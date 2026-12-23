package com.insectwood.devflow.llm;

/** The only way the application talks to a language model (ADR-0002). */
public interface LlmClient {

    /**
     * Sends at most one HTTP request. Retrying is the caller's job (DES-FLW-001).
     *
     * @throws LlmException when the call or the answer failed
     * @throws IllegalStateException when the client is not configured
     */
    LlmResponse complete(LlmRequest request);

    /** The model name written to the run log. */
    String model();

    /** False when a call cannot be made at all, so that no run is started. */
    boolean isConfigured();
}
