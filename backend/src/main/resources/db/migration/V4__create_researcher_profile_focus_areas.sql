
-- =========================================================
-- V4: CREATE RESEARCHER PROFILE FOCUS AREAS
-- ResearchGate DIU
-- =========================================================

CREATE TABLE researcher_profile_focus_areas (

    id UUID NOT NULL DEFAULT gen_random_uuid(),

    user_id UUID NOT NULL,

    category VARCHAR(20) NOT NULL,

    name VARCHAR(120) NOT NULL,

    display_order INTEGER NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_researcher_profile_focus_areas
        PRIMARY KEY (id),

    CONSTRAINT fk_researcher_focus_areas_profile
        FOREIGN KEY (user_id)
        REFERENCES researcher_profiles(user_id)
        ON DELETE CASCADE,

    CONSTRAINT ck_researcher_focus_areas_category
        CHECK (category IN ('INTEREST', 'WORK')),

    CONSTRAINT ck_researcher_focus_areas_name
        CHECK (
            name <> ''
            AND name = BTRIM(name)
        ),

    CONSTRAINT ck_researcher_focus_areas_display_order
        CHECK (display_order >= 0)
);


-- Prevent duplicate focus areas for the same user/category.
-- Comparison is case-insensitive.

CREATE UNIQUE INDEX uq_researcher_profile_focus_areas_user_category_name
    ON researcher_profile_focus_areas (
        user_id,
        category,
        LOWER(name)
    );


-- Support researcher discovery by research area.

CREATE INDEX idx_researcher_profile_focus_areas_category_name_user
    ON researcher_profile_focus_areas (
        category,
        LOWER(name),
        user_id
    );


-- Support ordered display of profile focus areas.

CREATE INDEX idx_researcher_profile_focus_areas_user_category_order
    ON researcher_profile_focus_areas (
        user_id,
        category,
        display_order,
        created_at
    );


-- =========================================================
-- END OF V4
-- =========================================================
