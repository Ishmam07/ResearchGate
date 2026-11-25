-- =========================================================
-- V11: ADD GOAL CATEGORY TO RESEARCHER PROFILE FOCUS AREAS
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
            'GOAL'
        )
    );


-- =========================================================
-- END OF V11
-- =========================================================