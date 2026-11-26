-- =========================================================
-- V20: TRACK ID-CARD SUBMISSION ATTEMPTS PER VERIFICATION CYCLE
-- =========================================================

ALTER TABLE affiliations
    ADD COLUMN verification_document_attempts INTEGER NOT NULL DEFAULT 0;

-- Backfill only the active verification cycle. Documents from a previously
-- approved cycle do not consume attempts in a later re-verification cycle.
-- Retained metadata is counted even when its image bytes were deleted.
UPDATE affiliations AS a
SET verification_document_attempts = LEAST(
    20,
    (
        SELECT COUNT(*)::INTEGER
        FROM verification_documents AS vd
        JOIN verification_records AS vr
          ON vr.id = vd.verification_record_id
        WHERE vr.affiliation_id = a.id
          AND vd.uploaded_at > COALESCE(
                (
                    SELECT MAX(ar.reviewed_at)
                    FROM verification_records AS ar
                    WHERE ar.affiliation_id = a.id
                      AND ar.status = 'VERIFIED'
                      AND ar.reviewed_at IS NOT NULL
                ),
                '-infinity'::timestamptz
          )
    )
);

ALTER TABLE affiliations
    ADD CONSTRAINT ck_affiliations_verification_document_attempts
    CHECK (verification_document_attempts >= 0 AND verification_document_attempts <= 20);

COMMENT ON COLUMN affiliations.verification_document_attempts IS
    'Number of ID-card submissions in the current verification cycle. Reset to zero after Admin approval.';

-- =========================================================
-- END OF V20
-- =========================================================
