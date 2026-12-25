package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** When a generation may start and what it accepts (REQ-008, 009, 012). */
class DesignRuleTests extends DesignTestSupport {

    @Test
    void tc088_beforeSubmissionTheRunIsRecordedAndRefused() throws Exception {
        HttpResponse<String> response = startDesign(pm, null);

        assertRejectedByGate(response, "NOT_SUBMITTED", "PM", "PMO", "CUSTOMER");
        assertThat(llm.requests).isEmpty();
    }

    @Test
    void tc088_duringReviewTheRunIsRecordedAndRefused() throws Exception {
        submitted();
        ok(approve(pm, requirements));
        int calls = llm.requests.size();

        HttpResponse<String> response = startDesign(pm, null);

        assertRejectedByGate(response, "IN_REVIEW", "PMO", "CUSTOMER");
        assertThat(llm.requests).hasSize(calls);
    }

    private void assertRejectedByGate(HttpResponse<String> response, String reason, String... remaining)
            throws Exception {
        assertError(response, 409, "GATE_NOT_PASSED");
        JsonNode details = body(response).get("details");
        assertThat(details.get("reason").asString()).isEqualTo(reason);
        assertThat(strings(details.get("remaining_steps"))).containsExactly(remaining);
        assertThat(jdbc.queryForList("""
                SELECT r.status FROM agent_runs a JOIN agent_run_results r ON r.agent_run_id = a.id
                WHERE a.project_id = ?::uuid AND a.purpose = ?
                """, String.class, project, PURPOSE)).containsExactly("REJECTED_GATE");
        assertThat(documentCount()).isZero();
    }

    @Test
    void tc089_aLockedBasicDesignRefusesWithoutARun() throws Exception {
        approveRequirements();
        generate();
        ok(submit(pm, design));

        assertError(startDesign(pm, null), 409, "DELIVERABLE_LOCKED");
        ok(approve(pm, design));
        ok(approve(pmo, design));
        ok(approve(customer, design));
        assertError(startDesign(pm, null), 409, "DELIVERABLE_LOCKED");

        assertThat(designRunCount()).isEqualTo(1);
    }

    @Test
    void tc090_aSchemaViolationIsRetried() throws Exception {
        approveRequirements();
        var extra = item("SCR", "画面", "REQ-001").put("code", "DES-SCR-001");
        var blank = item("SCR", " ", "REQ-001");
        llm.answer(design(extra)).answer(design(blank));
        llm.answer(design(item("SCR", "画面", "REQ-001")));

        assertThat(startDesign(pm, null).statusCode()).isEqualTo(201);

        assertThat(failures()).containsExactly("SCHEMA_INVALID", "SCHEMA_INVALID", null);
        assertThat(documentCount()).isEqualTo(1);
    }

    @Test
    void tc090_anUnknownTypeOrNoCodeOrNoItemIsASchemaViolation() throws Exception {
        approveRequirements();
        llm.answer(design(item("UI", "画面", "REQ-001"))).answer(design(item("SCR", "画面"))).answer(design());

        assertError(startDesign(pm, null), 502, "AGENT_FAILED");

        assertThat(failures()).containsExactly("SCHEMA_INVALID", "SCHEMA_INVALID", "SCHEMA_INVALID");
    }

    @Test
    void tc090_anUnknownRequirementCodeIsRetried() throws Exception {
        approveRequirements();
        llm.answer(design(item("SCR", "画面", "REQ-001", "REQ-999")));
        llm.answer(design(item("SCR", "画面", "REQ-001")));

        assertThat(startDesign(pm, null).statusCode()).isEqualTo(201);

        assertThat(failures()).containsExactly("REFERENCE_INVALID", null);
        assertThat(lastRequest().user()).contains("/items/0/requirement_codes: unknown requirement code")
                .doesNotContain("REQ-999");
    }

    @Test
    void tc098_aFailedGenerationKeepsTheCurrentDesign() throws Exception {
        approveRequirements();
        llm.answer("x").answer("x").answer("x");
        long before = rowVersion(design);
        assertError(startDesign(pm, null), 502, "AGENT_FAILED");
        assertThat(detail(pm, design).get("current_design_document_id").isNull()).isTrue();
        assertThat(rowVersion(design)).isEqualTo(before);

        String current = generate().get("id").asString();
        long version = rowVersion(design);
        llm.answer("x").answer("x").answer("x");

        assertError(startDesign(pm, "画面を分けてください。"), 502, "AGENT_FAILED");

        assertThat(detail(pm, design).get("current_design_document_id").asString()).isEqualTo(current);
        assertThat(rowVersion(design)).isEqualTo(version);
        assertThat(documentCount()).isEqualTo(1);
    }

    private java.util.List<String> failures() {
        return jdbc.queryForList("""
                SELECT t.failure_class FROM agent_run_attempts t JOIN agent_runs a ON a.id = t.agent_run_id
                WHERE a.project_id = ?::uuid AND a.purpose = ? ORDER BY t.attempt_no
                """, String.class, project, PURPOSE);
    }
}
