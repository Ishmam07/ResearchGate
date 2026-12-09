# Postman Manual QA — Research Gate Phase 8.2–8.5

This guide assumes Phase 8.1 is already working and the backend has successfully run `./mvnw clean test` locally.

## 0. Test accounts and Postman setup

You need:

- **Owner**: owns the Project being tested.
- **Active Member**: accepted a Phase 8.1 Project invitation and currently has membership `ACTIVE`.
- The Project must be `DRAFT` or `ACTIVE` for writes.

The previously used `fahima_07` membership in your earlier manual test was removed. Do not use that account as an Active Member unless you invite it again and it accepts. Use a currently active member for the steps below.

Environment variables:

| Variable | Value |
|---|---|
| `baseUrl` | `http://localhost:8081` (or your deployed API base URL) |
| `projectId` | Project UUID |
| `ownerUsername` / `ownerPassword` | Owner credentials |
| `memberUsername` / `memberPassword` | Active member credentials |
| `memberUserId` | Active member User UUID |
| `csrfToken` | Updated after login |
| `csrfHeader` | Header name returned by CSRF endpoint |
| `responsibilityId` | Save from create response |
| `taskId` | Save from create response |
| `contributionId` | Save from create response |
| `agreementId` | Save from create/publish response |

Use Postman cookie jar/session cookies. This backend uses session authentication and CSRF, not a Bearer token flow.

For each account switch:

1. `GET {{baseUrl}}/api/v1/auth/csrf`.
2. Login using that account's `/api/v1/auth/login` request.
3. Call the CSRF endpoint again after login and update `csrfToken` and `csrfHeader`.
4. For POST/PUT/PATCH/DELETE requests send `{{csrfHeader}}: {{csrfToken}}` and the current account's session cookie.

Every request should use `{{baseUrl}}`. `expectedVersion` must always come from the most recent response; do not keep using version `0` after an update.

---

## 1. Phase 8.2 — Responsibility Assignment

### Test 8.2.1 — Owner creates a Responsibility

**Account:** Owner  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/responsibilities
```

Body:

```json
{
  "title": "Bangla speech dataset collection",
  "description": "Collect and curate consented Bangla speech samples for the research project.",
  "category": "DATA_COLLECTION",
  "assigneeUserId": "{{memberUserId}}",
  "startDate": "2026-12-09",
  "dueDate": "2026-12-15"
}
```

Expected: `201 Created`, status `ASSIGNED`. Save `id` as `responsibilityId` and response `version`.

Email: `PROJECT_RESPONSIBILITY_ASSIGNED` to the assigned member.

### Test 8.2.2 — Member accepts the Responsibility

**Account:** Active Member  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/responsibilities/{{responsibilityId}}/decision
```

Body:

```json
{
  "decision": "ACCEPTED",
  "comment": "I accept responsibility for the dataset collection work."
}
```

Expected: `200 OK`, status `ACCEPTED`, `acceptedAt` populated.

Email: `PROJECT_RESPONSIBILITY_DECIDED` to Owner.

### Test 8.2.3 — Member starts progress

**Account:** Active Member  
**Method:** `PATCH`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/responsibilities/{{responsibilityId}}/status
```

Body (replace expectedVersion with the version from the accepted response):

```json
{
  "status": "IN_PROGRESS",
  "expectedVersion": 1,
  "comment": "Initial dataset collection has started."
}
```

Expected: `200 OK`, status `IN_PROGRESS`.

Email: `PROJECT_RESPONSIBILITY_STATUS_CHANGED` to Owner.

### Test 8.2.4 — Owner lists Responsibilities

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/responsibilities?page=0&size=20
```

Optional filters: `status=IN_PROGRESS` and/or `assigneeId={{memberUserId}}`. Expected: `200 OK` with paginated result.

### Test 8.2.5 — Owner edits/reassigns Responsibility (optional)

Update:

```http
PUT {{baseUrl}}/api/v1/research-projects/{{projectId}}/responsibilities/{{responsibilityId}}
```

