-- =====================================================
-- V19: EXTEND RATE-LIMIT BUCKETS FOR AFFILIATION UPLOADS
-- =====================================================

-- The existing persistent rate-limit table is reused for ID-card uploads.
-- Subject values are HMAC-SHA256 digests of authenticated user UUIDs.

ALTER TABLE rate_limit_buckets
    DROP CONSTRAINT ck_rate_limit_buckets_type;

ALTER TABLE rate_limit_buckets
    ADD CONSTRAINT ck_rate_limit_buckets_type
    CHECK (
        bucket_type IN (
            'OTP_REQUEST_EMAIL',
            'OTP_REQUEST_IP',
            'OTP_VERIFY_EMAIL',
            'OTP_VERIFY_IP',
            'OTP_VERIFY_CHALLENGE',
            'AFFIL_DOC_UPLOAD_USER_HOURLY',
            'AFFIL_DOC_UPLOAD_USER_DAILY'
        )
    );

COMMENT ON CONSTRAINT ck_rate_limit_buckets_type
    ON rate_limit_buckets IS
    'Allowed OTP and authenticated affiliation document upload rate-limit bucket types';

COMMENT ON TABLE rate_limit_buckets IS
    'Persistent fixed-window rate-limit buckets for OTP and authenticated affiliation document uploads.';

COMMENT ON COLUMN rate_limit_buckets.subject_digest IS
    'HMAC-SHA256 digest of normalized email, IP address, challenge identifier, or authenticated user UUID.';

-- =====================================================
-- END OF V19
-- =====================================================
