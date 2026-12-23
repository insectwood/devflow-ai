package com.insectwood.devflow.llm;

import java.time.Duration;
import java.util.Optional;

/**
 * A failed call. The message never contains the request or the answer, and the SDK exception is not
 * kept as the cause because its message can quote them.
 */
public class LlmException extends RuntimeException {

    /** The failure classes of DES-FLW-001 that a call can end with. */
    public enum FailureClass {
        API_RATE_LIMIT(true),
        API_5XX(true),
        NETWORK(true),
        TIMEOUT(true),
        TRUNCATED(true),
        INVALID_RESPONSE(true),
        REFUSAL(false),
        CLIENT_ERROR(false);

        private final boolean retryable;

        FailureClass(boolean retryable) {
            this.retryable = retryable;
        }

        public boolean retryable() {
            return retryable;
        }
    }

    private final FailureClass failureClass;
    private final Duration retryAfter;
    private final Long inputTokens;
    private final Long outputTokens;

    public LlmException(FailureClass failureClass, String detail) {
        this(failureClass, detail, null, null, null);
    }

    public LlmException(FailureClass failureClass, String detail, Duration retryAfter, Long inputTokens,
            Long outputTokens) {
        super("LLM call failed: " + failureClass + " (" + detail + ")");
        this.failureClass = failureClass;
        this.retryAfter = retryAfter;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
    }

    public FailureClass getFailureClass() {
        return failureClass;
    }

    /** The wait the server asked for, if it did. */
    public Optional<Duration> getRetryAfter() {
        return Optional.ofNullable(retryAfter);
    }

    /** Null when the answer carried no usage. */
    public Long getInputTokens() {
        return inputTokens;
    }

    public Long getOutputTokens() {
        return outputTokens;
    }
}
