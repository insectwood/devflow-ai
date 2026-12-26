package com.insectwood.devflow.eval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The result folder of one evaluation. Every file is written through {@link #write}, which removes anything
 * that looks like a key.
 */
public final class ResultFolder {

    public static final String SUFFIX = "-analysis-v0.1-v0.2";

    /** What the results document has to state about the comparison. */
    public static final String COMPARISON = "A와 B의 차이는 프롬프트 파일뿐이다. v0.1과 v0.2에서 모델에 보내는 문장의 "
            + "차이는 문단 하나(후보에 메모를 붙이지 말라는 지시)다. 데이터 취급에 대한 공통 규칙(PromptData)은 "
            + "A와 B 모두 현재 코드의 것을 쓴다.";

    static final JsonMapper JSON = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    private static final Pattern KEY = Pattern.compile("sk-ant-[A-Za-z0-9_\\-]{8,}");

    /** @param answerReceived set as soon as any answer of the model arrived; it decides what to do after a stop */
    public record Meta(String startedAt, String model, String effort, int maxTokens, String callTimeout,
            String runTimeout, int callLimit, double inputPriceUsdPerMillion, double outputPriceUsdPerMillion,
            boolean answerReceived, int callsMade, boolean finished, String stoppedBecause, List<String> notStarted,
            String comparison) {

        public Meta with(boolean answered, int calls, boolean done, String stopped, List<String> skipped) {
            return new Meta(startedAt, model, effort, maxTokens, callTimeout, runTimeout, callLimit,
                    inputPriceUsdPerMillion, outputPriceUsdPerMillion, answered, calls, done, stopped, skipped,
                    comparison);
        }
    }

    private final Path path;
    private final String secret;

    private ResultFolder(Path path, String secret) {
        this.path = path;
        this.secret = secret == null ? "" : secret.strip();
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
    public static ResultFolder create(Path root, LocalDate day, String secret) {
        List<Path> found = existing(root);
        if (!found.isEmpty()) {
            Path first = found.get(0).toAbsolutePath().normalize();
            boolean answered = found.stream().anyMatch(p -> new ResultFolder(p, "").answerReceived());
            throw new IllegalStateException("평가 결과 폴더가 이미 있어 AI를 부르지 않았습니다: " + first + "\n"
                    + advice(answered));
        }
        Path path = root.resolve(day + SUFFIX);
        createDirectories(path);
        return new ResultFolder(path, secret);
    }

    public static ResultFolder open(Path path) {
        return new ResultFolder(path, System.getenv("ANTHROPIC_API_KEY"));
    }

    /** What to do with the folder of an evaluation that stopped. */
    public static String advice(boolean answerReceived) {
        return answerReceived
                ? "AI의 답을 받은 결과가 있습니다. 결과를 남겨 두고 owner가 결정합니다."
                : "AI의 답을 하나도 받지 않았습니다. 원인을 고친 뒤 이 폴더를 지우고 처음부터 다시 실행할 수 있으며, "
                        + "그 사실을 결과에 적습니다.";
    }

    public Path path() {
        return path;
    }

    private boolean answerReceived() {
        // A folder whose state cannot be read is treated as holding answers, which keeps it
        return !Files.exists(path.resolve("meta.json")) || meta().answerReceived();
    }

    public Meta meta() {
        return JSON.readValue(read("meta.json"), Meta.class);
    }

    public void meta(Meta meta) {
        write("meta.json", JSON.writeValueAsString(meta));
    }

    /** Saves a finished run and brings the summary up to date. */
    public void run(RunRecord run) {
        write("raw/" + run.fileName(), JSON.writeValueAsString(run));
        List<EvaluationMetrics.Group> groups = EvaluationMetrics.of(runs());
        write("summary.json", JSON.writeValueAsString(Map.of("comparison", COMPARISON, "groups", groups)));
        write("summary.md", Summary.markdown(groups));
    }

    /** The saved runs in the order of execution: A1, B1, A2, B2 and so on. */
    public List<RunRecord> runs() {
        Path raw = path.resolve("raw");
        if (!Files.isDirectory(raw)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(raw)) {
            List<RunRecord> runs = new ArrayList<>(files.filter(f -> f.toString().endsWith(".json"))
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
        String safe = KEY.matcher(content).replaceAll("[REDACTED]");
        if (!secret.isEmpty()) {
            safe = safe.replace(secret, "[REDACTED]");
        }
        Path file = path.resolve(name);
        createDirectories(file.getParent());
        try {
            Path part = file.resolveSibling(file.getFileName() + ".part");
            Files.writeString(part, safe, StandardCharsets.UTF_8);
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void createDirectories(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
