package com.insectwood.devflow.llm;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** {@code LLM_MODE=fake}: no key and no network. The model name shows that answers are fake. */
class FakeLlmClient implements LlmClient {

    static final String MODEL = "fake";

    private final Map<String, FakeResponder> responders;

    FakeLlmClient(List<FakeResponder> responders) {
        this.responders = responders.stream()
                .collect(Collectors.toMap(FakeResponder::agentType, Function.identity()));
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        FakeResponder responder = responders.get(request.agentType());
        if (responder == null) {
            throw new IllegalStateException("No fake responder for agent type " + request.agentType());
        }
        return new LlmResponse(responder.respond(request), "end_turn", 0, 0);
    }

    @Override
    public String model() {
        return MODEL;
    }

    @Override
    public boolean isConfigured() {
        return true;
    }
}
