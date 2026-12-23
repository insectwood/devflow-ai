package com.insectwood.devflow.llm;

import java.time.Duration;

public record LlmRequest(String agentType, String system, String user, int maxTokens, Duration timeout) {

    /** Prompts never go to logs (NFR-001). */
    @Override
    public String toString() {
        return "LlmRequest[agentType=" + agentType + ", maxTokens=" + maxTokens + ", timeout=" + timeout + "]";
    }
}
