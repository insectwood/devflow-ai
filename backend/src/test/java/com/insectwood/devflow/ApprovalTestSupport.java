package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;

/**
 * A project with the default route (PM, PMO, CUSTOMER), one member per role and one requirement,
 * REQ-001. {@code pm} comes from the parent.
 */
abstract class ApprovalTestSupport extends AnalysisTestSupport {

    protected Session pmo;
    protected Session customer;
    protected String requirements;
    protected String design;

    private int analyses;

    @BeforeEach
    void addApprovers() throws Exception {
        pmo = newSession();
        customer = newSession();
        assertThat(addRole(pm, project, pmo, "PMO").statusCode()).isEqualTo(201);
        assertThat(addRole(pm, project, customer, "CUSTOMER").statusCode()).isEqualTo(201);
        requirements = deliverableId(project, "REQUIREMENTS");
        design = deliverableId(project, "BASIC_DESIGN");
    }

    protected String deliverableId(String projectId, String type) throws Exception {
        return body(get(pm, "/api/projects/" + projectId + "/deliverables")).valueStream()
                .filter(d -> d.get("type").asString().equals(type))
                .findFirst()
                .orElseThrow()
                .get("id")
                .asString();
    }

    /** Analyzes and adopts, so that every requirement is ANALYZED and has acceptance criteria. */
    protected void analyzeAndAdopt() throws Exception {
        List<String> codes = requirements().stream().map(r -> r.get("code").asString()).toList();
        clock.advance(Duration.ofMinutes(1));
        JsonNode analysis = analyze(answer("v" + ++analyses, codes.toArray(String[]::new)));
        List<String> selections = new ArrayList<>();
        for (String code : codes) {
            selections.add(selection(analysis, code, 0));
        }
        HttpResponse<String> adopted = adopt(pm, idOf(analysis), selections.toArray(String[]::new));
        assertThat(adopted.statusCode()).as(adopted.body()).isEqualTo(200);
    }

    /** The requirements deliverable waiting at step 1. */
    protected void submitted() throws Exception {
        analyzeAndAdopt();
        ok(submit(pm, requirements));
    }

    protected static String deliverablePath(String id) {
        return "/api/deliverables/" + id;
    }

    protected JsonNode detail(Session session, String id) throws Exception {
        return ok(get(session, deliverablePath(id)));
    }

    protected long rowVersion(String id) throws Exception {
        return detail(pm, id).get("row_version").asLong();
    }

    protected String decision(long rowVersion, String comment) {
        var node = objectMapper.createObjectNode().put("row_version", rowVersion);
        if (comment != null) {
            node.put("comment", comment);
        }
        return node.toString();
    }

    protected HttpResponse<String> submit(Session session, String id) throws Exception {
        return call(session, "POST", deliverablePath(id) + "/submit", decision(rowVersion(id), null));
    }

    protected HttpResponse<String> approve(Session session, String id) throws Exception {
        return call(session, "POST", deliverablePath(id) + "/approve", decision(rowVersion(id), null));
    }

    protected HttpResponse<String> reject(Session session, String id) throws Exception {
        return call(session, "POST", deliverablePath(id) + "/reject", decision(rowVersion(id), "見直してください。"));
    }

    protected CompletableFuture<HttpResponse<String>> decideAsync(Session session, String id, String operation,
            long rowVersion) {
        return callAsync(session, "POST", deliverablePath(id) + "/" + operation, decision(rowVersion, "確認"));
    }

    protected void replaceRoute(String type, String... roles) throws Exception {
        var node = objectMapper.createObjectNode();
        var steps = node.putArray("steps");
        for (String role : roles) {
            steps.add(role);
        }
        ok(call(pm, "PUT", "/api/projects/" + project + "/approval-routes/" + type, node.toString()));
    }

    protected JsonNode ok(HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return body(response);
    }

    /** "STATUS round step", with "-" when there is no current step. */
    protected String state(String id) {
        return jdbc.queryForObject("""
                SELECT status || ' ' || round_no || ' ' || coalesce(current_step::text, '-')
                FROM deliverables WHERE id = ?::uuid
                """, String.class, id);
    }

    /** "round ACTION step role", oldest first. */
    protected List<String> recorded(String id) {
        return jdbc.queryForList("""
                SELECT round_no || ' ' || action || ' ' || coalesce(step_no::text, '-') || ' ' || coalesce(role, '-')
                FROM approval_records WHERE deliverable_id = ?::uuid ORDER BY round_no, step_no NULLS FIRST
                """, String.class, id);
    }

    protected List<String> requirementStatuses() {
        return jdbc.queryForList("""
                SELECT status FROM requirements WHERE project_id = ?::uuid AND deleted_at IS NULL ORDER BY code
                """, String.class, project);
    }

    protected static List<String> strings(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }
}
