-- =========================================================
-- V21: RELIABLE AFFILIATION VERIFICATION DECISION EMAIL OUTBOX
-- =========================================================

CREATE TABLE affiliation_verification_email_outbox (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    verification_record_id UUID NOT NULL,
    recipient_email VARCHAR(320) NOT NULL,
    recipient_username VARCHAR(32) NOT NULL,
    institution_name VARCHAR(150) NOT NULL,
    affiliation_type VARCHAR(20) NOT NULL,
    verification_status VARCHAR(20) NOT NULL,
    decision_reason TEXT NOT NULL,
    reviewed_at TIMESTAMPTZ NOT NULL,
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at TIMESTAMPTZ,
    last_error VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_affiliation_verification_email_outbox_record
        UNIQUE (verification_record_id),

    CONSTRAINT fk_affiliation_verification_email_outbox_record
        FOREIGN KEY (verification_record_id)
        REFERENCES verification_records(id)
        ON DELETE CASCADE,

    CONSTRAINT ck_affiliation_verification_email_outbox_type
        CHECK (affiliation_type IN ('STUDENT', 'FACULTY')),

    CONSTRAINT ck_affiliation_verification_email_outbox_status
        CHECK (verification_status IN ('VERIFIED', 'REJECTED')),

    CONSTRAINT ck_affiliation_verification_email_outbox_delivery_status
        CHECK (delivery_status IN ('PENDING', 'SENT', 'DEAD')),

    CONSTRAINT ck_affiliation_verification_email_outbox_attempt_count
        CHECK (attempt_count >= 0 AND attempt_count <= 8),

    CONSTRAINT ck_affiliation_verification_email_outbox_recipient_email
        CHECK (char_length(btrim(recipient_email)) BETWEEN 3 AND 320),

    CONSTRAINT ck_affiliation_verification_email_outbox_username
        CHECK (char_length(btrim(recipient_username)) BETWEEN 1 AND 32),

    CONSTRAINT ck_affiliation_verification_email_outbox_institution
        CHECK (char_length(btrim(institution_name)) BETWEEN 1 AND 150),

    CONSTRAINT ck_affiliation_verification_email_outbox_decision_reason
        CHECK (char_length(btrim(decision_reason)) BETWEEN 10 AND 1000),

    CONSTRAINT ck_affiliation_verification_email_outbox_sent_at
        CHECK (
            (delivery_status = 'SENT' AND sent_at IS NOT NULL)
            OR (delivery_status <> 'SENT' AND sent_at IS NULL)
        )
);

CREATE INDEX idx_affiliation_verification_email_outbox_due
    ON affiliation_verification_email_outbox (next_attempt_at, created_at)
    WHERE delivery_status = 'PENDING';

CREATE INDEX idx_affiliation_verification_email_outbox_terminal_created
    ON affiliation_verification_email_outbox (created_at)
    WHERE delivery_status IN ('SENT', 'DEAD');

COMMENT ON TABLE affiliation_verification_email_outbox IS
    'Transactional outbox for email notifications sent after Admin affiliation verification decisions. SMTP delivery is asynchronous and retried; terminal notification payloads are purged after 90 days.';

COMMENT ON COLUMN affiliation_verification_email_outbox.last_error IS
    'Sanitized exception class/status only. SMTP response text, credentials and recipient data must never be stored here.';

-- =========================================================
-- END OF V21
-- =========================================================
