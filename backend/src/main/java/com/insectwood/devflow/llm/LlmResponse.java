package com.insectwood.devflow.llm;

public record LlmResponse(String text, String stopReason, long inputTokens, long outputTokens) {

    /** Answers never go to logs (NFR-001). */
    @Override
    public String toString() {
        return "LlmResponse[stopReason=" + stopReason + ", inputTokens=" + inputTokens
                + ", outputTokens=" + outputTokens + "]";
    }
}
