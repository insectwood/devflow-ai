package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** Submission, approval, rejection, history and detail (REQ-007, 009, 010, 014). */
class ApprovalApiTests extends ApprovalTestSupport {

    @Test
    void tc071_submittingStartsStepOneAndTakesASnapshot() throws Exception {
        String second = newRequirement(pm, project, "出荷指示");
        String deleted = newRequirement(pm, project, "削除する要件");
        call(pm, "DELETE", requirementPath(deleted), null);
        analyzeAndAdopt();
        long before = rowVersion(requirements);

        JsonNode detail = ok(submit(pm, requirements));

        assertThat(detail.get("status").asString()).isEqualTo("IN_REVIEW");
        assertThat(detail.get("current_step").asInt()).isEqualTo(1);
        assertThat(detail.get("row_version").asLong()).isGreaterThan(before).isEqualTo(rowVersion(requirements));
        assertThat(recorded(requirements)).containsExactly("1 SUBMIT - -");
        assertThat(second).isNotEqualTo(deleted);
        assertThat(snapshot(1)).containsExactlyElementsOf(current());
    }

    @Test
    void tc072_eachUnmetConditionRefusesTheSubmission() throws Exception {
        // A requirement that was never analyzed is both unanalyzed and without criteria
        assertMissing("[{\"condition\":\"NOT_ANALYZED\",\"targets\":[\"REQ-001\"]},"
                + "{\"condition\":\"NO_ACCEPTANCE_CONDITIONS\",\"targets\":[\"REQ-001\"]}]");

        analyze(answer("REQ-001"));
        assertMissing("[{\"condition\":\"NO_ACCEPTANCE_CONDITIONS\",\"targets\":[\"REQ-001\"]}]");

        analyzeAndAdopt();
        jdbc.update("UPDATE requirements SET status = 'DRAFT' WHERE project_id = ?::uuid", project);
        assertMissing("[{\"condition\":\"NOT_ANALYZED\",\"targets\":[\"REQ-001\"]}]");

        jdbc.update("UPDATE requirements SET status = 'ANALYZED' WHERE project_id = ?::uuid", project);
        call(pm, "DELETE", rolePath(project, customer, "CUSTOMER"), null);
        assertMissing("[{\"condition\":\"ROLE_WITHOUT_MEMBER\",\"targets\":[\"CUSTOMER\"]}]");
    }

    @Test
    void tc072_severalUnmetConditionsAreReturnedAtOnce() throws Exception {
        call(pm, "DELETE", rolePath(project, pmo, "PMO"), null);
        call(pm, "DELETE", rolePath(project, customer, "CUSTOMER"), null);
        call(pm, "DELETE", requirementPath(requirementByCode("REQ-001").get("id").asString()), null);

        assertMissing("[{\"condition\":\"ROLE_WITHOUT_MEMBER\",\"targets\":[\"PMO\",\"CUSTOMER\"]},"
                + "{\"condition\":\"NO_REQUIREMENTS\",\"targets\":[]}]");
    }

