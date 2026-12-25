package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Generating, reading and tracing a design (REQ-008, REQ-013). */
class DesignApiTests extends DesignTestSupport {

    @Test
    void tc087_aGeneratedDesignIsStoredNumberedAndCurrent() throws Exception {
        newRequirement(pm, project, "在庫確認");
        approveRequirements();

        JsonNode created = generate(design(item("SCR", "受注画面", "REQ-001"), item("API", "受注API", "REQ-001"),
                item("SCR", "在庫画面", "REQ-002"), item("DB", "受注テーブル", "REQ-002", "REQ-001")), null);

        String id = created.get("id").asString();
        assertThat(codesOf(created)).containsExactly("DES-SCR-001", "DES-SCR-002", "DES-API-001", "DES-DB-001");
        assertThat(created.get("items").get(1).get("title").asString()).isEqualTo("在庫画面");
        assertThat(strings(created.get("items").get(3).get("requirement_codes")))
                .containsExactly("REQ-001", "REQ-002");
        assertThat(created.get("project_id").asString()).isEqualTo(project);
        assertThat(created.get("model").asString()).isEqualTo("scripted");
        assertThat(created.get("current").asBoolean()).isTrue();
        assertThat(created.get("additional_instructions").isNull()).isTrue();
        assertThat(ok(get(pm, designPath(id)))).isEqualTo(created);
        assertThat(detail(pm, design).get("current_design_document_id").asString()).isEqualTo(id);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM design_item_requirements l JOIN design_items i ON i.id = l.design_item_id
                WHERE i.design_document_id = ?::uuid
                """, Integer.class, id)).isEqualTo(5);
    }

    @Test
    void tc091_anUncoveredRequirementIsShownAsUnmapped() throws Exception {
        newRequirement(pm, project, "在庫確認");
        approveRequirements();
        String id = generate(design(item("API", "受注API", "REQ-001"), item("SCR", "受注画面", "REQ-001")), null)
                .get("id").asString();

        JsonNode table = ok(get(pm, designPath(id) + "/traceability"));

        assertThat(table).hasSize(2);
        assertThat(table.get(0).get("requirement_code").asString()).isEqualTo("REQ-001");
        assertThat(table.get(0).get("title").asString()).isEqualTo("受注登録");
        assertThat(table.get(0).get("category").asString()).isEqualTo("FUNCTIONAL");
        assertThat(table.get(0).get("mapped").asBoolean()).isTrue();
        assertThat(table.get(0).get("items").valueStream().map(i -> i.get("code").asString()))
                .containsExactly("DES-SCR-001", "DES-API-001");
        assertThat(table.get(1).get("requirement_code").asString()).isEqualTo("REQ-002");
        assertThat(table.get(1).get("mapped").asBoolean()).isFalse();
        assertThat(table.get(1).get("items")).isEmpty();
    }

    @Test
    void tc096_accessToTheDesignApis() throws Exception {
        approveRequirements();
        String id = generate().get("id").asString();
        Session viewer = newSession();
        Session outsider = newSession();
        assertThat(addRole(pm, project, viewer, "VIEWER").statusCode()).isEqualTo(201);

        assertError(startDesign(outsider, null), 404, "NOT_FOUND");
        assertError(get(outsider, designPath(id)), 404, "NOT_FOUND");
        assertError(get(outsider, designPath(id) + "/traceability"), 404, "NOT_FOUND");
        for (Session member : new Session[] {pmo, customer, viewer}) {
            assertError(startDesign(member, null), 403, "FORBIDDEN");
        }
        HttpResponse<String> read = get(viewer, designPath(id));
        assertThat(read.statusCode()).isEqualTo(200);
        assertThat(get(viewer, designPath(id) + "/traceability").statusCode()).isEqualTo(200);
        assertError(get(pm, designPath(uuid())), 404, "NOT_FOUND");
        assertError(get(pm, designPath("not-an-id")), 404, "NOT_FOUND");
    }
}
