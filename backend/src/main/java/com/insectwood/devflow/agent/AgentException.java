package com.insectwood.devflow.agent;

import java.util.Map;

/** A run that was refused or did not succeed. Carries no prompt or answer. */
public class AgentException extends RuntimeException {

    public enum Code {
        LLM_NOT_CONFIGURED, GATE_NOT_PASSED, INPUT_TOO_LARGE, LIMIT_EXCEEDED, AGENT_FAILED, RUN_DISCARDED
    }

    private final Code code;
    private final transient Map<String, Object> details;

    AgentException(Code code, Map<String, Object> details) {
        super(code.name());
        this.code = code;
        this.details = details;
    }

    public Code getCode() {
        return code;
    }

    /** Null when the code has none. */
    public Map<String, Object> getDetails() {
        return details;
    }
}
