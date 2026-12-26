package com.insectwood.devflow.eval;

import java.util.List;
import java.util.Map;

/** summary.md: the values a program computes. It names the versions, so a judge must not see it. */
final class Summary {

    private Summary() {
    }

    static String markdown(List<EvaluationMetrics.Group> groups) {
        StringBuilder text = new StringBuilder("""
                # 자동 집계

                > 판정이 끝나기 전에는 judge 세션과 owner 모두 이 파일을 열지 않는다.

                - %s
                - A: 분석, 프롬프트 v0.1. B: 분석(v0.2)과 그 뒤의 기본설계 생성.
                - "제외"는 AI의 답을 받지 못해 분모에서 뺀 건수다. 에러율의 분모와 제외는 호출(시도) 수다.
                - 비용은 100만 토큰당 입력 $%.0f, 출력 $%.0f로 계산한 값이다. 토큰 수를 모르는 호출은 0으로 셌다.
                """.formatted(ResultFolder.COMPARISON, EvaluationMetrics.INPUT_PRICE,
                EvaluationMetrics.OUTPUT_PRICE));
        for (EvaluationMetrics.Group group : groups) {
            boolean analysis = group.step() == RunRecord.Step.ANALYSIS;
            text.append("\n## ").append(group.group()).append(analysis ? " 분석" : " 기본설계").append("\n\n");
            row(text, "실행", group.runs() + "회");
            row(text, "최종 적합률", group.finalConformance());
            row(text, "첫 시도 적합률", group.firstTry());
            row(text, "형식 에러율", group.formatErrors());
            row(text, "참조 에러율", group.referenceErrors());
            row(text, "그 밖의 거부된 답", counts(group.otherRejections()));
            row(text, "API 에러", counts(group.apiErrors()));
            row(text, "시간(초) 최소·중앙·최대", spread(group.seconds(), "%.1f"));
            row(text, "입력 토큰", spread(group.inputTokens(), "%.0f"));
            row(text, "출력 토큰", spread(group.outputTokens(), "%.0f"));
            row(text, "비용(USD)", spread(group.costUsd(), "%.3f"));
            row(text, "비용 합계(USD)", "%.3f".formatted(group.totalCostUsd()));
            text.append("\n| 실행 | 상태 | 사유 | 초 | 입력 | 출력 | 토큰 모름 | USD |\n")
                    .append("|---|---|---|---|---|---|---|---|\n");
            group.perRun().forEach(r -> text.append("| %s | %s | %s | %.1f | %d | %d | %d | %.3f |\n".formatted(
                    r.label(), r.status(), r.reasonCode() == null ? "" : r.reasonCode(), r.seconds(),
                    r.inputTokens(), r.outputTokens(), r.attemptsWithoutUsage(), r.costUsd())));
            text.append('\n');
            if (analysis) {
                group.findings().forEach((label, severities) -> row(text, label + " 지적 / 후보",
                        counts(severities) + " / 후보 " + group.candidates().get(label)));
            } else {
                group.designItems().forEach((label, types) -> {
                    row(text, label + " 항목 / 미대응",
                            counts(types) + " / 미대응 " + group.unmapped().get(label));
                    List<String> unseen = group.unseenNumbers().get(label);
                    row(text, label + " 요구사항·수락 조건에 없는 숫자(후보)",
                            unseen.isEmpty() ? "없음" : String.join("; ", unseen));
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
            return "없음";
        }
        return String.join(", ", counts.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).toList());
    }

    private static String spread(EvaluationMetrics.Spread spread, String format) {
        return (format + " · " + format + " · " + format).formatted(spread.min(), spread.median(), spread.max());
    }
}
