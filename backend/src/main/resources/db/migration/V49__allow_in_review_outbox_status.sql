-- V49: Permit the task review workflow status in collaboration notifications.
-- Preserve every status allowed by V30 and add the new task status IN_REVIEW.

ALTER TABLE collaboration_email_outbox
    DROP CONSTRAINT ck_collaboration_email_outbox_event_status;

ALTER TABLE collaboration_email_outbox
    ADD CONSTRAINT ck_collaboration_email_outbox_event_status
    CHECK (
        event_status IS NULL
        OR event_status IN (
            'SUBMITTED',
            'UNDER_REVIEW',
            'ACCEPTED',
            'REJECTED',
            'WITHDRAWN',
            'CANCELLED',
            'ASSIGNED',
            'DECLINED',
            'IN_PROGRESS',
            'UPDATED',
            'COMPLETED',
            'TODO',
            'BLOCKED',
            'ACKNOWLEDGED',
            'DISPUTED',
            'REASSIGNED',
            'PUBLISHED',
            'CHANGES_REQUESTED',
            'SUPERSEDED',
            'REMOVED',
            'IN_REVIEW'
        )
    );
