package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * TC-100: from the sample requirements to a regenerated design with the real AI, through the API. Run with
 * {@code ./gradlew liveTest --tests '*DesignLiveTests'}; not part of the build or CI. Every AI step prints
 * its time and tokens as soon as it ends, so that they remain when a later step fails.
 */
@Tag("live")
@TestPropertySource(properties = "app.llm.mode=anthropic")
class DesignLiveTests extends ApiTestSupport {

    private static final Path SAMPLES = Path.of("../tests/eval/samples/order-management-requirements.json");

    private Session pm;
    private String project;

    @Test
    void tc100_fromRequirementsToARegeneratedDesign() throws Exception {
        String key = System.getenv("ANTHROPIC_API_KEY");
        assertThat(key != null && !key.isBlank()).as("ANTHROPIC_API_KEY is set").isTrue();
        pm = newSession();
        Session pmo = newSession();
        Session customer = newSession();
        project = newProject(pm);
        assertThat(addRole(pm, project, pmo, "PMO").statusCode()).isEqualTo(201);
        assertThat(addRole(pm, project, customer, "CUSTOMER").statusCode()).isEqualTo(201);
        for (JsonNode sample : objectMapper.readTree(Files.readString(SAMPLES)).get("requirements")) {
            assertThat(call(pm, "POST", requirementsPath(project), sample.toString()).statusCode()).isEqualTo(201);
        }
        say("registered the sample requirements");

        JsonNode analysis = aiCall("analysis", "/api/projects/" + project + "/analysis-runs", null);
        adoptAll(analysis);
        String requirements = deliverableId("REQUIREMENTS");
        String design = deliverableId("BASIC_DESIGN");
        decide(pm, requirements, "submit", null);
        for (Session approver : List.of(pm, pmo, customer)) {
            decide(approver, requirements, "approve", null);
        }
        say("requirements approved");

        String runs = "/api/projects/" + project + "/design-runs";
        JsonNode first = aiCall("design generation", runs, null);
        report("first", first);

        decide(pm, design, "submit", null);
        decide(pm, design, "reject", "エラー時の動作が分かるように、画面と処理の説明を見直してください。");
        say("basic design rejected");

        JsonNode second = aiCall("design regeneration", runs,
                json("additional_instructions", "対応する設計がない要件があれば、追加してください。"));
        report("second", second);
    }

    private JsonNode aiCall(String step, String path, String body) throws Exception {
        long start = System.nanoTime();
        HttpResponse<String> response = call(pm, "POST", path, body);
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);
        // Printed before any check, so that a failed step is measured too
        say(step + ": http=" + response.statusCode() + ", elapsedMillis=" + elapsed.toMillis());
        Map<String, Object> run = jdbc.queryForMap("""
                SELECT id, model, input_summary FROM agent_runs WHERE project_id = ?::uuid
                ORDER BY started_at DESC LIMIT 1
                """, project);
        say(step + ": " + run.get("model") + ", " + run.get("input_summary"));
        jdbc.queryForList("""
                SELECT attempt_no, failure_class, validation_message, input_tokens, output_tokens,
                       round(extract(epoch FROM finished_at - started_at), 1) AS seconds
                FROM agent_run_attempts WHERE agent_run_id = ? ORDER BY attempt_no
                """, run.get("id")).forEach(attempt -> say(step + " attempt " + attempt));
        say(step + " result: " + response.body());
        assertThat(response.statusCode()).isEqualTo(201);
        return body(response);
    }

    private void report(String label, JsonNode design) throws Exception {
        JsonNode table = body(get(pm, "/api/designs/" + design.get("id").asString() + "/traceability"));
        List<String> unmapped = table.valueStream()
                .filter(row -> !row.get("mapped").asBoolean())
                .map(row -> row.get("requirement_code").asString())
                .toList();
        say(label + " design: items=" + design.get("items").size() + ", unmapped=" + unmapped.size() + " "
                + unmapped);
    }

    private void adoptAll(JsonNode analysis) throws Exception {
        var request = objectMapper.createObjectNode();
        var selections = request.putArray("selections");
        analysis.get("candidates").valueStream()
                .map(c -> c.get("requirement_id").asString())
                .distinct()
                .forEach(requirementId -> {
                    var ids = selections.addObject().put("requirement_id", requirementId).putArray("candidate_ids");
                    analysis.get("candidates").valueStream()
                            .filter(c -> c.get("requirement_id").asString().equals(requirementId))
                            .forEach(c -> ids.add(c.get("id").asString()));
                });
        HttpResponse<String> response = call(pm, "POST",
                "/api/analysis-runs/" + analysis.get("run_id").asString() + "/adoptions", request.toString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        say("adopted the candidates");
    }

    private String deliverableId(String type) throws Exception {
        return body(get(pm, "/api/projects/" + project + "/deliverables")).valueStream()
                .filter(d -> d.get("type").asString().equals(type))
                .findFirst()
                .orElseThrow()
                .get("id")
                .asString();
    }

    private void decide(Session session, String deliverable, String operation, String comment) throws Exception {
        String path = "/api/deliverables/" + deliverable;
        var request = objectMapper.createObjectNode()
                .put("row_version", body(get(pm, path)).get("row_version").asLong());
        if (comment != null) {
            request.put("comment", comment);
        }
        HttpResponse<String> response = call(session, "POST", path + "/" + operation, request.toString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    private static void say(String line) {
        System.out.println("TC-100 " + line);
    }
}
