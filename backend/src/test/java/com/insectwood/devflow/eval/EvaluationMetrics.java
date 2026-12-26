package com.insectwood.devflow.eval;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The values of design section 3, computed from saved runs only. */
public final class EvaluationMetrics {

    /** US dollars per million tokens. */
    public static final double INPUT_PRICE = 2.0;
    public static final double OUTPUT_PRICE = 10.0;

    /** A count over a count, and what was left out of it because nothing came back. */
    public record Rate(int count, int of, int excluded) {

        @Override
        public String toString() {
            String percent = of == 0 ? "-" : "%.0f%%".formatted(100.0 * count / of);
            return "%s (%d/%d, excluded %d)".formatted(percent, count, of, excluded);
        }
    }

    public record Spread(double min, double median, double max) {
    }

    public record RunValues(String label, String status, String reasonCode, double seconds, long inputTokens,
            long outputTokens, int attemptsWithoutUsage, double costUsd) {
    }

    public record Group(String group, RunRecord.Step step, int runs, Rate finalConformance, Rate firstTry,
            Rate formatErrors, Rate referenceErrors, Map<String, Integer> otherRejections,
            Map<String, Integer> apiErrors, Spread seconds, Spread inputTokens, Spread outputTokens,
            Spread costUsd, double totalCostUsd, List<RunValues> perRun, Map<String, Map<String, Integer>> findings,
            Map<String, Integer> candidates, Map<String, Map<String, Integer>> designItems,
            Map<String, Integer> unmapped, Map<String, List<String>> unseenNumbers) {
    }

    private static final Pattern ID = Pattern.compile("(REQ|NFR|TC|DES(-(SCR|API|DB|FLW))?)-\\d+");
    private static final Pattern THOUSANDS = Pattern.compile("(?<=\\d),(?=\\d{3})");
    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?");

    private EvaluationMetrics() {
    }

