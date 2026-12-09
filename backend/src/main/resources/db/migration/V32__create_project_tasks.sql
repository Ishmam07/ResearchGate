-- V32: Project task execution and immutable activity history.
CREATE TABLE research_project_tasks (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 responsibility_id UUID REFERENCES research_project_responsibilities(id) ON DELETE RESTRICT,
 milestone_id UUID REFERENCES research_project_milestones(id) ON DELETE RESTRICT,
 assignee_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 created_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 title VARCHAR(180) NOT NULL,
 description TEXT,
 priority VARCHAR(16) NOT NULL DEFAULT 'MEDIUM',
 status VARCHAR(20) NOT NULL DEFAULT 'TODO',
 blocked_reason VARCHAR(1000),
 start_date DATE,
 due_date DATE,
 completed_at TIMESTAMPTZ,
 cancelled_at TIMESTAMPTZ,
 version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT ck_project_task_title CHECK (title=btrim(title) AND char_length(title) BETWEEN 3 AND 180),
 CONSTRAINT ck_project_task_description CHECK (description IS NULL OR char_length(description)<=4000),
 CONSTRAINT ck_project_task_priority CHECK (priority IN ('LOW','MEDIUM','HIGH','URGENT')),
 CONSTRAINT ck_project_task_status CHECK (status IN ('TODO','IN_PROGRESS','BLOCKED','COMPLETED','CANCELLED')),
 CONSTRAINT ck_project_task_blocked CHECK ((status='BLOCKED' AND blocked_reason IS NOT NULL AND char_length(btrim(blocked_reason)) BETWEEN 3 AND 1000) OR (status<>'BLOCKED')),
 CONSTRAINT ck_project_task_dates CHECK (start_date IS NULL OR due_date IS NULL OR due_date>=start_date),
 CONSTRAINT ck_project_task_version CHECK (version>=0),
 CONSTRAINT ck_project_task_state_times CHECK ((status<>'COMPLETED' OR completed_at IS NOT NULL) AND (status<>'CANCELLED' OR cancelled_at IS NOT NULL))
);
CREATE INDEX idx_project_tasks_project_status_due ON research_project_tasks(project_id,status,due_date);
CREATE INDEX idx_project_tasks_assignee_status_due ON research_project_tasks(assignee_user_id,status,due_date);
CREATE INDEX idx_project_tasks_project_responsibility ON research_project_tasks(project_id,responsibility_id);
CREATE TABLE research_project_task_events (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 task_id UUID NOT NULL REFERENCES research_project_tasks(id) ON DELETE RESTRICT,
 project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
 actor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
 event_type VARCHAR(20) NOT NULL CHECK (event_type IN ('CREATED','ASSIGNED','REASSIGNED','UPDATED','STATUS_CHANGED','CANCELLED')),
 from_status VARCHAR(20), to_status VARCHAR(20),
 previous_assignee_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
 new_assignee_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
 detail TEXT,
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_project_task_events_history ON research_project_task_events(task_id,created_at DESC,id DESC);
