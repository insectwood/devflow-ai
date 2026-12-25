package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.insectwood.devflow.llm.FakeResponder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** The answer of {@code LLM_MODE=fake} (NFR-005). */
class FakeDesignTests extends DesignTestSupport {

    @Autowired
    private List<FakeResponder> responders;

    @ParameterizedTest
    @ValueSource(ints = {2, 6})
    void tc099_theFirstGenerationLeavesOneUnmappedAndRegenerationCoversAll(int count) throws Exception {
        for (int i = 2; i <= count; i++) {
            newRequirement(pm, project, "要件" + i);
        }
        approveRequirements();

        assertThat(unmapped(generateWithFake())).containsExactly("REQ-%03d".formatted(count));
        assertThat(unmapped(generateWithFake())).isEmpty();
    }

    @Test
    void tc099_oneRequirementIsEnough() throws Exception {
        approveRequirements();

        JsonNode created = generateWithFake();

        assertThat(codesOf(created)).containsExactly("DES-SCR-001", "DES-API-001", "DES-DB-001", "DES-FLW-001");
        assertThat(created.get("items").get(0).get("title").asString()).startsWith("【ダミー】");
        assertThat(unmapped(created)).isEmpty();
    }

    private JsonNode generateWithFake() throws Exception {
        FakeResponder fake = responders.stream()
                .filter(r -> r.agentType().equals("DESIGN"))
                .findFirst()
                .orElseThrow();
        llm.then(request -> ScriptedLlm.response(fake.respond(request)));
        var response = startDesign(pm, null);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return body(response);
    }

    private List<String> unmapped(JsonNode created) throws Exception {
        return ok(get(pm, designPath(created.get("id").asString()) + "/traceability")).valueStream()
                .filter(row -> !row.get("mapped").asBoolean())
                .map(row -> row.get("requirement_code").asString())
                .toList();
    }
}
