-- =========================================================
-- V23: ENFORCE PSEUDONYMIZED IDENTITY FOR DELETED ACCOUNTS
-- =========================================================

-- A DELETED account is a retained historical record, not a hard-deleted row.
-- Its direct login identifiers must be replaced with reserved, non-deliverable
-- pseudonyms before the DELETED state can be committed.

ALTER TABLE users
    ADD CONSTRAINT ck_users_deleted_identity_pseudonymized
    CHECK (
        account_status <> 'DELETED'
        OR (
            email = 'deleted+' || id::text || '@deleted.invalid'
            AND username = 'deleted_' || LEFT(REPLACE(id::text, '-', ''), 24)
            AND deleted_at IS NOT NULL
        )
    );

CREATE INDEX idx_users_deleted_at
    ON users (deleted_at DESC, id ASC)
    WHERE account_status = 'DELETED';

COMMENT ON CONSTRAINT ck_users_deleted_identity_pseudonymized ON users IS
    'Requires a DELETED account to use UUID-derived, non-deliverable email and username pseudonyms.';

-- =========================================================
-- END OF V23
-- =========================================================
