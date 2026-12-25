-- AI basic design documents (REQ-008, REQ-013). Insert and read only.

-- DES-DB-016
CREATE TABLE design_documents (
    id                      uuid          PRIMARY KEY,
    deliverable_id          uuid          NOT NULL REFERENCES deliverables (id) ON DELETE RESTRICT,
    agent_run_id            uuid          NOT NULL UNIQUE REFERENCES agent_runs (id) ON DELETE RESTRICT,
    additional_instructions varchar(1000),
    created_at              timestamptz   NOT NULL DEFAULT now()
);

-- DES-DB-017
CREATE TABLE design_items (
    id                 uuid         PRIMARY KEY,
    design_document_id uuid         NOT NULL REFERENCES design_documents (id) ON DELETE RESTRICT,
    code               varchar(20)  NOT NULL,
    item_type          varchar(10)  NOT NULL CHECK (item_type IN ('SCR', 'API', 'DB', 'FLW')),
    title              varchar(100) NOT NULL,
    body               varchar(800) NOT NULL,
    created_at         timestamptz  NOT NULL DEFAULT now(),
    UNIQUE (design_document_id, code)
);

CREATE INDEX design_items_document_idx ON design_items (design_document_id);

-- DES-DB-018
CREATE TABLE design_item_requirements (
    design_item_id uuid        NOT NULL REFERENCES design_items (id) ON DELETE RESTRICT,
    requirement_id uuid        NOT NULL REFERENCES requirements (id) ON DELETE RESTRICT,
    created_at     timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (design_item_id, requirement_id)
);

CREATE INDEX design_item_requirements_requirement_idx ON design_item_requirements (requirement_id);

-- The foreign keys that V3 and V7 left for this slice
ALTER TABLE deliverables
    ADD CONSTRAINT deliverables_current_design_document_fk
        FOREIGN KEY (current_design_document_id) REFERENCES design_documents (id) ON DELETE RESTRICT;

ALTER TABLE approval_records
    ADD CONSTRAINT approval_records_design_document_fk
        FOREIGN KEY (design_document_id) REFERENCES design_documents (id) ON DELETE RESTRICT;
