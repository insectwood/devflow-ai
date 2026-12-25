package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

/** Segregation of duties, access and locking (REQ-002, 004, 007, 014). */
class ApprovalRuleTests extends ApprovalTestSupport {

    @Test
    void tc077_case1_theSamePersonCannotApproveTheNextStepWithAnotherRole() throws Exception {
        addRole(pm, project, pm, "PMO");
        submitted();
        ok(approve(pm, requirements));

        assertError(approve(pm, requirements), 409, "SEGREGATION_OF_DUTIES");

        assertThat(state(requirements)).isEqualTo("IN_REVIEW 1 2");
        assertThat(recorded(requirements)).hasSize(2);
    }

    @Test
    void tc077_case2_anotherPersonApprovesTheNextStep() throws Exception {
        submitted();
        ok(approve(pm, requirements));

        ok(approve(pmo, requirements));

        assertThat(state(requirements)).isEqualTo("IN_REVIEW 1 3");
    }

    @Test
    void tc077_case3_approvingStepsThatAreNotConsecutiveIsAllowed() throws Exception {
        addRole(pm, project, pm, "CUSTOMER");
        submitted();
        ok(approve(pm, requirements));
        ok(approve(pmo, requirements));

        ok(approve(pm, requirements));

        assertThat(state(requirements)).isEqualTo("APPROVED 1 -");
    }

    @Test
    void tc077_case4_theRuleHoldsWithinANewRound() throws Exception {
        addRole(pm, project, pm, "PMO");
        submitted();
        ok(approve(pm, requirements));
        ok(reject(pmo, requirements));
        ok(submit(pm, requirements));
        ok(approve(pm, requirements));

        assertError(approve(pm, requirements), 409, "SEGREGATION_OF_DUTIES");
    }

    @Test
    void tc077_case5_aRepeatedRoleNeedsTwoPeople() throws Exception {
        replaceRoute("REQUIREMENTS", "PM", "PM");
        submitted();
        ok(approve(pm, requirements));

        assertError(approve(pm, requirements), 409, "SEGREGATION_OF_DUTIES");
    }

    @Test
    void tc077_case6_thePreviousApproverIsLookedUpInTheSameRoundOnly() throws Exception {
        Session otherPm = newSession();
        addRole(pm, project, otherPm, "PM");
        addRole(pm, project, pm, "PMO");
        submitted();
        ok(approve(pm, requirements));
        ok(reject(pmo, requirements));
        ok(submit(pm, requirements));
        ok(approve(otherPm, requirements));

        // A approved step 1 of the first round, which must not count here
        ok(approve(pm, requirements));

        assertThat(state(requirements)).isEqualTo("IN_REVIEW 2 3");
    }

    @Test
    void tc077_whoeverCannotApproveCanStillReject() throws Exception {
        addRole(pm, project, pm, "PMO");
        submitted();
        ok(approve(pm, requirements));

        ok(reject(pm, requirements));

        assertThat(state(requirements)).isEqualTo("DRAFT 2 -");
    }

    @Test
    void tc078_onlyTheRoleOfTheCurrentStepDecides() throws Exception {
        submitted();

        assertError(approve(pmo, requirements), 403, "FORBIDDEN");
        assertError(reject(customer, requirements), 403, "FORBIDDEN");
        ok(approve(pm, requirements));
        assertError(approve(pm, requirements), 403, "FORBIDDEN");
        assertError(reject(customer, requirements), 403, "FORBIDDEN");

        assertThat(state(requirements)).isEqualTo("IN_REVIEW 1 2");
    }

    @Test
    void tc078_viewersAndOutsidersAreRefusedBeforeTheBodyIsRead() throws Exception {
        Session viewer = newSession();
        addRole(pm, project, viewer, "VIEWER");
        Session outsider = newSession();
        submitted();

        for (String operation : new String[] { "submit", "approve", "reject" }) {
            String path = deliverablePath(requirements) + "/" + operation;
            assertError(call(viewer, "POST", path, "{"), 403, "FORBIDDEN");
            assertError(call(outsider, "POST", path, "{"), 404, "NOT_FOUND");
        }
        assertError(call(pm, "POST", deliverablePath(requirements) + "/approve", "{"), 400, "VALIDATION_ERROR");
        assertError(get(outsider, deliverablePath(requirements)), 404, "NOT_FOUND");
        assertError(get(outsider, deliverablePath(requirements) + "/approval-records"), 404, "NOT_FOUND");
        assertError(get(pm, deliverablePath(uuid())), 404, "NOT_FOUND");
        assertError(call(pm, "POST", deliverablePath("x") + "/approve", "{}"), 404, "NOT_FOUND");
        ok(get(viewer, deliverablePath(requirements)));
        ok(get(viewer, deliverablePath(requirements) + "/approval-records"));
    }

