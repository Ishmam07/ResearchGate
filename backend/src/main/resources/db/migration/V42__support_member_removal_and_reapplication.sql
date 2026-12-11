-- =========================================================
-- V42: RECRUITMENT MEMBER REMOVAL + REAPPLICATION HISTORY
-- =========================================================

-- Keep old applications as immutable history, but allow a new application
-- after the previous request has been rejected, withdrawn or the accepted
-- collaborator has been removed from the Project.
ALTER TABLE opportunity_applications
    DROP CONSTRAINT uq_opportunity_applications_opportunity_applicant,
    DROP CONSTRAINT ck_opportunity_applications_status;

ALTER TABLE opportunity_applications
    ADD CONSTRAINT ck_opportunity_applications_status
        CHECK (status IN (
            'SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'REMOVED'
        ));

CREATE UNIQUE INDEX uq_opportunity_applications_active_pair
    ON opportunity_applications (opportunity_id, applicant_user_id)
    WHERE status IN ('SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED');

-- Owner removal is a terminal historical transition, not a deletion.
ALTER TABLE opportunity_invitations
    DROP CONSTRAINT ck_opportunity_invitations_status;
ALTER TABLE opportunity_invitations
    ADD CONSTRAINT ck_opportunity_invitations_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'REMOVED'));

ALTER TABLE research_project_invitations
    DROP CONSTRAINT ck_project_invitation_status;
ALTER TABLE research_project_invitations
    ADD CONSTRAINT ck_project_invitation_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'REMOVED'));

COMMENT ON COLUMN opportunity_applications.status IS
    'REMOVED preserves an accepted application after the owner removes the collaborator; it does not block a later application.';

-- =========================================================
-- END OF V42
-- =========================================================
