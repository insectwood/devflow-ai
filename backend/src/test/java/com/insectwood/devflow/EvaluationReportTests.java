package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.List;

import com.insectwood.devflow.eval.JudgingFiles;
import com.insectwood.devflow.eval.ResultFolder;
import com.insectwood.devflow.eval.Tally;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * {@code ./gradlew evalReport}: makes judging files that are missing, rebuilds the summary and, once every
 * judgment is filled in, writes {@code tally.md}. No AI call. It prints no result, only what is still open.
 */
@Tag("eval-report")
class EvaluationReportTests {

    private static final Path RESULTS = Path.of("../docs/05-test/eval-results");
    private static final Path SAMPLES = Path.of("../tests/eval/samples");

    @Test
    void theJudgingFilesAndTheTally() {
        List<Path> found = ResultFolder.existing(RESULTS);
        assertThat(found).as("exactly one result folder under " + RESULTS).hasSize(1);
        ResultFolder folder = ResultFolder.open(found.get(0));

        JudgingFiles.generate(folder, SAMPLES, new SecureRandom());
        assertThat(folder.has("mapping.json")).as("a successful analysis to judge").isTrue();
        // Also here: a write of the summary may have failed during the evaluation
        folder.summarize();
        List<String> open = Tally.write(folder);

        if (open.isEmpty()) {
            System.out.println("tally.md was written: " + folder.path().resolve("tally.md"));
        } else {
            System.out.println("No tally yet: the judging is not complete.");
            open.forEach(System.out::println);
        }
    }
}
