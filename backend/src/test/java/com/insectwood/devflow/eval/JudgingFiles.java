package com.insectwood.devflow.eval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Stream;

import tools.jackson.databind.JsonNode;

/**
 * The blinded files of the judging (design section 4): {@code judge/} holds nothing that tells the prompt
 * version; the mapping, the owner's sample and the judgment forms are outside it.
 */
public final class JudgingFiles {

    static final List<String> FINDING_HEADER =
            List.of("eval", "issue_id", "issue", "found", "kind_correct", "finding_no", "note");
    static final List<String> CANDIDATE_HEADER =
            List.of("eval", "candidates_with_notes", "candidate_no", "note");

    private static final String CRITERIA = """
            # How to judge

            Read only the files of this folder. Do not open anything outside it (raw answers, summary, mapping).

            ## Order
            1. **First** judge every file in `findings/`. Do not open `candidates/` before that is done.
            2. For each file, judge the %d problems of `planted-issues.json` one by one.
            3. Then count, in each file of `candidates/`, the candidates that carry a note.

            ## Criteria
            - **found**: the content of a finding points to the problem that the note of the issue describes. A word
              mentioned inside another finding does not count.
            - **kind_correct**: found, and the finding has the same kind as the issue. N when not found.
            - **candidate with a note**: a candidate that carries, besides the acceptance criterion, a remark about
              an undecided point or a contradiction.

            ## Where to answer
            - Findings: `findings.csv`. Y or N in `found` and `kind_correct`. `finding_no` and `note` are optional.
            - Candidates: `candidates.csv`. A number in `candidates_with_notes`. `candidate_no` and `note` are optional.
            - Do not change columns or rows. Save as UTF-8 with BOM.
            """;

    private JudgingFiles() {
    }

    /**
     * Writes what is missing. The mapping is made once and kept, and a judgment form that exists is never
     * overwritten.
     *
     * @param samples the folder of the sample requirements and the planted problems
     */
    public static void generate(ResultFolder folder, Path samples, Random random) {
        Map<String, RunRecord> analyses = new LinkedHashMap<>();
        folder.runs().stream()
                .filter(r -> r.step() == RunRecord.Step.ANALYSIS && r.succeeded())
                .forEach(r -> analyses.put(r.label(), r));
        if (analyses.isEmpty()) {
            return;
        }
        Map<String, String> mapping = folder.has("mapping.json") ? mapping(folder)
                : newMapping(folder, analyses, random);

        String planted = read(samples.resolve("order-management-planted-issues.json"));
        List<JsonNode> issues = ResultFolder.JSON.readTree(planted).get("issues").valueStream().toList();
        folder.write("judge/criteria.md", CRITERIA.formatted(issues.size()));
        folder.write("judge/planted-issues.json", planted);
        folder.write("judge/requirements.md",
                requirements(read(samples.resolve("order-management-requirements.json"))));
        // In the order of the eval names, so that file times say nothing about the order of execution
        mapping.forEach((eval, label) -> {
            folder.write("judge/findings/" + eval + ".md", findings(eval, analyses.get(label)));
            folder.write("judge/candidates/" + eval + ".md", candidates(eval, analyses.get(label)));
        });

        List<String> evals = List.copyOf(mapping.keySet());
        if (!folder.has("owner-sample.txt")) {
            folder.write("owner-sample.txt", String.join("\n", sample(mapping, random)) + "\n");
        }
        List<String> sample = ownerSample(folder);
        form(folder, "judgments/claude/findings.csv", findingRows(evals, issues));
        List<List<String>> candidateRows = new ArrayList<>(List.of(CANDIDATE_HEADER));
        evals.forEach(eval -> candidateRows.add(List.of(eval, "", "", "")));
        form(folder, "judgments/claude/candidates.csv", candidateRows);
        form(folder, "judgments/owner/findings.csv", findingRows(sample, issues));
    }

