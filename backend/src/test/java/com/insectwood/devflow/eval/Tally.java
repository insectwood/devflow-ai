package com.insectwood.devflow.eval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The tally by prompt version, made only when every judgment is filled in (design section 4, step 5). */
public final class Tally {

    private record Verdict(boolean found, boolean kind) {
    }

    private record Key(String eval, String issue) {
    }

    private Tally() {
    }

    /**
     * Writes {@code tally.md} when the judging is complete.
     *
     * @return what is still missing, as file names and row counts only; empty when the tally was written
     */
    public static List<String> write(ResultFolder folder) {
        List<String> missing = new ArrayList<>();
        Map<String, String> mapping = JudgingFiles.mapping(folder);
        Map<Key, Verdict> claude = verdicts(folder, "judgments/claude/findings.csv", missing);
        Map<Key, Verdict> owner = verdicts(folder, "judgments/owner/findings.csv", missing);
        Map<String, Integer> notes = notes(folder, missing);
        if (!missing.isEmpty()) {
            return missing;
        }

        Set<String> issues = new LinkedHashSet<>();
        claude.keySet().forEach(k -> issues.add(k.issue()));
        require(claude.size() == mapping.size() * issues.size()
                && claude.keySet().stream().allMatch(k -> mapping.containsKey(k.eval())),
                "judgments/claude/findings.csv does not have one row per eval and problem");
        require(notes.keySet().equals(mapping.keySet()),
                "judgments/claude/candidates.csv does not have one row per eval");
        require(claude.keySet().containsAll(owner.keySet())
                && owner.size() == JudgingFiles.ownerSample(folder).size() * issues.size(),
                "judgments/owner/findings.csv does not have the rows of the sample");

        Map<Key, Verdict> effective = new LinkedHashMap<>(claude);
        effective.putAll(owner);

        StringBuilder text = new StringBuilder("""
                # Tally of the judging

                - %s
                - Judges: a separate Claude session judged %d files, and the owner %d of them (%s). The result of an AI
                  was judged by an AI.
                - Blinding: the judging files hold no prompt version, order of execution, time, token count or run ID.
                  The notes of candidates can give the version away, so the findings were to be judged first.
                - Where the owner judged differently, the owner's judgment is used.
                """.formatted(ResultFolder.COMPARISON, mapping.size(), JudgingFiles.ownerSample(folder).size(),
                String.join(", ", JudgingFiles.ownerSample(folder))));
        long found = owner.entrySet().stream().filter(e -> e.getValue().found() == claude.get(e.getKey()).found())
                .count();
        long kind = owner.entrySet().stream().filter(e -> e.getValue().kind() == claude.get(e.getKey()).kind())
                .count();
        long both = owner.entrySet().stream().filter(e -> e.getValue().equals(claude.get(e.getKey()))).count();
        text.append("- Agreement: found %d/%d, kind_correct %d/%d, both %d/%d\n".formatted(found, owner.size(), kind,
                owner.size(), both, owner.size()));

        text.append("\n## By version\n\n| version | analyses | found | kind_correct | candidates with notes |\n"
                + "|---|---|---|---|---|\n");
        for (String group : List.of("A", "B")) {
            List<String> evals = evalsOf(mapping, group);
            List<Verdict> verdicts = effective.entrySet().stream()
                    .filter(e -> evals.contains(e.getKey().eval()))
                    .map(Map.Entry::getValue)
                    .toList();
            int candidates = folder.runs().stream()
                    .filter(r -> r.step() == RunRecord.Step.ANALYSIS && r.group().equals(group) && r.succeeded())
                    .mapToInt(r -> r.candidates().size())
                    .sum();
            text.append("| %s (%s) | %d | %s | %s | %d/%d |\n".formatted(group, version(group), evals.size(),
                    ratio(verdicts.stream().filter(Verdict::found).count(), verdicts.size()),
                    ratio(verdicts.stream().filter(Verdict::kind).count(), verdicts.size()),
                    evals.stream().mapToInt(notes::get).sum(), candidates));
        }

        text.append("\n## By problem (kind_correct / found / analyses)\n\n| problem | A | B |\n|---|---|---|\n");
        for (String issue : issues) {
            text.append("| ").append(issue);
            for (String group : List.of("A", "B")) {
                List<Verdict> verdicts = evalsOf(mapping, group).stream()
                        .map(eval -> effective.get(new Key(eval, issue)))
                        .toList();
                text.append(" | %d / %d / %d".formatted(verdicts.stream().filter(Verdict::kind).count(),
                        verdicts.stream().filter(Verdict::found).count(), verdicts.size()));
            }
            text.append(" |\n");
        }
        folder.write("tally.md", text.toString());
        return List.of();
    }

    private static List<String> evalsOf(Map<String, String> mapping, String group) {
        return mapping.entrySet().stream()
                .filter(e -> e.getValue().startsWith(group))
                .map(Map.Entry::getKey)
                .toList();
    }

    private static String version(String group) {
        return "A".equals(group) ? "v0.1" : "v0.2";
    }

    private static String ratio(long count, int of) {
        return of == 0 ? "- (0/0)" : "%.0f%% (%d/%d)".formatted(100.0 * count / of, count, of);
    }

    private static Map<Key, Verdict> verdicts(ResultFolder folder, String name, List<String> missing) {
        Map<Key, Verdict> verdicts = new LinkedHashMap<>();
        int open = 0;
        for (List<String> row : rows(folder, name)) {
            String found = cell(row, 3);
            String kind = cell(row, 4);
            boolean notFound = found.equals("N");
            if (!(notFound || found.equals("Y")) || !(kind.equals("N") || kind.equals("Y")
                    || notFound && kind.isEmpty())) {
                open++;
                continue;
            }
            require(!(notFound && kind.equals("Y")), name + ": kind_correct is Y where found is N");
            require(verdicts.put(new Key(row.get(0), row.get(1)),
                    new Verdict(found.equals("Y"), kind.equals("Y"))) == null, name + " has a row twice");
        }
        if (open > 0) {
            missing.add(name + ": " + open + " rows without Y/N");
        }
        return verdicts;
    }

    private static Map<String, Integer> notes(ResultFolder folder, List<String> missing) {
        String name = "judgments/claude/candidates.csv";
        Map<String, Integer> notes = new LinkedHashMap<>();
        int open = 0;
        for (List<String> row : rows(folder, name)) {
            String count = cell(row, 1);
            if (count.matches("\\d{1,4}")) {
                notes.put(row.get(0), Integer.parseInt(count));
            } else {
                open++;
            }
        }
        if (open > 0) {
            missing.add(name + ": " + open + " rows without a count");
        }
        return notes;
    }

    /** Without the header and empty lines. */
    private static List<List<String>> rows(ResultFolder folder, String name) {
        try {
            return Csv.read(folder.path().resolve(name)).stream()
                    .skip(1)
                    .filter(row -> row.stream().anyMatch(c -> !c.isBlank()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String cell(List<String> row, int index) {
        return index < row.size() ? row.get(index).strip().toUpperCase(Locale.ROOT) : "";
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
