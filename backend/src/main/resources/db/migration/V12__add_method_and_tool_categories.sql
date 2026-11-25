-- =========================================================
-- V12: ADD METHOD AND TOOL CATEGORIES
-- ResearchConnect DIU
-- =========================================================

ALTER TABLE researcher_profile_focus_areas

    DROP CONSTRAINT ck_researcher_focus_areas_category;


ALTER TABLE researcher_profile_focus_areas

    ADD CONSTRAINT ck_researcher_focus_areas_category

    CHECK (
        category IN (
            'INTEREST',
            'WORK',
            'SKILL',
            'GOAL',
            'METHOD',
            'TOOL'
        )
    );


-- =========================================================
-- END OF V12
-- =========================================================