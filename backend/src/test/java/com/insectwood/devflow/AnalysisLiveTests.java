package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * TC-070: real analyses of the sample requirements through the API. Run with
 * {@code ./gradlew liveTest --tests '*AnalysisLiveTests'}; not part of the build or CI. Only the
 * requirement file is read, never the list of planted problems.
 */
@Tag("live")
@TestPropertySource(properties = "app.llm.mode=anthropic")
class AnalysisLiveTests extends ApiTestSupport {

    private static final Path SAMPLES = Path.of("../tests/eval/samples/order-management-requirements.json");

    @ParameterizedTest
    @ValueSource(ints = {10, 30})
    void tc070_aRealAnalysisOfTheSampleRequirements(int count) throws Exception {
        String key = System.getenv("ANTHROPIC_API_KEY");
        assertThat(key != null && !key.isBlank()).as("ANTHROPIC_API_KEY is set").isTrue();
        Session pm = newSession();
        String project = newProject(pm);
        JsonNode samples = objectMapper.readTree(Files.readString(SAMPLES)).get("requirements");
        for (int i = 0; i < count; i++) {
            assertThat(call(pm, "POST", requirementsPath(project), samples.get(i).toString()).statusCode())
                    .isEqualTo(201);
        }

        long start = System.nanoTime();
        HttpResponse<String> response = call(pm, "POST", "/api/projects/" + project + "/analysis-runs", null);
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        // Printed before any check, so that a failed run is measured too
        System.out.printf("TC-070 (%d requirements): http=%d, elapsedMillis=%d, settings: %s%n", count,
                response.statusCode(), elapsed.toMillis(), jdbc.queryForObject(
                        "SELECT model || ', ' || input_summary FROM agent_runs WHERE project_id = ?::uuid",
                        String.class, project)
                        + ", effort=" + System.getProperty("app.llm.effort", "default"));
        jdbc.queryForList("""
                SELECT t.attempt_no, t.failure_class, t.validation_message, t.input_tokens, t.output_tokens,
                       round(extract(epoch FROM t.finished_at - t.started_at), 1) AS seconds
                FROM agent_run_attempts t JOIN agent_runs a ON a.id = t.agent_run_id
                WHERE a.project_id = ?::uuid ORDER BY t.attempt_no
                """, project).forEach(attempt -> System.out.println("TC-070 attempt " + attempt));
        System.out.println("TC-070 result: " + response.body());

        assertThat(response.statusCode()).isEqualTo(201);
    }
}
