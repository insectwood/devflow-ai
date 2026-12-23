package com.insectwood.devflow.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import com.insectwood.devflow.llm.LlmException.FailureClass;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** TC-035 to TC-037: the real SDK against a local mock of the Messages API. */
class AnthropicLlmClientTests {

    private final AtomicInteger requests = new AtomicInteger();
    private ExecutorService executor;
    private HttpServer server;
    private volatile HttpHandler handler;
    private volatile String requestBody;
    private volatile Headers requestHeaders;

    @BeforeEach
    void startServer() throws IOException {
        executor = Executors.newVirtualThreadPerTaskExecutor();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(executor);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            requestHeaders = exchange.getRequestHeaders();
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            handler.handle(exchange);
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        executor.shutdownNow();
    }

    static Stream<Arguments> httpFailures() {
        return Stream.of(
                Arguments.of("429", 429, Map.of("retry-after", "1"), FailureClass.API_RATE_LIMIT),
                Arguments.of("500", 500, Map.of(), FailureClass.API_5XX),
                Arguments.of("529", 529, Map.of(), FailureClass.API_5XX),
                // The HTTP layer would resend these by itself if it were allowed to
                Arguments.of("503 retry-after 0", 503, Map.of("retry-after", "0"), FailureClass.API_5XX),
                Arguments.of("408", 408, Map.of(), FailureClass.CLIENT_ERROR),
                Arguments.of("307 redirect", 307, Map.of("location", "/v1/messages"), FailureClass.CLIENT_ERROR),
                Arguments.of("400", 400, Map.of(), FailureClass.CLIENT_ERROR),
                Arguments.of("401", 401, Map.of(), FailureClass.CLIENT_ERROR));
    }

    @ParameterizedTest(name = "TC-035 {0}")
    @MethodSource("httpFailures")
    void sendsOneRequestAndClassifiesHttpFailures(String name, int status, Map<String, String> headers,
            FailureClass expected) {
        handler = respond(status, headers,
                "{\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"mock\"}}");

        LlmException failure = fail(client(), Duration.ofSeconds(10));

        assertThat(failure.getFailureClass()).isEqualTo(expected);
        assertThat(requests).hasValue(1);
    }

    @Test
    void reportsTheRetryAfterOfARateLimit() {
        handler = respond(429, Map.of("retry-after", "7"), "{}");

        assertThat(fail(client(), Duration.ofSeconds(10)).getRetryAfter()).contains(Duration.ofSeconds(7));
    }

    @Test
    void tc035_timeoutSendsOneRequest() {
        handler = exchange -> {
            try {
                Thread.sleep(5_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };

        LlmException failure = fail(client(), Duration.ofSeconds(1));

        assertThat(failure.getFailureClass()).isEqualTo(FailureClass.TIMEOUT);
        assertThat(requests).hasValue(1);
    }

    @Test
    void tc035_droppedConnectionSendsOneRequest() {
        // Closing before any response header closes the socket
        handler = HttpExchange::close;

        LlmException failure = fail(client(), Duration.ofSeconds(10));

        assertThat(failure.getFailureClass()).isEqualTo(FailureClass.NETWORK);
        assertThat(requests).hasValue(1);
    }

    static Stream<String> unreadableBodies() {
        return Stream.of("<html>bad gateway</html>", "{\"id\":\"msg_1\",", "", "{}", message("null", "[]"));
    }

    @ParameterizedTest(name = "TC-035 unreadable 2xx: {0}")
    @MethodSource("unreadableBodies")
    void classifiesAnUnreadableSuccessResponse(String body) {
        handler = respond(200, Map.of(), body);

        LlmException failure = fail(client(), Duration.ofSeconds(10));

        assertThat(failure.getFailureClass()).isEqualTo(FailureClass.INVALID_RESPONSE);
        assertThat(failure.getFailureClass().retryable()).isTrue();
        assertThat(requests).hasValue(1);
    }

    @Test
    void tc036_readsOnlyTextFromAResponseThatStartsWithThinking() {
        handler = respond(200, Map.of(), message("\"end_turn\"",
                "[{\"type\":\"thinking\",\"thinking\":\"private\",\"signature\":\"s\"},"
                        + "{\"type\":\"text\",\"text\":\"回答\"},{\"type\":\"text\",\"text\":\"です\"}]"));

        LlmResponse response = client().complete(request(Duration.ofSeconds(10)));

        assertThat(response).isEqualTo(new LlmResponse("回答です", "end_turn", 12, 34));
    }

    static Stream<Arguments> stopReasons() {
        return Stream.of(
                Arguments.of("max_tokens", FailureClass.TRUNCATED),
                Arguments.of("refusal", FailureClass.REFUSAL),
                Arguments.of("model_context_window_exceeded", FailureClass.CLIENT_ERROR),
                Arguments.of("something_new", FailureClass.CLIENT_ERROR));
    }

    @ParameterizedTest(name = "TC-036 {0}")
    @MethodSource("stopReasons")
    void classifiesOtherStopReasonsAndKeepsTheUsage(String stopReason, FailureClass expected) {
        handler = respond(200, Map.of(), message("\"" + stopReason + "\"", "[]"));

        LlmException failure = fail(client(), Duration.ofSeconds(10));

        assertThat(failure.getFailureClass()).isEqualTo(expected);
        assertThat(failure.getInputTokens()).isEqualTo(12L);
        assertThat(failure.getOutputTokens()).isEqualTo(34L);
    }

    @Test
    void tc037_sendsModelMaxTokensAndEffortWithoutSamplingSettings() {
        handler = respond(200, Map.of(), message("\"end_turn\"", "[{\"type\":\"text\",\"text\":\"ok\"}]"));

        client().complete(request(Duration.ofSeconds(10)));

        // The SDK sends a configured key as a bearer token
        assertThat(requestHeaders.getFirst("authorization")).isEqualTo("Bearer test-key");
        assertThat(requestHeaders.getFirst("anthropic-version")).isNotBlank();
        JsonNode body = new ObjectMapper().readTree(requestBody);
        assertThat(body.path("model").asString()).isEqualTo("claude-sonnet-5-6");
        assertThat(body.path("max_tokens").asInt()).isEqualTo(1234);
        assertThat(body.path("output_config").path("effort").asString()).isEqualTo("medium");
        assertThat(body.path("system").asString()).isEqualTo("system prompt");
        assertThat(List.of("temperature", "top_p", "top_k", "thinking")).noneMatch(body::has);
    }

    private AnthropicLlmClient client() {
        return new AnthropicLlmClient(new LlmProperties(LlmProperties.Mode.ANTHROPIC, "test-key",
                "http://127.0.0.1:" + server.getAddress().getPort(), "claude-sonnet-5-6", "medium", 16_000, 80_000,
                30, Duration.ofSeconds(120), Duration.ofSeconds(240)));
    }

    private static LlmRequest request(Duration timeout) {
        return new LlmRequest("test", "system prompt", "user input", 1234, timeout);
    }

    private static LlmException fail(LlmClient client, Duration timeout) {
        return catchThrowableOfType(LlmException.class, () -> client.complete(request(timeout)));
    }

    private static String message(String stopReason, String content) {
        return "{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"claude-sonnet-5-6\","
                + "\"content\":" + content + ",\"stop_reason\":" + stopReason + ",\"stop_sequence\":null,"
                + "\"usage\":{\"input_tokens\":12,\"output_tokens\":34}}";
    }

    private static HttpHandler respond(int status, Map<String, String> headers, String body) {
        return exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            headers.forEach(exchange.getResponseHeaders()::add);
            exchange.getResponseHeaders().add("content-type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        };
    }
}
