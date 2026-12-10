-- =========================================================
-- V40: OPPORTUNITY-BASED PROJECT MEMBERSHIP
-- Research Gate · Phase 8 recruitment workflow
--
-- A researcher who accepts an invitation for a role in an Opportunity
-- linked to a Project joins that Project's team in the same transaction.
-- Direct Project invitations remain a separate path for later collaborators.
-- =========================================================

-- Composite references let the database verify that the membership's
-- Project, Opportunity, invitee and verified affiliation all match.
ALTER TABLE research_opportunities
    ADD CONSTRAINT uq_research_opportunities_id_project
        UNIQUE (id, research_project_id);

ALTER TABLE opportunity_invitations
    ADD CONSTRAINT uq_opportunity_invitation_membership_reference
        UNIQUE (id, opportunity_id, invitee_user_id, invitee_affiliation_id);

ALTER TABLE research_project_members
    ALTER COLUMN invitation_id DROP NOT NULL;

ALTER TABLE research_project_members
    ADD COLUMN opportunity_id UUID,
    ADD COLUMN opportunity_invitation_id UUID;

ALTER TABLE research_project_members
    ADD CONSTRAINT fk_project_member_opportunity_project
        FOREIGN KEY (opportunity_id, project_id)
        REFERENCES research_opportunities (id, research_project_id)
        ON DELETE RESTRICT,
    ADD CONSTRAINT fk_project_member_accepted_opportunity_invitation
        FOREIGN KEY (opportunity_invitation_id, opportunity_id, member_user_id, member_affiliation_id)
        REFERENCES opportunity_invitations (id, opportunity_id, invitee_user_id, invitee_affiliation_id)
        ON DELETE RESTRICT,
    ADD CONSTRAINT ck_project_member_invitation_source
        CHECK (
            (invitation_id IS NOT NULL
                AND opportunity_id IS NULL
                AND opportunity_invitation_id IS NULL)
            OR
            (invitation_id IS NULL
                AND opportunity_id IS NOT NULL
                AND opportunity_invitation_id IS NOT NULL)
        ),
    ADD CONSTRAINT uq_project_member_opportunity_invitation
        UNIQUE (opportunity_invitation_id);

CREATE INDEX idx_project_members_opportunity
    ON research_project_members (opportunity_id, joined_at ASC, id ASC)
    WHERE opportunity_id IS NOT NULL;

COMMENT ON TABLE research_project_invitations IS
    'Explicit invitations for adding additional collaborators directly from a private Project Workspace. Opportunity invitations are a separate recruitment path.';
COMMENT ON TABLE research_project_members IS
    'Historical Project membership created either from a direct Project invitation or from acceptance of an invitation to a Project-linked Opportunity.';
COMMENT ON COLUMN research_project_members.invitation_id IS
    'Direct Project invitation that produced this membership; NULL when membership came from an accepted invitation to a Project-linked Opportunity.';
COMMENT ON COLUMN research_project_members.opportunity_invitation_id IS
    'Accepted Opportunity invitation that produced this membership; NULL for direct Project invitations.';

-- =========================================================
-- END OF V40
-- =========================================================
