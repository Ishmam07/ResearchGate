ALTER TABLE users
    ADD COLUMN credential_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE users
    ADD CONSTRAINT chk_users_credential_version_nonnegative
    CHECK (credential_version >= 0);