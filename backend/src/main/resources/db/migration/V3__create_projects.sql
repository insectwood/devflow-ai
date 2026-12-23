-- Projects, members, approval routes and deliverables (REQ-002, 003, 014).

-- Used by every append-only table (NFR-002, basic design 5.4)
CREATE FUNCTION reject_append_only_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION '% is append-only: % is not allowed', TG_TABLE_NAME, TG_OP;
END;
$$;

-- DES-DB-002
CREATE TABLE projects (
    id                    uuid          PRIMARY KEY,
    name                  varchar(100)  NOT NULL,
    description           varchar(1000) NOT NULL,
    created_by            uuid          NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    active_run_id         uuid,
    active_run_expires_at timestamptz,
    created_at            timestamptz   NOT NULL DEFAULT now()
);

-- DES-DB-003
CREATE TABLE project_members (
    project_id uuid        NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    role       varchar(20) NOT NULL CHECK (role IN ('PM', 'PMO', 'CUSTOMER', 'VIEWER')),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (project_id, user_id, role)
);
CREATE INDEX project_members_user_id_idx ON project_members (user_id);

-- DES-DB-004
CREATE TABLE approval_routes (
    id               uuid        PRIMARY KEY,
    project_id       uuid        NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    deliverable_type varchar(20) NOT NULL CHECK (deliverable_type IN ('REQUIREMENTS', 'BASIC_DESIGN')),
    created_at       timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, deliverable_type)
);

-- DES-DB-005
CREATE TABLE approval_route_steps (
    route_id      uuid        NOT NULL REFERENCES approval_routes (id) ON DELETE RESTRICT,
    step_no       integer     NOT NULL CHECK (step_no BETWEEN 1 AND 3),
    required_role varchar(20) NOT NULL CHECK (required_role IN ('PM', 'PMO', 'CUSTOMER')),
    created_at    timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (route_id, step_no)
);

-- DES-DB-006, append-only
CREATE TABLE approval_route_changes (
    id           uuid        PRIMARY KEY,
    route_id     uuid        NOT NULL REFERENCES approval_routes (id) ON DELETE RESTRICT,
    changed_by   uuid        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    before_steps jsonb       NOT NULL,
    after_steps  jsonb       NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now()
);
CREATE TRIGGER approval_route_changes_no_update_delete
    BEFORE UPDATE OR DELETE ON approval_route_changes
    FOR EACH ROW EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER approval_route_changes_no_truncate
    BEFORE TRUNCATE ON approval_route_changes
    FOR EACH STATEMENT EXECUTE FUNCTION reject_append_only_change();

-- DES-DB-010. The design document foreign key is added in S7.
CREATE TABLE deliverables (
    id                         uuid        PRIMARY KEY,
    project_id                 uuid        NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    type                       varchar(20) NOT NULL CHECK (type IN ('REQUIREMENTS', 'BASIC_DESIGN')),
    status                     varchar(20) NOT NULL CHECK (status IN ('DRAFT', 'IN_REVIEW', 'APPROVED')),
    round_no                   integer     NOT NULL,
    current_step               integer     CHECK (current_step BETWEEN 1 AND 3),
    current_design_document_id uuid,
    row_version                bigint      NOT NULL,
    created_at                 timestamptz NOT NULL DEFAULT now(),
    UNIQUE (project_id, type)
);
