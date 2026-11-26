-- =========================================================
-- V17: INDEX REVIEWED VERIFICATION DOCUMENT RETENTION
-- =========================================================

-- Failed physical deletions are retried after a backoff period.
ALTER TABLE verification_documents
    ADD COLUMN deletion_attempted_at TIMESTAMPTZ;

-- The retention worker finds final decisions by reviewed_at and then
-- deletes image bytes for matching active document metadata.
CREATE INDEX idx_verification_records_reviewed_retention
    ON verification_records (reviewed_at ASC, id)
    WHERE reviewed_at IS NOT NULL
      AND status IN ('VERIFIED', 'REJECTED');

CREATE INDEX idx_verification_documents_active_retention
    ON verification_documents (verification_record_id)
    WHERE deleted_at IS NULL;

COMMENT ON COLUMN verification_documents.deleted_at IS
    'Timestamp when private image bytes were physically deleted. Document metadata and verification history are retained.';

COMMENT ON COLUMN verification_documents.deletion_attempted_at IS
    'Last failed physical image deletion attempt. A retry becomes eligible after the configured backoff.';

-- =========================================================
-- END OF V17
-- =========================================================
