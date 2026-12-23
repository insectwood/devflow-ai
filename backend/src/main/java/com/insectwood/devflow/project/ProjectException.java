package com.insectwood.devflow.project;

public class ProjectException extends RuntimeException {

    public enum Reason {
        NOT_FOUND, FORBIDDEN, ROLE_ALREADY_ASSIGNED, LAST_PM, DELIVERABLE_LOCKED, ROUTE_LOCKED, RUN_IN_PROGRESS
    }

    private final Reason reason;

    public ProjectException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
