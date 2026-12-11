-- =========================================================
-- V43: AUDIT THE REMOVED STATE FOR RECRUITMENT AND MEMBERSHIP
-- =========================================================
-- V42 introduced REMOVED as a historical terminal state for accepted
-- applications and invitations. Keep the append-only audit ledger aligned
-- with those source-state constraints so a member-removal transaction can
-- commit its state changes and audit events atomically.

ALTER TABLE collaboration_request_audit_events
    DROP CONSTRAINT ck_collaboration_request_audit_status_values;

ALTER TABLE collaboration_request_audit_events
    ADD CONSTRAINT ck_collaboration_request_audit_status_values
        CHECK (
            (
                opportunity_application_id IS NOT NULL
                AND to_status IN (
                    'SUBMITTED',
                    'UNDER_REVIEW',
                    'ACCEPTED',
                    'REJECTED',
                    'WITHDRAWN',
                    'REMOVED'
                )
                AND (
                    from_status IS NULL
                    OR from_status IN (
                        'SUBMITTED',
                        'UNDER_REVIEW',
                        'ACCEPTED',
                        'REJECTED',
                        'WITHDRAWN',
                        'REMOVED'
                    )
                )
                AND (from_status IS NOT NULL OR to_status = 'SUBMITTED')
            )
            OR
            (
                opportunity_invitation_id IS NOT NULL
                AND to_status IN (
                    'PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'REMOVED'
                )
                AND (
                    from_status IS NULL
                    OR from_status IN (
                        'PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'REMOVED'
                    )
                )
                AND (from_status IS NOT NULL OR to_status = 'PENDING')
            )
            OR
            (
                research_project_invitation_id IS NOT NULL
                AND to_status IN (
                    'PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'REMOVED'
                )
                AND (
                    from_status IS NULL
                    OR from_status IN (
                        'PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'REMOVED'
                    )
                )
                AND (from_status IS NOT NULL OR to_status = 'PENDING')
            )
        );

COMMENT ON CONSTRAINT ck_collaboration_request_audit_status_values
    ON collaboration_request_audit_events IS
    'Allows append-only audit transitions into REMOVED when an owner removes a collaborator; prior events remain unchanged.';

-- =========================================================
-- END OF V43
-- =========================================================
