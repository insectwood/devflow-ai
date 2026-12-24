-- AI run log (REQ-011, REQ-012, NFR-002). All three tables are append-only.

-- DES-DB-013
CREATE TABLE agent_runs (
    id            uuid         PRIMARY KEY,
    project_id    uuid         NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    agent_type    varchar(20)  NOT NULL CHECK (agent_type IN ('REQUIREMENT', 'DESIGN')),
    purpose       varchar(50)  NOT NULL,
    requested_by  uuid         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    model         varchar(100) NOT NULL,
    input_summary varchar(500) NOT NULL,
    started_at    timestamptz  NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX agent_runs_project_id_started_at_idx ON agent_runs (project_id, started_at);

-- DES-DB-014
CREATE TABLE agent_run_attempts (
    id                 uuid          PRIMARY KEY,
    agent_run_id       uuid          NOT NULL REFERENCES agent_runs (id) ON DELETE RESTRICT,
    attempt_no         integer       NOT NULL CHECK (attempt_no BETWEEN 1 AND 3),
    failure_class      varchar(30)   CHECK (failure_class IN ('API_RATE_LIMIT', 'API_5XX', 'NETWORK', 'TIMEOUT',
                           'TRUNCATED', 'INVALID_RESPONSE', 'SCHEMA_INVALID', 'REFERENCE_INVALID', 'REFUSAL',
                           'CLIENT_ERROR')),
    validation_message varchar(1000),
    input_tokens       bigint,
    output_tokens      bigint,
    started_at         timestamptz   NOT NULL,
    finished_at        timestamptz   NOT NULL,
    created_at         timestamptz   NOT NULL DEFAULT now(),
    -- Also serves as the agent_run_id index (basic design 5.3)
    UNIQUE (agent_run_id, attempt_no)
);

-- DES-DB-015
CREATE TABLE agent_run_results (
    id                  uuid        PRIMARY KEY,
    agent_run_id        uuid        NOT NULL UNIQUE REFERENCES agent_runs (id) ON DELETE RESTRICT,
    status              varchar(20) NOT NULL CHECK (status IN ('SUCCEEDED', 'FAILED', 'REJECTED_GATE',
                            'REJECTED_LIMIT', 'DISCARDED')),
    reason_code         varchar(30),
    output_json         jsonb,
    total_input_tokens  bigint,
    total_output_tokens bigint,
    finished_at         timestamptz NOT NULL,
    created_at          timestamptz NOT NULL DEFAULT now()
);

CREATE TRIGGER agent_runs_no_update_delete
    BEFORE UPDATE OR DELETE ON agent_runs
    FOR EACH ROW EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER agent_runs_no_truncate
    BEFORE TRUNCATE ON agent_runs
    FOR EACH STATEMENT EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER agent_run_attempts_no_update_delete
    BEFORE UPDATE OR DELETE ON agent_run_attempts
    FOR EACH ROW EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER agent_run_attempts_no_truncate
    BEFORE TRUNCATE ON agent_run_attempts
    FOR EACH STATEMENT EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER agent_run_results_no_update_delete
    BEFORE UPDATE OR DELETE ON agent_run_results
    FOR EACH ROW EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER agent_run_results_no_truncate
    BEFORE TRUNCATE ON agent_run_results
    FOR EACH STATEMENT EXECUTE FUNCTION reject_append_only_change();
