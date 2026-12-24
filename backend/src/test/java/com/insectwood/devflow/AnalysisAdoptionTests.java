package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Adopting acceptance criteria candidates (REQ-006, DES-API-023). */
class AnalysisAdoptionTests extends AnalysisTestSupport {

    private String secondId;
    private JsonNode analysis;

    @BeforeEach
    void analyzeTwoRequirements() throws Exception {
        secondId = newRequirement(pm, project, "在庫照会");
        analysis = analyze(answer("REQ-001", "REQ-002"));
    }

    @Test
    void tc063_adoptionReplacesTheCriteriaOfTheListedRequirementsOnly() throws Exception {
        String run = idOf(analysis);
        adopt(pm, run, selection(analysis, "REQ-002", 0));

        // Chosen in reverse order, stored in the order of the answer
        HttpResponse<String> first = adopt(pm, run, selection(analysis, "REQ-001", 1, 0));
        assertThat(first.statusCode()).as(first.body()).isEqualTo(200);
        assertThat(conditions("REQ-001")).containsExactly(text("v1", "REQ-001", 1), text("v1", "REQ-001", 2));
        assertThat(candidatesOf(body(first), "REQ-001"))
                .allSatisfy(c -> assertThat(c.get("adopted").asBoolean()).isTrue());

        HttpResponse<String> again = adopt(pm, run, selection(analysis, "REQ-001", 1, 0));
        assertThat(body(again)).isEqualTo(body(first));

        adopt(pm, run, selection(analysis, "REQ-001", 1));
        assertThat(conditions("REQ-001")).containsExactly(text("v1", "REQ-001", 2));
        adopt(pm, run, selection(analysis, "REQ-001"));
        assertThat(conditions("REQ-001")).isEmpty();
        assertThat(conditions("REQ-002")).containsExactly(text("v1", "REQ-002", 1));
    }

    @Test
    void tc064_onlyTheLatestAnalysisCanBeAdopted() throws Exception {
        clock.advance(Duration.ofMinutes(1));
        analyze(answer("v2", new String[] {"REQ-001", "REQ-002"}));

        assertError(adopt(pm, idOf(analysis), selection(analysis, "REQ-001", 0)), 409, "ANALYSIS_NOT_LATEST");

        assertThat(conditions("REQ-001")).isEmpty();
    }

    @Test
    void tc065_anEditedRequirementDoesNotTakeCandidatesMadeFromItsOldText() throws Exception {
        String run = idOf(analysis);
        adopt(pm, run, selection(analysis, "REQ-001", 0), selection(analysis, "REQ-002", 0));
        String oldSelection = selection(analysis, "REQ-001", 0);
        String otherSelection = selection(analysis, "REQ-002", 1);

        HttpResponse<String> edited = call(pm, "PUT",
                requirementPath(requirementByCode("REQ-001").get("id").asString()),
                requirement("受注登録", "FUNCTIONAL", "受注を電話で受け付ける。"));
        assertThat(edited.statusCode()).isEqualTo(200);

        assertError(adopt(pm, run, otherSelection, oldSelection), 409, "REQUIREMENT_NOT_ANALYZED");

        assertThat(conditions("REQ-001")).isEmpty();
        assertThat(conditions("REQ-002")).containsExactly(text("v1", "REQ-002", 1));
        assertThat(candidatesOf(body(get(pm, analysisRun(run))), "REQ-001"))
                .allSatisfy(c -> assertThat(c.get("adopted").asBoolean()).isFalse());
    }

    @Test
    void tc066_aLockedDeliverableRefusesAdoption() throws Exception {
        String chosen = selection(analysis, "REQ-001", 0);
        jdbc.update("UPDATE deliverables SET status = 'IN_REVIEW' WHERE project_id = ?::uuid "
                + "AND type = 'REQUIREMENTS'", project);

        assertError(adopt(pm, idOf(analysis), chosen), 409, "DELIVERABLE_LOCKED");
        assertThat(conditions("REQ-001")).isEmpty();
    }

    @Test
    void tc066_aRunningRunRefusesAdoption() throws Exception {
        String chosen = selection(analysis, "REQ-001", 0);
        Hold call = llm.hold(answer("REQ-001", "REQ-002"));
        CompletableFuture<HttpResponse<String>> running = callAsync(pm, "POST", analysisRuns(project), null);
        call.awaitCall();

        assertError(adopt(pm, idOf(analysis), chosen), 409, "RUN_IN_PROGRESS");

        call.release();
        assertThat(await(running).statusCode()).isEqualTo(201);
        assertThat(conditions("REQ-001")).isEmpty();
    }

    @Test
    void tc066_wrongRequirementsAndCandidatesAreInvalid() throws Exception {
        String run = idOf(analysis);
        String first = requirementByCode("REQ-001").get("id").asString();
        String own = candidatesOf(analysis, "REQ-001").get(0).get("id").asString();
        String others = candidatesOf(analysis, "REQ-002").get(0).get("id").asString();
        String foreign = newRequirement(pm, newProject(pm), "別の案件");
        String valid = selection(first, List.of(own));

        List<String[]> invalid = List.of(
                new String[] {},
                new String[] {valid, valid},
                new String[] {selection(first, List.of(own, own))},
                new String[] {selection(first, List.of(others))},
                new String[] {selection(first, List.of(uuid()))},
                new String[] {selection(foreign, List.of())},
                new String[] {selection(uuid(), List.of())},
                new String[] {"{\"requirement_id\":\"" + first + "\"}"},
                new String[] {"null"});
        for (String[] selections : invalid) {
            assertError(adopt(pm, run, selections), 400, "VALIDATION_ERROR");
        }
        assertError(call(pm, "POST", analysisRun(run) + "/adoptions", "{}"), 400, "VALIDATION_ERROR");

        // A candidate of another run of the same requirement
        clock.advance(Duration.ofMinutes(1));
        JsonNode newer = analyze(answer("v2", new String[] {"REQ-001", "REQ-002"}));
        assertError(adopt(pm, idOf(newer), valid), 400, "VALIDATION_ERROR");

        // A deleted requirement
        assertThat(call(pm, "DELETE", requirementPath(secondId), null).statusCode()).isEqualTo(204);
        assertError(adopt(pm, idOf(newer), selection(secondId, List.of())), 400, "VALIDATION_ERROR");
        assertThat(candidatesOf(body(get(pm, analysisRun(idOf(newer)))), "REQ-002")).hasSize(2);
        assertThat(conditions("REQ-001")).isEmpty();
    }
}
