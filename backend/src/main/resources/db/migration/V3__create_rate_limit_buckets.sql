
-- =====================================================
-- V3: CREATE RATE LIMIT BUCKETS
-- ResearchGate OTP rate limiting
-- =====================================================

CREATE TABLE rate_limit_buckets (

    id UUID NOT NULL DEFAULT gen_random_uuid(),

    bucket_type VARCHAR(40) NOT NULL,

    subject_digest BYTEA NOT NULL,

    window_started_at TIMESTAMPTZ NOT NULL,

    window_ends_at TIMESTAMPTZ NOT NULL,

    request_count INTEGER NOT NULL DEFAULT 1,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_rate_limit_buckets
        PRIMARY KEY (id),

    CONSTRAINT uq_rate_limit_buckets_subject_window
        UNIQUE (
            bucket_type,
            subject_digest,
            window_started_at
        ),

    CONSTRAINT ck_rate_limit_buckets_type
        CHECK (
            bucket_type IN (
                'OTP_REQUEST_EMAIL',
                'OTP_REQUEST_IP',
                'OTP_VERIFY_EMAIL',
                'OTP_VERIFY_IP',
                'OTP_VERIFY_CHALLENGE'
            )
        ),

    CONSTRAINT ck_rate_limit_buckets_digest_length
        CHECK (octet_length(subject_digest) = 32),

    CONSTRAINT ck_rate_limit_buckets_request_count
        CHECK (request_count >= 1),

    CONSTRAINT ck_rate_limit_buckets_window
        CHECK (window_ends_at > window_started_at)
);

CREATE INDEX idx_rate_limit_buckets_window_ends_at
    ON rate_limit_buckets (window_ends_at);

CREATE INDEX idx_rate_limit_buckets_type_window
    ON rate_limit_buckets (bucket_type, window_ends_at);

COMMENT ON TABLE rate_limit_buckets IS
    'Persistent fixed-window rate limiting buckets for ResearchGate';

COMMENT ON COLUMN rate_limit_buckets.subject_digest IS
    'HMAC-SHA256 digest of normalized email, IP address, or challenge identifier';
