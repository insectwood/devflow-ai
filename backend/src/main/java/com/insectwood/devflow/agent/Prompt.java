package com.insectwood.devflow.agent;

public record Prompt(String system, String user) {

    /** Prompts never go to logs (NFR-001). */
    @Override
    public String toString() {
        return "Prompt";
    }
}
