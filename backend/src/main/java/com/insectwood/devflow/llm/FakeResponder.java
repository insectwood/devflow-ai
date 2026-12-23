package com.insectwood.devflow.llm;

/** Builds the answer of the fake LLM for one kind of agent, matching the input. */
public interface FakeResponder {

    String agentType();

    String respond(LlmRequest request);
}
