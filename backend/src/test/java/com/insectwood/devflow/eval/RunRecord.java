package com.insectwood.devflow.eval;

import java.util.List;
import java.util.Set;

/**
 * One agent run of the evaluation as it is saved in {@code raw/}. It holds only the values named here, so no
 * request, header or setting with a key can get into a file.
 *
 * @param label A1 to A5 and B1 to B5
 * @param status SUCCEEDED, or how the run ended otherwise
 */
public record RunRecord(String label, Step step, String inputSummary, String model, String status, String reasonCode,
        long elapsedMillis, List<Attempt> attempts, List<Finding> findings, List<Candidate> candidates,
        List<String> perspectives, List<DesignItem> designItems, List<String> unmappedRequirements) {

    public enum Step {
        ANALYSIS, DESIGN
    }

    /** Failures where nothing came back from the model. */
    private static final Set<String> COMMUNICATION = Set.of("API_RATE_LIMIT", "API_5XX", "NETWORK", "TIMEOUT");

    /**
     * @param failureClass null when the attempt passed both validations
     * @param responseText null when the call ended with an error
     */
    public record Attempt(int attemptNo, String failureClass, String validationMessage, Long inputTokens,
            Long outputTokens, double seconds, String responseText) {

        /** Whether an answer of the model arrived. A client error with token usage is one, an HTTP error is not. */
        public boolean answered() {
            return isAnswer(failureClass, inputTokens);
        }
    }

    public static boolean isAnswer(String failureClass, Long inputTokens) {
        if (failureClass == null) {
            return true;
        }
        if ("CLIENT_ERROR".equals(failureClass)) {
            return inputTokens != null;
        }
        return !COMMUNICATION.contains(failureClass);
    }

    public record Finding(String kind, String severity, String description, List<String> requirementCodes) {
    }

    public record Candidate(String requirementCode, String text) {
    }

    public record DesignItem(String code, String type, String title, String body, List<String> requirementCodes,
            List<String> unseenNumbers) {
    }

    public String group() {
        return label.substring(0, 1);
    }

    public String fileName() {
        return "A".equals(group()) ? label + ".json"
                : label + (step == Step.ANALYSIS ? "-analysis.json" : "-design.json");
    }

    public boolean succeeded() {
        return "SUCCEEDED".equals(status);
    }

    /** A run that never got an answer is left out of the final conformance rate. */
    public boolean answered() {
        return attempts.stream().anyMatch(Attempt::answered);
    }
}
