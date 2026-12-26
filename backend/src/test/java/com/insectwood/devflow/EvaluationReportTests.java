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
 * {@code ./gradlew evalReport}: makes judging files that are missing and, once every judgment is filled in,
 * {@code tally.md}. No AI call. It prints no result, only what is still open.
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
        List<String> open = Tally.write(folder);

        if (open.isEmpty()) {
            System.out.println("tally.md를 만들었습니다: " + folder.path().resolve("tally.md"));
        } else {
            System.out.println("판정이 끝나지 않아 집계하지 않았습니다.");
            open.forEach(System.out::println);
        }
    }
}
