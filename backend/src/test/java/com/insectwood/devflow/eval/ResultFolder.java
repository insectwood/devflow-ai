package com.insectwood.devflow.eval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.insectwood.devflow.agent.Sleeper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The result folder of one evaluation. Everything written has what looks like a key removed. Another program
 * (an editor, a virus scanner, the search index) can hold a file open on Windows, so a write is tried again for
 * a few seconds. After that a raw file is saved under another name, and meta and summary only give a warning:
 * the evaluation costs money and must not end for them.
 */
public final class ResultFolder {

    public static final String SUFFIX = "-analysis-v0.1-v0.2";

    /** What the results document has to state about the comparison. */
    public static final String COMPARISON = "The only difference between A and B is the prompt file. The text sent "
            + "to the model differs between v0.1 and v0.2 by one paragraph (the instruction not to add notes to "
            + "candidates). Both use the common rule about data (PromptData) of the current code.";

    static final int WRITE_ATTEMPTS = 10;
    private static final Duration RETRY_WAIT = Duration.ofMillis(500);

    /** How a finished part file takes its place; replaced in tests only. */
    @FunctionalInterface
    interface Mover {
        void move(Path from, Path to) throws IOException;
    }

    static final JsonMapper JSON = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    private static final Pattern KEY = Pattern.compile("sk-ant-[A-Za-z0-9_\\-]{8,}");

    /** @param answerReceived set as soon as any answer of the model arrived; it decides what to do after a stop */
    public record Meta(String startedAt, String model, String effort, int maxTokens, String callTimeout,
            String runTimeout, long pauseBetweenRunsSeconds, int callLimit, double inputPriceUsdPerMillion, double outputPriceUsdPerMillion,
            boolean answerReceived, int callsMade, boolean finished, String stoppedBecause, List<String> notStarted,
            String comparison) {

        public Meta with(boolean answered, int calls, boolean done, String stopped, List<String> skipped) {
            return new Meta(startedAt, model, effort, maxTokens, callTimeout, runTimeout, pauseBetweenRunsSeconds, callLimit,
                    inputPriceUsdPerMillion, outputPriceUsdPerMillion, answered, calls, done, stopped, skipped,
                    comparison);
        }
    }

