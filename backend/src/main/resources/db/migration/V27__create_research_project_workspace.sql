
-- =========================================================
-- V27: RESEARCH PROJECT WORKSPACE FOUNDATION
-- Research Gate · Phase 7
--
-- Establishes:
-- 1. Persistent research projects.
-- 2. Project ownership and exact affiliation integrity.
-- 3. Optional one-to-one source opportunity relationship.
-- 4. Owner-managed project milestones.
--
-- Project membership, task assignment and contribution records
-- are intentionally deferred to Phase 8.
-- =========================================================


-- =========================================================
-- 1. OPPORTUNITY OWNERSHIP + AFFILIATION INTEGRITY
-- =========================================================

-- Allows a project created from an opportunity to reference
-- the exact creator and the exact affiliation used by that
-- original opportunity.

ALTER TABLE research_opportunities
    ADD CONSTRAINT uq_research_opportunities_id_creator_affiliation
    UNIQUE (
        id,
        creator_user_id,
        creator_affiliation_id
    );


-- =========================================================
-- 2. RESEARCH PROJECTS
-- =========================================================

CREATE TABLE research_projects (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- The authenticated Student or Faculty account
    -- that owns this private workspace.

    owner_user_id UUID NOT NULL,

    -- Must belong to the exact project owner.

    owner_affiliation_id UUID NOT NULL,

    -- Optional origin.
    -- NULL means this project was created independently.

    source_opportunity_id UUID,

    title VARCHAR(180) NOT NULL,

    research_goal TEXT,

    research_area VARCHAR(150),

    -- Research lifecycle stage, separate from project status.

    project_stage VARCHAR(30)
        NOT NULL DEFAULT 'IDEA',

    -- Independent project execution lifecycle.

    status VARCHAR(20)
        NOT NULL DEFAULT 'DRAFT',

    target_start_date DATE,

    target_end_date DATE,

    activated_at TIMESTAMPTZ,

    completed_at TIMESTAMPTZ,

    cancelled_at TIMESTAMPTZ,

    archived_at TIMESTAMPTZ,

    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,


    -- -----------------------------------------------
    -- Ownership constraints
    -- -----------------------------------------------

    CONSTRAINT fk_research_projects_owner
        FOREIGN KEY (owner_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,


    -- Database guarantees that the selected affiliation
    -- belongs to the exact project owner.

    CONSTRAINT fk_research_projects_owner_affiliation
        FOREIGN KEY (
            owner_affiliation_id,
            owner_user_id
        )
        REFERENCES affiliations (
            id,
            user_id
        )
        ON DELETE RESTRICT,


    -- If created from an opportunity:
    -- project owner and affiliation must exactly match
    -- that opportunity's creator and creator affiliation.

    CONSTRAINT fk_research_projects_source_opportunity
        FOREIGN KEY (
            source_opportunity_id,
            owner_user_id,
            owner_affiliation_id
        )
        REFERENCES research_opportunities (
            id,
            creator_user_id,
            creator_affiliation_id
        )
        ON DELETE RESTRICT,


    -- -----------------------------------------------
    -- Future relationship support
    -- -----------------------------------------------

    CONSTRAINT uq_research_projects_id_owner
        UNIQUE (id, owner_user_id),


    -- -----------------------------------------------
    -- Field validation
    -- -----------------------------------------------

    CONSTRAINT ck_research_projects_title
        CHECK (
            title = btrim(title)
            AND char_length(title) BETWEEN 5 AND 180
        ),


    CONSTRAINT ck_research_projects_research_goal
        CHECK (
            research_goal IS NULL
            OR (
                research_goal = btrim(research_goal)
                AND char_length(research_goal)
                    BETWEEN 1 AND 5000
            )
        ),


    CONSTRAINT ck_research_projects_research_area
        CHECK (
            research_area IS NULL
            OR (
                research_area = btrim(research_area)
                AND char_length(research_area)
                    BETWEEN 2 AND 150
            )
        ),


    CONSTRAINT ck_research_projects_stage
        CHECK (
            project_stage IN (
                'IDEA',
                'PLANNING',
                'LITERATURE_REVIEW',
                'DATA_COLLECTION',
                'EXPERIMENTATION',
                'ANALYSIS',
                'WRITING',
                'OTHER'
            )
        ),


    CONSTRAINT ck_research_projects_status
        CHECK (
            status IN (
                'DRAFT',
                'ACTIVE',
                'ON_HOLD',
                'COMPLETED',
                'CANCELLED',
                'ARCHIVED'
            )
        ),


    CONSTRAINT ck_research_projects_dates
        CHECK (
            target_start_date IS NULL
            OR target_end_date IS NULL
            OR target_end_date >= target_start_date
        ),


    -- ACTIVE, ON_HOLD and COMPLETED projects
    -- must have an activation timestamp.

    CONSTRAINT ck_research_projects_activation
        CHECK (
            status NOT IN (
                'ACTIVE',
                'ON_HOLD',
                'COMPLETED'
            )
            OR activated_at IS NOT NULL
        ),


    CONSTRAINT ck_research_projects_completion
        CHECK (
            (
                status <> 'COMPLETED'
                OR completed_at IS NOT NULL
            )
            AND (
                completed_at IS NULL
                OR (
                    activated_at IS NOT NULL
                    AND status IN ('COMPLETED', 'ARCHIVED')
                )
            )
        ),


    CONSTRAINT ck_research_projects_cancellation
        CHECK (
            (
                status <> 'CANCELLED'
                OR cancelled_at IS NOT NULL
            )
            AND (
                cancelled_at IS NULL
                OR status IN ('CANCELLED', 'ARCHIVED')
            )
        ),


    CONSTRAINT ck_research_projects_archive
        CHECK (
            (
                status = 'ARCHIVED'
                AND archived_at IS NOT NULL
                AND (
                    completed_at IS NOT NULL
                    OR cancelled_at IS NOT NULL
                )
            )
            OR (
                status <> 'ARCHIVED'
                AND archived_at IS NULL
            )
        ),


    CONSTRAINT ck_research_projects_terminal_exclusivity
        CHECK (
            NOT (
                completed_at IS NOT NULL
                AND cancelled_at IS NOT NULL
            )
        ),


    CONSTRAINT ck_research_projects_version
        CHECK (version >= 0)
);


-- =========================================================
-- 3. PROJECT INDEXES
-- =========================================================

-- Owner's project list, ordered by recent updates.

CREATE INDEX idx_research_projects_owner_updated
    ON research_projects (
        owner_user_id,
        updated_at DESC,
        id DESC
    );


-- Owner's project filtering by lifecycle status.

CREATE INDEX idx_research_projects_owner_status
    ON research_projects (
        owner_user_id,
        status,
        updated_at DESC,
        id DESC
    );


-- One source opportunity can create at most one project.

CREATE UNIQUE INDEX uq_research_projects_source_opportunity
    ON research_projects (source_opportunity_id)
    WHERE source_opportunity_id IS NOT NULL;


-- =========================================================
-- 4. PROJECT MILESTONES
-- =========================================================

CREATE TABLE research_project_milestones (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    project_id UUID NOT NULL,

    title VARCHAR(180) NOT NULL,

    description TEXT,

    due_date DATE,

    status VARCHAR(20)
        NOT NULL DEFAULT 'PLANNED',

    completed_at TIMESTAMPTZ,

    display_order INTEGER NOT NULL DEFAULT 0,

    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_research_project_milestones_project
        FOREIGN KEY (project_id)
        REFERENCES research_projects(id)
        ON DELETE RESTRICT,


    -- Supports future project-scoped references
    -- from Phase 8 task records.

    CONSTRAINT uq_research_project_milestones_id_project
        UNIQUE (id, project_id),


    CONSTRAINT ck_research_project_milestones_title
        CHECK (
            title = btrim(title)
            AND char_length(title) BETWEEN 3 AND 180
        ),


    CONSTRAINT ck_research_project_milestones_description
        CHECK (
            description IS NULL
            OR (
                description = btrim(description)
                AND char_length(description)
                    BETWEEN 1 AND 2000
            )
        ),


    CONSTRAINT ck_research_project_milestones_status
        CHECK (
            status IN (
                'PLANNED',
                'IN_PROGRESS',
                'COMPLETED',
                'CANCELLED'
            )
        ),


    CONSTRAINT ck_research_project_milestones_completion
        CHECK (
            (
                status = 'COMPLETED'
                AND completed_at IS NOT NULL
            )
            OR (
                status <> 'COMPLETED'
                AND completed_at IS NULL
            )
        ),


    CONSTRAINT ck_research_project_milestones_order
        CHECK (display_order >= 0),


    CONSTRAINT ck_research_project_milestones_version
        CHECK (version >= 0)
);


-- =========================================================
-- 5. MILESTONE INDEXES
-- =========================================================

CREATE INDEX idx_research_project_milestones_project_order
    ON research_project_milestones (
        project_id,
        display_order ASC,
        created_at ASC,
        id ASC
    );


CREATE INDEX idx_research_project_milestones_project_status
    ON research_project_milestones (
        project_id,
        status
    );


CREATE INDEX idx_research_project_milestones_due_date
    ON research_project_milestones (
        due_date ASC,
        id ASC
    )
    WHERE status IN ('PLANNED', 'IN_PROGRESS');


-- =========================================================
-- 6. DATABASE DOCUMENTATION
-- =========================================================

COMMENT ON TABLE research_projects IS
    'Private research workspaces. Phase 7 provides owner-only access; project membership is introduced in Phase 8.';

COMMENT ON COLUMN research_projects.source_opportunity_id IS
    'Optional originating research opportunity. The composite foreign key guarantees exact creator and affiliation consistency.';

COMMENT ON TABLE research_project_milestones IS
    'Owner-managed project milestones. Task assignment and member responsibility are deferred to Phase 8.';


-- =========================================================
-- END OF V27
-- =========================================================
