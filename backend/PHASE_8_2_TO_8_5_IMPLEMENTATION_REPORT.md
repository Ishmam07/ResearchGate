# Research Gate — Phase 8.2–8.5 Backend Implementation Report

## Scope

This package builds on the existing Phase 8.1 backend supplied by the project owner. It adds four Project collaboration modules:

- **8.2 Responsibility Assignment** — research-area ownership, assignment acceptance/decline, progress, reassignment and history.
- **8.3 Task Assignment & Tracking** — task assignment, priority, progress/blocking, optional milestone/responsibility links, activity history and derived overdue state.
- **8.4 Contribution Ledger** — member-submitted contribution records, Owner/member review rules, disputes, resolutions, history and project summary.
- **8.5 Working Agreements** — draft/published versioning, member acknowledgement/change requests, acknowledgement roster and event history.

The work is backend-only. No frontend pages, no project social feed, chat, likes, public ranking, time tracking or automatic authorship scoring were added.

## Added migrations

| Migration | Purpose |
|---|---|
| `V30__extend_collaboration_outbox_for_project_team_updates.sql` | Extends the existing transactional email outbox with typed related-record context and additional Project collaboration event types. |
| `V31__create_project_responsibilities.sql` | Responsibility records and assignment/activity events. |
| `V32__create_project_tasks.sql` | Task records and task activity events. |
| `V33__create_project_contribution_ledger.sql` | Contribution records and review/dispute events. |
| `V34__create_project_working_agreements.sql` | Versioned agreements, member acknowledgements and acknowledgement events. |

No new table was added for the email queue; the existing Collaboration Email Outbox is reused.

## API inventory

All endpoints below are rooted under `/api/v1`. All project endpoints are scoped to `/research-projects/{projectId}`.

### 8.2 Responsibilities

| Method | Path | Access |
|---|---|---|
| POST | `/research-projects/{projectId}/responsibilities` | Owner creates and assigns |
| GET | `/research-projects/{projectId}/responsibilities` | Owner / Active Member; filters: `status`, `assigneeId`, `page`, `size` |
| GET | `/research-projects/{projectId}/responsibilities/{responsibilityId}` | Owner / Active Member |
| PUT | `/research-projects/{projectId}/responsibilities/{responsibilityId}` | Owner only |
| PATCH | `/research-projects/{projectId}/responsibilities/{responsibilityId}/assignee` | Owner only |
| POST | `/research-projects/{projectId}/responsibilities/{responsibilityId}/decision` | Assigned researcher: ACCEPTED / DECLINED |
| PATCH | `/research-projects/{projectId}/responsibilities/{responsibilityId}/status` | Owner or assignee: IN_PROGRESS / COMPLETED |
| POST | `/research-projects/{projectId}/responsibilities/{responsibilityId}/cancel` | Owner only |
| GET | `/research-projects/{projectId}/responsibilities/{responsibilityId}/history` | Owner / Active Member |

Responsibility categories: `LITERATURE_REVIEW`, `METHODOLOGY`, `DATA_COLLECTION`, `EXPERIMENTATION`, `SOFTWARE_DEVELOPMENT`, `ANALYSIS`, `WRITING`, `PRESENTATION`, `PROJECT_COORDINATION`, `OTHER`.

Responsibility statuses: `ASSIGNED`, `ACCEPTED`, `DECLINED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`.

A Task can only be created under a Responsibility after that Responsibility is `ACCEPTED` or `IN_PROGRESS`. A Responsibility cannot be completed while it has open child Tasks (`TODO`, `IN_PROGRESS`, `BLOCKED`). Cancelling a Responsibility automatically cancels its open child Tasks and queues notifications to their assignees.

### 8.3 Tasks

| Method | Path | Access |
|---|---|---|
| POST | `/research-projects/{projectId}/tasks` | Owner creates and assigns |
| GET | `/research-projects/{projectId}/tasks` | Owner / Active Member; filters: `status`, `priority`, `assigneeId`, `responsibilityId`, `milestoneId`, `page`, `size` |
| GET | `/research-projects/{projectId}/tasks/{taskId}` | Owner / Active Member |
| PUT | `/research-projects/{projectId}/tasks/{taskId}` | Owner only |
| PATCH | `/research-projects/{projectId}/tasks/{taskId}/assignee` | Owner only |
| PATCH | `/research-projects/{projectId}/tasks/{taskId}/status` | Owner or assigned researcher (with transition restrictions) |
| GET | `/research-projects/{projectId}/tasks/{taskId}/history` | Owner / Active Member |

Task priorities: `LOW`, `MEDIUM`, `HIGH`, `URGENT`.

Task statuses: `TODO`, `IN_PROGRESS`, `BLOCKED`, `COMPLETED`, `CANCELLED`.

A Blocked Task requires a reason. Only the Owner can cancel a Task or move an open Task back to `TODO`. A Task can be linked only to records in the same Project. New Tasks cannot be linked to a completed/cancelled Milestone or a Responsibility that is not accepted/in progress. `isOverdue` is calculated from due date and current status; it is not stored as a separate status.

### 8.4 Contribution Ledger