    static Map<String, String> mapping(ResultFolder folder) {
        Map<String, String> mapping = new LinkedHashMap<>();
        ResultFolder.JSON.readTree(folder.read("mapping.json")).properties()
                .forEach(e -> mapping.put(e.getKey(), e.getValue().asString()));
        return mapping;
    }

    static List<String> ownerSample(ResultFolder folder) {
        return folder.read("owner-sample.txt").lines().filter(l -> !l.isBlank()).map(String::strip).toList();
    }

    private static Map<String, String> newMapping(ResultFolder folder, Map<String, RunRecord> analyses,
            Random random) {
        List<String> labels = new ArrayList<>(analyses.keySet());
        Collections.shuffle(labels, random);
        Map<String, String> mapping = new LinkedHashMap<>();
        for (int i = 0; i < labels.size(); i++) {
            mapping.put("eval-%02d".formatted(i + 1), labels.get(i));
        }
        folder.write("mapping.json", ResultFolder.JSON.writeValueAsString(mapping));
        return mapping;
    }

    /** One of each version, or any two when a version has no successful analysis. */
    private static List<String> sample(Map<String, String> mapping, Random random) {
        List<String> shuffled = new ArrayList<>(mapping.keySet());
        Collections.shuffle(shuffled, random);
        List<String> picked = new ArrayList<>();
        for (String group : List.of("A", "B")) {
            shuffled.stream().filter(e -> mapping.get(e).startsWith(group)).findFirst().ifPresent(picked::add);
        }
        shuffled.stream()
                .filter(e -> !picked.contains(e))
                .limit(Math.max(0, 2 - picked.size()))
                .toList()
                .forEach(picked::add);
        Collections.sort(picked);
        return picked;
    }

    private static List<List<String>> findingRows(List<String> evals, List<JsonNode> issues) {
        List<List<String>> rows = new ArrayList<>(List.of(FINDING_HEADER));
        for (String eval : evals) {
            for (JsonNode issue : issues) {
                String codes = String.join(", ",
                        issue.get("requirement_codes").valueStream().map(JsonNode::asString).toList());
                String description = "[%s] %s%s".formatted(issue.get("kind").asString(),
                        codes.isEmpty() ? "" : "(" + codes + ") ", issue.get("note").asString());
                rows.add(List.of(eval, issue.get("id").asString(), description, "", "", "", ""));
            }
        }
        return rows;
    }

    private static void form(ResultFolder folder, String name, List<List<String>> rows) {
        if (!folder.has(name)) {
            folder.write(name, Csv.write(rows));
        }
    }

    private static String findings(String eval, RunRecord run) {
        StringBuilder text = new StringBuilder("# " + eval + " — findings\n");
        if (run.findings().isEmpty()) {
            text.append("\nNo findings\n");
        }
        for (int i = 0; i < run.findings().size(); i++) {
            RunRecord.Finding f = run.findings().get(i);
            text.append("\n## Finding %d\n\n- kind: %s\n- severity: %s\n- requirements: %s\n\n%s\n".formatted(i + 1, f.kind(),
                    f.severity(), f.requirementCodes().isEmpty() ? "the whole project"
                            : String.join(", ", f.requirementCodes()),
                    f.description()));
        }
        return text.toString();
    }

    private static String candidates(String eval, RunRecord run) {
        StringBuilder text = new StringBuilder("# " + eval + " — acceptance criteria candidates\n\n");
        for (int i = 0; i < run.candidates().size(); i++) {
            RunRecord.Candidate c = run.candidates().get(i);
            text.append("%d. (%s) %s\n".formatted(i + 1, c.requirementCode(), c.text().replaceAll("\\R", " ")));
        }
        return text.toString();
    }

    private static String requirements(String json) {
        StringBuilder text = new StringBuilder("# Sample requirements\n");
        int number = 0;
        for (JsonNode r : ResultFolder.JSON.readTree(json).get("requirements")) {
            text.append("\n## REQ-%03d %s\n\n%s\n".formatted(++number, r.get("title").asString(),
                    r.get("original_text").asString()));
        }
        return text.toString();
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
