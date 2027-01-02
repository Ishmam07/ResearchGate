-- V48: Task specification, submission/review workflow, explicit reviewer roles, and profile avatars.
-- Additive and data-preserving: existing tasks keep their current state and receive safe defaults.

ALTER TABLE research_project_tasks
    ADD COLUMN requirements TEXT,
    ADD COLUMN deliverables TEXT,
    ADD COLUMN progress_percentage INTEGER NOT NULL DEFAULT 0;

-- Keep historical completed tasks consistent with the new progress indicator.
UPDATE research_project_tasks SET progress_percentage = 100 WHERE status = 'COMPLETED';

ALTER TABLE research_project_tasks
    DROP CONSTRAINT ck_project_task_status,
    ADD CONSTRAINT ck_project_task_status CHECK (status IN (
        'TODO', 'IN_PROGRESS', 'BLOCKED', 'IN_REVIEW', 'CHANGES_REQUESTED', 'COMPLETED', 'CANCELLED'
    )),
    ADD CONSTRAINT ck_project_task_progress_percentage CHECK (progress_percentage BETWEEN 0 AND 100),
    ADD CONSTRAINT ck_project_task_requirements CHECK (requirements IS NULL OR char_length(requirements) <= 10000),
    ADD CONSTRAINT ck_project_task_deliverables CHECK (deliverables IS NULL OR char_length(deliverables) <= 5000);

-- Existing members default to ordinary team membership; review permissions are explicit and owner-controlled.
ALTER TABLE research_project_members
    ADD COLUMN task_review_role VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    ADD CONSTRAINT ck_project_member_task_review_role
        CHECK (task_review_role IN ('MEMBER', 'MENTOR', 'SUPERVISOR'));

-- Optional profile image URL. No external image is fetched by the backend.
ALTER TABLE researcher_profiles
    ADD COLUMN avatar_url VARCHAR(1000);

CREATE TABLE research_project_task_submissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id UUID NOT NULL REFERENCES research_project_tasks(id) ON DELETE RESTRICT,
    project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
    submitted_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    progress_percentage INTEGER NOT NULL,
    update_summary TEXT NOT NULL,
    evidence_reference VARCHAR(1000),
    review_status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    reviewed_by_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    review_comment TEXT,
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMPTZ,
    CONSTRAINT ck_project_task_submission_progress CHECK (progress_percentage BETWEEN 0 AND 100),
    CONSTRAINT ck_project_task_submission_summary CHECK (char_length(btrim(update_summary)) BETWEEN 10 AND 5000),
    CONSTRAINT ck_project_task_submission_evidence CHECK (evidence_reference IS NULL OR char_length(btrim(evidence_reference)) <= 1000),
    CONSTRAINT ck_project_task_submission_review_status CHECK (review_status IN ('PENDING', 'ACKNOWLEDGED', 'APPROVED', 'CHANGES_REQUESTED', 'CANCELLED')),
    CONSTRAINT ck_project_task_submission_review_metadata CHECK (
        (review_status = 'PENDING' AND reviewed_by_user_id IS NULL AND reviewed_at IS NULL AND review_comment IS NULL)
        OR (review_status IN ('ACKNOWLEDGED', 'APPROVED', 'CANCELLED') AND reviewed_by_user_id IS NOT NULL AND reviewed_at IS NOT NULL)
        OR (review_status = 'CHANGES_REQUESTED' AND reviewed_by_user_id IS NOT NULL AND reviewed_at IS NOT NULL
            AND review_comment IS NOT NULL AND char_length(btrim(review_comment)) BETWEEN 3 AND 3000)
    )
);

CREATE INDEX idx_project_task_submissions_task_history
    ON research_project_task_submissions(task_id, submitted_at DESC, id DESC);
CREATE INDEX idx_project_task_submissions_review_queue
    ON research_project_task_submissions(project_id, review_status, submitted_at ASC);

-- Expand the append-only task activity type guard for review workflow events.
ALTER TABLE research_project_task_events
    DROP CONSTRAINT IF EXISTS research_project_task_events_event_type_check;
ALTER TABLE research_project_task_events
    ADD CONSTRAINT ck_project_task_event_type CHECK (event_type IN (
        'CREATED', 'ASSIGNED', 'REASSIGNED', 'UPDATED', 'STATUS_CHANGED', 'CANCELLED',
        'PROGRESS_UPDATED', 'SUBMITTED_FOR_REVIEW', 'REVIEW_APPROVED', 'CHANGES_REQUESTED'
    ));

COMMENT ON TABLE research_project_task_submissions IS
    'Task progress submissions and reviewer decisions. Submission history is retained; decisions are recorded on each submission.';
COMMENT ON COLUMN research_project_tasks.progress_percentage IS
    'Latest submitted task progress, from 0 to 100. Completion is reviewer-controlled.';

CREATE TABLE research_project_member_task_review_role_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL REFERENCES research_projects(id) ON DELETE RESTRICT,
    membership_id UUID NOT NULL REFERENCES research_project_members(id) ON DELETE RESTRICT,
    member_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    actor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    previous_role VARCHAR(20) NOT NULL,
    new_role VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_project_member_task_review_role_event_previous CHECK (previous_role IN ('MEMBER','MENTOR','SUPERVISOR')),
    CONSTRAINT ck_project_member_task_review_role_event_new CHECK (new_role IN ('MEMBER','MENTOR','SUPERVISOR')),
    CONSTRAINT ck_project_member_task_review_role_event_changed CHECK (previous_role <> new_role)
);
CREATE INDEX idx_project_member_task_review_role_events_history
    ON research_project_member_task_review_role_events(project_id, created_at DESC, id DESC);
