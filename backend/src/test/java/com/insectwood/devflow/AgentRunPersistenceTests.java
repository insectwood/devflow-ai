package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The run log cannot be rewritten (NFR-002, TC-052). */
class AgentRunPersistenceTests extends AgentTestSupport {

    @ParameterizedTest
    @CsvSource({
        "agent_runs, model",
        "agent_run_attempts, failure_class",
        "agent_run_results, status"
    })
    void tc052_updateDeleteAndTruncateAreRefused(String table, String column) throws Exception {
        llm.answer(VALID);
        assertThat(startRun().statusCode()).isEqualTo(201);

        assertThatThrownBy(() -> jdbc.update("UPDATE " + table + " SET " + column + " = " + column))
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM " + table)).hasMessageContaining("append-only");
        // CASCADE, so that the trigger and not a foreign key is what refuses
        assertThatThrownBy(() -> jdbc.execute("TRUNCATE " + table + " CASCADE"))
                .hasMessageContaining("append-only");
    }
}
