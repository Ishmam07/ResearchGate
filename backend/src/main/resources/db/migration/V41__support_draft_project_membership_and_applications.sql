-- =========================================================
-- V41: DRAFT PROJECT MEMBERSHIP + APPLICATION-BASED MEMBERSHIP
-- Research Gate · Project/Opportunity unified workflow
--
-- Accepted recruitment requests may reserve Project membership before
-- publication. Such members can see the Project in Shared with you, but
-- workspace authorization continues to require ACTIVE membership.
-- =========================================================

-- A linked Opportunity application can now be the source of a Project member.
ALTER TABLE opportunity_applications
    ADD CONSTRAINT uq_opportunity_application_membership_reference
        UNIQUE (id, opportunity_id, applicant_user_id, opportunity_role_id);

ALTER TABLE research_project_members
    ADD COLUMN application_id UUID,
    ADD COLUMN opportunity_role_id UUID;

ALTER TABLE research_project_members
    ADD CONSTRAINT fk_project_member_accepted_application
        FOREIGN KEY (application_id, opportunity_id, member_user_id, opportunity_role_id)
        REFERENCES opportunity_applications (
            id, opportunity_id, applicant_user_id, opportunity_role_id
        )
        ON DELETE RESTRICT;

ALTER TABLE research_project_members
    ADD CONSTRAINT fk_project_member_opportunity_role
        FOREIGN KEY (opportunity_role_id, opportunity_id)
        REFERENCES opportunity_roles (id, opportunity_id)
        ON DELETE RESTRICT;

-- Existing V40 Opportunity-invitation memberships already have an immutable
-- role on their invitation. Backfill it before enforcing the new role/source
-- invariant so existing team history remains valid.
UPDATE research_project_members member
SET opportunity_role_id = invitation.opportunity_role_id
FROM opportunity_invitations invitation
WHERE member.opportunity_invitation_id = invitation.id
  AND member.opportunity_id = invitation.opportunity_id
  AND member.opportunity_role_id IS NULL;

-- Include the invitation's original role in the composite membership FK.
ALTER TABLE opportunity_invitations
    ADD CONSTRAINT uq_opportunity_invitation_membership_role
        UNIQUE (id, opportunity_id, invitee_user_id, opportunity_role_id);

ALTER TABLE research_project_members
    DROP CONSTRAINT fk_project_member_accepted_opportunity_invitation,
    ADD CONSTRAINT fk_project_member_accepted_opportunity_invitation
        FOREIGN KEY (opportunity_invitation_id, opportunity_id, member_user_id, opportunity_role_id)
        REFERENCES opportunity_invitations (
            id, opportunity_id, invitee_user_id, opportunity_role_id
        )
        ON DELETE RESTRICT;

ALTER TABLE research_project_members
    ADD CONSTRAINT uq_project_member_application
        UNIQUE (application_id);

-- Keep the historical direct Project-invitation and Opportunity-invitation
-- sources, while allowing an accepted application to create membership.
ALTER TABLE research_project_members
    DROP CONSTRAINT ck_project_member_invitation_source;

ALTER TABLE research_project_members
    ADD CONSTRAINT ck_project_member_invitation_source
        CHECK (
            -- Direct Project membership, not yet assigned through recruitment.
            (invitation_id IS NOT NULL
                AND opportunity_id IS NULL
                AND opportunity_role_id IS NULL
                AND opportunity_invitation_id IS NULL
                AND application_id IS NULL)
            OR
            -- A recruitment role can also be assigned to a member who first
            -- joined through a direct Project invitation. The source records
            -- remain independently preserved.
            (opportunity_id IS NOT NULL
                AND opportunity_role_id IS NOT NULL
                AND ((opportunity_invitation_id IS NOT NULL AND application_id IS NULL)
                    OR (opportunity_invitation_id IS NULL AND application_id IS NOT NULL)))
        );

-- An accepted request during Project DRAFT creates a limited, non-workspace
-- membership. It is promoted when the owner activates/publishes the Project.
ALTER TABLE research_project_members
    DROP CONSTRAINT ck_project_member_status,
    DROP CONSTRAINT ck_project_member_removal_time;

ALTER TABLE research_project_members
    ADD CONSTRAINT ck_project_member_status
        CHECK (status IN ('ACTIVE', 'WAITING_FOR_PUBLISH', 'REMOVED')),
    ADD CONSTRAINT ck_project_member_removal_time
        CHECK (
            (status IN ('ACTIVE', 'WAITING_FOR_PUBLISH') AND removed_at IS NULL)
            OR (status = 'REMOVED' AND removed_at IS NOT NULL)
        );

-- Prevent duplicate current memberships regardless of whether they are
-- already active or waiting for the owner to publish the Project.
DROP INDEX uq_project_member_one_active_user;
CREATE UNIQUE INDEX uq_project_member_one_current_user
    ON research_project_members (project_id, member_user_id)
    WHERE status IN ('ACTIVE', 'WAITING_FOR_PUBLISH');

CREATE INDEX idx_project_members_waiting_for_publish
    ON research_project_members (project_id, joined_at ASC, id ASC)
    WHERE status = 'WAITING_FOR_PUBLISH';

