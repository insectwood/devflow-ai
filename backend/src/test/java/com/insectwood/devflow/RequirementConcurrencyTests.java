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

/** REQ-004 and REQ-002 under the project row lock (TC-031, TC-034). */
class RequirementConcurrencyTests extends ApiTestSupport {

    private static final long GATE = 1031;

    @Autowired
    private DataSource dataSource;

    /**
     * A test trigger holds every insertion at a gate until both requests are waiting. Without the
     * project row lock both pass the limit check and take the same number.
     */
    @Test
    void tc031_onlyOneOfTwoRegistrationsTakesTheLastPlace() throws Exception {
        Session pm = newSession();
        String project = newProject(pm);
        for (int i = 1; i <= 29; i++) {
            newRequirement(pm, project, String.valueOf(i));
        }
        jdbc.execute("""
                CREATE OR REPLACE FUNCTION test_insert_gate() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN PERFORM pg_advisory_xact_lock(%d); RETURN NEW; END $$
                """.formatted(GATE));
        jdbc.execute("CREATE TRIGGER test_insert_gate BEFORE INSERT ON requirements "
                + "FOR EACH ROW EXECUTE FUNCTION test_insert_gate()");
        try {
            String body = requirement("最後", "FUNCTIONAL", "最後の一件。");
            List<CompletableFuture<HttpResponse<String>>> requests;
            try (Connection gate = dataSource.getConnection(); Statement statement = gate.createStatement()) {
                statement.execute("SELECT pg_advisory_lock(" + GATE + ")");
                try {
                    requests = List.of(
                            callAsync(pm, "POST", requirementsPath(project), body),
                            callAsync(pm, "POST", requirementsPath(project), body));
                    awaitBlockedSessions(2);
                } finally {
                    statement.execute("SELECT pg_advisory_unlock(" + GATE + ")");
                }
            }

            assertThat(requests.stream()
                    .map(r -> r.orTimeout(30, TimeUnit.SECONDS).join().statusCode())
                    .sorted()).containsExactly(201, 409);
            assertThat(body(get(pm, requirementsPath(project)))).hasSize(30);
        } finally {
            jdbc.execute("DROP TRIGGER test_insert_gate ON requirements");
        }
    }

    /** With another role left the user is still a member (403), with none the project is hidden (404). */
    @ParameterizedTest
    @CsvSource({
        "POST, true, 403, FORBIDDEN",
        "PUT, true, 403, FORBIDDEN",
        "DELETE, true, 403, FORBIDDEN",
        "POST, false, 404, NOT_FOUND",
        "PUT, false, 404, NOT_FOUND",
        "DELETE, false, 404, NOT_FOUND"
    })
    void tc034_roleIsCheckedAgainAfterTheLock(String method, boolean keepsAnotherRole, int status, String code)
            throws Exception {
        Session pm = newSession();
        String project = newProject(pm);
        String id = newRequirement(pm, project, "受注登録");
        if (keepsAnotherRole) {
            addRole(pm, project, pm, "PMO");
        }
        String path = "POST".equals(method) ? requirementsPath(project) : requirementPath(id);
        String body = "DELETE".equals(method) ? null : requirement("変更", "FUNCTIONAL", "変更後。");

        CompletableFuture<HttpResponse<String>> request;
        try (Connection holder = dataSource.getConnection(); Statement statement = holder.createStatement()) {
            holder.setAutoCommit(false);
            try {
                statement.execute("SELECT id FROM projects WHERE id = '" + project + "' FOR UPDATE");
                request = callAsync(pm, method, path, body);
                awaitBlockedSessions(1);
                statement.execute("DELETE FROM project_members WHERE project_id = '" + project
                        + "' AND user_id = '" + pm.userId() + "' AND role = 'PM'");
                holder.commit();
            } finally {
                holder.rollback();
                holder.setAutoCommit(true);
            }
        }

        assertError(request.orTimeout(30, TimeUnit.SECONDS).join(), status, code);
        assertThat(jdbc.queryForList(
                "SELECT title FROM requirements WHERE project_id = ?::uuid AND deleted_at IS NULL",
                String.class, project)).containsExactly("受注登録");
    }
}