```json
{
  "title": "Bangla speech dataset collection and curation",
  "description": "Collect, label and curate the consented Bangla speech dataset.",
  "category": "DATA_COLLECTION",
  "startDate": "2026-12-09",
  "dueDate": "2026-12-15",
  "expectedVersion": 2
}
```

Reassign:

```http
PATCH {{baseUrl}}/api/v1/research-projects/{{projectId}}/responsibilities/{{responsibilityId}}/assignee
```

```json
{
  "assigneeUserId": "{{anotherActiveMemberUserId}}",
  "expectedVersion": 3
}
```

Expected: `200 OK`. Reassignment resets acceptance to `ASSIGNED`; previous and new assignee receive email. Use real current versions.

### Test 8.2.6 — Responsibility history

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/responsibilities/{{responsibilityId}}/history
```

Expected: `200 OK`; CREATED, ACCEPTED, STATUS_CHANGED, UPDATED/REASSIGNED events appear as applicable.

### Test 8.2.7 — Completion is blocked while child Tasks are open

Run this test after creating a Task in Section 2 (8.3). Keep the Responsibility in `ACCEPTED` or `IN_PROGRESS` while the Task is open. Then try setting the Responsibility to `COMPLETED` while that Task is `TODO`, `IN_PROGRESS` or `BLOCKED`.

Expected: `409 Conflict`.

After all child Tasks are completed/cancelled, the Responsibility may be completed using its current expectedVersion:

```json
{
  "status": "COMPLETED",
  "expectedVersion": 3,
  "comment": "All linked tasks have been completed."
}
```

### Test 8.2.8 — Cancel Responsibility cascades to open child Tasks

Use a **separate accepted/in-progress Responsibility and a separate open Task** for this test. Do not reuse the Responsibility completed in Test 8.2.7; a completed Responsibility cannot be cancelled.

Owner request:

```http
POST {{baseUrl}}/api/v1/research-projects/{{projectId}}/responsibilities/{{responsibilityId}}/cancel
```

No body. Expected `200 OK`, Responsibility `CANCELLED`. Its open child Tasks are also cancelled, event history is written, and Task assignees receive `PROJECT_TASK_CANCELLED` email.

---

## 2. Phase 8.3 — Task Assignment & Tracking

A Task linked to a Responsibility can be created only when the Responsibility is `ACCEPTED` or `IN_PROGRESS`. If you want an unlinked Task, send `responsibilityId: null`.

### Test 8.3.1 — Owner creates a Task

**Account:** Owner  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/tasks
```

Body:

```json
{
  "title": "Collect first ten pilot audio samples",
  "description": "Collect ten consented Bangla audio samples and record the required metadata.",
  "responsibilityId": "{{responsibilityId}}",
  "milestoneId": null,
  "assigneeUserId": "{{memberUserId}}",
  "priority": "HIGH",
  "startDate": "2026-12-09",
  "dueDate": "2026-12-12"
}
```

Expected: `201 Created`, status `TODO`. Save `id` as `taskId` and `version`.

Email: `PROJECT_TASK_ASSIGNED` to member.

If linking a Milestone, use a Milestone from the same Project that is not COMPLETED/CANCELLED.

### Test 8.3.2 — Task list / filtering

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/tasks?page=0&size=20
```

Optional filters: `status=TODO`, `priority=HIGH`, `assigneeId={{memberUserId}}`, `responsibilityId={{responsibilityId}}`, `milestoneId={{milestoneId}}`.

Expected: `200 OK` and paginated `content`.

### Test 8.3.3 — Assigned Member starts Task

**Account:** Member  
**Method:** `PATCH`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/tasks/{{taskId}}/status
```

```json
{
  "status": "IN_PROGRESS",
  "blockedReason": null,
  "expectedVersion": 0
}
```

Expected: `200 OK`, status `IN_PROGRESS`. Email to Owner: `PROJECT_TASK_STATUS_CHANGED`.

### Test 8.3.4 — Member marks Task BLOCKED

```json
{
  "status": "BLOCKED",
  "blockedReason": "Waiting for participant consent confirmation.",
  "expectedVersion": 1
}
```

Expected: `200 OK`, status `BLOCKED`, reason returned. Owner receives email. A missing/blank blocked reason should be rejected by validation/business rules.

