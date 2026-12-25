package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.project.ProjectRole;
import com.insectwood.devflow.workflow.ApprovalQueryService;
import com.insectwood.devflow.workflow.ApprovalQueryService.Gate;
import com.insectwood.devflow.workflow.ApprovalQueryService.GateReason;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** The basic design goes through the same workflow (TC-085), and the phase gate (TC-086). */
class ApprovalGateTests extends ApprovalTestSupport {

    @Autowired
    private ApprovalQueryService query;

    @Test
    void tc085_withoutADesignDocumentTheBasicDesignCannotBeSubmitted() throws Exception {
        HttpResponse<String> response = submit(pm, design);

        assertError(response, 409, "SUBMIT_PRECONDITION_FAILED");
        assertThat(body(response).get("details").get("missing"))
                .isEqualTo(objectMapper.readTree("[{\"condition\":\"NO_DESIGN_DOCUMENT\",\"targets\":[]}]"));
        assertThat(recorded(design)).isEmpty();
    }

    @Test
    void tc085_recordsOfTheBasicDesignHoldTheDocument() throws Exception {
        analyzeAndAdopt();
        String document = generateDesign();

        JsonNode submitted = ok(submit(pm, design));
        assertThat(submitted.get("current_design_document_id").asString()).isEqualTo(document);
        ok(approve(pm, design));
        ok(reject(pmo, design));
        ok(submit(pm, design));
        ok(approve(pm, design));
        ok(approve(pmo, design));
        ok(approve(customer, design));

        assertThat(state(design)).isEqualTo("APPROVED 2 -");
        assertThat(ok(get(pm, deliverablePath(design) + "/approval-records")))
                .hasSize(7)
                .allSatisfy(r -> assertThat(r.get("design_document_id").asString()).isEqualTo(document));
        assertThat(requirementStatuses()).containsOnly("APPROVED");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM deliverable_snapshot_items WHERE deliverable_id = ?::uuid", Integer.class,
                design)).isZero();
    }

    /** A real document: the foreign key added in S7 refuses a made-up ID. */
    private String generateDesign() throws Exception {
        ok(submit(pm, requirements));
        ok(approve(pm, requirements));
        ok(approve(pmo, requirements));
        ok(approve(customer, requirements));
        llm.answer("""
                {"items":[{"type":"SCR","title":"画面","body":"内容","requirement_codes":["REQ-001"]}]}""");
        HttpResponse<String> response = call(pm, "POST", "/api/projects/" + project + "/design-runs", null);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return body(response).get("id").asString();
    }

    @Test
    void tc086_theGateTellsWhyItIsClosedAndWhatRemains() throws Exception {
        List<ProjectRole> all = List.of(ProjectRole.PM, ProjectRole.PMO, ProjectRole.CUSTOMER);
        analyzeAndAdopt();
        assertThat(gate()).isEqualTo(new Gate(false, GateReason.NOT_SUBMITTED, all));

        ok(submit(pm, requirements));
        ok(approve(pm, requirements));
        assertThat(gate()).isEqualTo(
                new Gate(false, GateReason.IN_REVIEW, List.of(ProjectRole.PMO, ProjectRole.CUSTOMER)));

        ok(reject(pmo, requirements));
        assertThat(gate()).isEqualTo(new Gate(false, GateReason.NOT_SUBMITTED, all));

        ok(submit(pm, requirements));
        ok(approve(pm, requirements));
        ok(approve(pmo, requirements));
        ok(approve(customer, requirements));
        assertThat(gate()).isEqualTo(new Gate(true, null, List.of()));
    }

    private Gate gate() {
        return query.requirementsGate(UUID.fromString(project));
    }
}
