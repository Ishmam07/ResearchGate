-- =========================================================
-- V29: PROJECT TEAM MEMBERSHIP & INVITATIONS
-- Research Gate · Phase 8.1
-- =========================================================

CREATE TABLE research_project_invitations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL,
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

    CONSTRAINT fk_project_invitation_project_owner
        FOREIGN KEY (project_id, inviter_user_id)
        REFERENCES research_projects (id, owner_user_id)
        ON DELETE RESTRICT,
    CONSTRAINT fk_project_invitation_invitee
        FOREIGN KEY (invitee_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_invitation_invitee_affiliation
        FOREIGN KEY (invitee_affiliation_id, invitee_user_id)
        REFERENCES affiliations (id, user_id) ON DELETE RESTRICT,
    CONSTRAINT uq_project_invitation_member_reference
        UNIQUE (id, project_id, invitee_user_id, invitee_affiliation_id),
    CONSTRAINT ck_project_invitation_not_self
        CHECK (inviter_user_id <> invitee_user_id),
    CONSTRAINT ck_project_invitation_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_project_invitation_message
        CHECK (invitation_message IS NULL OR char_length(btrim(invitation_message)) BETWEEN 1 AND 1500),
    CONSTRAINT ck_project_invitation_response_time
        CHECK ((status = 'PENDING' AND responded_at IS NULL)
            OR (status <> 'PENDING' AND responded_at IS NOT NULL)),
    CONSTRAINT ck_project_invitation_version
        CHECK (version >= 0)
);

CREATE UNIQUE INDEX uq_project_invitation_pending_recipient
    ON research_project_invitations (project_id, invitee_user_id)
    WHERE status = 'PENDING';

CREATE INDEX idx_project_invitation_inbox
    ON research_project_invitations (invitee_user_id, status, sent_at DESC, id DESC);

CREATE INDEX idx_project_invitation_project_status
    ON research_project_invitations (project_id, status, sent_at DESC, id DESC);

COMMENT ON TABLE research_project_invitations IS
    'Explicit, recipient-scoped invitations to join a private Research Project. Opportunity applications and invitations do not create Project membership.';