-- Backfill legacy accepted recruitment records for Projects that already
-- existed before V41. Existing REMOVED memberships are deliberately retained
-- as history and are never recreated by this migration.
CREATE TEMPORARY TABLE tmp_project_recruitment_membership_backfill
ON COMMIT DROP AS
WITH accepted_sources AS (
    SELECT
        opportunity.research_project_id AS project_id,
        invitation.opportunity_id,
        invitation.invitee_user_id AS member_user_id,
        invitation.invitee_affiliation_id AS member_affiliation_id,
        invitation.opportunity_role_id,
        invitation.id AS opportunity_invitation_id,
        NULL::UUID AS application_id,
        COALESCE(invitation.responded_at, invitation.sent_at) AS accepted_at,
        1 AS source_priority
    FROM opportunity_invitations invitation
    JOIN research_opportunities opportunity
      ON opportunity.id = invitation.opportunity_id
    JOIN research_projects project
      ON project.id = opportunity.research_project_id
    WHERE invitation.status = 'ACCEPTED'
      AND project.status IN ('DRAFT', 'ACTIVE')
      -- Do not resurrect a historical membership whose owner-removal happened
      -- after this invitation was accepted. A later accepted request can still
      -- create a fresh membership because its accepted_at is after removed_at.
      AND NOT EXISTS (
          SELECT 1
          FROM research_project_members removed_member
          WHERE removed_member.project_id = opportunity.research_project_id
            AND removed_member.member_user_id = invitation.invitee_user_id
            AND removed_member.status = 'REMOVED'
            AND removed_member.removed_at >= COALESCE(invitation.responded_at, invitation.sent_at)
      )

    UNION ALL

    SELECT
        opportunity.research_project_id AS project_id,
        application.opportunity_id,
        application.applicant_user_id AS member_user_id,
        application.applicant_affiliation_id AS member_affiliation_id,
        application.opportunity_role_id,
        NULL::UUID AS opportunity_invitation_id,
        application.id AS application_id,
        COALESCE(application.reviewed_at, application.submitted_at) AS accepted_at,
        2 AS source_priority
    FROM opportunity_applications application
    JOIN research_opportunities opportunity
      ON opportunity.id = application.opportunity_id
    JOIN research_projects project
      ON project.id = opportunity.research_project_id
    WHERE application.status = 'ACCEPTED'
      AND project.status IN ('DRAFT', 'ACTIVE')
      AND NOT EXISTS (
          SELECT 1
          FROM research_project_members removed_member
          WHERE removed_member.project_id = opportunity.research_project_id
            AND removed_member.member_user_id = application.applicant_user_id
            AND removed_member.status = 'REMOVED'
            AND removed_member.removed_at >= COALESCE(application.reviewed_at, application.submitted_at)
      )
), chosen_source AS (
    SELECT DISTINCT ON (project_id, member_user_id)
        project_id, opportunity_id, member_user_id, member_affiliation_id,
        opportunity_role_id, opportunity_invitation_id, application_id, accepted_at
    FROM accepted_sources
    ORDER BY project_id, member_user_id, accepted_at ASC, source_priority ASC,
             COALESCE(opportunity_invitation_id, application_id) ASC
)
SELECT * FROM chosen_source;

-- If a collaborator originally joined through a direct Project invitation,
-- retain that invitation while attaching the earliest accepted recruitment
-- record and its role to the same membership row.
UPDATE research_project_members member
SET opportunity_id = source.opportunity_id,
    opportunity_role_id = source.opportunity_role_id,
    opportunity_invitation_id = source.opportunity_invitation_id,
    application_id = source.application_id
FROM tmp_project_recruitment_membership_backfill source
WHERE member.project_id = source.project_id
  AND member.member_user_id = source.member_user_id
  AND member.status IN ('ACTIVE', 'WAITING_FOR_PUBLISH')
  AND member.invitation_id IS NOT NULL
  AND member.opportunity_id IS NULL;

-- Accepted Applications and Opportunity invitations that have no historical
-- membership become current collaborators. Draft Projects grant preview only.
INSERT INTO research_project_members (
    id, project_id, member_user_id, member_affiliation_id, invitation_id,
    opportunity_id, opportunity_invitation_id, application_id, opportunity_role_id,
    status, joined_at, removed_at, version, created_at, updated_at
)
SELECT
    gen_random_uuid(), source.project_id, source.member_user_id,
    source.member_affiliation_id, NULL,
    source.opportunity_id, source.opportunity_invitation_id,
    source.application_id, source.opportunity_role_id,
    CASE WHEN project.status = 'DRAFT' THEN 'WAITING_FOR_PUBLISH' ELSE 'ACTIVE' END,
    source.accepted_at, NULL, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM tmp_project_recruitment_membership_backfill source
JOIN research_projects project ON project.id = source.project_id
WHERE NOT EXISTS (
    SELECT 1
    FROM research_project_members existing
    WHERE existing.project_id = source.project_id
      AND existing.member_user_id = source.member_user_id
      AND existing.status IN ('ACTIVE', 'WAITING_FOR_PUBLISH')
);

COMMENT ON COLUMN research_project_members.application_id IS
    'Accepted application that created or assigned this membership; may coexist with a prior direct Project invitation.';

COMMENT ON COLUMN research_project_members.opportunity_role_id IS
    'Recruitment role assigned to this Project member through an accepted Application or Opportunity invitation.';

COMMENT ON COLUMN research_project_members.status IS
    'WAITING_FOR_PUBLISH grants Shared with you preview only; ACTIVE grants full workspace access; REMOVED preserves membership history.';

-- =========================================================
-- END OF V41
-- =========================================================