    @Test
    void tc074_threeApprovalsApproveTheDeliverableAndEveryRequirement() throws Exception {
        String deleted = newRequirement(pm, project, "削除する要件");
        newRequirement(pm, project, "出荷指示");
        analyzeAndAdopt();
        call(pm, "DELETE", requirementPath(deleted), null);
        ok(submit(pm, requirements));

        assertThat(ok(approve(pm, requirements)).get("current_step").asInt()).isEqualTo(2);
        assertThat(ok(approve(pmo, requirements)).get("current_step").asInt()).isEqualTo(3);
        assertThat(requirementStatuses()).containsOnly("ANALYZED");
        JsonNode approved = ok(approve(customer, requirements));

        assertThat(approved.get("status").asString()).isEqualTo("APPROVED");
        assertThat(approved.get("current_step").isNull()).isTrue();
        assertThat(requirementStatuses()).containsExactly("APPROVED", "APPROVED");
        // A deleted requirement is left as it was
        assertThat(jdbc.queryForObject("SELECT status FROM requirements WHERE id = ?::uuid", String.class, deleted))
                .isEqualTo("ANALYZED");
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 2 })
    void tc074_shorterRoutesApproveAtTheirLastStep(int steps) throws Exception {
        replaceRoute("REQUIREMENTS", steps == 1 ? new String[] { "PMO" } : new String[] { "PM", "CUSTOMER" });
        submitted();

        if (steps == 2) {
            ok(approve(pm, requirements));
            ok(approve(customer, requirements));
        } else {
            ok(approve(pmo, requirements));
        }

        assertThat(state(requirements)).isEqualTo("APPROVED 1 -");
        assertThat(requirementStatuses()).containsOnly("APPROVED");
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 2, 3 })
    void tc075_aRejectionAtAnyStepStartsANewRound(int step) throws Exception {
        submitted();
        List<Session> approvers = List.of(pm, pmo, customer);
        for (int i = 0; i < step - 1; i++) {
            ok(approve(approvers.get(i), requirements));
        }
        List<String> firstSnapshot = snapshot(1);
        List<String> firstRound = recorded(requirements);

        JsonNode rejected = ok(reject(approvers.get(step - 1), requirements));

        assertThat(rejected.get("status").asString()).isEqualTo("DRAFT");
        assertThat(rejected.get("round_no").asInt()).isEqualTo(2);
        assertThat(rejected.get("current_step").isNull()).isTrue();
        assertThat(requirementStatuses()).containsOnly("ANALYZED");
        assertThat(conditions("REQ-001")).isNotEmpty();

        ok(call(pm, "PUT", requirementPath(requirementByCode("REQ-001").get("id").asString()),
                requirement("受注登録", "FUNCTIONAL", "受注を電話で受け付ける。")));
        analyzeAndAdopt();
        JsonNode resubmitted = ok(submit(pm, requirements));

        assertThat(resubmitted.get("current_step").asInt()).isEqualTo(1);
        assertThat(resubmitted.get("steps").valueStream().allMatch(s -> s.get("approved_by").isNull())).isTrue();
        assertThat(snapshot(1)).isEqualTo(firstSnapshot);
        assertThat(snapshot(2)).isEqualTo(current()).isNotEqualTo(firstSnapshot);
        assertThat(recorded(requirements)).startsWith(firstRound.toArray(String[]::new))
                .hasSize(firstRound.size() + 2)
                .endsWith("2 SUBMIT - -");
    }

    @Test
    void tc075_itCanBeSubmittedAgainWithoutChanges() throws Exception {
        submitted();
        ok(reject(pm, requirements));

        ok(submit(pm, requirements));

        assertThat(state(requirements)).isEqualTo("IN_REVIEW 2 1");
    }

    @Test
    void tc076_aRejectionNeedsACommentThatCanBeStored() throws Exception {
        submitted();
        long version = rowVersion(requirements);
        String path = deliverablePath(requirements) + "/reject";

        for (String comment : new String[] { null, "", " 　\n", "あ".repeat(1001), "a\u0000b" }) {
            HttpResponse<String> refused = call(pm, "POST", path, decision(version, comment));
            assertError(refused, 400, "VALIDATION_ERROR");
            assertThat(body(refused).get("details").get(0).get("field").asString()).isEqualTo("comment");
        }
        assertError(call(pm, "POST", path, "{\"comment\":\"x\"}"), 400, "VALIDATION_ERROR");
        assertThat(state(requirements)).isEqualTo("IN_REVIEW 1 1");
        assertThat(recorded(requirements)).hasSize(1);

        // 1,000 characters, counted after trimming
        ok(call(pm, "POST", path, decision(version, "  " + "𠮷".repeat(1000) + "  ")));
        assertThat(comments()).containsExactly(null, "𠮷".repeat(1000));
    }

    @Test
    void tc076_anApprovalCommentIsOptionalButLimited() throws Exception {
        submitted();
        String path = deliverablePath(requirements) + "/approve";

        assertError(call(pm, "POST", path, decision(rowVersion(requirements), "a".repeat(1001))), 400,
                "VALIDATION_ERROR");
        ok(call(pm, "POST", path, decision(rowVersion(requirements), "   ")));
        ok(call(pmo, "POST", path, decision(rowVersion(requirements), " 問題ありません。 ")));

        assertThat(comments()).containsExactly(null, null, "問題ありません。");
    }

    @Test
    void tc083_theHistoryListsEveryDecisionInOrder() throws Exception {
        // One person with several roles is recorded with the role exercised
        addRole(pm, project, customer, "PMO");
        submitted();
        ok(approve(pm, requirements));
        ok(call(pmo, "POST", deliverablePath(requirements) + "/reject",
                decision(rowVersion(requirements), "性能の条件がありません。")));
        ok(submit(pm, requirements));
        ok(approve(pm, requirements));
        ok(approve(customer, requirements));

        List<JsonNode> history = ok(get(customer, deliverablePath(requirements) + "/approval-records"))
                .valueStream()
                .toList();

        assertThat(history).extracting(r -> r.get("round_no").asInt() + " " + r.get("action").asString() + " "
                + r.get("step_no") + " " + r.get("role"))
                .containsExactly("1 SUBMIT null null", "1 APPROVE 1 \"PM\"", "1 REJECT 2 \"PMO\"",
                        "2 SUBMIT null null", "2 APPROVE 1 \"PM\"", "2 APPROVE 2 \"PMO\"");
        assertThat(history).allSatisfy(r -> {
            assertThat(r.get("actor_name").asString()).isEqualTo("テスト利用者");
            assertThat(r.get("created_at").asString()).isNotBlank();
            assertThat(r.get("design_document_id").isNull()).isTrue();
        });
        assertThat(history.get(2).get("comment").asString()).isEqualTo("性能の条件がありません。");
        assertThat(history.get(1).get("comment").isNull()).isTrue();
    }

    @Test
    void tc084_theDetailShowsRemainingStepsAndWhatTheUserMayDo() throws Exception {
        addRole(pm, project, pm, "PMO");
        analyzeAndAdopt();
        assertThat(actions(pm)).containsExactly("SUBMIT");
        assertThat(actions(pmo)).isEmpty();
        assertThat(strings(detail(pm, requirements).get("remaining_steps"))).containsExactly("PM", "PMO", "CUSTOMER");

        ok(submit(pm, requirements));
        assertThat(actions(pm)).containsExactly("APPROVE", "REJECT");
        assertThat(actions(pmo)).isEmpty();

        ok(approve(pm, requirements));
        JsonNode mine = detail(pm, requirements);
        assertThat(strings(mine.get("available_actions"))).containsExactly("REJECT");
        assertThat(mine.get("approve_blocked_by").asString()).isEqualTo("SEGREGATION_OF_DUTIES");
        assertThat(actions(pmo)).containsExactly("APPROVE", "REJECT");
        assertThat(detail(pmo, requirements).get("approve_blocked_by").isNull()).isTrue();
        assertThat(actions(customer)).isEmpty();
        assertThat(strings(mine.get("remaining_steps"))).containsExactly("PMO", "CUSTOMER");
        assertThat(mine.get("steps").get(0).get("approved_by").asString()).isEqualTo("テスト利用者");
        assertThat(mine.get("steps").get(0).get("approved_at").asString()).isNotBlank();
        assertThat(mine.get("steps").get(1).get("approved_by").isNull()).isTrue();
    }

    @Test
    void tc084_changingTheRouteAfterApprovalKeepsTheApprovedSteps() throws Exception {
        submitted();
        ok(approve(pm, requirements));
        ok(approve(pmo, requirements));
        ok(approve(customer, requirements));
        JsonNode approved = detail(pm, requirements);

        replaceRoute("REQUIREMENTS", "CUSTOMER");

        JsonNode after = detail(pm, requirements);
        assertThat(after.get("steps")).isEqualTo(approved.get("steps"));
        assertThat(after.get("steps").valueStream().map(s -> s.get("required_role").asString()))
                .containsExactly("PM", "PMO", "CUSTOMER");
        assertThat(after.get("remaining_steps")).isEmpty();
        assertThat(after.get("available_actions")).isEmpty();
    }

    private List<String> actions(Session session) throws Exception {
        return strings(detail(session, requirements).get("available_actions"));
    }

    private void assertMissing(String expected) throws Exception {
        String before = state(requirements);
        long version = rowVersion(requirements);

        HttpResponse<String> response = submit(pm, requirements);

        assertError(response, 409, "SUBMIT_PRECONDITION_FAILED");
        assertThat(body(response).get("details").get("missing")).isEqualTo(objectMapper.readTree(expected));
        assertThat(state(requirements)).isEqualTo(before);
        assertThat(rowVersion(requirements)).isEqualTo(version);
        assertThat(recorded(requirements)).isEmpty();
        assertThat(snapshot(1)).isEmpty();
    }

    private List<String> snapshot(int round) {
        return jdbc.queryForList("""
                SELECT concat_ws('|', requirement_id, title, category, original_text, acceptance_conditions)
                FROM deliverable_snapshot_items WHERE deliverable_id = ?::uuid AND round_no = ?
                ORDER BY requirement_id
                """, String.class, requirements, round);
    }

    private List<String> current() {
        return jdbc.queryForList("""
                SELECT concat_ws('|', id, title, category, original_text, acceptance_conditions)
                FROM requirements WHERE project_id = ?::uuid AND deleted_at IS NULL ORDER BY id
                """, String.class, project);
    }

    private List<String> comments() {
        return jdbc.queryForList("""
                SELECT comment FROM approval_records WHERE deliverable_id = ?::uuid
                ORDER BY round_no, step_no NULLS FIRST
                """, String.class, requirements);
    }
}
