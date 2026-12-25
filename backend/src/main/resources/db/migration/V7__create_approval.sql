-- Approval records and submission snapshots (REQ-007, REQ-010). Both are append-only (NFR-002).

-- DES-DB-011
CREATE TABLE deliverable_snapshot_items (
    id                    uuid          PRIMARY KEY,
    deliverable_id        uuid          NOT NULL REFERENCES deliverables (id) ON DELETE RESTRICT,
    round_no              integer       NOT NULL,
    requirement_id        uuid          NOT NULL REFERENCES requirements (id) ON DELETE RESTRICT,
    title                 varchar(100)  NOT NULL,
    category              varchar(20)   NOT NULL CHECK (category IN ('FUNCTIONAL', 'NON_FUNCTIONAL')),
    original_text         varchar(2000) NOT NULL,
    acceptance_conditions jsonb         NOT NULL,
    created_at            timestamptz   NOT NULL DEFAULT now(),
    UNIQUE (deliverable_id, round_no, requirement_id)
);

-- DES-DB-012. The design document foreign key is added in S7.
CREATE TABLE approval_records (
    id                 uuid          PRIMARY KEY,
    deliverable_id     uuid          NOT NULL REFERENCES deliverables (id) ON DELETE RESTRICT,
    round_no           integer       NOT NULL,
    design_document_id uuid,
    step_no            integer       CHECK (step_no BETWEEN 1 AND 3),
    role               varchar(20)   CHECK (role IN ('PM', 'PMO', 'CUSTOMER')),
    actor_id           uuid          NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    action             varchar(10)   NOT NULL CHECK (action IN ('SUBMIT', 'APPROVE', 'REJECT')),
    comment            varchar(1000),
    created_at         timestamptz   NOT NULL,
    -- One submission and one decision per step in a round; also the history index (basic design 5.3)
    UNIQUE NULLS NOT DISTINCT (deliverable_id, round_no, step_no),
    CHECK ((action = 'SUBMIT') = (step_no IS NULL)),
    CHECK ((action = 'SUBMIT') = (role IS NULL)),
    CHECK (action <> 'REJECT' OR comment IS NOT NULL)
);

CREATE TRIGGER deliverable_snapshot_items_no_update_delete
    BEFORE UPDATE OR DELETE ON deliverable_snapshot_items
    FOR EACH ROW EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER deliverable_snapshot_items_no_truncate
    BEFORE TRUNCATE ON deliverable_snapshot_items
    FOR EACH STATEMENT EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER approval_records_no_update_delete
    BEFORE UPDATE OR DELETE ON approval_records
    FOR EACH ROW EXECUTE FUNCTION reject_append_only_change();
CREATE TRIGGER approval_records_no_truncate
    BEFORE TRUNCATE ON approval_records
    FOR EACH STATEMENT EXECUTE FUNCTION reject_append_only_change();
