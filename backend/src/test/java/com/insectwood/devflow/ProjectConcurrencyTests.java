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

/** REQ-002: the project row lock and the role check after it (TC-019). */
class ProjectConcurrencyTests extends ApiTestSupport {

    private static final long GATE = 1019;

    @Autowired
    private DataSource dataSource;

    @Test
    void tc019_lastPmCannotBeRemoved() throws Exception {
        Session pm = newSession();
        Session second = newSession();
        String id = newProject(pm);

        assertError(call(pm, "DELETE", rolePath(id, pm, "PM"), null), 409, "LAST_PM");

        addRole(pm, id, second, "PM");
        assertThat(call(pm, "DELETE", rolePath(id, pm, "PM"), null).statusCode()).isEqualTo(204);
        assertError(call(second, "DELETE", rolePath(id, second, "PM"), null), 409, "LAST_PM");
    }

    /**
     * Both deletions are forced to overlap: a test trigger holds every deletion at a gate until both
     * requests are waiting. Without the project row lock both pass the last-PM check and no PM is left.
     */
    @ParameterizedTest
    @CsvSource({"false, 404", "true, 403"})
    void tc019_twoPmsRemovingEachOtherLeaveOne(boolean otherRole, int loserStatus) throws Exception {
        Session first = newSession();
        Session second = newSession();
        String id = newProject(first);
        addRole(first, id, second, "PM");
        if (otherRole) {
            addRole(first, id, first, "PMO");
            addRole(first, id, second, "PMO");
        }
        jdbc.execute("""
                CREATE OR REPLACE FUNCTION test_delete_gate() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN PERFORM pg_advisory_xact_lock(%d); RETURN OLD; END $$
                """.formatted(GATE));
        jdbc.execute("CREATE TRIGGER test_delete_gate BEFORE DELETE ON project_members "
                + "FOR EACH ROW EXECUTE FUNCTION test_delete_gate()");
        try {
            List<CompletableFuture<HttpResponse<String>>> requests;
            try (Connection gate = dataSource.getConnection(); Statement statement = gate.createStatement()) {
                statement.execute("SELECT pg_advisory_lock(" + GATE + ")");
                try {
                    requests = List.of(
                            callAsync(first, "DELETE", rolePath(id, second, "PM"), null),
                            callAsync(second, "DELETE", rolePath(id, first, "PM"), null));
                    awaitBlockedSessions(2);
                } finally {
                    statement.execute("SELECT pg_advisory_unlock(" + GATE + ")");
                }
            }

            List<Integer> statuses = requests.stream()
                    .map(r -> r.orTimeout(30, TimeUnit.SECONDS).join().statusCode())
                    .sorted()
                    .toList();
            assertThat(countRole(id, "PM")).as("remaining PMs, responses %s", statuses).isEqualTo(1);
            assertThat(statuses).containsExactly(204, loserStatus);
        } finally {
            jdbc.execute("DROP TRIGGER test_delete_gate ON project_members");
        }
    }

    /**
     * A PM loses the role while the request waits for the lock. Every change must see that: it has to
     * take the lock and then read the role from the database again.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "PUT    | ''                                | {\"name\":\"changed\"}",
        "POST   | /members                          | ADD",
        "DELETE | /members/OTHER/VIEWER             |",
        "PUT    | /approval-routes/REQUIREMENTS     | {\"steps\":[\"PM\"]}"
    })
    void tc019_roleIsCheckedAgainAfterTheLock(String method, String subPath, String body) throws Exception {
        Session pm = newSession();
        Session other = newSession();
        String id = newProject(pm);
        addRole(pm, id, other, "VIEWER");
        addRole(pm, id, pm, "PMO");
        String path = "/api/projects/" + id + subPath.replace("OTHER", other.userId());
        String requestBody = "ADD".equals(body) ? json("login_id", other.loginId(), "role", "PM") : body;

        CompletableFuture<HttpResponse<String>> request;
        try (Connection holder = dataSource.getConnection(); Statement statement = holder.createStatement()) {
            holder.setAutoCommit(false);
            try {
                statement.execute("SELECT id FROM projects WHERE id = '" + id + "' FOR UPDATE");
                request = callAsync(pm, method, path, requestBody);
                awaitBlockedSessions(1);
                statement.execute("DELETE FROM project_members WHERE project_id = '" + id
                        + "' AND user_id = '" + pm.userId() + "' AND role = 'PM'");
                holder.commit();
            } finally {
                holder.rollback();
                holder.setAutoCommit(true);
            }
        }

        assertError(request.orTimeout(30, TimeUnit.SECONDS).join(), 403, "FORBIDDEN");
        assertThat(countRole(id, "PM")).isZero();
        assertThat(countRole(id, "VIEWER")).isEqualTo(1);
    }

    private void awaitBlockedSessions(int expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        Integer blocked = 0;
        while (System.nanoTime() < deadline) {
            blocked = jdbc.queryForObject("""
                    SELECT count(*) FROM pg_stat_activity
                    WHERE datname = current_database() AND wait_event_type = 'Lock'
                    """, Integer.class);
            if (blocked == expected) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError(expected + " sessions should be waiting for a lock, found " + blocked);
    }
}
