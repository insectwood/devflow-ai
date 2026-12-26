package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import com.insectwood.devflow.eval.ResultFolder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * TC-106: ten real analyses and five real design generations. Run once, by the owner, with
 * {@code ./gradlew evalTest}; not part of the build or CI. It costs money.
 */
@Tag("eval")
@TestPropertySource(properties = "app.llm.mode=anthropic")
class EvaluationTests extends EvaluationRunSupport {

    private static final Path RESULTS = Path.of("../docs/05-test/eval-results");
    private static final Path SAMPLES = Path.of("../tests/eval/samples");

    @Test
    void tc106_theRepeatedEvaluation() throws Exception {
        String key = System.getenv("ANTHROPIC_API_KEY");
        assertThat(key != null && !key.isBlank()).as("ANTHROPIC_API_KEY is set").isTrue();

        Outcome outcome = evaluate(RESULTS, SAMPLES);

        System.out.println("eval finished: " + outcome.calls() + " AI calls, result " + outcome.folder().path());
        assertThat(outcome.stoppedBecause())
                .as("Stopped. " + ResultFolder.advice(recording.answered()))
                .isNull();
    }
}