### Test 8.3.5 — Member resumes and completes Task

Resume:

```json
{
  "status": "IN_PROGRESS",
  "blockedReason": null,
  "expectedVersion": 2
}
```

Complete:

```json
{
  "status": "COMPLETED",
  "blockedReason": null,
  "expectedVersion": 3
}
```

Completion is allowed only from `IN_PROGRESS` or `BLOCKED`. Expected: `200 OK`, `completedAt` set. Owner receives status email.

### Test 8.3.6 — Owner edits/reassigns Task (optional)

Run this optional test while the Task is still open, before Test 8.3.5 completes it. Completed/cancelled Tasks cannot be edited or reassigned; alternatively create a second open Task for this test.

Edit:

```http
PUT {{baseUrl}}/api/v1/research-projects/{{projectId}}/tasks/{{taskId}}
```

```json
{
  "title": "Collect and label first ten pilot samples",
  "description": "Collect ten consented samples and add the speaker and session metadata.",
  "priority": "URGENT",
  "startDate": "2026-12-09",
  "dueDate": "2026-12-13",
  "expectedVersion": 0
}
```

Do not edit a completed/cancelled Task. Use actual version.

Reassign:

```http
PATCH {{baseUrl}}/api/v1/research-projects/{{projectId}}/tasks/{{taskId}}/assignee
```

```json
{
  "assigneeUserId": "{{anotherActiveMemberUserId}}",
  "expectedVersion": 1
}
```

Expected: `200 OK`; old and new assignees receive email.

### Test 8.3.7 — Task history

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/tasks/{{taskId}}/history
```

Expected: `200 OK`; creation, assignment, status and reassignment events as applicable.

### Test 8.3.8 — Permission tests

- Unassigned Active Member tries to update Task status: expected `403`.
- Assigned member tries to edit Task title/priority with `PUT`: expected `403` or owner-scoped `404`.
- Member tries to change assignee: expected `403` or `404`.
- Member tries `CANCELLED`: expected `403`.
- Owner tries to move an open `IN_PROGRESS`/`BLOCKED` task to `TODO`: allowed.
- Member tries same transition: expected `403`.

---

## 3. Phase 8.4 — Contribution Ledger

### Test 8.4.1 — Member submits a Contribution

**Account:** Active Member  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/contributions
```

Body:

```json
{
  "category": "DATA_COLLECTION",
  "title": "Collected initial pilot Bangla speech samples",
  "description": "Collected and organized the first pilot batch of consented Bangla speech samples with basic metadata and source references.",
  "contributionDate": "2026-12-08",
  "taskId": "{{taskId}}",
  "responsibilityId": "{{responsibilityId}}",
  "milestoneId": null,
  "evidenceReference": "internal-project-evidence:pilot-batch-01"
}
```

Expected: `201 Created`, status `SUBMITTED`. Save `id` as `contributionId`, and `version`.

Email: `PROJECT_CONTRIBUTION_SUBMITTED` to Owner.

### Test 8.4.2 — Contributor edits a pending record (optional)

**Account:** Contributor  
**Method:** `PUT`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/contributions/{{contributionId}}
```

```json
{
  "category": "DATA_COLLECTION",
  "title": "Collected initial pilot Bangla speech samples",
  "description": "Collected and organized the pilot batch of consented Bangla speech samples, including source metadata and collection notes.",
  "contributionDate": "2026-12-08",
  "evidenceReference": "internal-project-evidence:pilot-batch-01-v2",
  "expectedVersion": 0
}
```

Only a `SUBMITTED` contribution can be edited. Expected: `200 OK`; Owner receives `PROJECT_CONTRIBUTION_UPDATED`.

### Test 8.4.3 — Owner reviews and rejects (for dispute testing)

**Account:** Owner  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/contributions/{{contributionId}}/review
```

```json
{
  "status": "REJECTED",
  "reviewComment": "Please clarify the participant consent reference and collection date range.",
  "expectedVersion": 1
}
```

Expected: `200 OK`, status `REJECTED`; contributor receives `PROJECT_CONTRIBUTION_REVIEWED`. A rejection reason is required.

