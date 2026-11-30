-- =========================================================
-- V24: RESEARCH OPPORTUNITY DATABASE FOUNDATION
-- =========================================================

-- 1. A composite unique key allows the database to guarantee
-- that an opportunity's creator and selected affiliation
-- belong to the same user.

ALTER TABLE affiliations
    ADD CONSTRAINT uq_affiliations_id_user
    UNIQUE (id, user_id);


-- =========================================================
-- 2. RESEARCH OPPORTUNITIES
-- =========================================================

CREATE TABLE research_opportunities (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    creator_user_id UUID NOT NULL,
    creator_affiliation_id UUID NOT NULL,

    title VARCHAR(180) NOT NULL,
    summary VARCHAR(600),

    abstract_text TEXT,
    problem_statement TEXT,

    research_area VARCHAR(150),

    project_stage VARCHAR(30),

    expected_tasks TEXT,
    expected_deliverables TEXT,

    expected_commitment_hours_per_week NUMERIC(5, 2),
    duration_weeks INTEGER,

    expected_start_date DATE,
    application_deadline_at TIMESTAMPTZ,

    credit_expectations TEXT,
    data_access_restrictions TEXT,

    confidentiality_level VARCHAR(20)
        NOT NULL DEFAULT 'STANDARD',

    visibility VARCHAR(20)
        NOT NULL DEFAULT 'CAMPUS',

    status VARCHAR(20)
        NOT NULL DEFAULT 'DRAFT',

    published_at TIMESTAMPTZ,

    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,


    -- Creator must be a retained user account.

    CONSTRAINT fk_research_opportunities_creator
        FOREIGN KEY (creator_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,


    -- The selected affiliation must belong to that exact creator.

    CONSTRAINT fk_research_opportunities_creator_affiliation
        FOREIGN KEY (creator_affiliation_id, creator_user_id)
        REFERENCES affiliations(id, user_id)
        ON DELETE RESTRICT,


    CONSTRAINT ck_research_opportunities_title
        CHECK (
            char_length(btrim(title))
            BETWEEN 5 AND 180
        ),


    CONSTRAINT ck_research_opportunities_summary
        CHECK (
            summary IS NULL
            OR (
                summary = btrim(summary)
                AND char_length(summary) <= 600
            )
        ),


    CONSTRAINT ck_research_opportunities_research_area
        CHECK (
            research_area IS NULL
            OR (
                research_area = btrim(research_area)
                AND char_length(research_area)
                    BETWEEN 2 AND 150
            )
        ),


    CONSTRAINT ck_research_opportunities_project_stage
        CHECK (
            project_stage IS NULL
            OR project_stage IN (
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


    CONSTRAINT ck_research_opportunities_commitment
        CHECK (
            expected_commitment_hours_per_week IS NULL
            OR expected_commitment_hours_per_week
                BETWEEN 0.5 AND 168.00
        ),


    CONSTRAINT ck_research_opportunities_duration
        CHECK (
            duration_weeks IS NULL
            OR duration_weeks BETWEEN 1 AND 520
        ),


    CONSTRAINT ck_research_opportunities_confidentiality
        CHECK (
            confidentiality_level IN (
                'STANDARD',
                'CONFIDENTIAL',
                'RESTRICTED'
            )
        ),


    CONSTRAINT ck_research_opportunities_visibility
        CHECK (
            visibility IN (
                'CAMPUS',
                'PRIVATE'
            )
        ),


    CONSTRAINT ck_research_opportunities_status
        CHECK (
            status IN (
                'DRAFT',
                'OPEN',
                'PAUSED',
                'FILLED',
                'COMPLETED',
                'CANCELLED',
                'ARCHIVED'
            )
        ),


    -- A published opportunity must have its minimum
    -- discovery and application information completed.

    CONSTRAINT ck_research_opportunities_publish_requirements
        CHECK (
            status NOT IN (
                'OPEN',
                'PAUSED',
                'FILLED',
                'COMPLETED'
            )
            OR (
                summary IS NOT NULL
                AND char_length(btrim(summary))
                    BETWEEN 20 AND 600

                AND research_area IS NOT NULL
                AND project_stage IS NOT NULL

                AND application_deadline_at IS NOT NULL
                AND published_at IS NOT NULL
            )
        ),


    CONSTRAINT ck_research_opportunities_version
        CHECK (version >= 0)
);


-- =========================================================
-- 3. OPPORTUNITY ROLES AND OPENINGS
-- =========================================================

CREATE TABLE opportunity_roles (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    opportunity_id UUID NOT NULL,

    role_name VARCHAR(100) NOT NULL,

    description TEXT,
    responsibilities TEXT,

    openings_total INTEGER NOT NULL DEFAULT 1,
    filled_openings INTEGER NOT NULL DEFAULT 0,

    display_order INTEGER NOT NULL DEFAULT 0,

    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_opportunity_roles_opportunity
        FOREIGN KEY (opportunity_id)
        REFERENCES research_opportunities(id)
        ON DELETE CASCADE,


    -- Required as a composite target for role-specific requirements.

    CONSTRAINT uq_opportunity_roles_id_opportunity
        UNIQUE (id, opportunity_id),


    CONSTRAINT ck_opportunity_roles_name
        CHECK (
            char_length(btrim(role_name))
            BETWEEN 2 AND 100
        ),


    CONSTRAINT ck_opportunity_roles_openings
        CHECK (
            openings_total BETWEEN 1 AND 100
        ),


    CONSTRAINT ck_opportunity_roles_filled_openings
        CHECK (
            filled_openings >= 0
            AND filled_openings <= openings_total
        ),


    CONSTRAINT ck_opportunity_roles_display_order
        CHECK (display_order >= 0),


    CONSTRAINT ck_opportunity_roles_version
        CHECK (version >= 0)
);


CREATE INDEX idx_opportunity_roles_opportunity_order
    ON opportunity_roles (
        opportunity_id,
        display_order,
        id
    );


CREATE UNIQUE INDEX uq_opportunity_roles_name
    ON opportunity_roles (
        opportunity_id,
        LOWER(role_name)
    );


-- =========================================================
-- 4. OPPORTUNITY RESEARCH REQUIREMENTS
-- =========================================================

CREATE TABLE opportunity_focus_areas (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    opportunity_id UUID NOT NULL,

    -- NULL means the requirement applies to the whole opportunity.
    -- Non-NULL means it applies to one specific recruitment role.

    opportunity_role_id UUID,

    requirement_type VARCHAR(30) NOT NULL,

    name VARCHAR(120) NOT NULL,

    display_order INTEGER NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ
        NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_opportunity_focus_areas_opportunity
        FOREIGN KEY (opportunity_id)
        REFERENCES research_opportunities(id)
        ON DELETE CASCADE,


    -- Prevent attaching a role from another opportunity.

    CONSTRAINT fk_opportunity_focus_areas_role
        FOREIGN KEY (opportunity_role_id, opportunity_id)
        REFERENCES opportunity_roles(id, opportunity_id)
        ON DELETE CASCADE,


    CONSTRAINT ck_opportunity_focus_areas_type
        CHECK (
            requirement_type IN (
                'RESEARCH_TOPIC',
                'REQUIRED_SKILL',
                'OPTIONAL_SKILL',
                'METHOD',
                'TOOL'
            )
        ),


    CONSTRAINT ck_opportunity_focus_areas_name
        CHECK (
            name = btrim(name)
            AND char_length(name) BETWEEN 1 AND 120
        ),


    CONSTRAINT ck_opportunity_focus_areas_order
        CHECK (display_order >= 0)
);


-- General opportunity requirements.

CREATE UNIQUE INDEX uq_opportunity_focus_general_name
    ON opportunity_focus_areas (
        opportunity_id,
        requirement_type,
        LOWER(name)
    )
    WHERE opportunity_role_id IS NULL;


-- Role-specific requirements.

CREATE UNIQUE INDEX uq_opportunity_focus_role_name
    ON opportunity_focus_areas (
        opportunity_role_id,
        requirement_type,
        LOWER(name)
    )
    WHERE opportunity_role_id IS NOT NULL;


CREATE INDEX idx_opportunity_focus_type_name
    ON opportunity_focus_areas (
        requirement_type,
        LOWER(name),
        opportunity_id
    );


-- =========================================================
-- 5. OPPORTUNITY DISCOVERY AND CREATOR LOOKUPS
-- =========================================================

CREATE INDEX idx_research_opportunities_creator_status_created
    ON research_opportunities (
        creator_user_id,
        status,
        created_at DESC
    );


CREATE INDEX idx_research_opportunities_open_campus
    ON research_opportunities (
        application_deadline_at,
        published_at DESC,
        id
    )
    WHERE status = 'OPEN'
      AND visibility = 'CAMPUS';


CREATE INDEX idx_research_opportunities_affiliation
    ON research_opportunities (
        creator_affiliation_id,
        status
    );


COMMENT ON TABLE research_opportunities IS
    'Research opportunities created by active Student or Faculty accounts. Drafts are private to their creators until published.';


COMMENT ON TABLE opportunity_roles IS
    'Recruitment roles and capacity for a research opportunity. Filled openings are updated by application acceptance workflows.';


COMMENT ON TABLE opportunity_focus_areas IS
    'Research topics, skills, methods and tools required by an opportunity or an individual recruitment role.';


COMMENT ON COLUMN research_opportunities.creator_affiliation_id IS
    'The exact creator affiliation selected when the opportunity was created. It must belong to creator_user_id.';


COMMENT ON COLUMN opportunity_roles.filled_openings IS
    'Denormalized accepted-member count. Future application acceptance must update this value transactionally with capacity protection.';


-- =========================================================
-- END OF V24
-- =========================================================