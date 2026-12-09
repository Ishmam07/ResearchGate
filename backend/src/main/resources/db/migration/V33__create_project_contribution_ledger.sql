-- V33: Research contribution ledger, review/dispute state and immutable history.
CREATE TABLE research_project_contributions (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 contributor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 related_task_id UUID REFERENCES research_project_tasks(id) ON DELETE RESTRICT,
 related_responsibility_id UUID REFERENCES research_project_responsibilities(id) ON DELETE RESTRICT,
 related_milestone_id UUID REFERENCES research_project_milestones(id) ON DELETE RESTRICT,
 category VARCHAR(32) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',
 title VARCHAR(180) NOT NULL,
 description TEXT NOT NULL,
 contribution_date DATE NOT NULL,
 evidence_reference VARCHAR(500),
 reviewed_by_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
 reviewed_at TIMESTAMPTZ,
 review_comment VARCHAR(1000),
 dispute_reason VARCHAR(1500),
 disputed_at TIMESTAMPTZ,
 version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT ck_project_contribution_category CHECK (category IN ('CONCEPTUALIZATION','METHODOLOGY','DATA_COLLECTION','DATA_CURATION','SOFTWARE_DEVELOPMENT','EXPERIMENTATION','ANALYSIS','VALIDATION','VISUALIZATION','WRITING','PROJECT_COORDINATION','PRESENTATION','OTHER')),
 CONSTRAINT ck_project_contribution_status CHECK (status IN ('SUBMITTED','ACKNOWLEDGED','REJECTED','DISPUTED')),
 CONSTRAINT ck_project_contribution_title CHECK (title=btrim(title) AND char_length(title) BETWEEN 3 AND 180),
 CONSTRAINT ck_project_contribution_description CHECK (char_length(btrim(description)) BETWEEN 10 AND 5000),
 CONSTRAINT ck_project_contribution_version CHECK (version>=0),
 CONSTRAINT ck_project_contribution_dispute CHECK ((status='DISPUTED' AND dispute_reason IS NOT NULL AND disputed_at IS NOT NULL) OR status<>'DISPUTED')
);
CREATE INDEX idx_project_contributions_project_status ON research_project_contributions(project_id,status,contribution_date DESC);
CREATE INDEX idx_project_contributions_contributor ON research_project_contributions(contributor_user_id,contribution_date DESC);
CREATE TABLE research_project_contribution_events (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 contribution_id UUID NOT NULL REFERENCES research_project_contributions(id) ON DELETE RESTRICT,
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 actor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 event_type VARCHAR(24) NOT NULL CHECK (event_type IN ('SUBMITTED','UPDATED','ACKNOWLEDGED','REJECTED','DISPUTED','DISPUTE_RESOLVED')),
 from_status VARCHAR(20), to_status VARCHAR(20),
 detail TEXT,
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_project_contribution_events_history ON research_project_contribution_events(contribution_id,created_at DESC,id DESC);
