-- V34: Versioned Project working agreements and member acknowledgements.
CREATE TABLE research_project_working_agreements (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 created_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 version_number INTEGER NOT NULL,
 title VARCHAR(180) NOT NULL,
 content TEXT NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
 published_at TIMESTAMPTZ,
 version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT uq_project_working_agreement_version UNIQUE(project_id,version_number),
 CONSTRAINT ck_project_working_agreement_version_number CHECK (version_number>0),
 CONSTRAINT ck_project_working_agreement_title CHECK (title=btrim(title) AND char_length(title) BETWEEN 3 AND 180),
 CONSTRAINT ck_project_working_agreement_content CHECK (char_length(btrim(content)) BETWEEN 20 AND 20000),
 CONSTRAINT ck_project_working_agreement_status CHECK (status IN ('DRAFT','PUBLISHED','SUPERSEDED')),
 CONSTRAINT ck_project_working_agreement_published CHECK ((status='DRAFT' AND published_at IS NULL) OR (status IN ('PUBLISHED','SUPERSEDED') AND published_at IS NOT NULL)),
 CONSTRAINT ck_project_working_agreement_version CHECK (version>=0)
);
CREATE UNIQUE INDEX uq_project_working_agreement_one_draft ON research_project_working_agreements(project_id) WHERE status='DRAFT';
CREATE UNIQUE INDEX uq_project_working_agreement_current ON research_project_working_agreements(project_id) WHERE status='PUBLISHED';
CREATE TABLE research_project_working_agreement_acknowledgements (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 agreement_id UUID NOT NULL REFERENCES research_project_working_agreements(id) ON DELETE RESTRICT,
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 member_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 status VARCHAR(20) NOT NULL,
 comment VARCHAR(1500),
 acted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_project_agreement_ack_member UNIQUE(agreement_id,member_user_id),
 CONSTRAINT ck_project_agreement_ack_status CHECK (status IN ('ACKNOWLEDGED','CHANGES_REQUESTED')),
 CONSTRAINT ck_project_agreement_ack_comment CHECK (comment IS NULL OR char_length(comment)<=1500),
 CONSTRAINT ck_project_agreement_ack_version CHECK (version>=0)
);
CREATE INDEX idx_project_agreement_ack_project ON research_project_working_agreement_acknowledgements(project_id,agreement_id,status);
CREATE TABLE research_project_agreement_acknowledgement_events (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 agreement_id UUID NOT NULL REFERENCES research_project_working_agreements(id) ON DELETE RESTRICT,
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 member_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 event_type VARCHAR(24) NOT NULL CHECK (event_type IN ('ACKNOWLEDGED','CHANGES_REQUESTED')),
 comment TEXT,
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_project_agreement_ack_events ON research_project_agreement_acknowledgement_events(agreement_id,created_at DESC,id DESC);
