package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.JsonNode;

/** REQ-002, 003, 014: DES-API-006 to 014 over real HTTP. */
class ProjectApiTests extends ApiTestSupport {

    private static final String BROKEN_JSON = "{not json";
    private static final String NUL = "a\u0000b";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void tc014_creationGivesPmRoleDefaultRoutesAndDraftDeliverables() throws Exception {
        Session pm = newSession();

        HttpResponse<String> created = call(pm, "POST", "/api/projects",
                json("name", "  受発注システム刷新  ", "description", "架空の案件"));

        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(body(created).get("name").asString()).isEqualTo("受発注システム刷新");
        assertThat(body(created).get("my_roles").toString()).isEqualTo("[\"PM\"]");
        String id = body(created).get("id").asString();

        JsonNode detail = body(get(pm, "/api/projects/" + id));
        assertThat(detail.get("phases").size()).isEqualTo(2);
        for (int i = 0; i < 2; i++) {
            JsonNode phase = detail.get("phases").get(i);
            assertThat(phase.get("type").asString()).isEqualTo(i == 0 ? "REQUIREMENTS" : "BASIC_DESIGN");
            assertThat(phase.get("status").asString()).isEqualTo("DRAFT");
            assertThat(phase.get("current_step").isNull()).isTrue();
            assertThat(phase.get("steps").toString()).isEqualTo(steps("PM", "PMO", "CUSTOMER"));
        }
        JsonNode routes = body(get(pm, "/api/projects/" + id + "/approval-routes"));
        assertThat(routes.size()).isEqualTo(2);
        assertThat(routes.get(1).get("steps").toString()).isEqualTo(steps("PM", "PMO", "CUSTOMER"));
        assertThat(jdbc.queryForList(
                "SELECT status || ':' || round_no FROM deliverables WHERE project_id = ?::uuid", String.class, id))
                .containsExactly("DRAFT:1", "DRAFT:1");
    }

    @Test
    void tc014_nameAndDescriptionLimits() throws Exception {
        Session pm = newSession();

        assertThat(create(pm, "あ".repeat(100), "a".repeat(1000)).statusCode()).isEqualTo(201);
        assertInvalid(create(pm, "あ".repeat(101), ""), "name");
        assertInvalid(create(pm, "   ", ""), "name");
        assertInvalid(create(pm, "ok", "a".repeat(1001)), "description");
        assertThat(call(pm, "POST", "/api/projects", "{\"name\":\"ok\"}").statusCode()).isEqualTo(201);
    }

    @Test
    void tc015_listShowsOnlyMyProjectsNewestFirst() throws Exception {
        Session pm = newSession();
        Session other = newSession();
        String first = newProject(pm);
        String second = newProject(pm);
        String othersProject = newProject(other);
        assertThat(addRole(other, othersProject, pm, "VIEWER").statusCode()).isEqualTo(201);
        newProject(other);

        JsonNode list = body(get(pm, "/api/projects"));

        List<String> ids = new ArrayList<>();
        list.forEach(project -> ids.add(project.get("id").asString()));
        assertThat(ids).containsExactly(othersProject, second, first);
        assertThat(list.get(0).get("my_roles").toString()).isEqualTo("[\"VIEWER\"]");
    }

    /** Walks the registered mappings, so an API added later is covered without changing this test. */
    @Test
    void tc016_nonMemberGetsTheSameNotFoundFromEveryProjectApi() throws Exception {
        Session pm = newSession();
        Session outsider = newSession();
        String id = newProject(pm);
        String missing = UUID.randomUUID().toString();
        int checked = 0;

        for (var mapping : mappings.getHandlerMethods().keySet()) {
            for (String pattern : mapping.getPatternValues()) {
                if (!pattern.startsWith("/api/projects/{")) {
                    continue;
                }
                for (var method : mapping.getMethodsCondition().getMethods()) {
                    String path = pattern.replace("{memberId}", pm.userId())
                            .replace("{role}", "PM")
                            .replace("{type}", "REQUIREMENTS");
                    String body = method.name().equals("GET") ? null : "{}";
                    var forExisting = call(outsider, method.name(), path.replace("{projectId}", id), body);
                    var forMissing = call(outsider, method.name(), path.replace("{projectId}", missing), body);

                    assertError(forExisting, 404, "NOT_FOUND");
                    assertThat(forExisting.body()).as(method + " " + pattern).isEqualTo(forMissing.body());
                    checked++;
                }
            }
        }
        assertThat(checked).isGreaterThanOrEqualTo(7);
        assertThat(countRole(id, "PM")).isEqualTo(1);
    }

