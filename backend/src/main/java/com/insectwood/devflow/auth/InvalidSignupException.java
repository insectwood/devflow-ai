package com.insectwood.devflow.auth;

import java.util.List;

/** Sign-up input rule violations. Carries field names only, never the submitted values. */
public class InvalidSignupException extends RuntimeException {

    private final transient List<String> fields;

    InvalidSignupException(List<String> fields) {
        super("Invalid sign-up input: " + fields);
        this.fields = List.copyOf(fields);
    }

    public List<String> getFields() {
        return fields;
    }
}
