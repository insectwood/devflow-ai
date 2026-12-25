package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

/** Running an analysis (REQ-005, REQ-006, REQ-012). */
class AnalysisTests extends AnalysisTestSupport {

    private static final String FINDINGS = """
            {"findings": [
              {"kind": "AMBIGUOUS", "severity": "WARN", "description": "期限が決まっていません。",
               "requirement_codes": ["REQ-001", "REQ-002"]},
              {"kind": "MISSING", "severity": "ERROR", "description": "返品の要件がありません。",
               "requirement_codes": []}],
             "acceptance_candidates": [
              {"requirement_code": "REQ-001", "text": "受注を登録できること。"},
              {"requirement_code": "REQ-002", "text": "在庫数が表示されること。"}],
             "checked_perspectives": ["機能の抜け漏れ", "権限"]}
            """;

    @Test
    void tc057_findingsAndCandidatesAreSavedAndEveryRequirementIsAnalyzed() throws Exception {
        newRequirement(pm, project, "在庫照会");

        JsonNode created = analyze(FINDINGS);

        assertThat(body(get(pm, analysisRun(idOf(created))))).isEqualTo(created);
        assertThat(created.get("latest").asBoolean()).isTrue();
        assertThat(created.get("model").asString()).isEqualTo("scripted");
        assertThat(created.get("findings")).hasSize(2);
        assertThat(created.get("findings").get(0).get("requirement_codes").toString())
                .isEqualTo("[\"REQ-001\",\"REQ-002\"]");
        assertThat(created.get("findings").get(1).get("severity").asString()).isEqualTo("ERROR");
        assertThat(created.get("candidates").valueStream().map(c -> c.get("requirement_code").asString()))
                .containsExactly("REQ-001", "REQ-002");
        assertThat(created.get("candidates").get(0).get("adopted").asBoolean()).isFalse();
        assertThat(created.get("checked_perspectives").toString()).isEqualTo("[\"機能の抜け漏れ\",\"権限\"]");
        assertThat(analysisRows("analysis_findings")).isEqualTo(2);
        assertThat(analysisRows("acceptance_candidates")).isEqualTo(2);
        assertThat(requirements()).extracting(r -> r.get("status").asString())
                .containsExactly("ANALYZED", "ANALYZED");

        assertThat(runs().get(0))
                .containsEntry("purpose", "REQUIREMENT_ANALYSIS")
                .containsEntry("agent_type", "REQUIREMENT");
        assertThat(runs().get(0).get("input_summary").toString())
                .startsWith("プロンプトv0.2、要件2件（REQ-001〜REQ-002）、");
        assertThat(llm.requests.get(0).system())
                .startsWith("You are a systems analyst")
                .doesNotContain("History");
    }

    /** More missing requirements than the ten errors a retry prompt carries: all must be named. */
    @Test
    void tc058_unknownCodesAndMissingCandidatesAreRetriedWithEveryMissingNumber() throws Exception {
        for (int i = 2; i <= 13; i++) {
            newRequirement(pm, project, "要件" + i);
        }
        String broken = """
                {"findings": [{"kind": "AMBIGUOUS", "severity": "INFO", "description": "確認が必要です。",
                               "requirement_codes": ["REQ-900"]}],
                 "acceptance_candidates": [{"requirement_code": "REQ-001", "text": "a"},
                                           {"requirement_code": "REQ-901", "text": "b"}],
                 "checked_perspectives": ["権限"]}
                """;
        String[] codes = IntStream.rangeClosed(1, 13).mapToObj("REQ-%03d"::formatted).toArray(String[]::new);
        llm.answer(broken);

        analyze(answer(codes));

        UUID run = runId();
        assertThat(attempts(run)).extracting(a -> a.get("failure_class")).containsExactly("REFERENCE_INVALID", null);
        String retry = llm.requests.get(1).user();
        assertThat(retry)
                .contains("no candidate for " + String.join(", ", List.of(codes).subList(1, 13)))
                .contains("/findings/0/requirement_codes: unknown requirement code")
                .doesNotContain("REQ-900", "REQ-901");
        assertThat(analysisRows("acceptance_candidates")).isEqualTo(26);
    }

