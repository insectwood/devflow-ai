package com.insectwood.devflow.llm;

import java.io.InterruptedIOException;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.stream.Collectors;

import com.anthropic.backends.AnthropicBackend;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.AnthropicClientImpl;
import com.anthropic.client.okhttp.OkHttpClient;
import com.anthropic.core.ClientOptions;
import com.anthropic.core.LogLevel;
import com.anthropic.core.RequestOptions;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.insectwood.devflow.llm.LlmException.FailureClass;

/**
 * Thin layer over the official SDK. One call is one HTTP request: no SDK retries and no redirects.
 * Thinking cannot be turned off on the model, so no thinking or sampling setting is sent and only
 * text blocks are read.
 */
class AnthropicLlmClient implements LlmClient {

    private final LlmProperties properties;
    private final AnthropicClient client;

    AnthropicLlmClient(LlmProperties properties) {
        this.properties = properties;
        // Everything comes from the application settings; fromEnv() is not used
        this.client = properties.apiKey().isEmpty() ? null : create(properties);
    }

    /** What AnthropicOkHttpClient.builder() does, with the HTTP client wrapped in between. */
    private static AnthropicClient create(LlmProperties properties) {
        AnthropicBackend backend = AnthropicBackend.builder()
                .apiKey(properties.apiKey())
                .baseUrl(properties.baseUrl())
                .build();
        OkHttpClient http = OkHttpClient.builder().backend(backend).build();
        ClientOptions.Builder options = ClientOptions.builder()
                .httpClient(new SingleSendHttpClient(http))
                .baseUrl(properties.baseUrl())
                .maxRetries(0)
                // ANTHROPIC_LOG would otherwise print prompts and answers, bypassing log masking
                .logLevel(LogLevel.OFF);
        backend.applyCredentials(http, options);
        return new AnthropicClientImpl(options.build());
    }

    @Override
    public String model() {
        return properties.model();
    }

    @Override
    public boolean isConfigured() {
        return client != null;
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        if (client == null) {
            throw new IllegalStateException("The LLM API key is not set");
        }
        MessageCreateParams params = MessageCreateParams.builder()
                .model(properties.model())
                .maxTokens(request.maxTokens())
                .system(request.system())
                .addUserMessage(request.user())
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.of(properties.effort())).build())
                .build();
        RequestOptions options = RequestOptions.builder()
                .timeout(request.timeout())
                .followRedirects(false)
                .build();
        try {
            return read(client.messages().create(params, options));
        } catch (AnthropicServiceException e) {
            throw httpFailure(e);
        } catch (AnthropicIoException e) {
            throw ioFailure(e);
        } catch (AnthropicInvalidDataException e) {
            throw new LlmException(FailureClass.INVALID_RESPONSE, "unreadable response");
        } catch (AnthropicException e) {
            throw new LlmException(FailureClass.CLIENT_ERROR, e.getClass().getSimpleName());
        }
    }

    /** Checks the stop reason before the content is used. Missing fields throw invalid-data errors. */
    private static LlmResponse read(Message message) {
        long inputTokens = message.usage().inputTokens();
        long outputTokens = message.usage().outputTokens();
        StopReason stopReason = message.stopReason()
                .orElseThrow(() -> new LlmException(FailureClass.INVALID_RESPONSE, "no stop_reason"));
        if (!StopReason.END_TURN.equals(stopReason)) {
            FailureClass failure = StopReason.MAX_TOKENS.equals(stopReason) ? FailureClass.TRUNCATED
                    : StopReason.REFUSAL.equals(stopReason) ? FailureClass.REFUSAL
                    : FailureClass.CLIENT_ERROR;
            throw new LlmException(failure, "stop_reason " + stopReason.asString(), null, inputTokens, outputTokens);
        }
        // Thinking blocks come first and are not kept
        String text = message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(block -> block.text())
                .collect(Collectors.joining());
        return new LlmResponse(text, stopReason.asString(), inputTokens, outputTokens);
    }

    private static LlmException httpFailure(AnthropicServiceException e) {
        int status = e.statusCode();
        FailureClass failure = status == 429 ? FailureClass.API_RATE_LIMIT
                : status >= 500 ? FailureClass.API_5XX
                : FailureClass.CLIENT_ERROR;
        return new LlmException(failure, "HTTP " + status,
                retryAfter(e.headers().values("retry-after").stream().findFirst().orElse(null)), null, null);
    }

    private static LlmException ioFailure(AnthropicIoException e) {
        for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
            // SocketTimeoutException and the call timeout are both interrupted I/O
            if (cause instanceof InterruptedIOException) {
                return new LlmException(FailureClass.TIMEOUT, "timed out");
            }
        }
        return new LlmException(FailureClass.NETWORK, "connection failed");
    }

    /** Seconds or an HTTP date; anything else is ignored. */
    private static Duration retryAfter(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Duration.ofSeconds(Math.max(0, Long.parseLong(value.strip())));
        } catch (NumberFormatException notSeconds) {
            try {
                Duration wait = Duration.between(ZonedDateTime.now(),
                        ZonedDateTime.parse(value.strip(), DateTimeFormatter.RFC_1123_DATE_TIME));
                return wait.isNegative() ? Duration.ZERO : wait;
            } catch (DateTimeParseException notADate) {
                return null;
            }
        }
    }
}
