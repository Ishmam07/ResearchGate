-- =========================================================
-- V26: OPPORTUNITY INVITATIONS AND COLLABORATION EMAIL OUTBOX
-- =========================================================

ALTER TABLE research_opportunities
    ADD CONSTRAINT uq_research_opportunities_id_creator
    UNIQUE (id, creator_user_id);

CREATE TABLE opportunity_invitations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id UUID NOT NULL,
    opportunity_role_id UUID NOT NULL,
    inviter_user_id UUID NOT NULL,
    invitee_user_id UUID NOT NULL,
    invitee_affiliation_id UUID NOT NULL,
    invitation_message VARCHAR(1500),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    sent_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_opportunity_invitations_opportunity
        FOREIGN KEY (opportunity_id)
        REFERENCES research_opportunities(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_opportunity_invitations_role
        FOREIGN KEY (opportunity_role_id, opportunity_id)
        REFERENCES opportunity_roles(id, opportunity_id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_opportunity_invitations_inviter
        FOREIGN KEY (opportunity_id, inviter_user_id)
        REFERENCES research_opportunities(id, creator_user_id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_opportunity_invitations_invitee
        FOREIGN KEY (invitee_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_opportunity_invitations_invitee_affiliation
        FOREIGN KEY (invitee_affiliation_id, invitee_user_id)
        REFERENCES affiliations(id, user_id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_opportunity_invitations_distinct_users
        CHECK (inviter_user_id <> invitee_user_id),

    CONSTRAINT ck_opportunity_invitations_message
        CHECK (
            invitation_message IS NULL
            OR (
                invitation_message = btrim(invitation_message)
                AND char_length(invitation_message) BETWEEN 1 AND 1500
            )
        ),

    CONSTRAINT ck_opportunity_invitations_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED')),

    CONSTRAINT ck_opportunity_invitations_response_time
        CHECK (
            (status = 'PENDING' AND responded_at IS NULL)
            OR (status <> 'PENDING' AND responded_at IS NOT NULL)
        ),

    CONSTRAINT ck_opportunity_invitations_version
        CHECK (version >= 0)
);

-- A researcher may have only one pending or accepted invitation per opportunity.
-- Rejected/cancelled invitations remain as history and do not block a later invite.
CREATE UNIQUE INDEX uq_opportunity_invitations_active_pair
    ON opportunity_invitations (opportunity_id, invitee_user_id)
    WHERE status IN ('PENDING', 'ACCEPTED');

CREATE INDEX idx_opportunity_invitations_invitee_status_sent
    ON opportunity_invitations (invitee_user_id, status, sent_at DESC, id DESC);

CREATE INDEX idx_opportunity_invitations_opportunity_status_sent
    ON opportunity_invitations (opportunity_id, status, sent_at DESC, id DESC);

CREATE TABLE collaboration_email_outbox (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_type VARCHAR(40) NOT NULL,
    event_status VARCHAR(20),
    recipient_user_id UUID NOT NULL,
    actor_user_id UUID NOT NULL,
    recipient_email VARCHAR(320) NOT NULL,
    recipient_username VARCHAR(32) NOT NULL,
    actor_username VARCHAR(32) NOT NULL,
    opportunity_id UUID NOT NULL,
    application_id UUID,
    invitation_id UUID,
    opportunity_title VARCHAR(180) NOT NULL,
    opportunity_role_name VARCHAR(100) NOT NULL,
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at TIMESTAMPTZ,
    last_error VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_collaboration_email_outbox_recipient
        FOREIGN KEY (recipient_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_collaboration_email_outbox_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_collaboration_email_outbox_event_type
        CHECK (
            event_type IN (
                'APPLICATION_RECEIVED',
                'APPLICATION_STATUS_CHANGED',
                'APPLICATION_WITHDRAWN',
                'OPPORTUNITY_INVITATION_RECEIVED',
                'OPPORTUNITY_INVITATION_DECIDED',
                'OPPORTUNITY_INVITATION_CANCELLED'
            )
        ),

    CONSTRAINT ck_collaboration_email_outbox_event_status
        CHECK (
            event_status IS NULL
            OR event_status IN (
                'SUBMITTED',
                'UNDER_REVIEW',
                'ACCEPTED',
                'REJECTED',
                'WITHDRAWN',
                'CANCELLED'
            )
        ),

    CONSTRAINT ck_collaboration_email_outbox_event_status_required
        CHECK (
            event_type NOT IN (
                'APPLICATION_STATUS_CHANGED',
                'APPLICATION_WITHDRAWN',
                'OPPORTUNITY_INVITATION_DECIDED',
                'OPPORTUNITY_INVITATION_CANCELLED'
            )
            OR event_status IS NOT NULL
        ),

    CONSTRAINT ck_collaboration_email_outbox_delivery_status
        CHECK (delivery_status IN ('PENDING', 'SENT', 'DEAD')),

    CONSTRAINT ck_collaboration_email_outbox_attempt_count
        CHECK (attempt_count >= 0 AND attempt_count <= 8),

    CONSTRAINT ck_collaboration_email_outbox_recipient_email
        CHECK (char_length(btrim(recipient_email)) BETWEEN 3 AND 320),

    CONSTRAINT ck_collaboration_email_outbox_recipient_username
        CHECK (char_length(btrim(recipient_username)) BETWEEN 1 AND 32),

    CONSTRAINT ck_collaboration_email_outbox_actor_username
        CHECK (char_length(btrim(actor_username)) BETWEEN 1 AND 32),

    CONSTRAINT ck_collaboration_email_outbox_title
        CHECK (char_length(btrim(opportunity_title)) BETWEEN 1 AND 180),

    CONSTRAINT ck_collaboration_email_outbox_role
        CHECK (char_length(btrim(opportunity_role_name)) BETWEEN 1 AND 100),

    CONSTRAINT ck_collaboration_email_outbox_event_reference
        CHECK (
            (event_type IN ('APPLICATION_RECEIVED', 'APPLICATION_STATUS_CHANGED', 'APPLICATION_WITHDRAWN')
                AND application_id IS NOT NULL AND invitation_id IS NULL)
            OR
            (event_type IN ('OPPORTUNITY_INVITATION_RECEIVED', 'OPPORTUNITY_INVITATION_DECIDED', 'OPPORTUNITY_INVITATION_CANCELLED')
                AND invitation_id IS NOT NULL AND application_id IS NULL)
        ),

    CONSTRAINT ck_collaboration_email_outbox_sent_at
        CHECK (
            (delivery_status = 'SENT' AND sent_at IS NOT NULL)
            OR (delivery_status <> 'SENT' AND sent_at IS NULL)
        )
);

CREATE INDEX idx_collaboration_email_outbox_due
    ON collaboration_email_outbox (next_attempt_at, created_at)
    WHERE delivery_status = 'PENDING';

CREATE INDEX idx_collaboration_email_outbox_terminal_created
    ON collaboration_email_outbox (created_at)
    WHERE delivery_status IN ('SENT', 'DEAD');

COMMENT ON TABLE opportunity_invitations IS
    'Private, recipient-scoped invitations to a role in an opportunity. Accepting an invitation consumes an opening under the same row-locking rules as application acceptance.';

COMMENT ON TABLE collaboration_email_outbox IS
    'Transactional outbox for application and invitation emails. SMTP is dispatched after commit with bounded retries; terminal records are purged after 90 days.';

COMMENT ON COLUMN collaboration_email_outbox.last_error IS
    'Sanitized failure class only. SMTP response details, credentials and message content are never retained.';

-- =========================================================
-- END OF V26
-- =========================================================
