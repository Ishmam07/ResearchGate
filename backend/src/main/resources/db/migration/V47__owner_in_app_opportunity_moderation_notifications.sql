-- V47: OWNER IN-APP NOTIFICATIONS FOR ADMIN OPPORTUNITY MODERATION
-- Moderation decisions intentionally do not create email-outbox entries.
-- Preserve the complete 1,000-character moderation reason in the owner notice.
ALTER TABLE in_app_notifications
    ALTER COLUMN body TYPE VARCHAR(1200);

ALTER TABLE in_app_notifications
    DROP CONSTRAINT ck_in_app_notifications_body;

ALTER TABLE in_app_notifications
    ADD CONSTRAINT ck_in_app_notifications_body CHECK (
        body = btrim(body) AND char_length(body) BETWEEN 1 AND 1200
    );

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
            'PROJECT_MEMBER_REMOVED',
            'OPPORTUNITY_MODERATION_HIDDEN',
            'OPPORTUNITY_MODERATION_RESTORED',
            'OPPORTUNITY_MODERATION_REMOVED'
        )
    );

COMMENT ON CONSTRAINT ck_in_app_notifications_type ON in_app_notifications IS
    'Supported in-app activity types, including owner-facing admin opportunity moderation notices. Moderation notices are in-app only.';
