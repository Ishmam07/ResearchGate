-- =========================================================
-- V9: SCOPE ACTIVE OTP CHALLENGES BY PURPOSE
-- ResearchConnect DIU
-- PostgreSQL
-- =========================================================

-- Remove the previous email-only uniqueness constraint.

DROP INDEX uq_email_otp_challenges_active_email;


-- Allow one active challenge per email and purpose.

CREATE UNIQUE INDEX uq_email_otp_challenges_active_email_purpose
    ON email_otp_challenges (email, purpose)
    WHERE status IN ('PENDING', 'VERIFIED');


-- Document the updated constraint.

COMMENT ON INDEX uq_email_otp_challenges_active_email_purpose IS
    'Allows at most one active OTP challenge per email and purpose.';


-- =========================================================
-- END OF V9
-- =========================================================