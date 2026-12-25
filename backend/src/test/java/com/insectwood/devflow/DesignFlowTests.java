package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** A generated design through the whole approval (REQ-007, 008, 010). */
class DesignFlowTests extends DesignTestSupport {

    @Test
    void tc097_rejectionRegenerationAndFinalApproval() throws Exception {
        approveRequirements();
        String first = generate().get("id").asString();
        ok(submit(pm, design));
        ok(approve(pm, design));
        ok(reject(pmo, design));
        String second = generate(design(item("API", "受注API", "REQ-001")), "APIを追加してください。")
                .get("id").asString();
        ok(submit(pm, design));
        ok(approve(pm, design));
        ok(approve(pmo, design));
        ok(approve(customer, design));

        assertThat(state(design)).isEqualTo("APPROVED 2 -");
        JsonNode history = ok(get(pm, deliverablePath(design) + "/approval-records"));
        assertThat(history.valueStream()
                .map(r -> r.get("round_no").asInt() + " " + r.get("design_document_id").asString()))
                .containsExactly("1 " + first, "1 " + first, "1 " + first,
                        "2 " + second, "2 " + second, "2 " + second, "2 " + second);
        assertThat(ok(get(pm, designPath(first))).get("items")).hasSize(1);
    }
}
