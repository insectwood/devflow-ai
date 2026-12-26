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

    static final List<String> CLAUDE_HEADER =
            List.of("eval", "문제 ID", "문제 설명", "찾음", "종류 맞음", "지적 번호", "메모");
    static final List<String> CANDIDATE_HEADER = List.of("eval", "메모가 붙은 후보 수", "후보 번호", "메모");

    private static final String CRITERIA = """
            # 판정 안내

            이 폴더의 파일만 읽는다. 폴더 밖의 파일(원본, 집계, 대응표)은 열지 않는다.

            ## 순서
            1. **먼저** `findings/`의 모든 파일을 판정한다. 끝내기 전에는 `candidates/`를 열지 않는다.
            2. 파일마다 `planted-issues.json`의 문제 %d개를 하나씩 판정한다.
            3. 그 다음 `candidates/`의 파일마다 메모가 붙은 후보를 센다.

            ## 기준
            - **찾음**: 지적의 내용이 문제의 note가 말하는 문제를 가리킨다. 다른 지적 안에서 낱말만 언급한 것은 찾음이 아니다.
            - **종류 맞음**: 찾았고, 지적의 kind가 문제의 kind와 같다. 찾지 못했으면 N이다.
            - **후보의 메모**: 수락 조건 외에 미정 사항이나 모순에 대한 설명이 붙은 후보.

            ## 답을 적는 곳
            - 지적: `findings.csv`. `찾음`, `종류 맞음`에 Y 또는 N. `지적 번호`, `메모`는 선택.
            - 후보: `candidates.csv`. `메모가 붙은 후보 수`에 숫자, `후보 번호`는 선택.
            - 열과 행은 바꾸지 않는다. UTF-8(BOM)로 저장한다.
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
        List<List<String>> rows = new ArrayList<>(List.of(CLAUDE_HEADER));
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
        StringBuilder text = new StringBuilder("# " + eval + " — 지적\n");
        if (run.findings().isEmpty()) {
            text.append("\n지적 없음\n");
        }
        for (int i = 0; i < run.findings().size(); i++) {
            RunRecord.Finding f = run.findings().get(i);
            text.append("\n## 지적 %d\n\n- kind: %s\n- severity: %s\n- 대상: %s\n\n%s\n".formatted(i + 1, f.kind(),
                    f.severity(), f.requirementCodes().isEmpty() ? "프로젝트 전체"
                            : String.join(", ", f.requirementCodes()),
                    f.description()));
        }
        return text.toString();
    }

    private static String candidates(String eval, RunRecord run) {
        StringBuilder text = new StringBuilder("# " + eval + " — 수락 조건 후보\n\n");
        for (int i = 0; i < run.candidates().size(); i++) {
            RunRecord.Candidate c = run.candidates().get(i);
            text.append("%d. (%s) %s\n".formatted(i + 1, c.requirementCode(), c.text().replaceAll("\\R", " ")));
        }
        return text.toString();
    }

    private static String requirements(String json) {
        StringBuilder text = new StringBuilder("# 샘플 요구사항\n");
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