    /** Numbers as written with digits, full-width or half-width. IDs are not numbers; kanji numerals are missed. */
    public static Set<String> numbers(Collection<String> texts) {
        Set<String> found = new LinkedHashSet<>();
        for (String text : texts) {
            String plain = ID.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC)).replaceAll(" ");
            Matcher number = NUMBER.matcher(THOUSANDS.matcher(plain).replaceAll(""));
            while (number.find()) {
                found.add(new BigDecimal(number.group()).stripTrailingZeros().toPlainString());
            }
        }
        return found;
    }

    public static List<String> unseenNumbers(Set<String> seen, String... texts) {
        return numbers(List.of(texts)).stream().filter(n -> !seen.contains(n)).toList();
    }

    public static List<Group> of(List<RunRecord> runs) {
        List<Group> groups = new ArrayList<>();
        for (String name : List.of("A", "B")) {
            for (RunRecord.Step step : RunRecord.Step.values()) {
                List<RunRecord> found = runs.stream()
                        .filter(r -> r.group().equals(name) && r.step() == step)
                        .toList();
                if (!found.isEmpty()) {
                    groups.add(group(name, step, found));
                }
            }
        }
        return groups;
    }

    private static Group group(String name, RunRecord.Step step, List<RunRecord> runs) {
        List<RunRecord> answered = runs.stream().filter(RunRecord::answered).toList();
        Rate conformance = new Rate((int) answered.stream().filter(RunRecord::succeeded).count(), answered.size(),
                runs.size() - answered.size());
        // Only the first call counts here: a run whose first call brought nothing is left out
        List<RunRecord.Attempt> firsts = runs.stream()
                .filter(r -> !r.attempts().isEmpty() && r.attempts().get(0).answered())
                .map(r -> r.attempts().get(0))
                .toList();
        Rate firstTry = new Rate((int) firsts.stream().filter(a -> a.failureClass() == null).count(),
                firsts.size(), runs.size() - firsts.size());

        List<RunRecord.Attempt> attempts = runs.stream().flatMap(r -> r.attempts().stream()).toList();
        List<RunRecord.Attempt> responses = attempts.stream().filter(RunRecord.Attempt::answered).toList();
        int silent = attempts.size() - responses.size();
        Map<String, Integer> other = new LinkedHashMap<>();
        responses.stream()
                .map(RunRecord.Attempt::failureClass)
                .filter(f -> f != null && !f.equals("SCHEMA_INVALID") && !f.equals("REFERENCE_INVALID"))
                .forEach(f -> other.merge(f, 1, Integer::sum));
        Map<String, Integer> apiErrors = new LinkedHashMap<>();
        attempts.stream()
                .filter(a -> !a.answered())
                .forEach(a -> apiErrors.merge(a.failureClass(), 1, Integer::sum));

        List<RunValues> values = runs.stream().map(EvaluationMetrics::values).toList();
        Map<String, Map<String, Integer>> findings = new LinkedHashMap<>();
        Map<String, Integer> candidates = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> items = new LinkedHashMap<>();
        Map<String, Integer> unmapped = new LinkedHashMap<>();
        Map<String, List<String>> unseen = new LinkedHashMap<>();
        for (RunRecord run : runs.stream().filter(RunRecord::succeeded).toList()) {
            if (step == RunRecord.Step.ANALYSIS) {
                Map<String, Integer> bySeverity = new LinkedHashMap<>(Map.of());
                List.of("ERROR", "WARN", "INFO").forEach(s -> bySeverity.put(s, (int) run.findings().stream()
                        .filter(f -> f.severity().equals(s))
                        .count()));
                findings.put(run.label(), bySeverity);
                candidates.put(run.label(), run.candidates().size());
            } else {
                Map<String, Integer> byType = new LinkedHashMap<>();
                List.of("SCR", "API", "DB", "FLW").forEach(t -> byType.put(t, (int) run.designItems().stream()
                        .filter(i -> i.type().equals(t))
                        .count()));
                items.put(run.label(), byType);
                unmapped.put(run.label(), run.unmappedRequirements().size());
                unseen.put(run.label(), run.designItems().stream()
                        .filter(i -> !i.unseenNumbers().isEmpty())
                        .map(i -> i.code() + " " + String.join(", ", i.unseenNumbers()))
                        .toList());
            }
        }
        return new Group(name, step, runs.size(), conformance, firstTry,
                new Rate(count(responses, "SCHEMA_INVALID"), responses.size(), silent),
                new Rate(count(responses, "REFERENCE_INVALID"), responses.size(), silent), other, apiErrors,
                spread(values.stream().map(RunValues::seconds).toList()),
                spread(values.stream().map(v -> (double) v.inputTokens()).toList()),
                spread(values.stream().map(v -> (double) v.outputTokens()).toList()),
                spread(values.stream().map(RunValues::costUsd).toList()),
                values.stream().mapToDouble(RunValues::costUsd).sum(), values, findings, candidates, items,
                unmapped, unseen);
    }

    private static int count(List<RunRecord.Attempt> attempts, String failure) {
        return (int) attempts.stream().filter(a -> failure.equals(a.failureClass())).count();
    }

    /** Sums of the known token counts; a call that ended without usage is only counted. */
    private static RunValues values(RunRecord run) {
        long input = run.attempts().stream().map(RunRecord.Attempt::inputTokens).filter(Objects::nonNull)
                .mapToLong(Long::longValue).sum();
        long output = run.attempts().stream().map(RunRecord.Attempt::outputTokens).filter(Objects::nonNull)
                .mapToLong(Long::longValue).sum();
        int without = (int) run.attempts().stream().filter(a -> a.inputTokens() == null).count();
        return new RunValues(run.label(), run.status(), run.reasonCode(), run.elapsedMillis() / 1000.0, input,
                output, without, (input * INPUT_PRICE + output * OUTPUT_PRICE) / 1_000_000);
    }

    private static Spread spread(List<Double> values) {
        List<Double> sorted = values.stream().sorted().toList();
        int size = sorted.size();
        double median = (sorted.get((size - 1) / 2) + sorted.get(size / 2)) / 2;
        return new Spread(sorted.get(0), median, sorted.get(size - 1));
    }
}
