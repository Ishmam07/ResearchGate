-- Expand the original V37 notification constraint as collaboration events
-- gained in-app delivery. Existing rows and unread/read state are preserved.
ALTER TABLE in_app_notifications
    DROP CONSTRAINT ck_in_app_notifications_type;

ALTER TABLE in_app_notifications
    ADD CONSTRAINT ck_in_app_notifications_type CHECK (
        notification_type IN (
        'APPLICATION_SUBMITTED',
        'APPLICATION_STATUS_CHANGED',
        'APPLICATION_WITHDRAWN',
        'NEW_MESSAGE',
        'OPPORTUNITY_INVITATION_RECEIVED',
        'OPPORTUNITY_INVITATION_DECIDED',
        'OPPORTUNITY_INVITATION_CANCELLED',
        'PROJECT_INVITATION_RECEIVED',
        'PROJECT_INVITATION_DECIDED',
        'PROJECT_INVITATION_CANCELLED',
        'PROJECT_MILESTONE_CREATED',
        'PROJECT_MILESTONE_UPDATED',
        'AFFILIATION_VERIFICATION_DECIDED',
        'PROJECT_RESPONSIBILITY_ASSIGNED',
        'PROJECT_RESPONSIBILITY_UPDATED',
        'PROJECT_RESPONSIBILITY_DECIDED',
        'PROJECT_RESPONSIBILITY_REASSIGNED',
        'PROJECT_RESPONSIBILITY_STATUS_CHANGED',
        'PROJECT_RESPONSIBILITY_CANCELLED',
        'PROJECT_TASK_ASSIGNED',
        'PROJECT_TASK_UPDATED',
        'PROJECT_TASK_REASSIGNED',
        'PROJECT_TASK_STATUS_CHANGED',
        'PROJECT_TASK_CANCELLED',
        'PROJECT_CONTRIBUTION_SUBMITTED',
        'PROJECT_CONTRIBUTION_UPDATED',
        'PROJECT_CONTRIBUTION_REVIEWED',
        'PROJECT_CONTRIBUTION_DISPUTED',
        'PROJECT_CONTRIBUTION_DISPUTE_RESOLVED',
        'PROJECT_AGREEMENT_PUBLISHED',
        'PROJECT_AGREEMENT_ACKNOWLEDGED',
        'PROJECT_AGREEMENT_CHANGE_REQUESTED',
        'PROJECT_MEMBER_REMOVED'
        )
    );

COMMENT ON CONSTRAINT ck_in_app_notifications_type ON in_app_notifications IS
    'Supported in-app activity types; email-worthy events also have a transactional email outbox entry.';
