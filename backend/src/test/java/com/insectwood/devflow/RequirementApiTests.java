package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** REQ-004: requirement registration, editing and deletion (TC-025 to 033). */
class RequirementApiTests extends ApiTestSupport {

    private static final String BROKEN_JSON = "{\"title\":";

    @Test
    void tc025_newRequirementsAreDraftAndListedInNumberOrder() throws Exception {
        Session pm = newSession();
        String project = newProject(pm);

        HttpResponse<String> created = call(pm, "POST", requirementsPath(project),
                requirement("  受注登録  ", "FUNCTIONAL", " 受注を登録する。\n在庫を引き当てる。 "));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(body(created).get("code").asString()).isEqualTo("REQ-001");
        assertThat(body(created).get("status").asString()).isEqualTo("DRAFT");
        assertThat(body(created).get("title").asString()).isEqualTo("受注登録");
        assertThat(body(created).get("original_text").asString()).isEqualTo("受注を登録する。\n在庫を引き当てる。");
        assertThat(body(created).get("acceptance_conditions")).isEmpty();
        assertThat(body(created).get("created_at").asString()).isNotBlank();

        call(pm, "POST", requirementsPath(project), requirement("性能", "NON_FUNCTIONAL", "1秒以内に応答する。"));
        var list = body(get(pm, requirementsPath(project)));
        assertThat(list.valueStream().map(r -> r.get("code").asString())).containsExactly("REQ-001", "REQ-002");
        assertThat(list.get(1).get("category").asString()).isEqualTo("NON_FUNCTIONAL");

        // Numbers are per project
        String other = newProject(pm);
        assertThat(body(createRequirement(pm, other, "別案件")).get("code").asString()).isEqualTo("REQ-001");
    }

    @Test
    void tc026_inputRules() throws Exception {
        Session pm = newSession();
        String project = newProject(pm);
        // A supplementary character counts as one, as in the database
        String title = "𠮷".repeat(100);
        String text = "あ".repeat(2000);
        HttpResponse<String> accepted = call(pm, "POST", requirementsPath(project),
                requirement(title, "FUNCTIONAL", " " + text + " "));
        assertThat(accepted.statusCode()).as(accepted.body()).isEqualTo(201);
        String id = body(accepted).get("id").asString();

        Map<String, List<String>> invalid = new LinkedHashMap<>();
        invalid.put(requirement(title + "a", "FUNCTIONAL", "a"), List.of("title"));
        invalid.put(requirement(" 　 ", "FUNCTIONAL", "a"), List.of("title"));
        invalid.put(requirement("a", "FUNCTIONAL", text + "a"), List.of("original_text"));
        invalid.put(requirement("a", "FUNCTIONAL", " \n "), List.of("original_text"));
        invalid.put(requirement("a", "OTHER", "a"), List.of("category"));
        invalid.put(requirement("a\u0000", "FUNCTIONAL", "a"), List.of("title"));
        invalid.put(requirement("a", "FUNCTIONAL\u0000", "a"), List.of("category"));
        invalid.put(requirement("a", "FUNCTIONAL", "a\u0000b"), List.of("original_text"));
        invalid.put("{}", List.of("title", "category", "original_text"));

        for (var entry : invalid.entrySet()) {
            for (var response : List.of(
                    call(pm, "POST", requirementsPath(project), entry.getKey()),
                    call(pm, "PUT", requirementPath(id), entry.getKey()))) {
                assertError(response, 400, "VALIDATION_ERROR");
                assertThat(body(response).get("details").valueStream().map(d -> d.get("field").asString()))
                        .as(entry.getKey())
                        .containsExactlyElementsOf(entry.getValue());
            }
        }
        assertThat(body(get(pm, requirementsPath(project)))).hasSize(1);
    }

