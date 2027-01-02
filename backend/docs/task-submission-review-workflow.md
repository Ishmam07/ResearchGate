# Task submissions, review, and profile avatars (V48)

## Workflow

- Task requirements and expected deliverables are stored on the task record.
- Only the assignee can submit progress. The submission enters `IN_REVIEW`; direct status changes to `COMPLETED`, `IN_REVIEW`, or `CHANGES_REQUESTED` are rejected.
- The Project owner or an active member explicitly designated as `MENTOR` or `SUPERVISOR` may review. The assignee cannot review their own task, even if they are the Project owner.
- A reviewer can acknowledge partial progress, request changes (with a comment), or approve a 100% submission. A task becomes `COMPLETED` only after approval.
- Task events, submission history, and reviewer-role changes are recorded separately. Avatar URLs are optional and are never fetched by the backend.

## Safe application rollback

Use the GitHub PR revert to restore the previous application code. Do not automatically delete V48 tables/columns: they may contain real task submissions, reviewer decisions, avatar URLs, and role audit records. The migration is additive, except for extending existing status/event constraints.

If the application must be rolled back to a version that does not understand `IN_REVIEW` or `CHANGES_REQUESTED`, first take a database backup and review the affected records. The following transaction normalizes task states and event enums so the previous application can read them. It intentionally keeps all newly-added columns and tables, preserving review evidence. Run it only after the previous code is deployed and after confirming that no application instance using the new workflow is still running.

```sql
BEGIN;

UPDATE research_project_tasks
SET status = 'IN_PROGRESS',
    completed_at = NULL,
    version = version + 1,
    updated_at = CURRENT_TIMESTAMP
WHERE status IN ('IN_REVIEW', 'CHANGES_REQUESTED');

UPDATE research_project_task_events
SET event_type = 'STATUS_CHANGED',
    from_status = CASE WHEN from_status IN ('IN_REVIEW', 'CHANGES_REQUESTED') THEN 'IN_PROGRESS' ELSE from_status END,
    to_status = CASE WHEN to_status IN ('IN_REVIEW', 'CHANGES_REQUESTED') THEN 'IN_PROGRESS' ELSE to_status END
WHERE event_type IN ('PROGRESS_UPDATED', 'SUBMITTED_FOR_REVIEW', 'REVIEW_APPROVED', 'CHANGES_REQUESTED')
   OR from_status IN ('IN_REVIEW', 'CHANGES_REQUESTED')
   OR to_status IN ('IN_REVIEW', 'CHANGES_REQUESTED');

ALTER TABLE research_project_tasks DROP CONSTRAINT ck_project_task_status;
ALTER TABLE research_project_tasks
  ADD CONSTRAINT ck_project_task_status
  CHECK (status IN ('TODO', 'IN_PROGRESS', 'BLOCKED', 'COMPLETED', 'CANCELLED'));

ALTER TABLE research_project_task_events DROP CONSTRAINT ck_project_task_event_type;
ALTER TABLE research_project_task_events
  ADD CONSTRAINT research_project_task_events_event_type_check
  CHECK (event_type IN ('CREATED', 'ASSIGNED', 'REASSIGNED', 'UPDATED', 'STATUS_CHANGED', 'CANCELLED'));

COMMIT;
```

The normalization above does **not** erase submissions: `research_project_task_submissions`, avatar URLs, the reviewer-role column, and reviewer-role audit events remain in place. Keep a backup of the database and retain V48 audit tables unless a separate approved data-retention process explicitly calls for their removal.
