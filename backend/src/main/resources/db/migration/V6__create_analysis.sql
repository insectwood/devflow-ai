-- Results of the requirement analysis (REQ-005, REQ-006). Rows are only inserted and read.

-- DES-DB-008
CREATE TABLE analysis_findings (
    id                uuid         PRIMARY KEY,
    agent_run_id      uuid         NOT NULL REFERENCES agent_runs (id) ON DELETE RESTRICT,
    -- The order of the answer
    seq               integer      NOT NULL,
    kind              varchar(20)  NOT NULL CHECK (kind IN ('MISSING', 'AMBIGUOUS', 'CONTRADICTION')),
    severity          varchar(10)  NOT NULL CHECK (severity IN ('INFO', 'WARN', 'ERROR')),
    description       varchar(500) NOT NULL,
    requirement_codes text[]       NOT NULL,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    UNIQUE (agent_run_id, seq)
);

-- DES-DB-009. Whether a candidate is adopted is derived from the requirement, not stored.
CREATE TABLE acceptance_candidates (
    id             uuid         PRIMARY KEY,
    agent_run_id   uuid         NOT NULL REFERENCES agent_runs (id) ON DELETE RESTRICT,
    seq            integer      NOT NULL,
    requirement_id uuid         NOT NULL REFERENCES requirements (id) ON DELETE RESTRICT,
    text           varchar(300) NOT NULL,
    created_at     timestamptz  NOT NULL DEFAULT now(),
    UNIQUE (agent_run_id, seq)
);
