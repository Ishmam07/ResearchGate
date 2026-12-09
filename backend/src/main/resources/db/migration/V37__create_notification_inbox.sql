-- =========================================================
-- V37: IN-APP NOTIFICATION INBOX
-- =========================================================

CREATE TABLE in_app_notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_user_id UUID NOT NULL,
    actor_user_id UUID,
    notification_type VARCHAR(50) NOT NULL,
    title VARCHAR(160) NOT NULL,
    body VARCHAR(500) NOT NULL,
    resource_type VARCHAR(40),
    resource_id UUID,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_in_app_notifications_recipient
        FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_in_app_notifications_actor
        FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT ck_in_app_notifications_type CHECK (
        notification_type IN (
            'APPLICATION_SUBMITTED',
            'APPLICATION_STATUS_CHANGED',
            'NEW_MESSAGE',
            'OPPORTUNITY_INVITATION_RECEIVED',
            'OPPORTUNITY_INVITATION_DECIDED',
            'OPPORTUNITY_INVITATION_CANCELLED',
            'PROJECT_INVITATION_RECEIVED',
            'PROJECT_INVITATION_DECIDED',
            'PROJECT_INVITATION_CANCELLED',
            'PROJECT_MILESTONE_CREATED',
            'PROJECT_MILESTONE_UPDATED'
        )
    ),
    CONSTRAINT ck_in_app_notifications_title CHECK (
        title = btrim(title) AND char_length(title) BETWEEN 1 AND 160
    ),
    CONSTRAINT ck_in_app_notifications_body CHECK (
        body = btrim(body) AND char_length(body) BETWEEN 1 AND 500
    )
);

CREATE INDEX idx_in_app_notifications_recipient_recent
    ON in_app_notifications(recipient_user_id, created_at DESC, id DESC);
CREATE INDEX idx_in_app_notifications_unread
    ON in_app_notifications(recipient_user_id, created_at DESC)
    WHERE read_at IS NULL;

COMMENT ON TABLE in_app_notifications IS
    'Persistent in-app notifications, separate from transactional email outbox delivery.';