| Method | Path | Access |
|---|---|---|
| POST | `/research-projects/{projectId}/contributions` | Owner / Active Member submits own record |
| GET | `/research-projects/{projectId}/contributions` | Owner / Active Member; filters: `status`, `category`, `contributorId`, `page`, `size` |
| GET | `/research-projects/{projectId}/contributions/summary` | Owner / Active Member |
| GET | `/research-projects/{projectId}/contributions/{contributionId}` | Owner / Active Member |
| PUT | `/research-projects/{projectId}/contributions/{contributionId}` | Contributor edits own SUBMITTED record only |
| POST | `/research-projects/{projectId}/contributions/{contributionId}/review` | Owner reviews member record; Active Member may review Owner's record |
| POST | `/research-projects/{projectId}/contributions/{contributionId}/dispute` | Contributor disputes own reviewed record |
| GET | `/research-projects/{projectId}/contributions/{contributionId}/history` | Owner / Active Member |

Contribution categories: `CONCEPTUALIZATION`, `METHODOLOGY`, `DATA_COLLECTION`, `DATA_CURATION`, `SOFTWARE_DEVELOPMENT`, `EXPERIMENTATION`, `ANALYSIS`, `VALIDATION`, `VISUALIZATION`, `WRITING`, `PROJECT_COORDINATION`, `PRESENTATION`, `OTHER`.

Contribution statuses: `SUBMITTED`, `ACKNOWLEDGED`, `REJECTED`, `DISPUTED`.

The Project Owner cannot review their own contribution. An Active Member can review only a contribution submitted by the Project Owner. A rejection requires a review comment. A contributor can dispute an acknowledged or rejected record; the reviewer/Owner resolves a dispute using the review endpoint. This ledger is an internal record of claimed and reviewed contributions; it does not determine academic authorship or author order.

### 8.5 Working Agreements

| Method | Path | Access |
|---|---|---|
| GET | `/research-projects/{projectId}/working-agreement` | Owner / Active Member; current published version |
| GET | `/research-projects/{projectId}/working-agreements/versions` | Owner / Active Member |
| POST | `/research-projects/{projectId}/working-agreements` | Owner creates Draft |
| PUT | `/research-projects/{projectId}/working-agreements/{agreementId}` | Owner edits Draft only |
| POST | `/research-projects/{projectId}/working-agreements/{agreementId}/publish` | Owner publishes Draft |
| POST | `/research-projects/{projectId}/working-agreements/{agreementId}/acknowledgement` | Active Member acknowledges / requests changes |
| GET | `/research-projects/{projectId}/working-agreements/{agreementId}/acknowledgements` | Owner dashboard; includes every Active Member, with null status representing Pending |
| GET | `/research-projects/{projectId}/working-agreements/{agreementId}/acknowledgement-history` | Owner / Active Member |

Agreement status: `DRAFT`, `PUBLISHED`, `SUPERSEDED`.

Acknowledgement status: `ACKNOWLEDGED`, `CHANGES_REQUESTED`.

A Project can have one Draft and one current Published version. Published versions are immutable; a new version supersedes the previous one. A new version requires a new acknowledgement from every current Active Member. The Project Owner cannot acknowledge their own agreement. The agreement is a team collaboration charter, not a legal contract or substitute for institutional ethics/data-use approval.

## Cross-module rules

- The Project Owner remains separate from membership rows.
- Only an Owner or an Active Member can read Project collaboration records.
- Active Members retain read-only access to the core Project, lifecycle and milestone endpoints. Their operational write access is limited to their assigned Responsibility/Task actions, own Contribution submission and Working Agreement acknowledgement.
- Owner controls creation, edit, cancellation and reassignment of operational work.
- Assignees must be the Project Owner or an Active Project Member.
- Task-to-Responsibility, Task-to-Milestone and Contribution-to-Task/Responsibility/Milestone references are validated against the same Project.
- Removing a team member hands their open Responsibilities and Tasks to the Project Owner. Declined Responsibilities are reset to `ASSIGNED` during handover. Completed/cancelled work and contribution/agreement history remain intact.
- When a Project becomes `COMPLETED`, `CANCELLED` or `ARCHIVED`, open Responsibilities and Tasks are cancelled, history is written and email events are queued.
- Project `ON_HOLD` blocks new collaboration writes; existing records remain readable.
- Account pseudonymization redacts new collaboration content and audit details. Open work on a Project whose owner is pseudonymized is cancelled; open work assigned to a pseudonymized member in another Project is reassigned to that Project Owner. Historical rows are retained.
- Optimistic version checks protect update/decision endpoints; project-row locking serializes collaboration updates against member removal and Project lifecycle changes.

## Email notification integration

All Phase 8.2–8.5 notification events are written to the existing `collaboration_email_outbox` **inside the same transaction** as the business action. The scheduler dispatches committed outbox rows asynchronously; a failed SMTP send does not undo the Responsibility/Task/Contribution/Agreement operation. Retry policy is inherited from the existing outbox dispatcher (up to eight attempts, with back-off, then `DEAD`). Self-notifications are skipped when actor and recipient are the same. Notification email does not include user-authored free-text comments/reasons.

