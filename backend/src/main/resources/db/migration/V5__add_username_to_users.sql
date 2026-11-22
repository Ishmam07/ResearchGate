
-- ==========================================
-- V5: ADD USERNAME TO USERS
-- ==========================================

-- Add username column.
-- 32 characters allows deterministic backfill
-- for any existing users using their UUID.

ALTER TABLE users
ADD COLUMN username VARCHAR(32);

-- Backfill existing accounts with their UUID
-- without hyphens. UUID values are unique.

UPDATE users
SET username = REPLACE(id::TEXT, '-', '')
WHERE username IS NULL;

-- Username is mandatory for every account.

ALTER TABLE users
ALTER COLUMN username SET NOT NULL;

-- Allow only ASCII letters, numbers, dots,
-- underscores and hyphens.

ALTER TABLE users
ADD CONSTRAINT chk_users_username_format
CHECK (
    CHAR_LENGTH(username) BETWEEN 3 AND 32
    AND username = BTRIM(username)
    AND username ~ '^[A-Za-z0-9._-]+$'
);

-- Usernames must be unique regardless of case.
-- Example: Ishmum and ishmum cannot coexist.

CREATE UNIQUE INDEX uq_users_username_ci
ON users (LOWER(username));
