-- =========================================================
-- V10: ADD SKILL CATEGORY TO RESEARCHER PROFILE FOCUS AREAS
-- ResearchConnect DIU
-- =========================================================

-- Allow INTEREST, WORK and SKILL categories.

ALTER TABLE researcher_profile_focus_areas

    DROP CONSTRAINT ck_researcher_focus_areas_category;


ALTER TABLE researcher_profile_focus_areas

    ADD CONSTRAINT ck_researcher_focus_areas_category

    CHECK (
        category IN ('INTEREST', 'WORK', 'SKILL')
    );


-- =========================================================
-- END OF V10
-- =========================================================