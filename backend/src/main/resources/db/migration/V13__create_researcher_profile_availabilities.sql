-- =========================================================
-- V13: CREATE RESEARCHER PROFILE AVAILABILITIES
-- ResearchConnect DIU
-- =========================================================


-- =========================================================
-- 1. ADD AVAILABILITY TIMEZONE TO RESEARCHER PROFILES
-- =========================================================

ALTER TABLE researcher_profiles

    ADD COLUMN availability_timezone VARCHAR(64)
        NOT NULL DEFAULT 'Asia/Dhaka';


ALTER TABLE researcher_profiles

    ADD CONSTRAINT ck_researcher_profile_availability_timezone

    CHECK (
        availability_timezone <> ''
        AND availability_timezone = BTRIM(availability_timezone)
    );


-- =========================================================
-- 2. CREATE RESEARCHER PROFILE AVAILABILITIES
-- =========================================================

CREATE TABLE researcher_profile_availabilities (

    id UUID NOT NULL DEFAULT gen_random_uuid(),

    user_id UUID NOT NULL,

    day_of_week VARCHAR(9) NOT NULL,

    start_time TIME WITHOUT TIME ZONE NOT NULL,

    end_time TIME WITHOUT TIME ZONE NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT pk_researcher_profile_availabilities

        PRIMARY KEY (id),


    CONSTRAINT fk_researcher_profile_availabilities_profile

        FOREIGN KEY (user_id)

        REFERENCES researcher_profiles(user_id)

        ON DELETE CASCADE,


    CONSTRAINT ck_researcher_profile_availabilities_day

        CHECK (
            day_of_week IN (
                'MONDAY',
                'TUESDAY',
                'WEDNESDAY',
                'THURSDAY',
                'FRIDAY',
                'SATURDAY',
                'SUNDAY'
            )
        ),


    CONSTRAINT ck_researcher_profile_availabilities_time

        CHECK (start_time < end_time)

);


-- =========================================================
-- 3. PREVENT EXACT DUPLICATE AVAILABILITY SLOTS
-- =========================================================

CREATE UNIQUE INDEX uq_researcher_profile_availabilities_user_day_time

    ON researcher_profile_availabilities (
        user_id,
        day_of_week,
        start_time,
        end_time
    );


-- =========================================================
-- 4. SUPPORT AVAILABILITY LOOKUP
-- =========================================================

CREATE INDEX idx_researcher_profile_availabilities_user_day

    ON researcher_profile_availabilities (
        user_id,
        day_of_week,
        start_time
    );


-- =========================================================
-- END OF V13
-- =========================================================