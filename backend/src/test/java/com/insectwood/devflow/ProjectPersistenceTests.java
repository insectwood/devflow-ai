package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** NFR-002 and the all-or-nothing creation of a project (REQ-003). */
class ProjectPersistenceTests extends ApiTestSupport {

    @ParameterizedTest
    @ValueSource(strings = {
        "UPDATE approval_route_changes SET after_steps = '[]'",
        "DELETE FROM approval_route_changes",
        "TRUNCATE approval_route_changes"
    })
    void tc022_routeHistoryIsAppendOnly(String sql) throws Exception {
        Session pm = newSession();
        String id = newProject(pm);
        assertThat(call(pm, "PUT", "/api/projects/" + id + "/approval-routes/REQUIREMENTS",
                "{\"steps\":[\"PM\"]}").statusCode()).isEqualTo(200);
        Integer before = count("approval_route_changes");

        assertThatThrownBy(() -> jdbc.execute(sql)).hasMessageContaining("is append-only");
        assertThat(count("approval_route_changes")).isEqualTo(before);
    }

    @Test
    void tc023_failureDuringCreationLeavesNothing() throws Exception {
        Session pm = newSession();
        // Deliverables are written last, so everything else has been written when this fails
        jdbc.execute("""
                CREATE OR REPLACE FUNCTION test_fail() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN RAISE EXCEPTION 'forced failure'; END $$
                """);
        jdbc.execute("CREATE TRIGGER test_fail BEFORE INSERT ON deliverables "
                + "FOR EACH ROW EXECUTE FUNCTION test_fail()");
        try {
            var before = counts();

            var response = call(pm, "POST", "/api/projects", json("name", "失敗する案件"));

            assertError(response, 500, "INTERNAL_ERROR");
            assertThat(counts()).isEqualTo(before);
        } finally {
            jdbc.execute("DROP TRIGGER test_fail ON deliverables");
        }
    }

    private java.util.List<Integer> counts() {
        return java.util.stream.Stream
                .of("projects", "project_members", "approval_routes", "approval_route_steps", "deliverables")
                .map(this::count)
                .toList();
    }

    private Integer count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }
}
