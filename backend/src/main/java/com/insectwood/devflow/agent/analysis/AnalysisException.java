package com.insectwood.devflow.agent.analysis;

public class AnalysisException extends RuntimeException {

    public enum Reason {
        NO_REQUIREMENTS, ANALYSIS_NOT_LATEST, REQUIREMENT_NOT_ANALYZED
    }

    private final Reason reason;

    AnalysisException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