    @Test
    void tc016_nonMemberGetsNotFoundWhateverTheInput() throws Exception {
        Session pm = newSession();
        Session outsider = newSession();
        String base = "/api/projects/" + newProject(pm);

        assertError(call(outsider, "PUT", base, BROKEN_JSON), 404, "NOT_FOUND");
        assertError(call(outsider, "POST", base + "/members", BROKEN_JSON), 404, "NOT_FOUND");
        assertError(call(outsider, "PUT", base + "/approval-routes/REQUIREMENTS", BROKEN_JSON), 404, "NOT_FOUND");
        assertError(call(outsider, "PUT", base + "/approval-routes/NOPE", "{}"), 404, "NOT_FOUND");
        assertError(call(outsider, "DELETE", base + "/members/x/NOPE", null), 404, "NOT_FOUND");
        assertError(get(outsider, base + "/unknown"), 404, "NOT_FOUND");
        assertError(get(outsider, "/api/projects/not-a-uuid"), 404, "NOT_FOUND");
        // A member with a malformed URL value gets the same answer
        assertError(call(pm, "PUT", base + "/approval-routes/NOPE", "{}"), 404, "NOT_FOUND");
        assertError(call(pm, "DELETE", base + "/members/x/PM", null), 404, "NOT_FOUND");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PMO", "CUSTOMER", "VIEWER"})
    void tc017_memberWithoutPmMayReadButNotChange(String role) throws Exception {
        Session pm = newSession();
        Session member = newSession();
        String id = newProject(pm);
        String base = "/api/projects/" + id;
        addRole(pm, id, member, role);

        for (String path : List.of(base, base + "/members", base + "/approval-routes")) {
            assertThat(get(member, path).statusCode()).isEqualTo(200);
        }
        assertError(call(member, "PUT", base, json("name", "x")), 403, "FORBIDDEN");
        assertError(addRole(member, id, member, "PM"), 403, "FORBIDDEN");
        assertError(call(member, "DELETE", rolePath(id, pm, "PM"), null), 403, "FORBIDDEN");
        assertError(call(member, "PUT", base + "/approval-routes/REQUIREMENTS", "{\"steps\":[\"PM\"]}"),
                403, "FORBIDDEN");
        assertError(call(member, "PUT", base, BROKEN_JSON), 403, "FORBIDDEN");
        assertError(call(member, "POST", base + "/members", BROKEN_JSON), 403, "FORBIDDEN");
        assertError(call(member, "PUT", base + "/approval-routes/REQUIREMENTS", BROKEN_JSON), 403, "FORBIDDEN");
        // The PM gets the input error
        assertError(call(pm, "PUT", base, BROKEN_JSON), 400, "VALIDATION_ERROR");
        assertThat(call(pm, "PUT", base, json("name", "新しい名前", "description", "")).statusCode())
                .isEqualTo(200);
        assertThat(body(get(member, base)).get("name").asString()).isEqualTo("新しい名前");
    }

    @Test
    void tc018_severalRolesDuplicateAndUnknownLoginId() throws Exception {
        Session pm = newSession();
        Session user = newSession();
        String id = newProject(pm);

        assertThat(addRole(pm, id, user, "PMO").statusCode()).isEqualTo(201);
        HttpResponse<String> second = addRole(pm, id, user, "CUSTOMER");

        assertThat(second.statusCode()).isEqualTo(201);
        assertThat(body(second).get("login_id").asString()).isEqualTo(user.loginId());
        assertThat(body(second).get("roles").toString()).isEqualTo("[\"PMO\",\"CUSTOMER\"]");
        assertError(addRole(pm, id, user, "PMO"), 409, "ROLE_ALREADY_ASSIGNED");
        assertInvalid(call(pm, "POST", "/api/projects/" + id + "/members",
                json("login_id", "nobody-here", "role", "PMO")), "login_id");
        assertInvalid(addRole(pm, id, user, "OWNER"), "role");

        JsonNode members = body(get(pm, "/api/projects/" + id + "/members"));
        assertThat(members.size()).isEqualTo(2);
        assertThat(members.get(1).get("display_name").asString()).isEqualTo("テスト利用者");

        assertThat(call(pm, "DELETE", rolePath(id, user, "PMO"), null).statusCode()).isEqualTo(204);
        assertError(call(pm, "DELETE", rolePath(id, user, "PMO"), null), 404, "NOT_FOUND");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"steps\":[]}",
        "{\"steps\":[\"PM\",\"PMO\",\"CUSTOMER\",\"PM\"]}",
        "{\"steps\":[\"VIEWER\"]}",
        "{\"steps\":[\"PM\",null]}",
        "{\"steps\":\"PM\"}"
    })
    void tc020_invalidRouteIsRejected(String body) throws Exception {
        Session pm = newSession();
        String id = newProject(pm);

        assertError(call(pm, "PUT", "/api/projects/" + id + "/approval-routes/REQUIREMENTS", body),
                400, "VALIDATION_ERROR");
        assertThat(historyOf(id)).isEmpty();
    }