    static List<String> brokenAnswers() {
        String candidate = "{\"requirement_code\":\"REQ-001\",\"text\":\"a\"}";
        String finding = "{\"kind\":\"MISSING\",\"severity\":\"INFO\",\"description\":\"d\",\"requirement_codes\":[]}";
        String valid = "{\"findings\":[],\"acceptance_candidates\":[" + candidate
                + "],\"checked_perspectives\":[\"p\"]}";
        return List.of(
                valid.replace("\"a\"", "\"" + "あ".repeat(301) + "\""),
                valid.replace("\"a\"", "\"  \""),
                valid.replace(candidate, ""),
                valid.replace(candidate, candidate + "," + candidate),
                valid.replace("[\"p\"]", "[]"),
                valid.replace("[\"p\"]", "[" + "\"p\",".repeat(10) + "\"q\"]"),
                valid.replace("\"findings\":[]", "\"findings\":[" + finding.replace("MISSING", "OTHER") + "]"),
                valid.replace("\"findings\":[]", "\"findings\":["
                        + finding.replace("\"d\"", "\"" + "d".repeat(501) + "\"") + "]"),
                valid.replace("\"findings\":[]", "\"findings\":[" + finding + "," + finding + "]"),
                valid.replace("{\"findings\"", "{\"extra\":1,\"findings\""),
                valid.replace("\"a\"", "\"a\\u0000b\""),
                valid.replace("\"a\"", "\"a\\ud800b\""));
    }

    @ParameterizedTest
    @MethodSource("brokenAnswers")
    void tc059_answersOutsideTheSchemaOrThatCannotBeStoredAreRetried(String broken) throws Exception {
        llm.answer(broken);

        analyze(answer("REQ-001"));

        assertThat(attempts(runId())).extracting(a -> a.get("failure_class"))
                .containsExactly("SCHEMA_INVALID", null);
    }

    @Test
    void tc059_aPairedSurrogateIsStored() throws Exception {
        JsonNode created = analyze(answer("𠮷😀", new String[] {"REQ-001"}));

        assertThat(created.get("candidates").get(0).get("text").asString()).startsWith("𠮷😀");
        assertThat(llm.requests).hasSize(1);
    }

    @Test
    void tc060_withoutRequirementsNothingIsRun() throws Exception {
        String empty = newProject(pm);

        assertError(call(pm, "POST", analysisRuns(empty), null), 409, "NO_REQUIREMENTS");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM agent_runs WHERE project_id = ?::uuid", Integer.class,
                empty)).isZero();
        assertThat(llm.requests).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"IN_REVIEW", "APPROVED"})
    void tc060_aLockedDeliverableCannotBeAnalyzed(String status) throws Exception {
        jdbc.update("UPDATE deliverables SET status = ? WHERE project_id = ?::uuid AND type = 'REQUIREMENTS'",
                status, project);

        assertError(call(pm, "POST", analysisRuns(project), null), 409, "DELIVERABLE_LOCKED");

        assertThat(runs()).isEmpty();
        assertThat(llm.requests).isEmpty();
    }

    @Test
    void tc061_anAnalysisWithoutFindingsShowsTheCheckedPerspectives() throws Exception {
        JsonNode created = analyze(answer("REQ-001"));

        JsonNode read = body(get(pm, analysisRun(idOf(created))));
        assertThat(read.get("findings")).isEmpty();
        assertThat(read.get("checked_perspectives").toString()).isEqualTo("[\"機能の抜け漏れ\"]");
    }

    @Test
    void tc062_earlierResultsStayAndAdoptedCriteriaAreKept() throws Exception {
        JsonNode first = analyze(answer("REQ-001"));
        assertThat(adopt(pm, idOf(first), selection(first, "REQ-001", 0)).statusCode()).isEqualTo(200);

        clock.advance(java.time.Duration.ofMinutes(1));
        JsonNode second = analyze(answer("v2", new String[] {"REQ-001"}));
        clock.advance(java.time.Duration.ofMinutes(1));
        llm.answer("x").answer("x").answer("x");
        HttpResponse<String> failed = call(pm, "POST", analysisRuns(project), null);
        assertError(failed, 502, "AGENT_FAILED");

        JsonNode history = body(get(pm, analysisRuns(project)));
        assertThat(history.valueStream().map(r -> r.get("run_id").asString()))
                .containsExactly(idOf(second), idOf(first));
        assertThat(history.get(0).get("candidate_count").asInt()).isEqualTo(2);
        assertThat(history.get(0).get("finding_count").asInt()).isZero();
        assertThat(history.get(0).get("requested_by_name").asString()).isEqualTo("テスト利用者");
        assertThat(body(get(pm, analysisRun(idOf(first)))).get("latest").asBoolean()).isFalse();
        assertThat(body(get(pm, analysisRun(idOf(second)))).get("latest").asBoolean()).isTrue();
        assertError(get(pm, analysisRun(failed.body().replaceAll(".*\"run_id\":\"([^\"]+)\".*", "$1"))), 404,
                "NOT_FOUND");

        assertThat(conditions("REQ-001")).containsExactly(text("v1", "REQ-001", 1));
        // The kept criterion is not among the new texts
        assertThat(candidatesOf(body(get(pm, analysisRun(idOf(second)))), "REQ-001"))
                .allSatisfy(c -> assertThat(c.get("adopted").asBoolean()).isFalse());
    }
}
