CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY,

    challenge_id UUID NOT NULL,

    token_digest BYTEA NOT NULL,

    issued_at TIMESTAMPTZ NOT NULL,

    expires_at TIMESTAMPTZ NOT NULL,

    consumed_at TIMESTAMPTZ,

    revoked_at TIMESTAMPTZ,

    CONSTRAINT fk_password_reset_tokens_challenge
        FOREIGN KEY (challenge_id)
        REFERENCES email_otp_challenges(id),

    CONSTRAINT uq_password_reset_tokens_challenge
        UNIQUE (challenge_id),

    CONSTRAINT uq_password_reset_tokens_digest
        UNIQUE (token_digest),

    CONSTRAINT chk_password_reset_token_digest_length
        CHECK (octet_length(token_digest) = 32),

    CONSTRAINT chk_password_reset_token_expiry
        CHECK (expires_at > issued_at),

    CONSTRAINT chk_password_reset_token_consumption
        CHECK (
            consumed_at IS NULL
            OR consumed_at >= issued_at
        )
);

CREATE INDEX idx_password_reset_tokens_expires_at
    ON password_reset_tokens(expires_at);