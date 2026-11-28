-- =========================================================
-- V22: ACCOUNT LIFECYCLE DATABASE FOUNDATION
-- =========================================================

-- 1. Record when an account enters the terminal DELETED state.

ALTER TABLE users
    ADD COLUMN deleted_at TIMESTAMPTZ;


-- 2. Allow DELETED as a valid account status.

ALTER TABLE users
    DROP CONSTRAINT ck_users_account_status;

ALTER TABLE users
    ADD CONSTRAINT ck_users_account_status
    CHECK (
        account_status IN (
            'ACTIVE',
            'SUSPENDED',
            'DEACTIVATED',
            'DELETED'
        )
    );


-- 3. Keep account status and deleted_at consistent.
--
-- A DELETED account must have a timestamp.
-- Every non-DELETED account must have a null deleted_at.

ALTER TABLE users
    ADD CONSTRAINT ck_users_deleted_at_consistency
    CHECK (
        (
            account_status = 'DELETED'
            AND deleted_at IS NOT NULL
        )
        OR
        (
            account_status <> 'DELETED'
            AND deleted_at IS NULL
        )
    );


-- 4. Store account lifecycle audit history.
--
-- Do not store passwords, tokens, or ID-card contents here.
-- Events are intended to be append-only at the application layer.

CREATE TABLE account_lifecycle_audit_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    actor_user_id UUID NOT NULL,
    target_user_id UUID NOT NULL,

    actor_username_snapshot VARCHAR(32) NOT NULL,

    action_type VARCHAR(40) NOT NULL,

    previous_status VARCHAR(20) NOT NULL,
    new_status VARCHAR(20) NOT NULL,

    reason TEXT NOT NULL,

    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_account_lifecycle_audit_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_account_lifecycle_audit_target
        FOREIGN KEY (target_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_account_lifecycle_audit_not_self
        CHECK (actor_user_id <> target_user_id),

    CONSTRAINT ck_account_lifecycle_audit_actor_username
        CHECK (
            char_length(btrim(actor_username_snapshot))
            BETWEEN 1 AND 32
        ),

    CONSTRAINT ck_account_lifecycle_audit_action
        CHECK (
            action_type IN (
                'ACCOUNT_DEACTIVATED',
                'ACCOUNT_REACTIVATED',
                'ACCOUNT_PSEUDONYMIZED'
            )
        ),

    CONSTRAINT ck_account_lifecycle_audit_previous_status
        CHECK (
            previous_status IN (
                'ACTIVE',
                'SUSPENDED',
                'DEACTIVATED'
            )
        ),

    CONSTRAINT ck_account_lifecycle_audit_new_status
        CHECK (
            new_status IN (
                'ACTIVE',
                'SUSPENDED',
                'DEACTIVATED',
                'DELETED'
            )
        ),

    CONSTRAINT ck_account_lifecycle_audit_transition
        CHECK (
            (
                action_type = 'ACCOUNT_DEACTIVATED'
                AND previous_status = 'ACTIVE'
                AND new_status = 'DEACTIVATED'
            )
            OR
            (
                action_type = 'ACCOUNT_REACTIVATED'
                AND previous_status = 'DEACTIVATED'
                AND new_status = 'ACTIVE'
            )
            OR
            (
                action_type = 'ACCOUNT_PSEUDONYMIZED'
                AND new_status = 'DELETED'
            )
        ),

    CONSTRAINT ck_account_lifecycle_audit_reason
        CHECK (
            char_length(btrim(reason)) BETWEEN 10 AND 1000
        )
);


-- 5. Efficient account-specific and Admin activity history lookups.

CREATE INDEX idx_account_lifecycle_audit_target_time
    ON account_lifecycle_audit_events (
        target_user_id,
        occurred_at DESC,
        id DESC
    );

CREATE INDEX idx_account_lifecycle_audit_actor_time
    ON account_lifecycle_audit_events (
        actor_user_id,
        occurred_at DESC,
        id DESC
    );


COMMENT ON TABLE account_lifecycle_audit_events IS
    'Audit history for administrative account lifecycle transitions.';

COMMENT ON COLUMN account_lifecycle_audit_events.actor_username_snapshot IS
    'Actor username captured at action time for historical accountability.';

COMMENT ON COLUMN account_lifecycle_audit_events.reason IS
    'Administrative reason for the account lifecycle action. Never store secrets or private document contents.';

-- =========================================================
-- END OF V22
-- =========================================================