### Test 8.4.4 — Contributor disputes the review

**Account:** Contributor  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/contributions/{{contributionId}}/dispute
```

```json
{
  "reason": "The consent reference is retained in the restricted research evidence folder and can be verified by the Project Owner.",
  "expectedVersion": 2
}
```

Expected: `200 OK`, status `DISPUTED`; reviewer receives `PROJECT_CONTRIBUTION_DISPUTED`.

### Test 8.4.5 — Owner resolves the dispute

**Account:** Owner (or permitted member reviewer if the contributor is the Owner)  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/contributions/{{contributionId}}/review
```

```json
{
  "status": "ACKNOWLEDGED",
  "reviewComment": "Verified the restricted evidence reference and accepted the contribution.",
  "expectedVersion": 3
}
```

Expected: `200 OK`, status `ACKNOWLEDGED`; contributor receives `PROJECT_CONTRIBUTION_DISPUTE_RESOLVED`.

### Test 8.4.6 — Contribution list, summary and history

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/contributions?page=0&size=20
```

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/contributions/summary
```

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/contributions/{{contributionId}}/history
```

Expected: `200 OK`. Summary contains counts per contributor (total, submitted, acknowledged, rejected, disputed). This is not an authorship ranking.

### Test 8.4.7 — Permission tests

- A contributor cannot edit another person's record: `403`.
- Owner cannot review their own contribution: `403`.
- Active Member can review only a contribution submitted by the Project Owner.
- A contribution cannot be linked to a Task/Responsibility/Milestone from another Project.
- Member must be Active to submit, edit or dispute; a removed member cannot create new contribution changes.

---

## 4. Phase 8.5 — Working Agreements

### Test 8.5.1 — Owner creates a Draft

**Account:** Owner  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/working-agreements
```

```json
{
  "title": "Research Team Working Agreement",
  "content": "The team will communicate progress weekly, protect participant privacy, document research decisions, report blockers promptly, and agree on contribution and publication expectations before manuscript submission."
}
```

Expected: `201 Created`, status `DRAFT`. Save `id` as `agreementId` and `version`.

### Test 8.5.2 — Owner updates Draft

```http
PUT {{baseUrl}}/api/v1/research-projects/{{projectId}}/working-agreements/{{agreementId}}
```

```json
{
  "title": "Research Team Working Agreement",
  "content": "The team will share progress weekly, protect participant privacy, document research decisions, report blockers within one working day, and discuss contribution and publication expectations before manuscript submission.",
  "expectedVersion": 0
}
```

Expected: `200 OK`, still `DRAFT`. Draft edits do not notify all members; the notification is sent when the agreement is published.

### Test 8.5.3 — Owner publishes

```http
POST {{baseUrl}}/api/v1/research-projects/{{projectId}}/working-agreements/{{agreementId}}/publish
```

No body. Expected: `200 OK`, status `PUBLISHED`, `publishedAt` populated. All current Active Members receive `PROJECT_AGREEMENT_PUBLISHED`.

### Test 8.5.4 — Member requests changes

**Account:** Active Member  
**Method:** `POST`  
**URL:**

```http
{{baseUrl}}/api/v1/research-projects/{{projectId}}/working-agreements/{{agreementId}}/acknowledgement
```

```json
{
  "status": "CHANGES_REQUESTED",
  "comment": "Please clarify the expected response time when a research task becomes blocked.",
  "expectedVersion": null
}
```

For a first acknowledgement, omit `expectedVersion` or send `null`. Expected: `200 OK`; Owner receives `PROJECT_AGREEMENT_CHANGE_REQUESTED`.

### Test 8.5.5 — Owner checks the acknowledgement dashboard

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/working-agreements/{{agreementId}}/acknowledgements
```

Expected: `200 OK`. Every current Active Member appears. A member with no decision has `status: null` (Pending); the dashboard also returns total, acknowledged, changes requested and pending counts.

### Test 8.5.6 — Member acknowledges the same version

Use the acknowledgement response's current `version` as `expectedVersion`:

```json
{
  "status": "ACKNOWLEDGED",
  "comment": "The updated expectations are clear and understood.",
  "expectedVersion": 0
}
```

Expected: `200 OK`; Owner receives `PROJECT_AGREEMENT_ACKNOWLEDGED`.

### Test 8.5.7 — Owner publishes a new version

Owner creates a new Draft and publishes it. New `versionNumber` should be previous + 1; previous published version becomes `SUPERSEDED`. All active members receive email for the new published version. Old acknowledgements remain attached to the old version; the new version starts with all current members Pending.

### Test 8.5.8 — Agreement history

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/working-agreements/versions
```

