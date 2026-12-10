-- =========================================================
-- V39: APPEND-ONLY COLLABORATION REQUEST AUDIT EVENTS
-- =========================================================

CREATE TABLE collaboration_request_audit_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Exactly one request reference is populated for every transition.
    opportunity_application_id UUID,
    opportunity_invitation_id UUID,
    research_project_invitation_id UUID,

    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,

    actor_user_id UUID NOT NULL,
    actor_username_snapshot VARCHAR(32) NOT NULL,

    note TEXT,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_collaboration_request_audit_application
        FOREIGN KEY (opportunity_application_id)
        REFERENCES opportunity_applications(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_collaboration_request_audit_opportunity_invitation
        FOREIGN KEY (opportunity_invitation_id)
        REFERENCES opportunity_invitations(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_collaboration_request_audit_project_invitation
        FOREIGN KEY (research_project_invitation_id)
        REFERENCES research_project_invitations(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_collaboration_request_audit_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_collaboration_request_audit_one_request
        CHECK (
            num_nonnulls(
                opportunity_application_id,
                opportunity_invitation_id,
                research_project_invitation_id
            ) = 1
        ),

    CONSTRAINT ck_collaboration_request_audit_actor_username
        CHECK (
            char_length(btrim(actor_username_snapshot))
            BETWEEN 1 AND 32
        ),

    CONSTRAINT ck_collaboration_request_audit_distinct_states
        CHECK (
            from_status IS NULL
            OR from_status <> to_status
        ),

    CONSTRAINT ck_collaboration_request_audit_status_values
        CHECK (
            (
                opportunity_application_id IS NOT NULL
                AND to_status IN (
                    'SUBMITTED',
                    'UNDER_REVIEW',
                    'ACCEPTED',
                    'REJECTED',
                    'WITHDRAWN'
                )
                AND (
                    from_status IS NULL
                    OR from_status IN (
                        'SUBMITTED',
                        'UNDER_REVIEW',
                        'ACCEPTED',
                        'REJECTED',
                        'WITHDRAWN'
                    )
                )
                AND (
                    from_status IS NOT NULL
                    OR to_status = 'SUBMITTED'
                )
            )
            OR
            (
                opportunity_invitation_id IS NOT NULL
                AND to_status IN (
                    'PENDING',
                    'ACCEPTED',
                    'REJECTED',
                    'CANCELLED'
                )
                AND (
                    from_status IS NULL
                    OR from_status IN (
                        'PENDING',
                        'ACCEPTED',
                        'REJECTED',
                        'CANCELLED'
                    )
                )
                AND (
                    from_status IS NOT NULL
                    OR to_status = 'PENDING'
                )
            )
            OR
            (
                research_project_invitation_id IS NOT NULL
                AND to_status IN (
                    'PENDING',
                    'ACCEPTED',
                    'REJECTED',
                    'CANCELLED'
                )
                AND (
                    from_status IS NULL
                    OR from_status IN (
                        'PENDING',
                        'ACCEPTED',
                        'REJECTED',
                        'CANCELLED'
                    )
                )
                AND (
                    from_status IS NOT NULL
                    OR to_status = 'PENDING'
                )
            )
        )
);

CREATE INDEX idx_collaboration_request_audit_application_time
    ON collaboration_request_audit_events (
        opportunity_application_id,
        occurred_at ASC,
        id ASC
    )
    WHERE opportunity_application_id IS NOT NULL;

CREATE INDEX idx_collaboration_request_audit_opportunity_invitation_time
    ON collaboration_request_audit_events (
        opportunity_invitation_id,
        occurred_at ASC,
        id ASC
    )
    WHERE opportunity_invitation_id IS NOT NULL;

CREATE INDEX idx_collaboration_request_audit_project_invitation_time
    ON collaboration_request_audit_events (
        research_project_invitation_id,
        occurred_at ASC,
        id ASC
    )
    WHERE research_project_invitation_id IS NOT NULL;

CREATE INDEX idx_collaboration_request_audit_actor_time
    ON collaboration_request_audit_events (
        actor_user_id,
        occurred_at DESC,
        id DESC
    );

COMMENT ON TABLE collaboration_request_audit_events IS
    'Append-only state transition history for Opportunity Applications, Opportunity Invitations, and Research Project Invitations.';

COMMENT ON COLUMN collaboration_request_audit_events.from_status IS
    'Previous request state. NULL only for the initial SUBMITTED or PENDING event.';

COMMENT ON COLUMN collaboration_request_audit_events.actor_username_snapshot IS
    'Actor username captured at transition time for historical accountability.';

COMMENT ON COLUMN collaboration_request_audit_events.note IS
    'Optional decision note or invitation message snapshot. Does not store application statement content.';

-- =========================================================
-- END OF V39
-- =========================================================
