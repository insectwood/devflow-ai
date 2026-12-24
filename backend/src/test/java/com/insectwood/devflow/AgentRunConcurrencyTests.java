package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

/** Starting a run under the project row lock (REQ-012, TC-047). */
class AgentRunConcurrencyTests extends AgentTestSupport {

    @Autowired
    private DataSource dataSource;

    @Test
    void tc047_onlyOneOfTwoStartsRunsAndTheOtherIsNotRecorded() throws Exception {
        Hold call = llm.hold(VALID);
        List<CompletableFuture<HttpResponse<String>>> requests;
        try (Connection holder = dataSource.getConnection(); Statement statement = holder.createStatement()) {
            holder.setAutoCommit(false);
            try {
                statement.execute("SELECT id FROM projects WHERE id = '" + project + "' FOR UPDATE");
                requests = List.of(startRunAsync(), startRunAsync());
                awaitBlockedSessions(2);
            } finally {
                holder.rollback();
                holder.setAutoCommit(true);
            }
        }

        // The refused one answers while the other is still inside the call
        HttpResponse<?> refused = (HttpResponse<?>) CompletableFuture.anyOf(requests.get(0), requests.get(1))
                .get(30, TimeUnit.SECONDS);
        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(refused.body().toString()).contains("RUN_IN_PROGRESS");
        call.release();

        assertThat(requests.stream().map(r -> await(r).statusCode()).sorted()).containsExactly(201, 409);
        assertThat(runs()).hasSize(1);
        assertThat(llm.requests).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({
        "true, 403, FORBIDDEN",
        "false, 404, NOT_FOUND"
    })
    void tc047_thePmRoleIsCheckedAgainAfterTheLock(boolean keepsAnotherRole, int status, String code)
            throws Exception {
        if (keepsAnotherRole) {
            addRole(pm, project, pm, "PMO");
        }
        CompletableFuture<HttpResponse<String>> request;
        try (Connection holder = dataSource.getConnection(); Statement statement = holder.createStatement()) {
            holder.setAutoCommit(false);
            try {
                statement.execute("SELECT id FROM projects WHERE id = '" + project + "' FOR UPDATE");
                request = startRunAsync();
                awaitBlockedSessions(1);
                statement.execute("DELETE FROM project_members WHERE project_id = '" + project
                        + "' AND user_id = '" + pm.userId() + "' AND role = 'PM'");
                holder.commit();
            } finally {
                holder.rollback();
                holder.setAutoCommit(true);
            }
        }

        assertError(await(request), status, code);
        assertThat(runs()).isEmpty();
        assertThat(llm.requests).isEmpty();
    }
}