    private final Path path;
    private final String secret;
    private final Sleeper sleeper;
    /** The last meta given to {@link #meta(Meta)}, which stays right when the file could not be written. */
    private Meta current;
    Mover mover = (from, to) -> Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);

    private ResultFolder(Path path, String secret, Sleeper sleeper) {
        this.path = path;
        this.secret = secret == null ? "" : secret.strip();
        this.sleeper = sleeper;
    }

    /** The result folders of this evaluation, of any date. */
    public static List<Path> existing(Path root) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> found = Files.list(root)) {
            return found.filter(p -> Files.isDirectory(p) && p.getFileName().toString().endsWith(SUFFIX))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Makes the folder of a new evaluation, and fails when one of any date is there: an evaluation is not
     * repeated because its result is not liked. Call it before any AI call.
     */
    public static ResultFolder create(Path root, LocalDate day, String secret, Sleeper sleeper) {
        List<Path> found = existing(root);
        if (!found.isEmpty()) {
            Path first = found.get(0).toAbsolutePath().normalize();
            boolean answered = found.stream().anyMatch(p -> new ResultFolder(p, "", sleeper).answerReceived());
            throw new IllegalStateException("No AI call was made: a result folder already exists: " + first + "\n"
                    + advice(answered));
        }
        Path path = root.resolve(day + SUFFIX);
        createDirectories(path);
        return new ResultFolder(path, secret, sleeper);
    }

    public static ResultFolder open(Path path) {
        return new ResultFolder(path, System.getenv("ANTHROPIC_API_KEY"), duration -> {
            try {
                Thread.sleep(duration);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting to write again", e);
            }
        });
    }

    /** What to do with the folder of an evaluation that stopped. */
    public static String advice(boolean answerReceived) {
        return answerReceived
                ? "This folder holds answers of the AI. Keep the result; the owner decides what to do."
                : "No answer of the AI was received. After fixing the cause you may delete this folder and start "
                        + "again from the beginning, and state that in the results.";
    }

    public Path path() {
        return path;
    }

    /** A folder whose state cannot be read counts as holding answers, which keeps it. */
    private boolean answerReceived() {
        try {
            return !Files.exists(path.resolve("meta.json")) || meta().answerReceived()
                    || runs().stream().anyMatch(RunRecord::answered);
        } catch (RuntimeException e) {
            return true;
        }
    }

    public Meta meta() {
        return current != null ? current : JSON.readValue(read("meta.json"), Meta.class);
    }

    public void meta(Meta meta) {
        current = meta;
        writeOrWarn("meta.json", JSON.writeValueAsString(meta));
    }

    /** Saves a finished run and brings the summary up to date. */
    public void run(RunRecord run) {
        writeRaw(run.fileName(), JSON.writeValueAsString(run));
        summarize();
    }

    /** Rebuilds summary.json and summary.md from the raw files. */
    public void summarize() {
        List<EvaluationMetrics.Group> groups;
        try {
            groups = EvaluationMetrics.of(runs());
        } catch (UncheckedIOException e) {
            warn("read the raw files for the summary", e);
            return;
        }
        writeOrWarn("summary.json",
                JSON.writeValueAsString(Map.of("comparison", COMPARISON, "groups", groups)));
        writeOrWarn("summary.md", Summary.markdown(groups));
    }

    /** The saved runs in the order of execution: A1, B1, A2, B2 and so on. */
    public List<RunRecord> runs() {
        Path raw = path.resolve("raw");
        if (!Files.isDirectory(raw)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(raw)) {
            List<RunRecord> runs = new ArrayList<>(files
                    .filter(f -> Files.isRegularFile(f) && f.toString().endsWith(".json"))
                    .map(f -> JSON.readValue(read("raw/" + f.getFileName()), RunRecord.class))
                    .toList());
            runs.sort(Comparator.<RunRecord, String>comparing(r -> r.label().substring(1))
                    .thenComparing(RunRecord::group)
                    .thenComparing(RunRecord::step));
            return runs;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public boolean has(String name) {
        return Files.exists(path.resolve(name));
    }

    public String read(String name) {
        try {
            return Files.readString(path.resolve(name), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Replaces the file as a whole, so that a stop in the middle leaves no half file. */
    public void write(String name, String content) {
        String safe = redact(content);
        Path file = path.resolve(name);
        createDirectories(file.getParent());
        Path part = file.resolveSibling(file.getFileName() + ".part");
        IOException failure = null;
        for (int attempt = 1; attempt <= WRITE_ATTEMPTS; attempt++) {
            try {
                Files.writeString(part, safe, StandardCharsets.UTF_8);
                mover.move(part, file);
                return;
            } catch (IOException e) {
                failure = e;
                if (attempt < WRITE_ATTEMPTS) {
                    sleeper.sleep(RETRY_WAIT);
                }
            }
        }
        try {
            Files.deleteIfExists(part);
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
        throw new UncheckedIOException(failure);
    }

    /** An answer that was paid for is kept: when its file cannot be written, it gets another name. */
    private void writeRaw(String fileName, String content) {
        try {
            write("raw/" + fileName, content);
        } catch (UncheckedIOException failure) {
            for (int i = 1; i <= WRITE_ATTEMPTS; i++) {
                String other = fileName.replace(".json", ".alt" + i + ".json");
                try {
                    Files.writeString(path.resolve("raw").resolve(other), redact(content), StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE_NEW);
                    System.out.println("Warning: could not write raw/" + fileName + "; the run was saved as raw/"
                            + other);
                    return;
                } catch (IOException e) {
                    failure.addSuppressed(e);
                }
            }
            throw failure;
        }
    }

    private void writeOrWarn(String name, String content) {
        try {
            write(name, content);
        } catch (UncheckedIOException e) {
            warn("write " + name, e);
        }
    }

    private static void warn(String what, UncheckedIOException e) {
        System.out.println("Warning: could not " + what + " (" + e.getCause().getClass().getSimpleName()
                + "). The evaluation goes on; ./gradlew evalReport rebuilds the summary from raw/.");
    }

    private String redact(String content) {
        String safe = KEY.matcher(content).replaceAll("[REDACTED]");
        return secret.isEmpty() ? safe : safe.replace(secret, "[REDACTED]");
    }

    private static void createDirectories(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
