package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.insectwood.devflow.audit.AgentRunRecorder;
import com.insectwood.devflow.audit.AgentType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** DES-API-034 and 035 (REQ-011, TC-053). */
class AgentRunApiTests extends AgentTestSupport {

    @Autowired
    private AgentRunRecorder recorder;

    @Test
    void tc053_aRunWithoutResultIsRunningWhileItsMarkIsValidThenInterrupted() throws Exception {
        Hold call = llm.hold(VALID);
        CompletableFuture<HttpResponse<String>> request = startRunAsync();
        call.awaitCall();
        UUID run = runId();

        JsonNode running = body(get(pm, listPath(project))).get(0);
        assertThat(running.get("status").asString()).isEqualTo("RUNNING");
        assertThat(running.get("finished_at").isNull()).isTrue();
        assertThat(running.get("total_input_tokens").isNull()).isTrue();

        // REQ-004: the mark set by a real run refuses changes
        assertError(createRequirement(pm, project, "実行中の追加"), 409, "RUN_IN_PROGRESS");

        clock.advance(Duration.ofSeconds(301));
        assertThat(body(get(pm, runPath(run))).get("status").asString()).isEqualTo("INTERRUPTED");

        call.release();
        assertError(await(request), 409, "RUN_DISCARDED");
    }

    @Test
    void tc053_aRunLeftWithoutResultAndMarkIsInterrupted() throws Exception {
        recorder.start(new AgentRunRecorder.NewRun(UUID.fromString(project), AgentType.REQUIREMENT, "TEST_PURPOSE",
                UUID.fromString(pm.userId()), "scripted", "earlier", clock.instant()));

        assertThat(body(get(pm, listPath(project))).get(0).get("status").asString()).isEqualTo("INTERRUPTED");
    }

    @Test
    void tc053_listAndDetailShowTheRunNewestFirst() throws Exception {
        llm.answer("{\"answer\":1}").answer(VALID).answer(VALID);
        assertThat(startRun().statusCode()).isEqualTo(201);
        UUID first = runId();
        clock.advance(Duration.ofMinutes(1));
        assertThat(startRun().statusCode()).isEqualTo(201);

        JsonNode list = body(get(pm, listPath(project)));
        assertThat(list).hasSize(2);
        JsonNode older = list.get(1);
        assertThat(older.get("id").asString()).isEqualTo(first.toString());
        assertThat(older.get("agent_type").asString()).isEqualTo("REQUIREMENT");
        assertThat(older.get("purpose").asString()).isEqualTo("TEST_PURPOSE");
        assertThat(older.get("requested_by_name").asString()).isEqualTo("テスト利用者");
        assertThat(older.get("model").asString()).isEqualTo("scripted");
        assertThat(older.get("status").asString()).isEqualTo("SUCCEEDED");
        assertThat(older.get("attempt_count").asInt()).isEqualTo(2);
        assertThat(older.get("total_input_tokens").asLong()).isEqualTo(200);
        assertThat(older.get("total_output_tokens").asLong()).isEqualTo(40);

        JsonNode detail = body(get(pm, runPath(first)));
        assertThat(detail.get("input_summary").asString()).isEqualTo("requirements=1");
        assertThat(detail.get("attempts")).hasSize(2);
        assertThat(detail.get("attempts").get(0).get("validation_message").asString()).isNotEmpty();
        assertThat(detail.get("output").get("answer").asString()).isEqualTo("確認しました");
        assertThat(detail.get("output_hidden").asBoolean()).isFalse();
    }

    @Test
    void tc053_aViewerDoesNotSeeBodiesAndANonMemberSeesNothing() throws Exception {
        llm.answer("{\"answer\":1}").answer(VALID);
        assertThat(startRun().statusCode()).isEqualTo(201);
        UUID run = runId();
        Session viewer = newSession();
        addRole(pm, project, viewer, "VIEWER");
        Session stranger = newSession();

        JsonNode hidden = body(get(viewer, runPath(run)));
        assertThat(hidden.get("output_hidden").asBoolean()).isTrue();
        assertThat(hidden.get("output").isNull()).isTrue();
        assertThat(hidden.get("attempts").get(0).get("validation_message").isNull()).isTrue();
        assertThat(hidden.get("attempts").get(0).get("failure_class").asString()).isEqualTo("SCHEMA_INVALID");
        assertThat(hidden.get("input_summary").asString()).isEqualTo("requirements=1");

        // Another role besides VIEWER shows them
        addRole(pm, project, viewer, "CUSTOMER");
        assertThat(body(get(viewer, runPath(run))).get("output_hidden").asBoolean()).isFalse();

        assertError(get(stranger, listPath(project)), 404, "NOT_FOUND");
        assertError(get(stranger, runPath(run)), 404, "NOT_FOUND");
        assertError(get(pm, runPath(UUID.randomUUID())), 404, "NOT_FOUND");
        assertError(get(pm, "/api/agent-runs/not-an-id"), 404, "NOT_FOUND");
    }

    private static String listPath(String projectId) {
        return "/api/projects/" + projectId + "/agent-runs";
    }

    private static String runPath(UUID runId) {
        return "/api/agent-runs/" + runId;
    }
}
