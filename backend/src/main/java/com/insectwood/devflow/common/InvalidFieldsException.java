package com.insectwood.devflow.common;

import java.util.List;

/** Input rule violations. Carries field names and message keys only, never the submitted values. */
public class InvalidFieldsException extends RuntimeException {

    public record Violation(String field, String messageKey) {
    }

    private final transient List<Violation> violations;

    public InvalidFieldsException(List<Violation> violations) {
        super("Invalid input: " + violations.stream().map(Violation::field).toList());
        this.violations = List.copyOf(violations);
    }

    public static Violation field(String field) {
        return new Violation(field, "error.field." + field);
    }

    public List<Violation> getViolations() {
        return violations;
    }
}