    @Test
    void tc027_nonMemberGetsTheSameNotFoundFromEveryRequirementApi() throws Exception {
        Session pm = newSession();
        Session outsider = newSession();
        String project = newProject(pm);
        String id = newRequirement(pm, project, "受注登録");
        String unknown = UUID.randomUUID().toString();
        String valid = requirement("a", "FUNCTIONAL", "a");

        List<HttpResponse<String>> responses = new ArrayList<>();
        for (String target : List.of(project, unknown, "not-a-uuid")) {
            responses.add(get(outsider, requirementsPath(target)));
            responses.add(call(outsider, "POST", requirementsPath(target), valid));
            responses.add(call(outsider, "POST", requirementsPath(target), BROKEN_JSON));
        }
        for (String target : List.of(id, unknown, "not-a-uuid")) {
            responses.add(call(outsider, "PUT", requirementPath(target), valid));
            responses.add(call(outsider, "PUT", requirementPath(target), BROKEN_JSON));
            responses.add(call(outsider, "DELETE", requirementPath(target), null));
        }
        // The PM of the project gets the same answer for an ID that does not exist
        responses.add(call(pm, "PUT", requirementPath(unknown), BROKEN_JSON));

        for (var response : responses) {
            assertError(response, 404, "NOT_FOUND");
            assertThat(response.body()).isEqualTo(responses.get(0).body());
        }
        assertThat(body(get(pm, requirementsPath(project))).get(0).get("title").asString()).isEqualTo("受注登録");
    }

    @ParameterizedTest
    @ValueSource(strings = { "PMO", "CUSTOMER", "VIEWER" })
    void tc027_memberWithoutPmMayReadButNotChange(String role) throws Exception {
        Session pm = newSession();
        Session member = newSession();
        String project = newProject(pm);
        String id = newRequirement(pm, project, "受注登録");
        addRole(pm, project, member, role);
        String valid = requirement("a", "FUNCTIONAL", "a");

        assertThat(get(member, requirementsPath(project)).statusCode()).isEqualTo(200);
        for (String body : List.of(valid, BROKEN_JSON)) {
            assertError(call(member, "POST", requirementsPath(project), body), 403, "FORBIDDEN");
            assertError(call(member, "PUT", requirementPath(id), body), 403, "FORBIDDEN");
        }
        assertError(call(member, "DELETE", requirementPath(id), null), 403, "FORBIDDEN");
    }

    @Test
    void tc029_changedContentReturnsToDraftAndClearsAcceptanceConditions() throws Exception {
        Session pm = newSession();
        String project = newProject(pm);
        String id = newRequirement(pm, project, "受注登録");
        String[][] changes = {
            { "受注変更", "FUNCTIONAL", "受注を登録する。" },
            { "受注変更", "NON_FUNCTIONAL", "受注を登録する。" },
            { "受注変更", "NON_FUNCTIONAL", "受注を取り消す。" },
        };

        for (String[] change : changes) {
            markAnalyzed(id);
            var current = body(get(pm, requirementsPath(project))).get(0);
            var same = call(pm, "PUT", requirementPath(id), requirement(" " + current.get("title").asString(),
                    current.get("category").asString(), current.get("original_text").asString() + "\n"));
            assertThat(same.statusCode()).isEqualTo(200);
            assertThat(body(same).get("status").asString()).isEqualTo("ANALYZED");
            assertThat(body(same).get("acceptance_conditions")).hasSize(1);

            var changed = call(pm, "PUT", requirementPath(id), requirement(change[0], change[1], change[2]));
            assertThat(changed.statusCode()).isEqualTo(200);
            assertThat(body(changed).get("status").asString()).isEqualTo("DRAFT");
            assertThat(body(changed).get("acceptance_conditions")).isEmpty();
            assertThat(body(get(pm, requirementsPath(project))).get(0)).isEqualTo(body(changed));
        }
    }

