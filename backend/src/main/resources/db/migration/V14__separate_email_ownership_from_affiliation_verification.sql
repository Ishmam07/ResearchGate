
-- =========================================================
-- V14: SEPARATE EMAIL OWNERSHIP FROM AFFILIATION VERIFICATION
-- =========================================================

-- Institutional email OTP proves mailbox ownership only.
-- It does not independently prove current student/faculty status.

-- First, reclassify historical OTP-only verification records.
-- Only unreviewed records that were automatically marked VERIFIED
-- are converted to pending.

UPDATE verification_records
SET verification_method = 'EMAIL_OWNERSHIP_OTP',
    status = 'PENDING'
WHERE verification_method = 'INSTITUTIONAL_EMAIL_OTP'
  AND status = 'VERIFIED'
  AND reviewer_id IS NULL
  AND reviewed_at IS NULL;


-- Then correct the corresponding affiliation records.
-- Do not modify affiliations that have a recorded verifier.

UPDATE affiliations a
SET verification_status = 'PENDING',
    verified_at = NULL,
    updated_at = CURRENT_TIMESTAMP
WHERE a.verification_status = 'VERIFIED'
  AND a.verified_by IS NULL
  AND EXISTS (
      SELECT 1
      FROM verification_records vr
      WHERE vr.affiliation_id = a.id
        AND vr.verification_method = 'EMAIL_OWNERSHIP_OTP'
        AND vr.status = 'PENDING'
        AND vr.reviewer_id IS NULL
        AND vr.reviewed_at IS NULL
  );


COMMENT ON COLUMN verification_records.verification_method IS
    'Evidence/method associated with the verification record. Email ownership OTP alone does not approve institutional affiliation.';


-- =========================================================
-- END OF V14
-- =========================================================
