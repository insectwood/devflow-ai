package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

/** Stale screens, concurrent decisions and AI runs (REQ-007). */
class ApprovalConcurrencyTests extends ApprovalTestSupport {

    @Autowired
    private DataSource dataSource;

    @Test
    void tc080_anOldRowVersionIsRefused() throws Exception {
        analyzeAndAdopt();
        long draft = rowVersion(requirements);
        ok(submit(pm, requirements));
        String path = deliverablePath(requirements);

        assertError(call(pm, "POST", path + "/submit", decision(draft, null)), 409, "CONCURRENT_UPDATE");
        assertError(call(pm, "POST", path + "/approve", decision(draft, null)), 409, "CONCURRENT_UPDATE");
        assertError(call(pm, "POST", path + "/reject", decision(draft, "x")), 409, "CONCURRENT_UPDATE");

        assertThat(state(requirements)).isEqualTo("IN_REVIEW 1 1");
        assertThat(recorded(requirements)).hasSize(1);
    }

    /**
     * Both requests are made to wait for the project lock, so that both started before either decided. An
     * implementation that reads the deliverable before the lock sees the old state in the second one.
     */
    @ParameterizedTest
    @CsvSource({"approve, approve", "approve, reject"})
    void tc080_onlyOneOfTwoConcurrentDecisionsSucceeds(String first, String second) throws Exception {
        Session otherPmo = newSession();
        addRole(pm, project, otherPmo, "PMO");
        submitted();
        ok(approve(pm, requirements));
        long version = rowVersion(requirements);

        List<CompletableFuture<HttpResponse<String>>> requests;
        try (Connection holder = dataSource.getConnection(); Statement statement = holder.createStatement()) {
            holder.setAutoCommit(false);
            try {
                statement.execute("SELECT id FROM projects WHERE id = '" + project + "' FOR UPDATE");
                requests = List.of(
                        decideAsync(pmo, requirements, first, version),
                        decideAsync(otherPmo, requirements, second, version));
                awaitBlockedSessions(2);
            } finally {
                holder.rollback();
                holder.setAutoCommit(true);
            }
        }

        List<HttpResponse<String>> responses = requests.stream().map(AgentTestSupport::await).toList();
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
        assertError(responses.stream().filter(r -> r.statusCode() == 409).findFirst().orElseThrow(), 409,
                "CONCURRENT_UPDATE");
        assertThat(recorded(requirements)).hasSize(3);
    }

    @Test
    void tc080_aPmWhoLosesTheRoleWhileWaitingCannotSubmit() throws Exception {
        analyzeAndAdopt();
        Session other = newSession();
        addRole(pm, project, other, "PM");
        long version = rowVersion(requirements);

        CompletableFuture<HttpResponse<String>> request;
        try (Connection holder = dataSource.getConnection(); Statement statement = holder.createStatement()) {
            holder.setAutoCommit(false);
            try {
                statement.execute("SELECT id FROM projects WHERE id = '" + project + "' FOR UPDATE");
                request = decideAsync(pm, requirements, "submit", version);
                awaitBlockedSessions(1);
                statement.execute("DELETE FROM project_members WHERE project_id = '" + project
                        + "' AND user_id = '" + pm.userId() + "' AND role = 'PM'");
                // Still a member, so the answer is 403 and not 404
                statement.execute("INSERT INTO project_members (project_id, user_id, role) VALUES ('" + project
                        + "', '" + pm.userId() + "', 'PMO')");
                holder.commit();
            } finally {
                holder.rollback();
                holder.setAutoCommit(true);
            }
        }

        assertError(await(request), 403, "FORBIDDEN");
        assertThat(jdbc.queryForObject("SELECT status FROM deliverables WHERE id = ?::uuid", String.class,
                requirements)).isEqualTo("DRAFT");
        assertThat(recorded(requirements)).isEmpty();
    }

    @Test
    void tc081_nothingIsSubmittedDuringAnAiRun() throws Exception {
        analyzeAndAdopt();
        Hold call = llm.hold(answer("REQ-001"));
        CompletableFuture<HttpResponse<String>> running = callAsync(pm, "POST", analysisRuns(project), null);
        call.awaitCall();

        assertError(submit(pm, requirements), 409, "RUN_IN_PROGRESS");
        assertThat(recorded(requirements)).isEmpty();

        call.release();
        assertThat(await(running).statusCode()).isEqualTo(201);
    }

    @Test
    void tc081_anExpiredRunDoesNotBlockTheSubmission() throws Exception {
        analyzeAndAdopt();
        Hold call = llm.hold(answer("REQ-001"));
        CompletableFuture<HttpResponse<String>> running = callAsync(pm, "POST", analysisRuns(project), null);
        call.awaitCall();
        clock.advance(Duration.ofHours(1));

        ok(submit(pm, requirements));

        call.release();
        assertError(await(running), 409, "RUN_DISCARDED");
        assertThat(state(requirements)).isEqualTo("IN_REVIEW 1 1");
    }
}
