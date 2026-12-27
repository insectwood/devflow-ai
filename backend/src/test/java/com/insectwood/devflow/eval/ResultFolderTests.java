package com.insectwood.devflow.eval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** TC-107: writing the results while another program holds a file. */
@ExtendWith(OutputCaptureExtension.class)
class ResultFolderTests {

    private static final LocalDate DAY = LocalDate.of(2026, 1, 1);

    @TempDir
    Path root;

    private final List<Duration> waits = new ArrayList<>();
    private int tries;

    private ResultFolder folder() {
        return ResultFolder.create(root, DAY, "", waits::add);
    }

    /** Fails as Windows does for a file that is held, for targets of this name. */
    private ResultFolder.Mover held(String name, int times) {
        return (from, to) -> {
            if (to.getFileName().toString().equals(name) && tries++ < times) {
                throw new AccessDeniedException(to.toString());
            }
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        };
    }

    private static RunRecord answered() {
        return new RunRecord("A1", RunRecord.Step.ANALYSIS, "", "m", "SUCCEEDED", null, 1000,
                List.of(new RunRecord.Attempt(1, null, null, 1L, 1L, 1.0, "text")), List.of(), List.of(), List.of(),
                List.of(), List.of());
    }

    private static ResultFolder.Meta meta(boolean answerReceived) {
        return new ResultFolder.Meta("", "m", "medium", 1, "", "", 20, 25, 2, 10, answerReceived, 0, false, null,
                List.of(), "");
    }

    @Test
    void tc107_aWriteIsTriedAgainUntilTheFileIsFree() {
        ResultFolder folder = folder();
        folder.mover = held("tally.md", 3);

        folder.write("tally.md", "done");

        assertThat(folder.read("tally.md")).isEqualTo("done");
        assertThat(tries).isEqualTo(4);
        assertThat(waits).hasSize(3);
    }

    @Test
    void tc107_aWriteGivesUpAfterAFewSecondsAndLeavesNoPartFile() {
        ResultFolder folder = folder();
        folder.mover = held("tally.md", Integer.MAX_VALUE);

        assertThatThrownBy(() -> folder.write("tally.md", "done")).hasCauseInstanceOf(IOException.class);

        assertThat(waits).hasSize(ResultFolder.WRITE_ATTEMPTS - 1);
        assertThat(waits.stream().reduce(Duration.ZERO, Duration::plus)).isBetween(Duration.ofSeconds(2),
                Duration.ofSeconds(10));
        assertThat(folder.path().resolve("tally.md.part")).doesNotExist();
    }

    @Test
    void tc107_aRawFileThatStaysHeldIsSavedUnderAnotherName(CapturedOutput output) {
        ResultFolder folder = folder();
        folder.mover = held("A1.json", Integer.MAX_VALUE);

        folder.run(answered());

        assertThat(folder.has("raw/A1.json")).isFalse();
        assertThat(folder.runs()).containsExactly(answered());
        assertThat(output.getAll()).contains("the run was saved as raw/A1.alt1.json");
    }

    @Test
    void tc107_aSummaryThatStaysHeldOnlyWarnsAndIsRebuiltLater(CapturedOutput output) {
        ResultFolder folder = folder();
        folder.mover = held("summary.md", Integer.MAX_VALUE);

        folder.run(answered());

        assertThat(folder.has("summary.md")).isFalse();
        assertThat(output.getAll()).contains("Warning: could not write summary.md");
        ResultFolder.open(folder.path()).summarize();
        assertThat(folder.read("summary.md")).contains("Final conformance rate: 100%");
    }

    @Test
    void tc107_aStaleMetaDoesNotAllowTheResultToBeDeleted() {
        ResultFolder folder = folder();
        folder.meta(meta(false));
        folder.run(answered());
        folder.mover = held("meta.json", Integer.MAX_VALUE);

        folder.meta(meta(true));

        assertThat(folder.meta().answerReceived()).isTrue();
        // The file still says false; the raw answer counts
        assertThatThrownBy(this::folder).hasMessageContaining("Keep the result");
    }
}
