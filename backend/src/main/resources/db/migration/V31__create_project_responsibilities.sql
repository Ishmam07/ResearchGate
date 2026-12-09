-- V31: Project responsibilities and immutable assignment/activity history.
CREATE TABLE research_project_responsibilities (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 assigned_to_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 created_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 title VARCHAR(180) NOT NULL,
 description TEXT,
 category VARCHAR(40) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'ASSIGNED',
 start_date DATE,
 due_date DATE,
 accepted_at TIMESTAMPTZ,
 completed_at TIMESTAMPTZ,
 cancelled_at TIMESTAMPTZ,
 version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT ck_project_responsibility_title CHECK (title=btrim(title) AND char_length(title) BETWEEN 3 AND 180),
 CONSTRAINT ck_project_responsibility_description CHECK (description IS NULL OR char_length(description)<=3000),
 CONSTRAINT ck_project_responsibility_category CHECK (category IN ('LITERATURE_REVIEW','METHODOLOGY','DATA_COLLECTION','EXPERIMENTATION','SOFTWARE_DEVELOPMENT','ANALYSIS','WRITING','PRESENTATION','PROJECT_COORDINATION','OTHER')),
 CONSTRAINT ck_project_responsibility_status CHECK (status IN ('ASSIGNED','ACCEPTED','DECLINED','IN_PROGRESS','COMPLETED','CANCELLED')),
 CONSTRAINT ck_project_responsibility_dates CHECK (start_date IS NULL OR due_date IS NULL OR due_date>=start_date),
 CONSTRAINT ck_project_responsibility_version CHECK (version>=0),
 CONSTRAINT ck_project_responsibility_state_times CHECK ((status NOT IN ('ACCEPTED','IN_PROGRESS','COMPLETED') OR accepted_at IS NOT NULL) AND (status<>'COMPLETED' OR completed_at IS NOT NULL) AND (status<>'CANCELLED' OR cancelled_at IS NOT NULL))
);
CREATE INDEX idx_project_responsibilities_project_status_due ON research_project_responsibilities(project_id,status,due_date);
CREATE INDEX idx_project_responsibilities_assignee_status ON research_project_responsibilities(assigned_to_user_id,status,due_date);
CREATE TABLE research_project_responsibility_events (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 responsibility_id UUID NOT NULL REFERENCES research_project_responsibilities(id) ON DELETE RESTRICT,
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 actor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 event_type VARCHAR(24) NOT NULL CHECK (event_type IN ('CREATED','ACCEPTED','DECLINED','REASSIGNED','STATUS_CHANGED','UPDATED','CANCELLED')),
 from_status VARCHAR(20), to_status VARCHAR(20),
 previous_assignee_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
 new_assignee_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
 detail TEXT,
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_project_responsibility_events_history ON research_project_responsibility_events(responsibility_id,created_at DESC,id DESC);