```http
GET {{baseUrl}}/api/v1/research-projects/{{projectId}}/working-agreements/{{agreementId}}/acknowledgement-history
```

Expected: `200 OK` with version and acknowledgement event history.

---

## 5. Cross-module and security regression tests

### Member removal handover

Create an open Responsibility and an open Task assigned to the active member. Owner removes the member using the Phase 8.1 endpoint:

```http
DELETE {{baseUrl}}/api/v1/research-projects/{{projectId}}/members/{{memberId}}
```

Expected:

- Membership response `REMOVED`.
- Open Responsibilities and Tasks assigned to that former member are reassigned to the Project Owner.
- A previously declined Responsibility is reset to `ASSIGNED` under the Owner.
- Completed/cancelled work stays historical.
- Former member receives removal and reassignment notifications.
- Former member's shared Project list no longer contains this Project; direct read is denied.

### Terminal Project lifecycle

Use a **disposable test Project** only; this test closes open work permanently. Owner changes Project status to `COMPLETED`, `CANCELLED` or `ARCHIVED` through the Phase 7 endpoint. Expected: pending Project invitations cancelled; open Responsibilities and Tasks cancelled; histories written; assignees notified. Do not use the Project you intend to keep working on.

### Other security cases

- Admin-only account gets `403` on all Phase 8.2–8.5 collaboration endpoints.
- Member cannot create/update/reassign/cancel Responsibilities or Tasks owned by Project Owner.
- Member can only update their assigned Task status.
- Member can submit/edit/dispute only their own Contribution.
- Owner cannot review own Contribution or acknowledge own Working Agreement.
- Removed Member cannot read Project collaboration data.
- Missing CSRF on state-changing request: `403`.
- Stale `expectedVersion`: `409 Conflict`.
- Page < 0, size < 1, or size > 50: `400 Bad Request`.
- Wrong-project linked record ID: rejected; never rely only on a UUID supplied by the client.

---

## 6. Email delivery verification

Phase 8.2–8.5 business actions insert notification rows into the existing transactional Collaboration Email Outbox. Check the outbox delivery status and recipient Inbox/Spam separately.

Local environment variables (existing `application.properties` bindings):

```text
RESEARCHGATE_MAIL_HOST
RESEARCHGATE_MAIL_PORT=587
RESEARCHGATE_MAIL_USERNAME
RESEARCHGATE_MAIL_PASSWORD
RESEARCHGATE_MAIL_FROM
RESEARCHGATE_FRONTEND_BASE_URL
RESEARCHCONNECT_NOTIFICATIONS_ENABLED=true
RESEARCHCONNECT_NOTIFICATIONS_DISPATCH_INTERVAL=PT15S
RESEARCHCONNECT_NOTIFICATIONS_INITIAL_DELAY=PT5S
```

The scheduler runs by default when notifications are enabled. If SMTP is missing or rejected, the API business transaction can still succeed while the outbox retries delivery; repeated failure eventually moves the notification to `DEAD`. The API response is therefore not proof that an email reached the Inbox.

## 7. Suggested manual-test order

1. Verify owner/member sessions and active membership.
2. Complete Responsibility create → accept → progress.
3. Create linked Task → status transitions → history.
4. Verify open-child-task completion guard and Responsibility cancellation cascade.
5. Complete Contribution submit → review → dispute → resolution → summary.
6. Complete Working Agreement Draft → publish → member change request/acknowledgement → version 2.
7. Verify member-removal handover and access revocation using a separate test member.
8. Verify terminal Project lifecycle using a disposable Project only.
9. Verify outbox dispatch and actual Inbox delivery.
