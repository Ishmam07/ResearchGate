-- =========================================================
-- V25: OPPORTUNITY APPLICATIONS
-- =========================================================

CREATE TABLE opportunity_applications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    opportunity_id UUID NOT NULL,
    opportunity_role_id UUID NOT NULL,

    applicant_user_id UUID NOT NULL,
    applicant_affiliation_id UUID NOT NULL,

    application_statement VARCHAR(3000) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',

    submitted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMPTZ,
    reviewed_by_user_id UUID,
    decision_note VARCHAR(1000),

    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_opportunity_applications_opportunity
        FOREIGN KEY (opportunity_id)
        REFERENCES research_opportunities(id)
        ON DELETE RESTRICT,

    -- A role from another opportunity cannot be selected.
    CONSTRAINT fk_opportunity_applications_role
        FOREIGN KEY (opportunity_role_id, opportunity_id)
        REFERENCES opportunity_roles(id, opportunity_id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_opportunity_applications_applicant
        FOREIGN KEY (applicant_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    -- Preserve the exact affiliation used at application time and
    -- guarantee that it belongs to the applicant.
    CONSTRAINT fk_opportunity_applications_applicant_affiliation
        FOREIGN KEY (applicant_affiliation_id, applicant_user_id)
        REFERENCES affiliations(id, user_id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_opportunity_applications_reviewer
        FOREIGN KEY (reviewed_by_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT uq_opportunity_applications_opportunity_applicant
        UNIQUE (opportunity_id, applicant_user_id),

    CONSTRAINT ck_opportunity_applications_statement
        CHECK (
            application_statement = btrim(application_statement)
            AND char_length(application_statement) BETWEEN 30 AND 3000
        ),

    CONSTRAINT ck_opportunity_applications_status
        CHECK (
            status IN (
                'SUBMITTED',
                'UNDER_REVIEW',
                'ACCEPTED',
                'REJECTED',
                'WITHDRAWN'
            )
        ),

    CONSTRAINT ck_opportunity_applications_decision_note
        CHECK (
            decision_note IS NULL
            OR (
                decision_note = btrim(decision_note)
                AND char_length(decision_note) <= 1000
            )
        ),

    CONSTRAINT ck_opportunity_applications_review_metadata
        CHECK (
            (reviewed_at IS NULL AND reviewed_by_user_id IS NULL)
            OR
            (reviewed_at IS NOT NULL AND reviewed_by_user_id IS NOT NULL)
        ),

    CONSTRAINT ck_opportunity_applications_version
        CHECK (version >= 0)
);

CREATE INDEX idx_opportunity_applications_applicant_submitted
    ON opportunity_applications (
        applicant_user_id,
        submitted_at DESC,
        id DESC
    );

CREATE INDEX idx_opportunity_applications_opportunity_status_submitted
    ON opportunity_applications (
        opportunity_id,
        status,
        submitted_at DESC,
        id DESC
    );

CREATE INDEX idx_opportunity_applications_role_status
    ON opportunity_applications (
        opportunity_role_id,
        status
    );

COMMENT ON TABLE opportunity_applications IS
    'One application per researcher per opportunity. Acceptance updates the selected opportunity role capacity in the same transaction.';

COMMENT ON COLUMN opportunity_applications.applicant_affiliation_id IS
    'The exact current, Admin-verified DIU affiliation selected by the applicant when submitting the application.';

COMMENT ON COLUMN opportunity_applications.reviewed_by_user_id IS
    'The opportunity creator who most recently changed the application review state.';

-- =========================================================
-- END OF V25
-- =========================================================
