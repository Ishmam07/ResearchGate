-- V30: Extend transactional outbox for Phase 8.2-8.5 team updates.
ALTER TABLE collaboration_email_outbox
    ADD COLUMN related_record_type VARCHAR(32),
    ADD COLUMN related_record_id UUID,
    ADD COLUMN related_record_title VARCHAR(180),
    ADD COLUMN notification_detail VARCHAR(500);

ALTER TABLE collaboration_email_outbox
    DROP CONSTRAINT ck_collaboration_email_outbox_event_type,
    DROP CONSTRAINT ck_collaboration_email_outbox_event_status,
    DROP CONSTRAINT ck_collaboration_email_outbox_event_status_required,
    DROP CONSTRAINT ck_collaboration_email_outbox_opportunity_context,
    DROP CONSTRAINT ck_collaboration_email_outbox_event_reference;

ALTER TABLE collaboration_email_outbox
    ADD CONSTRAINT ck_collaboration_email_outbox_event_type CHECK (event_type IN (
        'APPLICATION_RECEIVED','APPLICATION_STATUS_CHANGED','APPLICATION_WITHDRAWN',
        'OPPORTUNITY_INVITATION_RECEIVED','OPPORTUNITY_INVITATION_DECIDED','OPPORTUNITY_INVITATION_CANCELLED',
        'PROJECT_INVITATION_RECEIVED','PROJECT_INVITATION_DECIDED','PROJECT_INVITATION_CANCELLED',
        'PROJECT_RESPONSIBILITY_ASSIGNED','PROJECT_RESPONSIBILITY_UPDATED','PROJECT_RESPONSIBILITY_DECIDED','PROJECT_RESPONSIBILITY_REASSIGNED',
        'PROJECT_RESPONSIBILITY_STATUS_CHANGED','PROJECT_RESPONSIBILITY_CANCELLED',
        'PROJECT_TASK_ASSIGNED','PROJECT_TASK_UPDATED','PROJECT_TASK_REASSIGNED','PROJECT_TASK_STATUS_CHANGED','PROJECT_TASK_CANCELLED',
        'PROJECT_CONTRIBUTION_SUBMITTED','PROJECT_CONTRIBUTION_UPDATED','PROJECT_CONTRIBUTION_REVIEWED','PROJECT_CONTRIBUTION_DISPUTED','PROJECT_CONTRIBUTION_DISPUTE_RESOLVED',
        'PROJECT_AGREEMENT_PUBLISHED','PROJECT_AGREEMENT_ACKNOWLEDGED','PROJECT_AGREEMENT_CHANGE_REQUESTED',
        'PROJECT_MEMBER_REMOVED'
    )),
    ADD CONSTRAINT ck_collaboration_email_outbox_event_status CHECK (
        event_status IS NULL OR event_status IN (
            'SUBMITTED','UNDER_REVIEW','ACCEPTED','REJECTED','WITHDRAWN','CANCELLED',
            'ASSIGNED','DECLINED','IN_PROGRESS','UPDATED','COMPLETED','TODO','BLOCKED','ACKNOWLEDGED',
            'DISPUTED','REASSIGNED','PUBLISHED','CHANGES_REQUESTED','SUPERSEDED','REMOVED'
        )
    ),
    ADD CONSTRAINT ck_collaboration_email_outbox_event_status_required CHECK (
        event_type NOT IN (
            'APPLICATION_STATUS_CHANGED','APPLICATION_WITHDRAWN',
            'OPPORTUNITY_INVITATION_DECIDED','OPPORTUNITY_INVITATION_CANCELLED',
            'PROJECT_INVITATION_DECIDED','PROJECT_INVITATION_CANCELLED',
            'PROJECT_RESPONSIBILITY_ASSIGNED','PROJECT_RESPONSIBILITY_UPDATED','PROJECT_RESPONSIBILITY_DECIDED','PROJECT_RESPONSIBILITY_REASSIGNED',
            'PROJECT_RESPONSIBILITY_STATUS_CHANGED','PROJECT_RESPONSIBILITY_CANCELLED',
            'PROJECT_TASK_ASSIGNED','PROJECT_TASK_UPDATED','PROJECT_TASK_REASSIGNED','PROJECT_TASK_STATUS_CHANGED','PROJECT_TASK_CANCELLED',
            'PROJECT_CONTRIBUTION_SUBMITTED','PROJECT_CONTRIBUTION_UPDATED','PROJECT_CONTRIBUTION_REVIEWED','PROJECT_CONTRIBUTION_DISPUTED','PROJECT_CONTRIBUTION_DISPUTE_RESOLVED',
            'PROJECT_AGREEMENT_PUBLISHED','PROJECT_AGREEMENT_ACKNOWLEDGED','PROJECT_AGREEMENT_CHANGE_REQUESTED',
        'PROJECT_MEMBER_REMOVED'
        ) OR event_status IS NOT NULL
    ),
    ADD CONSTRAINT ck_collaboration_email_outbox_opportunity_context CHECK (
        (event_type IN ('APPLICATION_RECEIVED','APPLICATION_STATUS_CHANGED','APPLICATION_WITHDRAWN',
                        'OPPORTUNITY_INVITATION_RECEIVED','OPPORTUNITY_INVITATION_DECIDED','OPPORTUNITY_INVITATION_CANCELLED')
            AND opportunity_id IS NOT NULL AND opportunity_title IS NOT NULL
            AND char_length(btrim(opportunity_title)) BETWEEN 1 AND 180
            AND opportunity_role_name IS NOT NULL AND char_length(btrim(opportunity_role_name)) BETWEEN 1 AND 100
            AND project_id IS NULL AND project_title IS NULL AND related_record_id IS NULL AND related_record_type IS NULL)
        OR
        (event_type IN ('PROJECT_INVITATION_RECEIVED','PROJECT_INVITATION_DECIDED','PROJECT_INVITATION_CANCELLED')
            AND opportunity_id IS NULL AND opportunity_title IS NULL AND opportunity_role_name IS NULL
            AND project_id IS NOT NULL AND project_title IS NOT NULL
            AND char_length(btrim(project_title)) BETWEEN 1 AND 180
            AND related_record_id IS NULL AND related_record_type IS NULL)
        OR
        (event_type LIKE 'PROJECT_%' AND event_type NOT IN ('PROJECT_INVITATION_RECEIVED','PROJECT_INVITATION_DECIDED','PROJECT_INVITATION_CANCELLED')
            AND opportunity_id IS NULL AND opportunity_title IS NULL AND opportunity_role_name IS NULL
            AND application_id IS NULL AND invitation_id IS NULL
            AND project_id IS NOT NULL AND project_title IS NOT NULL
            AND char_length(btrim(project_title)) BETWEEN 1 AND 180
            AND related_record_id IS NOT NULL AND related_record_type IS NOT NULL
            AND char_length(btrim(related_record_type)) BETWEEN 1 AND 32
            AND related_record_title IS NOT NULL AND char_length(btrim(related_record_title)) BETWEEN 1 AND 180)
    ),
    ADD CONSTRAINT ck_collaboration_email_outbox_event_reference CHECK (
        (event_type IN ('APPLICATION_RECEIVED','APPLICATION_STATUS_CHANGED','APPLICATION_WITHDRAWN')
            AND application_id IS NOT NULL AND invitation_id IS NULL)
        OR (event_type IN ('OPPORTUNITY_INVITATION_RECEIVED','OPPORTUNITY_INVITATION_DECIDED','OPPORTUNITY_INVITATION_CANCELLED')
            AND invitation_id IS NOT NULL AND application_id IS NULL)
        OR (event_type IN ('PROJECT_INVITATION_RECEIVED','PROJECT_INVITATION_DECIDED','PROJECT_INVITATION_CANCELLED')
            AND invitation_id IS NOT NULL AND application_id IS NULL)
        OR (event_type LIKE 'PROJECT_%' AND event_type NOT IN ('PROJECT_INVITATION_RECEIVED','PROJECT_INVITATION_DECIDED','PROJECT_INVITATION_CANCELLED')
            AND invitation_id IS NULL AND application_id IS NULL)
    );

CREATE INDEX idx_collaboration_email_outbox_related
    ON collaboration_email_outbox (related_record_type, related_record_id)
    WHERE related_record_id IS NOT NULL;
