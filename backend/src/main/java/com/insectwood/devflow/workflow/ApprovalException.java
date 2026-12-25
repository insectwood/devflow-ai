package com.insectwood.devflow.workflow;

/** A refused approval operation; every reason answers 409. */
public class ApprovalException extends RuntimeException {

    public enum Reason {
        CONCURRENT_UPDATE, NOT_IN_REVIEW, SUBMIT_PRECONDITION_FAILED, SEGREGATION_OF_DUTIES
    }

    private final Reason reason;
    private final transient Object details;

    public ApprovalException(Reason reason) {
        this(reason, null);
    }

    public ApprovalException(Reason reason, Object details) {
        super(reason.name());
        this.reason = reason;
        this.details = details;
    }

    public Reason getReason() {
        return reason;
    }

    /** Null when the reason says it all. */
    public Object getDetails() {
        return details;
    }
}