    @Test
    void tc030_deletionIsLogicalAndNumbersAreNotReused() throws Exception {
        Session pm = newSession();
        String project = newProject(pm);
        newRequirement(pm, project, "一");
        String second = newRequirement(pm, project, "二");

        assertThat(call(pm, "DELETE", requirementPath(second), null).statusCode()).isEqualTo(204);

        assertThat(body(get(pm, requirementsPath(project)))).hasSize(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM requirements WHERE id = ?::uuid AND deleted_at IS NOT NULL",
                Integer.class, second)).isEqualTo(1);
        assertError(call(pm, "PUT", requirementPath(second), requirement("a", "FUNCTIONAL", "a")),
                404, "NOT_FOUND");
        assertError(call(pm, "DELETE", requirementPath(second), null), 404, "NOT_FOUND");
        assertThat(body(createRequirement(pm, project, "三")).get("code").asString()).isEqualTo("REQ-003");
    }

    @Test
    void tc031_limitCountsOnlyRequirementsThatAreNotDeleted() throws Exception {
        Session pm = newSession();
        String project = newProject(pm);
        String first = newRequirement(pm, project, "1");
        for (int i = 2; i <= 30; i++) {
            newRequirement(pm, project, String.valueOf(i));
        }

        var refused = createRequirement(pm, project, "31");
        assertError(refused, 409, "REQUIREMENT_LIMIT");
        assertThat(body(refused).get("details").get("limit").asInt()).isEqualTo(30);

        call(pm, "DELETE", requirementPath(first), null);
        assertThat(body(createRequirement(pm, project, "31")).get("code").asString()).isEqualTo("REQ-031");
    }

    @ParameterizedTest
    @ValueSource(strings = { "IN_REVIEW", "APPROVED" })
    void tc032_requirementsAreLockedDuringAndAfterReview(String status) throws Exception {
        Session pm = newSession();
        String project = newProject(pm);
        String id = newRequirement(pm, project, "受注登録");

        // The other phase does not lock requirements
        setDeliverableStatus(project, "BASIC_DESIGN", status);
        newRequirement(pm, project, "二");

        setDeliverableStatus(project, "REQUIREMENTS", status);
        assertChangesRefused(pm, project, id, "DELIVERABLE_LOCKED");
        // Input is checked before the lock state
        assertError(call(pm, "POST", requirementsPath(project), "{}"), 400, "VALIDATION_ERROR");
    }

    @Test
    void tc033_changesAreRefusedWhileAnAiRunIsActive() throws Exception {
        Session pm = newSession();
        String project = newProject(pm);
        String id = newRequirement(pm, project, "受注登録");

        setActiveRun(project, "1 hour");
        assertChangesRefused(pm, project, id, "RUN_IN_PROGRESS");

        setActiveRun(project, "-1 second");
        assertThat(createRequirement(pm, project, "二").statusCode()).isEqualTo(201);
        assertThat(call(pm, "PUT", requirementPath(id), requirement("a", "FUNCTIONAL", "a")).statusCode())
                .isEqualTo(200);
        assertThat(call(pm, "DELETE", requirementPath(id), null).statusCode()).isEqualTo(204);
    }

    private void assertChangesRefused(Session pm, String project, String id, String code) throws Exception {
        String before = get(pm, requirementsPath(project)).body();
        assertError(createRequirement(pm, project, "追加"), 409, code);
        assertError(call(pm, "PUT", requirementPath(id), requirement("a", "FUNCTIONAL", "a")), 409, code);
        assertError(call(pm, "DELETE", requirementPath(id), null), 409, code);
        assertThat(get(pm, requirementsPath(project)).body()).isEqualTo(before);
    }

    private void markAnalyzed(String requirementId) {
        jdbc.update("""
                UPDATE requirements SET status = 'ANALYZED', acceptance_conditions = '["条件"]'
                WHERE id = ?::uuid
                """, requirementId);
    }

    private void setDeliverableStatus(String projectId, String type, String status) {
        jdbc.update("UPDATE deliverables SET status = ? WHERE project_id = ?::uuid AND type = ?",
                status, projectId, type);
    }

    private void setActiveRun(String projectId, String expiresIn) {
        jdbc.update("""
                UPDATE projects SET active_run_id = gen_random_uuid(), active_run_expires_at = now() + ?::interval
                WHERE id = ?::uuid
                """, expiresIn, projectId);
    }
}
