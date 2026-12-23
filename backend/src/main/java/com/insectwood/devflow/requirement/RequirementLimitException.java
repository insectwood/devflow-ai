package com.insectwood.devflow.requirement;

public class RequirementLimitException extends RuntimeException {

    private final int limit;

    RequirementLimitException(int limit) {
        super("Requirement limit reached: " + limit);
        this.limit = limit;
    }

    public int getLimit() {
        return limit;
    }
}