    @Test
    void tc020_changeReplacesTheRouteAndKeepsHistory() throws Exception {
        Session pm = newSession();
        String id = newProject(pm);
        String path = "/api/projects/" + id + "/approval-routes/REQUIREMENTS";

        HttpResponse<String> changed = call(pm, "PUT", path, "{\"steps\":[\"PM\",\"PM\"]}");

        assertThat(changed.statusCode()).isEqualTo(200);
        assertThat(body(changed).get("steps").toString()).isEqualTo(steps("PM", "PM"));
        JsonNode routes = body(get(pm, "/api/projects/" + id + "/approval-routes"));
        assertThat(routes.get(0).get("steps").toString()).isEqualTo(steps("PM", "PM"));
        assertThat(routes.get(1).get("steps").toString()).isEqualTo(steps("PM", "PMO", "CUSTOMER"));

        // Same content: accepted, but no second history row
        assertThat(call(pm, "PUT", path, "{\"steps\":[\"PM\",\"PM\"]}").statusCode()).isEqualTo(200);
        assertThat(historyOf(id)).containsExactly(
                "[\"PM\", \"PMO\", \"CUSTOMER\"] -> [\"PM\", \"PM\"] by " + pm.userId());

        assertThat(call(pm, "PUT", path, "{\"steps\":[\"CUSTOMER\",\"PMO\",\"PM\"]}").statusCode())
                .isEqualTo(200);
        assertThat(historyOf(id)).hasSize(2);
    }

