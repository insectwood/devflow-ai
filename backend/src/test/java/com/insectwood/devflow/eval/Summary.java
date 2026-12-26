package com.insectwood.devflow.eval;

import java.util.List;
import java.util.Map;

/** summary.md: the values a program computes. It names the versions, so a judge must not see it. */
final class Summary {

    private Summary() {
    }

    static String markdown(List<EvaluationMetrics.Group> groups) {
        StringBuilder text = new StringBuilder("""
                # Computed values

                > Neither the judging session nor the owner opens this file before the judging is finished.

                - %s
                - A: analysis with prompt v0.1. B: analysis with v0.2 and the basic design generation after it.
                - "excluded" is what was left out of a denominator because no answer of the AI arrived. The error
                  rates count calls (attempts).
                - Cost is computed with $%.0f per million input tokens and $%.0f per million output tokens. A call
                  with unknown token counts is counted as 0.
                """.formatted(ResultFolder.COMPARISON, EvaluationMetrics.INPUT_PRICE,
                EvaluationMetrics.OUTPUT_PRICE));
        for (EvaluationMetrics.Group group : groups) {
            boolean analysis = group.step() == RunRecord.Step.ANALYSIS;
            text.append("\n## ").append(group.group()).append(analysis ? " analysis" : " basic design").append("\n\n");
            row(text, "Runs", group.runs());
            row(text, "Final conformance rate", group.finalConformance());
            row(text, "First-attempt conformance rate", group.firstTry());
            row(text, "Format error rate", group.formatErrors());
            row(text, "Reference error rate", group.referenceErrors());
            row(text, "Other rejected answers", counts(group.otherRejections()));
            row(text, "API errors", counts(group.apiErrors()));
            row(text, "Seconds (min · median · max)", spread(group.seconds(), "%.1f"));
            row(text, "Input tokens", spread(group.inputTokens(), "%.0f"));
            row(text, "Output tokens", spread(group.outputTokens(), "%.0f"));
            row(text, "Cost (USD)", spread(group.costUsd(), "%.3f"));
            row(text, "Total cost (USD)", "%.3f".formatted(group.totalCostUsd()));
            text.append("\n| run | status | reason | seconds | input | output | calls without usage | USD |\n")
                    .append("|---|---|---|---|---|---|---|---|\n");
            group.perRun().forEach(r -> text.append("| %s | %s | %s | %.1f | %d | %d | %d | %.3f |\n".formatted(
                    r.label(), r.status(), r.reasonCode() == null ? "" : r.reasonCode(), r.seconds(),
                    r.inputTokens(), r.outputTokens(), r.attemptsWithoutUsage(), r.costUsd())));
            text.append('\n');
            if (analysis) {
                group.findings().forEach((label, severities) -> row(text, label + " findings / candidates",
                        counts(severities) + " / candidates " + group.candidates().get(label)));
            } else {
                group.designItems().forEach((label, types) -> {
                    row(text, label + " items / unmapped requirements",
                            counts(types) + " / unmapped " + group.unmapped().get(label));
                    List<String> unseen = group.unseenNumbers().get(label);
                    row(text, label + " numbers not in requirements or conditions (candidates)",
                            unseen.isEmpty() ? "none" : String.join("; ", unseen));
                });
            }
        }
        return text.toString();
    }

    private static void row(StringBuilder text, String name, Object value) {
        text.append("- ").append(name).append(": ").append(value).append('\n');
    }

    private static String counts(Map<String, Integer> counts) {
        if (counts.isEmpty()) {
            return "none";
        }
        return String.join(", ", counts.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).toList());
    }

    private static String spread(EvaluationMetrics.Spread spread, String format) {
        return (format + " · " + format + " · " + format).formatted(spread.min(), spread.median(), spread.max());
    }
}