| Action | Event type | Recipient |
|---|---|---|
| Owner assigns Responsibility | `PROJECT_RESPONSIBILITY_ASSIGNED` | Assigned researcher |
| Owner edits Responsibility | `PROJECT_RESPONSIBILITY_UPDATED` | Assigned researcher |
| Assignee accepts/declines Responsibility | `PROJECT_RESPONSIBILITY_DECIDED` | Project Owner |
| Owner reassigns Responsibility | `PROJECT_RESPONSIBILITY_REASSIGNED` | Previous and new assignee |
| Owner changes Responsibility progress | `PROJECT_RESPONSIBILITY_STATUS_CHANGED` | Assigned researcher |
| Assignee changes Responsibility progress | `PROJECT_RESPONSIBILITY_STATUS_CHANGED` | Project Owner |
| Owner cancels Responsibility | `PROJECT_RESPONSIBILITY_CANCELLED` | Assignee |
| Owner creates/edits Task | `PROJECT_TASK_ASSIGNED` / `PROJECT_TASK_UPDATED` | Task assignee |
| Owner reassigns Task | `PROJECT_TASK_REASSIGNED` | Previous and new assignee |
| Owner changes/cancels Task | `PROJECT_TASK_STATUS_CHANGED` / `PROJECT_TASK_CANCELLED` | Task assignee |
| Assignee changes Task status or marks Blocked/Completed | `PROJECT_TASK_STATUS_CHANGED` | Project Owner |
| Owner/member submits or edits Contribution | `PROJECT_CONTRIBUTION_SUBMITTED` / `PROJECT_CONTRIBUTION_UPDATED` | Project Owner |
| Contribution is reviewed/resolved | `PROJECT_CONTRIBUTION_REVIEWED` / `PROJECT_CONTRIBUTION_DISPUTE_RESOLVED` | Contributor |
| Contributor disputes a review | `PROJECT_CONTRIBUTION_DISPUTED` | Reviewer (or Project Owner fallback) |
| Owner publishes Working Agreement | `PROJECT_AGREEMENT_PUBLISHED` | All current Active Members |
| Member acknowledges / requests changes | `PROJECT_AGREEMENT_ACKNOWLEDGED` / `PROJECT_AGREEMENT_CHANGE_REQUESTED` | Project Owner |
| Owner removes a member | `PROJECT_MEMBER_REMOVED` | Removed member |
| Member removal hands open work to Owner | Responsibility/Task `..._REASSIGNED` events | Former assignee |
| Project terminal state cancels open work | Responsibility/Task `..._CANCELLED` events | Assigned researchers |

### Email configuration

Existing application property/environment bindings are reused:

- `RESEARCHGATE_MAIL_HOST`
- `RESEARCHGATE_MAIL_PORT` (default `587`)
- `RESEARCHGATE_MAIL_USERNAME`
- `RESEARCHGATE_MAIL_PASSWORD`
- `RESEARCHGATE_MAIL_FROM`
- `RESEARCHGATE_FRONTEND_BASE_URL`
- `RESEARCHCONNECT_NOTIFICATIONS_ENABLED` (default `true`)
- `RESEARCHCONNECT_NOTIFICATIONS_DISPATCH_INTERVAL` (default `PT15S`)
- `RESEARCHCONNECT_NOTIFICATIONS_INITIAL_DELAY` (default `PT5S`)

Email delivery is not confirmed merely because an API returns success. Check the outbox delivery state and the recipient Inbox/Spam after configuring a working SMTP provider.

## Tests added

New service integration test coverage includes:

- Responsibility create/accept/progress/history and outbox notifications.
- Task status transitions, blocked reason, completion, history and emails.
- Contribution submission/edit/review/dispute/resolution/history/summary and emails.
- Working Agreement draft/publish/supersede/acknowledgement dashboard/events and emails.
- Member removal handover of open Responsibilities/Tasks to the Owner and notifications.
- Project terminal lifecycle closing open work and notifications.
- Task creation rejection for non-accepted/declined/terminal Responsibility and terminal Milestone.
- Responsibility completion blocked while child Tasks remain open; Responsibility cancellation cascades to open child Tasks and emails.
- Admin role denial, including accounts combining ADMIN and Student/Faculty roles.
- Owner cannot acknowledge their own Working Agreement.

The existing Phase 8.1 service/security tests remain in the package.

## Validation performed in this environment

- Java source parsing: **364 source files parsed; 0 Java syntax errors**.
- Static review confirmed the Phase 8.2–8.5 enum values used by the code are represented in their migration CHECK constraints and outbox event/status constraints.
- Maven tests were **not executed** in this environment. `./mvnw clean test` could not start because the Maven wrapper could not download Maven 3.10.1 from `repo.maven.apache.org` (network/DNS unavailable in the execution environment). No test pass is claimed here.

Run on the project machine before Postman QA:

```bash
cd "$HOME/Documents/Research Gate/researchconnect-ui/backend"
./mvnw clean test
```

The `test` Spring profile must point to the dedicated `researchconnect_test` PostgreSQL database. Confirm Flyway applies V30–V34 there. Do not point the test profile at the development/production database.
