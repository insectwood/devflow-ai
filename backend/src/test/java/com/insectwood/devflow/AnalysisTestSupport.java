package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

/**
 * The real analysis agent with the scripted LLM and the movable clock. The project starts with one
 * requirement, REQ-001.
 */
abstract class AnalysisTestSupport extends AgentTestSupport {

    protected static String analysisRuns(String projectId) {
        return "/api/projects/" + projectId + "/analysis-runs";
    }

    protected static String analysisRun(String runId) {
        return "/api/analysis-runs/" + runId;
    }

    /** A valid answer with one candidate per code and no finding. */
    protected String answer(String... codes) {
        return answer("v1", codes);
    }

    /** The same with a mark, so that the texts of two answers differ. */
    protected String answer(String mark, String[] codes) {
        var root = objectMapper.createObjectNode();
        root.putArray("findings");
        var candidates = root.putArray("acceptance_candidates");
        for (String code : codes) {
            candidates.addObject().put("requirement_code", code).put("text", text(mark, code, 1));
            candidates.addObject().put("requirement_code", code).put("text", text(mark, code, 2));
        }
        root.putArray("checked_perspectives").add("機能の抜け漏れ");
        return root.toString();
    }

    protected static String text(String mark, String code, int number) {
        return mark + " " + code + " の受入条件" + number;
    }

    /** Runs an analysis that succeeds and returns its body. */
    protected JsonNode analyze(String answer) throws Exception {
        llm.answer(answer);
        HttpResponse<String> response = call(pm, "POST", analysisRuns(project), null);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return body(response);
    }

    protected List<JsonNode> requirements() throws Exception {
        return body(get(pm, requirementsPath(project))).valueStream().toList();
    }

    protected JsonNode requirementByCode(String code) throws Exception {
        return requirements().stream().filter(r -> r.get("code").asString().equals(code)).findFirst().orElseThrow();
    }

    protected List<String> conditions(String code) throws Exception {
        return requirementByCode(code).get("acceptance_conditions").valueStream().map(JsonNode::asString).toList();
    }

    protected static List<JsonNode> candidatesOf(JsonNode analysis, String code) {
        return analysis.get("candidates").valueStream()
                .filter(c -> c.get("requirement_code").asString().equals(code))
                .toList();
    }

    /** The selection of candidates, by their position among the requirement's candidates. */
    protected String selection(JsonNode analysis, String code, int... positions) throws Exception {
        List<String> ids = new ArrayList<>();
        for (int position : positions) {
            ids.add(candidatesOf(analysis, code).get(position).get("id").asString());
        }
        return selection(requirementByCode(code).get("id").asString(), ids);
    }

    protected String selection(String requirementId, List<String> candidateIds) {
        var node = objectMapper.createObjectNode().put("requirement_id", requirementId);
        var ids = node.putArray("candidate_ids");
        candidateIds.forEach(ids::add);
        return node.toString();
    }

    protected HttpResponse<String> adopt(Session session, String runId, String... selections) throws Exception {
        return call(session, "POST", analysisRun(runId) + "/adoptions",
                "{\"selections\":[" + String.join(",", selections) + "]}");
    }

    protected static String idOf(JsonNode analysis) {
        return analysis.get("run_id").asString();
    }

    protected int analysisRows(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table
                + " t JOIN agent_runs a ON a.id = t.agent_run_id WHERE a.project_id = ?::uuid", Integer.class,
                project);
    }

    protected static String uuid() {
        return UUID.randomUUID().toString();
    }
}