    @Test
    void tc021_reviewLocksRouteAndRoleRemovalButNotAdding() throws Exception {
        Session pm = newSession();
        Session user = newSession();
        String id = newProject(pm);
        String routes = "/api/projects/" + id + "/approval-routes/";
        addRole(pm, id, user, "PMO");
        setStatus(id, "REQUIREMENTS", "IN_REVIEW");

        assertError(call(pm, "PUT", routes + "REQUIREMENTS", "{\"steps\":[\"PM\"]}"), 409, "ROUTE_LOCKED");
        assertError(call(pm, "PUT", routes + "REQUIREMENTS", "{\"steps\":[\"PM\",\"PMO\",\"CUSTOMER\"]}"),
                409, "ROUTE_LOCKED");
        // Input is checked before the lock
        assertError(call(pm, "PUT", routes + "REQUIREMENTS", "{\"steps\":[]}"), 400, "VALIDATION_ERROR");
        assertThat(call(pm, "PUT", routes + "BASIC_DESIGN", "{\"steps\":[\"PM\"]}").statusCode()).isEqualTo(200);
        assertError(call(pm, "DELETE", rolePath(id, user, "PMO"), null), 409, "DELIVERABLE_LOCKED");
        // LAST_PM is reported before the review lock
        assertError(call(pm, "DELETE", rolePath(id, pm, "PM"), null), 409, "LAST_PM");
        assertThat(addRole(pm, id, user, "CUSTOMER").statusCode()).isEqualTo(201);

        setStatus(id, "REQUIREMENTS", "APPROVED");
        assertThat(call(pm, "PUT", routes + "REQUIREMENTS", "{\"steps\":[\"PM\"]}").statusCode()).isEqualTo(200);
        assertThat(call(pm, "DELETE", rolePath(id, user, "PMO"), null).statusCode()).isEqualTo(204);
    }

    @Test
    void tc024_nulCharacterIsInvalidInputEverywhere() throws Exception {
        String loginId = "u-" + UUID.randomUUID().toString().substring(0, 12);
        assertInvalid(anonymous("/api/auth/signup",
                json("login_id", NUL, "password", PASSWORD, "display_name", "A")), "login_id");
        assertInvalid(anonymous("/api/auth/signup",
                json("login_id", loginId, "password", PASSWORD + "\u0000", "display_name", "A")), "password");
        assertInvalid(anonymous("/api/auth/signup",
                json("login_id", loginId, "password", PASSWORD, "display_name", NUL)), "display_name");
        assertInvalid(anonymous("/api/auth/login", json("login_id", NUL, "password", PASSWORD)), "login_id");
        assertInvalid(anonymous("/api/auth/login", json("login_id", loginId, "password", NUL)), "password");

        Session pm = newSession();
        String base = "/api/projects/" + newProject(pm);
        assertInvalid(create(pm, NUL, ""), "name");
        assertInvalid(create(pm, "ok", NUL), "description");
        assertInvalid(call(pm, "PUT", base, json("name", NUL)), "name");
        assertInvalid(call(pm, "PUT", base, json("name", "ok", "description", NUL)), "description");
        assertInvalid(call(pm, "POST", base + "/members", json("login_id", NUL, "role", "PMO")), "login_id");
        assertInvalid(call(pm, "POST", base + "/members", json("login_id", pm.loginId(), "role", NUL)), "role");
        assertInvalid(call(pm, "PUT", base + "/approval-routes/REQUIREMENTS", "{\"steps\":[\"PM\\u0000\"]}"),
                "steps");
    }

    private HttpResponse<String> create(Session session, String name, String description) throws Exception {
        return call(session, "POST", "/api/projects", json("name", name, "description", description));
    }

    private void assertInvalid(HttpResponse<String> response, String field) {
        assertError(response, 400, "VALIDATION_ERROR");
        assertThat(body(response).get("details").get(0).get("field").asString()).isEqualTo(field);
    }

    private void setStatus(String projectId, String type, String status) {
        jdbc.update("UPDATE deliverables SET status = ? WHERE project_id = ?::uuid AND type = ?",
                status, projectId, type);
    }

    private List<String> historyOf(String projectId) {
        return jdbc.queryForList("""
                SELECT c.before_steps::text || ' -> ' || c.after_steps::text || ' by ' || c.changed_by
                FROM approval_route_changes c JOIN approval_routes r ON r.id = c.route_id
                WHERE r.project_id = ?::uuid ORDER BY c.created_at
                """, String.class, projectId);
    }

    private static String steps(String... roles) {
        StringBuilder expected = new StringBuilder("[");
        for (int i = 0; i < roles.length; i++) {
            expected.append(i == 0 ? "" : ",")
                    .append("{\"step_no\":").append(i + 1)
                    .append(",\"required_role\":\"").append(roles[i]).append("\"}");
        }
        return expected.append(']').toString();
    }
}
