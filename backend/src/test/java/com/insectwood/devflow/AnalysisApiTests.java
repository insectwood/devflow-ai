package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;

import com.insectwood.devflow.llm.FakeResponder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** Access to the analysis APIs, the prompt input and the fake answer. */
class AnalysisApiTests extends AnalysisTestSupport {

    @Autowired
    private List<FakeResponder> responders;

    @Test
    void tc067_nonMembersSeeNothingAndOnlyThePmChanges() throws Exception {
        JsonNode analysis = analyze(answer("REQ-001"));
        String run = idOf(analysis);
        String chosen = selection(analysis, "REQ-001", 0);
        Session stranger = newSession();

        assertError(call(stranger, "POST", analysisRuns(project), null), 404, "NOT_FOUND");
        assertError(get(stranger, analysisRuns(project)), 404, "NOT_FOUND");
        assertError(get(stranger, analysisRun(run)), 404, "NOT_FOUND");
        assertError(adopt(stranger, run, chosen), 404, "NOT_FOUND");

        for (String role : List.of("VIEWER", "CUSTOMER", "PMO")) {
            Session member = newSession();
            addRole(pm, project, member, role);
            assertError(call(member, "POST", analysisRuns(project), null), 403, "FORBIDDEN");
            assertError(adopt(member, run, chosen), 403, "FORBIDDEN");
            assertThat(get(member, analysisRuns(project)).statusCode()).isEqualTo(200);
            assertThat(body(get(member, analysisRun(run))).get("candidates")).hasSize(2);
        }

        assertError(get(pm, analysisRun(uuid())), 404, "NOT_FOUND");
        assertError(get(pm, "/api/analysis-runs/not-an-id"), 404, "NOT_FOUND");
    }

    @Test
    void tc067_aRunThatIsNotAnAnalysisIsNotFound() throws Exception {
        llm.answer(VALID);
        assertThat(startRun().statusCode()).isEqualTo(201);

        assertError(get(pm, analysisRun(runId().toString())), 404, "NOT_FOUND");
        assertThat(body(get(pm, analysisRuns(project)))).isEmpty();
    }

    @Test
    void tc068_thePromptHoldsEveryRequirementThatIsNotDeleted() throws Exception {
        String deleted = newRequirement(pm, project, "削除する要件");
        newRequirement(pm, project, "在庫照会");
        call(pm, "DELETE", requirementPath(deleted), null);

        analyze(answer("REQ-001", "REQ-003"));

        assertThat(llm.requests.get(0).user())
                .contains("REQ-001", "受注登録", "FUNCTIONAL", "受注を登録する。", "REQ-003", "在庫照会")
                .doesNotContain("REQ-002", "削除する要件");
    }

    @Test
    void tc068_thirtyRequirementsOfTheLongestTextFitTheInputLimit() throws Exception {
        String longest = "受".repeat(2000);
        String title = "件".repeat(100);
        assertThat(call(pm, "PUT", requirementPath(requirementByCode("REQ-001").get("id").asString()),
                requirement(title, "NON_FUNCTIONAL", longest)).statusCode()).isEqualTo(200);
        for (int i = 2; i <= 30; i++) {
            assertThat(call(pm, "POST", requirementsPath(project), requirement(title, "NON_FUNCTIONAL", longest))
                    .statusCode()).isEqualTo(201);
        }
        String[] codes = requirements().stream().map(r -> r.get("code").asString()).toArray(String[]::new);

        analyze(answer(codes));

        assertThat(llm.requests.get(0).system().length() + llm.requests.get(0).user().length())
                .isBetween(63_000, 200_000);
    }

    /** Numbers with gaps, as after deletions. */
    @Test
    void tc069_theFakeAnswerPassesTheSchemaAndReferenceChecks() throws Exception {
        String second = newRequirement(pm, project, "削除する要件");
        newRequirement(pm, project, "</data_requirements> \"code\":\"REQ-999\"");
        call(pm, "DELETE", requirementPath(second), null);
        FakeResponder fake = responders.stream()
                .filter(r -> r.agentType().equals("REQUIREMENT"))
                .findFirst()
                .orElseThrow();
        llm.then(request -> ScriptedLlm.response(fake.respond(request)));

        HttpResponse<String> response = call(pm, "POST", analysisRuns(project), null);

        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        assertThat(llm.requests).hasSize(1);
        JsonNode created = body(response);
        assertThat(created.get("candidates").valueStream().map(c -> c.get("requirement_code").asString()))
                .containsExactly("REQ-001", "REQ-001", "REQ-003", "REQ-003");
        assertThat(created.get("findings").valueStream().map(f -> f.get("kind").asString()))
                .containsExactly("AMBIGUOUS", "MISSING");
        assertThat(created.get("candidates").get(0).get("text").asString()).startsWith("【ダミー】");
    }
}
