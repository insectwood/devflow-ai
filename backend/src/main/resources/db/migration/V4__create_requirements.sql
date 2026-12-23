-- Requirements (REQ-004, DES-DB-007).
CREATE TABLE requirements (
    id                    uuid          PRIMARY KEY,
    project_id            uuid          NOT NULL REFERENCES projects (id) ON DELETE RESTRICT,
    code                  varchar(10)   NOT NULL,
    title                 varchar(100)  NOT NULL,
    category              varchar(20)   NOT NULL CHECK (category IN ('FUNCTIONAL', 'NON_FUNCTIONAL')),
    original_text         varchar(2000) NOT NULL,
    -- Array of strings, filled when candidates are adopted (S5)
    acceptance_conditions jsonb         NOT NULL DEFAULT '[]',
    status                varchar(20)   NOT NULL CHECK (status IN ('DRAFT', 'ANALYZED', 'APPROVED')),
    deleted_at            timestamptz,
    created_at            timestamptz   NOT NULL DEFAULT now(),
    -- Also serves as the project_id index (basic design 5.3)
    UNIQUE (project_id, code)
);
