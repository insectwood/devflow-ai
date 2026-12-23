package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Signed-in HTTP calls and project fixtures shared by the API tests. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class ApiTestSupport {

    protected static final String PASSWORD = "correct-horse-battery";

    protected record Session(String userId, String loginId, String token, String csrf) {
    }

    protected final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected ObjectMapper objectMapper;

    @DynamicPropertySource
    static void jwtSecret(DynamicPropertyRegistry registry) {
        registry.add("app.auth.jwt-secret", () -> "k".repeat(48));
    }

    protected Session newSession() throws Exception {
        String loginId = "u-" + UUID.randomUUID().toString().substring(0, 12);
        String credentials = json("login_id", loginId, "password", PASSWORD, "display_name", "テスト利用者");
        assertThat(anonymous("/api/auth/signup", credentials).statusCode()).isEqualTo(201);
        HttpResponse<String> login = anonymous("/api/auth/login", credentials);
        String token = cookie(login, "devflow_token");
        HttpResponse<String> me = send(HttpRequest.newBuilder(uri("/api/me"))
                .header("Cookie", "devflow_token=" + token)
                .build());
        return new Session(body(login).get("id").asString(), loginId, token, cookie(me, "XSRF-TOKEN"));
    }

    protected HttpResponse<String> anonymous(String path, String body) throws Exception {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build());
    }

    protected HttpRequest request(Session session, String method, String path, String body) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Cookie", "devflow_token=" + session.token() + "; XSRF-TOKEN=" + session.csrf())
                .header("X-XSRF-TOKEN", session.csrf());
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return builder.build();
    }

    protected HttpResponse<String> call(Session session, String method, String path, String body) throws Exception {
        return send(request(session, method, path, body));
    }

    protected HttpResponse<String> get(Session session, String path) throws Exception {
        return call(session, "GET", path, null);
    }

    protected CompletableFuture<HttpResponse<String>> callAsync(Session session, String method, String path,
            String body) {
        return client.sendAsync(request(session, method, path, body), HttpResponse.BodyHandlers.ofString());
    }

    protected String newProject(Session pm) throws Exception {
        HttpResponse<String> response = call(pm, "POST", "/api/projects",
                json("name", "受発注システム刷新", "description", "架空の案件"));
        assertThat(response.statusCode()).isEqualTo(201);
        return body(response).get("id").asString();
    }

    protected HttpResponse<String> addRole(Session actor, String projectId, Session user, String role)
            throws Exception {
        return call(actor, "POST", "/api/projects/" + projectId + "/members",
                json("login_id", user.loginId(), "role", role));
    }

    protected String requirement(String title, String category, String originalText) {
        return json("title", title, "category", category, "original_text", originalText);
    }

    protected HttpResponse<String> createRequirement(Session actor, String projectId, String title)
            throws Exception {
        return call(actor, "POST", requirementsPath(projectId), requirement(title, "FUNCTIONAL", "受注を登録する。"));
    }

    protected String newRequirement(Session actor, String projectId, String title) throws Exception {
        HttpResponse<String> response = createRequirement(actor, projectId, title);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return body(response).get("id").asString();
    }

    protected static String requirementsPath(String projectId) {
        return "/api/projects/" + projectId + "/requirements";
    }

    protected static String requirementPath(String requirementId) {
        return "/api/requirements/" + requirementId;
    }

    protected static String rolePath(String projectId, Session user, String role) {
        return "/api/projects/" + projectId + "/members/" + user.userId() + "/" + role;
    }

    protected int countRole(String projectId, String role) {
        return jdbc.queryForObject("SELECT count(*) FROM project_members WHERE project_id = ?::uuid AND role = ?",
                Integer.class, projectId, role);
    }

    protected String json(String... pairs) {
        var node = objectMapper.createObjectNode();
        for (int i = 0; i < pairs.length; i += 2) {
            node.put(pairs[i], pairs[i + 1]);
        }
        return node.toString();
    }

    protected JsonNode body(HttpResponse<String> response) {
        return objectMapper.readTree(response.body());
    }

    protected void assertError(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(body(response).get("code").asString()).isEqualTo(code);
    }

    protected URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    protected HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    protected void awaitBlockedSessions(int expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        Integer blocked = 0;
        while (System.nanoTime() < deadline) {
            blocked = jdbc.queryForObject("""
                    SELECT count(*) FROM pg_stat_activity
                    WHERE datname = current_database() AND wait_event_type = 'Lock'
                    """, Integer.class);
            if (blocked == expected) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError(expected + " sessions should be waiting for a lock, found " + blocked);
    }

    private static String cookie(HttpResponse<String> response, String name) {
        return response.headers().allValues("set-cookie").stream()
                .filter(c -> c.startsWith(name + "="))
                .findFirst()
                .map(c -> c.split(";", 2)[0].substring(name.length() + 1))
                .orElseThrow(() -> new AssertionError("No cookie " + name));
    }
}
