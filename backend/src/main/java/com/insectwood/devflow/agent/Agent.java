package com.insectwood.devflow.agent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.insectwood.devflow.audit.AgentType;

/**
 * What differs between agents. Order, retries, records and limits belong to {@link AgentOrchestrator}.
 *
 * @param <I> the input read from the project
 * @param <O> the answer, bound from the validated JSON
 */
public interface Agent<I, O> {

    AgentType type();

    /** A short code for the run log, at most 50 characters. */
    String purpose();

    /**
     * Checks the preconditions and reads the input, in the start transaction under the project lock. A
     * failed precondition is thrown, and then no run is recorded.
     */
    I readInput(UUID projectId);

    /** Counts and numbers only, never text written by users. */
    String inputSummary(I input);

    /** Called in the start transaction after the run is recorded. A violation rejects the run. */
    Optional<GateViolation> checkGate(UUID projectId);

    /** Text written by users goes into the prompt through {@link PromptData} only. */
    Prompt prompt(I input);

    /** The JSON schema of the answer. It must refuse fields it does not name. */
    String schema();

    Class<O> outputType();

    /** Broken references, as location and rule only. Empty when there is none. */
    List<String> validateReferences(I input, O output);

    /** Saves the result, in the finish transaction under the project lock. */
    void save(UUID projectId, UUID runId, I input, O output);
}
