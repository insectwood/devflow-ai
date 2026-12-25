package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import com.insectwood.devflow.llm.LlmRequest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** The real design agent on a project whose requirements are approved through the API. */
abstract class DesignTestSupport extends ApprovalTestSupport {

    protected static final String PURPOSE = "BASIC_DESIGN_GENERATION";

    protected static String designRuns(String projectId) {
        return "/api/projects/" + projectId + "/design-runs";
    }

    protected static String designPath(String designId) {
        return "/api/designs/" + designId;
    }

    protected void approveRequirements() throws Exception {
        submitted();
        ok(approve(pm, requirements));
        ok(approve(pmo, requirements));
        ok(approve(customer, requirements));
    }

    protected ObjectNode item(String type, String title, String... codes) {
        var node = objectMapper.createObjectNode().put("type", type).put("title", title).put("body", title + "の内容");
        var array = node.putArray("requirement_codes");
        for (String code : codes) {
            array.add(code);
        }
        return node;
    }

    protected String design(JsonNode... items) {
        var root = objectMapper.createObjectNode();
        var array = root.putArray("items");
        for (JsonNode item : items) {
            array.add(item);
        }
        return root.toString();
    }

    protected HttpResponse<String> startDesign(Session session, String instructions) throws Exception {
        clock.advance(Duration.ofMinutes(1));
        return call(session, "POST", designRuns(project),
                instructions == null ? null : json("additional_instructions", instructions));
    }

    /** A generation that succeeds. */
    protected JsonNode generate(String answer, String instructions) throws Exception {
        llm.answer(answer);
        HttpResponse<String> response = startDesign(pm, instructions);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return body(response);
    }

    protected JsonNode generate() throws Exception {
        return generate(design(item("SCR", "受注画面", "REQ-001")), null);
    }

    protected LlmRequest lastRequest() {
        return llm.requests.get(llm.requests.size() - 1);
    }

    /** What a data block of a prompt holds, null when the block is absent. */
    protected JsonNode block(LlmRequest request, String name) {
        String user = request.user();
        String open = "<data_" + name + ">\n";
        int start = user.indexOf(open);
        if (start < 0) {
            return null;
        }
        return objectMapper.readTree(
                user.substring(start + open.length(), user.indexOf("\n</data_" + name + ">")));
    }

    protected int designRunCount() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM agent_runs WHERE project_id = ?::uuid AND purpose = ?", Integer.class,
                project, PURPOSE);
    }

    protected int documentCount() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM design_documents WHERE deliverable_id = ?::uuid", Integer.class, design);
    }

    protected static List<String> codesOf(JsonNode designDetail) {
        return designDetail.get("items").valueStream().map(i -> i.get("code").asString()).toList();
    }
}
