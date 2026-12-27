package com.insectwood.devflow.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** TC-107: the calculation, from fixed runs. */
class EvaluationMetricsTests {

    private static RunRecord.Attempt ok() {
        return attempt(null, 1000L);
    }

    private static RunRecord.Attempt attempt(String failure, Long tokens) {
        return new RunRecord.Attempt(1, failure, null, tokens, tokens == null ? null : tokens / 10, 1.0, null);
    }

    private static RunRecord run(String label, String status, String reason, RunRecord.Attempt... attempts) {
        return new RunRecord(label, RunRecord.Step.ANALYSIS, "", "m", status, reason, 1000, List.of(attempts),
                List.of(), List.of(), List.of(), List.of(), List.of());
    }

    private static EvaluationMetrics.Group groupOf(RunRecord... runs) {
        List<EvaluationMetrics.Group> groups = EvaluationMetrics.of(List.of(runs));
        assertThat(groups).hasSize(1);
        return groups.get(0);
    }

    @Test
    void tc107_aRetryThatSucceedsIsInTheFinalRateOnly() {
        EvaluationMetrics.Group group = groupOf(
                run("A1", "SUCCEEDED", null, ok()),
                run("A2", "SUCCEEDED", null, attempt("SCHEMA_INVALID", 1000L), ok()),
                run("A3", "SUCCEEDED", null, attempt("REFERENCE_INVALID", 1000L), ok()));

        assertThat(group.finalConformance()).isEqualTo(new EvaluationMetrics.Rate(3, 3, 0));
        assertThat(group.firstTry()).isEqualTo(new EvaluationMetrics.Rate(1, 3, 0));
        assertThat(group.formatErrors()).isEqualTo(new EvaluationMetrics.Rate(1, 5, 0));
        assertThat(group.referenceErrors()).isEqualTo(new EvaluationMetrics.Rate(1, 5, 0));
        // 5,000 input and 500 output tokens at 2 and 10 dollars per million
        assertThat(group.totalCostUsd()).isEqualTo(0.015);
    }

    @Test
    void tc107_onlyARunThatNeverGotAnAnswerIsLeftOut() {
        RunRecord.Attempt network = attempt("NETWORK", null);
        EvaluationMetrics.Group group = groupOf(
                run("A1", "SUCCEEDED", null, ok()),
                // Never answered: left out
                run("A2", "FAILED", "API_5XX", attempt("API_5XX", null), network, attempt("TIMEOUT", null)),
                // Answered once, then lost to the connection or the time limit: not conforming
                run("A3", "FAILED", "NETWORK", attempt("SCHEMA_INVALID", 1000L), network, network),
                run("A4", "FAILED", "TIME_LIMIT", attempt("TRUNCATED", 1000L)),
                run("A5", "FAILED", "TIME_LIMIT", attempt("TIMEOUT", null)),
                // The first call brought nothing: left out of the first-try rate, counted in the final one
                run("A6", "SUCCEEDED", null, attempt("API_RATE_LIMIT", null), ok()));

        assertThat(group.finalConformance()).isEqualTo(new EvaluationMetrics.Rate(2, 4, 2));
        assertThat(group.firstTry()).isEqualTo(new EvaluationMetrics.Rate(1, 3, 3));
        assertThat(group.formatErrors()).isEqualTo(new EvaluationMetrics.Rate(1, 4, 7));
        assertThat(group.otherRejections()).containsEntry("TRUNCATED", 1);
        assertThat(group.apiErrors()).containsEntry("NETWORK", 3).containsEntry("TIMEOUT", 2);
        assertThat(group.finalConformance().toString()).isEqualTo("50% (2/4, excluded 2)");
    }

    @Test
    void tc107_aClientErrorIsAnAnswerOnlyWithTokenUsage() {
        assertThat(attempt("CLIENT_ERROR", null).answered()).isFalse();
        assertThat(attempt("CLIENT_ERROR", 10L).answered()).isTrue();
        assertThat(attempt("REFUSAL", 10L).answered()).isTrue();
        assertThat(attempt("INVALID_RESPONSE", null).answered()).isTrue();
    }

    @Test
    void tc107_numbersThatTheInputDoesNotHave() {
        var seen = EvaluationMetrics.numbers(List.of("締め時刻は17:00。上限は1,000円。", "ＲＥＱ-009の割引は10%"));

        assertThat(seen).containsExactlyInAnyOrder("17", "0", "1000", "10");
        assertThat(EvaluationMetrics.unseenNumbers(seen, "DES-API-001 の応答", "１０００件を3秒以内。REQ-030"))
                .containsExactly("3");
        assertThat(EvaluationMetrics.unseenNumbers(seen, new ArrayList<String>().toString())).isEmpty();
    }
}