    @Test
    void tc078_approveAndRejectAreTheOnlyExceptionsForNonPms() throws Exception {
        submitted();
        String base = "/api/projects/" + project;

        for (Session member : new Session[] { pmo, customer }) {
            assertError(submit(member, design), 403, "FORBIDDEN");
            assertError(createRequirement(member, project, "追加"), 403, "FORBIDDEN");
            assertError(call(member, "PUT", base, "{}"), 403, "FORBIDDEN");
            assertError(call(member, "PUT", base + "/approval-routes/BASIC_DESIGN", "{}"), 403, "FORBIDDEN");
            assertError(call(member, "POST", base + "/members", "{}"), 403, "FORBIDDEN");
            assertError(call(member, "POST", analysisRuns(project), null), 403, "FORBIDDEN");
        }
    }

    @Test
    void tc079_whileInReviewTheLocksApply() throws Exception {
        newRequirement(pm, project, "出荷指示");
        analyzeAndAdopt();
        String analysisId = body(get(pm, analysisRuns(project))).get(0).get("run_id").asString();
        String chosen = selection(body(get(pm, analysisRun(analysisId))), "REQ-001", 1);
        ok(submit(pm, requirements));

        assertRequirementsLocked(analysisId, chosen);
        assertError(call(pm, "PUT", routePath(), "{\"steps\":[\"PM\"]}"), 409, "ROUTE_LOCKED");
        assertError(call(pm, "DELETE", rolePath(project, customer, "CUSTOMER"), null), 409, "DELIVERABLE_LOCKED");
        assertError(submit(pm, requirements), 409, "DELIVERABLE_LOCKED");
        assertThat(addRole(pm, project, pmo, "CUSTOMER").statusCode()).isEqualTo(201);
    }

    @Test
    void tc079_afterApprovalOnlyTheDeliverableStaysLocked() throws Exception {
        analyzeAndAdopt();
        String analysisId = body(get(pm, analysisRuns(project))).get(0).get("run_id").asString();
        String chosen = selection(body(get(pm, analysisRun(analysisId))), "REQ-001", 1);
        ok(submit(pm, requirements));
        ok(approve(pm, requirements));
        ok(approve(pmo, requirements));
        ok(approve(customer, requirements));

        assertRequirementsLocked(analysisId, chosen);
        assertError(submit(pm, requirements), 409, "DELIVERABLE_LOCKED");
        assertError(approve(customer, requirements), 409, "NOT_IN_REVIEW");
        assertError(reject(customer, requirements), 409, "NOT_IN_REVIEW");
        replaceRoute("REQUIREMENTS", "PM");
        assertThat(addRole(pm, project, pmo, "CUSTOMER").statusCode()).isEqualTo(201);
        assertThat(call(pm, "DELETE", rolePath(project, customer, "CUSTOMER"), null).statusCode()).isEqualTo(204);
        assertError(call(pm, "DELETE", rolePath(project, pm, "PM"), null), 409, "LAST_PM");
    }

    private void assertRequirementsLocked(String analysisId, String selection) throws Exception {
        String id = requirementByCode("REQ-001").get("id").asString();
        String before = get(pm, requirementsPath(project)).body();

        assertError(createRequirement(pm, project, "追加"), 409, "DELIVERABLE_LOCKED");
        assertError(call(pm, "PUT", requirementPath(id), requirement("a", "FUNCTIONAL", "a")), 409,
                "DELIVERABLE_LOCKED");
        assertError(call(pm, "DELETE", requirementPath(id), null), 409, "DELIVERABLE_LOCKED");
        HttpResponse<String> run = call(pm, "POST", analysisRuns(project), null);
        assertError(run, 409, "DELIVERABLE_LOCKED");
        assertError(adopt(pm, analysisId, selection), 409, "DELIVERABLE_LOCKED");

        assertThat(get(pm, requirementsPath(project)).body()).isEqualTo(before);
    }

    private String routePath() {
        return "/api/projects/" + project + "/approval-routes/REQUIREMENTS";
    }
}
