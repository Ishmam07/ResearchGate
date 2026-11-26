-- =========================================================
-- V18: APPEND-ONLY AFFILIATION VERIFICATION AUDIT EVENTS
-- =========================================================

-- Support a composite foreign key so an audit event cannot accidentally
-- reference a document belonging to a different verification attempt.
ALTER TABLE verification_documents
    ADD CONSTRAINT uq_verification_documents_id_record
    UNIQUE (id, verification_record_id);

CREATE TABLE affiliation_verification_audit_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    verification_record_id UUID NOT NULL,
    document_id UUID NOT NULL,
    actor_user_id UUID NOT NULL,
    actor_username VARCHAR(32) NOT NULL,

    event_type VARCHAR(40) NOT NULL,
    reason TEXT,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_affiliation_verification_audit_document_record
        FOREIGN KEY (document_id, verification_record_id)
        REFERENCES verification_documents(id, verification_record_id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_affiliation_verification_audit_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_affiliation_verification_audit_event_type
        CHECK (
            event_type IN (
                'DOCUMENT_VIEWED',
                'DECISION_APPROVED',
                'DECISION_REJECTED'
            )
        ),

    CONSTRAINT ck_affiliation_verification_audit_actor_username
        CHECK (char_length(btrim(actor_username)) BETWEEN 1 AND 32),

    CONSTRAINT ck_affiliation_verification_audit_reason
        CHECK (
            (
                event_type IN ('DECISION_APPROVED', 'DECISION_REJECTED')
                AND reason IS NOT NULL
                AND char_length(reason) BETWEEN 10 AND 1000
            )
            OR
            (
                event_type = 'DOCUMENT_VIEWED'
                AND reason IS NULL
            )
        )
);

CREATE INDEX idx_affiliation_verification_audit_record_time
    ON affiliation_verification_audit_events (
        verification_record_id,
        occurred_at DESC,
        id DESC
    );

CREATE INDEX idx_affiliation_verification_audit_actor_time
    ON affiliation_verification_audit_events (
        actor_user_id,
        occurred_at DESC
    );

COMMENT ON TABLE affiliation_verification_audit_events IS
    'Append-only application audit history for privileged affiliation ID-card document retrievals and Admin decisions. Does not store image bytes or image content.';

COMMENT ON COLUMN affiliation_verification_audit_events.actor_username IS
    'Username snapshot at the time of the event, retained even if the user later changes their username.';

COMMENT ON COLUMN affiliation_verification_audit_events.reason IS
    'Decision reason snapshot for approval or rejection events. Null for document retrieval events.';

-- =========================================================
-- END OF V18
-- =========================================================