CREATE TABLE research_project_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL,
    member_user_id UUID NOT NULL,
    member_affiliation_id UUID NOT NULL,
    invitation_id UUID NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    removed_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_project_member_project
        FOREIGN KEY (project_id) REFERENCES research_projects(id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_member_user
        FOREIGN KEY (member_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_member_affiliation
        FOREIGN KEY (member_affiliation_id, member_user_id)
        REFERENCES affiliations (id, user_id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_member_accepted_invitation
        FOREIGN KEY (invitation_id, project_id, member_user_id, member_affiliation_id)
        REFERENCES research_project_invitations (
            id, project_id, invitee_user_id, invitee_affiliation_id
        )
        ON DELETE RESTRICT,
    CONSTRAINT ck_project_member_status
        CHECK (status IN ('ACTIVE', 'REMOVED')),
    CONSTRAINT ck_project_member_removal_time
        CHECK ((status = 'ACTIVE' AND removed_at IS NULL)
            OR (status = 'REMOVED' AND removed_at IS NOT NULL)),
    CONSTRAINT ck_project_member_version
        CHECK (version >= 0)
);

CREATE UNIQUE INDEX uq_project_member_one_active_user
    ON research_project_members (project_id, member_user_id)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_project_members_user_status
    ON research_project_members (member_user_id, status, joined_at DESC, id DESC);

CREATE INDEX idx_project_members_project_status
    ON research_project_members (project_id, status, joined_at ASC, id ASC);

COMMENT ON TABLE research_project_members IS
    'Historical Project membership. An ACTIVE row is created only when its linked Project invitation is accepted; removed rows are retained for audit/history.';

-- Extend the existing transactional collaboration email outbox for Project invitations.
ALTER TABLE collaboration_email_outbox
    ALTER COLUMN opportunity_id DROP NOT NULL,
    ALTER COLUMN opportunity_title DROP NOT NULL,
    ALTER COLUMN opportunity_role_name DROP NOT NULL;

ALTER TABLE collaboration_email_outbox
    ADD COLUMN project_id UUID,
    ADD COLUMN project_title VARCHAR(180);

ALTER TABLE collaboration_email_outbox
    ADD CONSTRAINT fk_collaboration_email_outbox_project
        FOREIGN KEY (project_id) REFERENCES research_projects(id) ON DELETE RESTRICT;

ALTER TABLE collaboration_email_outbox
    DROP CONSTRAINT ck_collaboration_email_outbox_event_type,
    DROP CONSTRAINT ck_collaboration_email_outbox_event_status_required,
    DROP CONSTRAINT ck_collaboration_email_outbox_title,
    DROP CONSTRAINT ck_collaboration_email_outbox_role,
    DROP CONSTRAINT ck_collaboration_email_outbox_event_reference;

ALTER TABLE collaboration_email_outbox
    ADD CONSTRAINT ck_collaboration_email_outbox_event_type
        CHECK (event_type IN (
            'APPLICATION_RECEIVED', 'APPLICATION_STATUS_CHANGED', 'APPLICATION_WITHDRAWN',
            'OPPORTUNITY_INVITATION_RECEIVED', 'OPPORTUNITY_INVITATION_DECIDED', 'OPPORTUNITY_INVITATION_CANCELLED',
            'PROJECT_INVITATION_RECEIVED', 'PROJECT_INVITATION_DECIDED', 'PROJECT_INVITATION_CANCELLED'
        )),
    ADD CONSTRAINT ck_collaboration_email_outbox_event_status_required
        CHECK (event_type NOT IN (
            'APPLICATION_STATUS_CHANGED', 'APPLICATION_WITHDRAWN',
            'OPPORTUNITY_INVITATION_DECIDED', 'OPPORTUNITY_INVITATION_CANCELLED',
            'PROJECT_INVITATION_DECIDED', 'PROJECT_INVITATION_CANCELLED'
        ) OR event_status IS NOT NULL),
    ADD CONSTRAINT ck_collaboration_email_outbox_opportunity_context
        CHECK (
            (event_type IN (
                'APPLICATION_RECEIVED', 'APPLICATION_STATUS_CHANGED', 'APPLICATION_WITHDRAWN',
                'OPPORTUNITY_INVITATION_RECEIVED', 'OPPORTUNITY_INVITATION_DECIDED', 'OPPORTUNITY_INVITATION_CANCELLED'
            ) AND opportunity_id IS NOT NULL
              AND opportunity_title IS NOT NULL AND char_length(btrim(opportunity_title)) BETWEEN 1 AND 180
              AND opportunity_role_name IS NOT NULL AND char_length(btrim(opportunity_role_name)) BETWEEN 1 AND 100
              AND project_id IS NULL AND project_title IS NULL)
            OR
            (event_type IN ('PROJECT_INVITATION_RECEIVED', 'PROJECT_INVITATION_DECIDED', 'PROJECT_INVITATION_CANCELLED')
              AND opportunity_id IS NULL AND opportunity_title IS NULL AND opportunity_role_name IS NULL
              AND project_id IS NOT NULL AND project_title IS NOT NULL
              AND char_length(btrim(project_title)) BETWEEN 1 AND 180)
        ),
    ADD CONSTRAINT ck_collaboration_email_outbox_event_reference
        CHECK (
            (event_type IN ('APPLICATION_RECEIVED', 'APPLICATION_STATUS_CHANGED', 'APPLICATION_WITHDRAWN')
                AND application_id IS NOT NULL AND invitation_id IS NULL)
            OR
            (event_type IN ('OPPORTUNITY_INVITATION_RECEIVED', 'OPPORTUNITY_INVITATION_DECIDED', 'OPPORTUNITY_INVITATION_CANCELLED')
                AND invitation_id IS NOT NULL AND application_id IS NULL)
            OR
            (event_type IN ('PROJECT_INVITATION_RECEIVED', 'PROJECT_INVITATION_DECIDED', 'PROJECT_INVITATION_CANCELLED')
                AND invitation_id IS NOT NULL AND application_id IS NULL)
        );

CREATE INDEX idx_collaboration_email_outbox_project
    ON collaboration_email_outbox (project_id, created_at DESC)
    WHERE project_id IS NOT NULL;

-- =========================================================
-- END OF V29
-- =========================================================
