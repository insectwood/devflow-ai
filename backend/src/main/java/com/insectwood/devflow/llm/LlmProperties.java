package com.insectwood.devflow.llm;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * LLM settings. The limits and time limits are used by the orchestrator. The API key may be empty:
 * the application still starts (NFR-005). It is never part of {@code toString()} (NFR-001).
 */
@ConfigurationProperties("app.llm")
public record LlmProperties(Mode mode, String apiKey, String baseUrl, String model, String effort, int maxTokens,
        int inputLimitChars, int dailyCallLimit, Duration callTimeout, Duration runTimeout) {

    public enum Mode {
        ANTHROPIC, FAKE
    }

    public LlmProperties {
        // An empty LLM_MODE means the default; any other unknown value fails to bind and stops startup
        mode = mode == null ? Mode.ANTHROPIC : mode;
        apiKey = apiKey == null ? "" : apiKey.strip();
    }

    @Override
    public String toString() {
        return "LlmProperties[mode=" + mode + ", model=" + model + ", effort=" + effort + ", maxTokens="
                + maxTokens + "]";
    }
}
