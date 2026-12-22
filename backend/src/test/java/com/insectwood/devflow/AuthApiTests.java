package com.insectwood.devflow;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** REQ-001, NFR-001: DES-API-001 to 004 over real HTTP. */
@ExtendWith(OutputCaptureExtension.class)
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthApiTests {

    private static final String SECRET = "k".repeat(48);
    private static final String PASSWORD = "correct-horse-battery";

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @DynamicPropertySource
    static void jwtSecret(DynamicPropertyRegistry registry) {
        registry.add("app.auth.jwt-secret", () -> SECRET);
    }

    @Test
    void tc001_signupCreatesUserAndStoresOnlyBcryptHash() throws Exception {
        String loginId = newLoginId();

        HttpResponse<String> response = signup(loginId, PASSWORD, "  山田 太郎  ");

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json(response).get("login_id").asString()).isEqualTo(loginId);
        assertThat(json(response).get("display_name").asString()).isEqualTo("山田 太郎");
        assertThat(response.headers().allValues("set-cookie")).noneMatch(c -> c.startsWith("devflow_token="));
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE login_id = ?", String.class, loginId);
        assertThat(hash).startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void tc002_duplicateLoginIdIsRejected() throws Exception {
        String loginId = newLoginId();
        signup(loginId, PASSWORD, "A");

        HttpResponse<String> response = signup(loginId, PASSWORD, "B");

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(json(response).get("code").asString()).isEqualTo("LOGIN_ID_TAKEN");
    }

    @Test
    void tc002_onlyOneOfConcurrentSignupsSucceeds() {
        String body = signupBody(newLoginId(), PASSWORD, "A");

        List<CompletableFuture<HttpResponse<String>>> futures = IntStream.range(0, 8)
                .mapToObj(i -> client.sendAsync(jsonPost("/api/auth/signup", body), HttpResponse.BodyHandlers.ofString()))
                .toList();

        assertThat(futures.stream().map(f -> f.join().statusCode()).sorted().toList())
                .containsExactly(201, 409, 409, 409, 409, 409, 409, 409);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
        "abc, correct-horse-battery, Name, login_id",
        "abcdefghijklmnopqrstuvwxyz12345, correct-horse-battery, Name, login_id",
        "Upper-case, correct-horse-battery, Name, login_id",
        "has space, correct-horse-battery, Name, login_id",
        "null, correct-horse-battery, Name, login_id",
        "valid-id, elevenchars, Name, password",
        "valid-id, null, Name, password",
        "valid-id, correct-horse-battery, '   ', display_name",
        "valid-id, correct-horse-battery, null, display_name",
        "valid-id, correct-horse-battery, 123456789012345678901234567890123456789012345678901, display_name"
    })
    void tc003_invalidSignupNamesTheField(String loginId, String password, String name, String field)
            throws Exception {
        assertInvalidField(signup(loginId, password, name), field);
    }

    @Test
    void tc003_passwordLimitIsSeventyTwoUtf8Bytes() throws Exception {
        assertInvalidField(signup(newLoginId(), "a".repeat(73), "A"), "password");
        assertInvalidField(signup(newLoginId(), "あ".repeat(25), "A"), "password"); // 75 bytes
        assertThat(signup(newLoginId(), "a".repeat(72), "A").statusCode()).isEqualTo(201);
        assertThat(signup(newLoginId(), "a".repeat(12), "A").statusCode()).isEqualTo(201);
    }

    @Test
    void tc004_loginSetsProtectedCookie() throws Exception {
        String loginId = newUser();

        HttpResponse<String> response = login(loginId, PASSWORD);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).get("login_id").asString()).isEqualTo(loginId);
        assertThat(setCookie(response, "devflow_token"))
                .contains("HttpOnly", "SameSite=Strict", "Secure", "Path=/", "Max-Age=7200");
    }

    @Test
    void tc005_unknownIdAndWrongPasswordGiveTheSameResponse() throws Exception {
        HttpResponse<String> wrongPassword = login(newUser(), "wrong-password-value");
        HttpResponse<String> unknownId = login(newLoginId(), PASSWORD);

        assertThat(wrongPassword.statusCode()).isEqualTo(401);
        assertThat(unknownId.statusCode()).isEqualTo(401);
        assertThat(unknownId.body()).isEqualTo(wrongPassword.body());
        assertThat(json(unknownId).get("message_key").asString()).isEqualTo("error.login_failed");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"login_id\":\"\",\"password\":\"x\"}", "{\"login_id\":\"abcd\"}", "{not json"})
    void tc005_emptyOrMalformedLoginIsBadRequest(String body) throws Exception {
        HttpResponse<String> response = send(jsonPost("/api/auth/login", body));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).get("code").asString()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void tc006_meWithoutTokenIsUnauthenticated() throws Exception {
        HttpResponse<String> response = send(get("/api/me").build());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(json(response).get("code").asString()).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    void tc007_expiredOrForgedTokenIsRejectedButLoginStillWorks() throws Exception {
        String loginId = newUser();
        UUID userId = jdbc.queryForObject("SELECT id FROM users WHERE login_id = ?", UUID.class, loginId);
        Instant now = Instant.now();
        String expired = token(SECRET, userId, now.minusSeconds(10));
        String forged = token("z".repeat(48), userId, now.plusSeconds(600));
        String valid = token(SECRET, userId, now.plusSeconds(600));

        assertThat(me(valid).statusCode()).isEqualTo(200);
        for (String bad : List.of(expired, forged, "garbage")) {
            assertThat(me(bad).statusCode()).isEqualTo(401);
            HttpRequest loginWithBadCookie = HttpRequest.newBuilder(uri("/api/auth/login"))
                    .header("Content-Type", "application/json")
                    .header("Cookie", "devflow_token=" + bad)
                    .POST(HttpRequest.BodyPublishers.ofString(loginBody(loginId, PASSWORD)))
                    .build();
            assertThat(send(loginWithBadCookie).statusCode()).isEqualTo(200);
        }
    }

    @Test
    void tc008_logoutRequiresTheCsrfHeader() throws Exception {
        String token = cookieValue(login(newUser(), PASSWORD), "devflow_token");

        // Checked first and without any CSRF cookie, so that disabled protection shows up here as 204.
        HttpResponse<String> forgedRequest = send(HttpRequest.newBuilder(uri("/api/auth/logout"))
                .header("Cookie", "devflow_token=" + token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build());
        assertThat(forgedRequest.statusCode()).isEqualTo(403);

        String csrf = cookieValue(me(token), "XSRF-TOKEN");
        HttpRequest.Builder logout = HttpRequest.newBuilder(uri("/api/auth/logout"))
                .header("Cookie", "devflow_token=" + token + "; XSRF-TOKEN=" + csrf)
                .POST(HttpRequest.BodyPublishers.noBody());

        HttpResponse<String> withoutHeader = send(logout.build());
        HttpResponse<String> wrongHeader = send(logout.copy().header("X-XSRF-TOKEN", "wrong").build());
        HttpResponse<String> withHeader = send(logout.copy().header("X-XSRF-TOKEN", csrf).build());

        assertThat(withoutHeader.statusCode()).isEqualTo(403);
        assertThat(json(withoutHeader).get("code").asString()).isEqualTo("FORBIDDEN");
        assertThat(wrongHeader.statusCode()).isEqualTo(403);
        assertThat(withHeader.statusCode()).isEqualTo(204);
        assertThat(setCookie(withHeader, "devflow_token")).contains("Max-Age=0");
    }

    @ParameterizedTest
    @CsvSource({
        "/api/auth/signup, text/plain",
        "/api/auth/signup, application/x-www-form-urlencoded",
        "/api/auth/login, text/plain",
        "/api/auth/login, application/x-www-form-urlencoded"
    })
    void tc009_nonJsonContentIsUnsupported(String path, String contentType) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString("login_id=abcd&password=x"))
                .build();

        HttpResponse<String> response = send(request);

        assertThat(response.statusCode()).isEqualTo(415);
        assertThat(json(response).get("code").asString()).isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void tc011_passwordsAndTokensAreNotLoggedOrEchoed(CapturedOutput output) throws Exception {
        String secretPassword = "s3cret-marker-" + UUID.randomUUID();
        String shortPassword = "pw-marker";
        String forgedToken = token("z".repeat(48), UUID.randomUUID(), Instant.now().plusSeconds(600));
        String loginId = newUser();

        List<HttpResponse<String>> failures = List.of(
                signup("x", shortPassword, "A"),
                login(loginId, secretPassword),
                send(jsonPost("/api/auth/login", "{\"password\":\"" + secretPassword)),
                me(forgedToken));
        String issuedToken = cookieValue(login(loginId, PASSWORD), "devflow_token");

        for (HttpResponse<String> response : failures) {
            assertThat(response.statusCode()).isBetween(400, 401);
            assertThat(response.body()).doesNotContain(secretPassword, shortPassword, forgedToken);
        }
        assertThat(output.getAll())
                .doesNotContain(secretPassword, shortPassword, forgedToken, issuedToken, PASSWORD);
    }

    @Test
    void tc012_loginScreenOpensDirectlyAndUnknownApiIsNotFound() throws Exception {
        HttpResponse<String> screen = send(get("/login").build());
        String token = cookieValue(login(newUser(), PASSWORD), "devflow_token");
        HttpResponse<String> unknown = send(get("/api/unknown").header("Cookie", "devflow_token=" + token).build());

        assertThat(screen.statusCode()).isEqualTo(200);
        assertThat(screen.body()).contains("test fixture for static serving");
        assertThat(unknown.statusCode()).isEqualTo(404);
        assertThat(json(unknown).get("code").asString()).isEqualTo("NOT_FOUND");
    }

    private static String newLoginId() {
        return "u-" + UUID.randomUUID().toString().substring(0, 12);
    }

    private String newUser() throws Exception {
        String loginId = newLoginId();
        assertThat(signup(loginId, PASSWORD, "A").statusCode()).isEqualTo(201);
        return loginId;
    }

    private void assertInvalidField(HttpResponse<String> response, String field) {
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).get("code").asString()).isEqualTo("VALIDATION_ERROR");
        assertThat(json(response).get("details").get(0).get("field").asString()).isEqualTo(field);
    }

    private String signupBody(String loginId, String password, String name) {
        var body = objectMapper.createObjectNode();
        body.put("login_id", loginId);
        body.put("password", password);
        body.put("display_name", name);
        return body.toString();
    }

    private String loginBody(String loginId, String password) {
        var body = objectMapper.createObjectNode();
        body.put("login_id", loginId);
        body.put("password", password);
        return body.toString();
    }

    private HttpResponse<String> signup(String loginId, String password, String name) throws Exception {
        return send(jsonPost("/api/auth/signup", signupBody(loginId, password, name)));
    }

    private HttpResponse<String> login(String loginId, String password) throws Exception {
        return send(jsonPost("/api/auth/login", loginBody(loginId, password)));
    }

    private HttpResponse<String> me(String token) throws Exception {
        return send(get("/api/me").header("Cookie", "devflow_token=" + token).build());
    }

    private static String token(String secret, UUID userId, Instant expiresAt) {
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA256")));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(userId.toString())
                .issuedAt(expiresAt.minusSeconds(3600))
                .expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private HttpRequest.Builder get(String path) {
        return HttpRequest.newBuilder(uri(path)).GET();
    }

    private HttpRequest jsonPost(String path, String body) {
        return HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) {
        return objectMapper.readTree(response.body());
    }

    private static String setCookie(HttpResponse<String> response, String name) {
        return response.headers().allValues("set-cookie").stream()
                .filter(cookie -> cookie.startsWith(name + "="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No cookie " + name));
    }

    private static String cookieValue(HttpResponse<String> response, String name) {
        return setCookie(response, name).split(";", 2)[0].substring(name.length() + 1);
    }
}
