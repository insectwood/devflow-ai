package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;

/** NFR-002: approval records and snapshots can only be added (TC-082). */
class ApprovalPersistenceTests extends ApprovalTestSupport {

    @ParameterizedTest
    @ValueSource(strings = { "approval_records", "deliverable_snapshot_items" })
    void tc082_theTableRefusesUpdateDeleteAndTruncate(String table) throws Exception {
        submitted();
        int rows = count(table);
        assertThat(rows).isPositive();

        for (String sql : new String[] {
                "UPDATE " + table + " SET round_no = 9 WHERE deliverable_id = '" + requirements + "'",
                "DELETE FROM " + table + " WHERE deliverable_id = '" + requirements + "'",
                "TRUNCATE " + table }) {
            assertThatThrownBy(() -> jdbc.execute(sql)).isInstanceOf(DataAccessException.class)
                    .hasMessageContaining("append-only");
        }

        assertThat(count(table)).isEqualTo(rows);
    }

    @Test
    void tc082_theDatabaseRefusesASecondSubmissionOrDecision() throws Exception {
        submitted();
        ok(approve(pm, requirements));

        // The submission has no step number; NULLS NOT DISTINCT still makes it unique
        assertThatThrownBy(() -> insert("SUBMIT", null, null, null)).isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> insert("REJECT", 1, "PM", "x")).isInstanceOf(DuplicateKeyException.class);
        // The CHECK constraints
        assertThatThrownBy(() -> insert("SUBMIT", 3, "PM", null)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> insert("APPROVE", null, null, null)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> insert("REJECT", 2, "PMO", null)).isInstanceOf(DataAccessException.class);

        assertThat(recorded(requirements)).hasSize(2);
    }

    private void insert(String action, Integer stepNo, String role, String comment) {
        jdbc.update("""
                INSERT INTO approval_records
                    (id, deliverable_id, round_no, step_no, role, actor_id, action, comment, created_at)
                VALUES (gen_random_uuid(), ?::uuid, 1, ?, ?, ?::uuid, ?, ?, now())
                """, requirements, stepNo, role, pm.userId(), action, comment);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE deliverable_id = ?::uuid",
                Integer.class, requirements);
    }
}
