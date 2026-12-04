-- =========================================================
-- V28: PROJECT-INITIATED RECRUITMENT
-- Research Gate · Phase 7 / Opportunity integration
--
-- Allows a project owner to publish one active campus recruitment
-- opportunity at a time for a private research project. Older
-- campaigns remain linked for history. The existing source_opportunity_id
-- on research_projects remains the separate recruitment-first path.
-- =========================================================

-- A project link must match the exact owner and selected affiliation.
ALTER TABLE research_projects
    ADD CONSTRAINT uq_research_projects_id_owner_affiliation
    UNIQUE (id, owner_user_id, owner_affiliation_id);

ALTER TABLE research_opportunities
    ADD COLUMN research_project_id UUID;

ALTER TABLE research_opportunities
    ADD CONSTRAINT fk_research_opportunities_project_owner_affiliation
    FOREIGN KEY (research_project_id, creator_user_id, creator_affiliation_id)
    REFERENCES research_projects (id, owner_user_id, owner_affiliation_id)
    ON DELETE RESTRICT;

CREATE INDEX idx_research_opportunities_project_created
    ON research_opportunities (research_project_id, created_at DESC)
    WHERE research_project_id IS NOT NULL;

-- A project may have multiple historical campaigns, but only one active
-- campaign (OPEN or PAUSED) at any moment. Drafts can coexist and be
-- published later after the active campaign closes.
CREATE UNIQUE INDEX uq_research_opportunities_one_active_per_project
    ON research_opportunities (research_project_id)
    WHERE research_project_id IS NOT NULL
      AND status IN ('OPEN', 'PAUSED');

COMMENT ON COLUMN research_opportunities.research_project_id IS
    'Optional private project whose owner is recruiting collaborators through this opportunity. Project details remain private.';
