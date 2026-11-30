# Phase 5.2 — Applications, Direct Opportunity Invitations and Email Notifications

## Scope

This increment implements the opportunity application lifecycle, owner-to-researcher invitations for a role in an opportunity, invitation decisions, and reliable email notifications for both workflows.

It does not create project records, project memberships, tasks or workspace access. Those belong to the later Project Workspace / Team Management phase. An accepted application or invitation records the collaboration decision and consumes one opening in the selected opportunity role; it is not yet a `project_member` record.

## Application API

All endpoints require an authenticated Student or Faculty session. Existing session authentication and CSRF protection remain enabled. Mutating requests require the session's current CSRF token.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/opportunities/{opportunityId}/applications` | Submit an application |
| GET | `/api/v1/opportunity-applications/me` | List the authenticated applicant's applications; optional `status`, `page`, `size` |
| GET | `/api/v1/opportunity-applications/me/{applicationId}` | Read one of the applicant's own applications |
| POST | `/api/v1/opportunity-applications/{applicationId}/withdraw` | Withdraw an application that is still submitted or under review |
| GET | `/api/v1/opportunities/{opportunityId}/applications` | Creator-only paginated application list; optional `status`, `page`, `size` |
| GET | `/api/v1/opportunities/{opportunityId}/applications/{applicationId}` | Creator-only application detail |
| PATCH | `/api/v1/opportunities/{opportunityId}/applications/{applicationId}/status` | Creator changes review status |

### Submit request

```json
{
  "affiliationId": "<current-admin-verified-diu-affiliation-uuid>",
  "opportunityRoleId": "<role-uuid-from-opportunity-details>",
  "applicationStatement": "I am interested in this research project and can contribute the required skills and time."
}
```

`applicationStatement` must contain 30–3000 characters after trimming. The applicant must choose the exact current affiliation to use for the application.

### Review request

```json
{
  "status": "UNDER_REVIEW",
  "decisionNote": "Reviewing the applicant's research experience."
}
```

Allowed creator transitions are:

- `SUBMITTED` → `UNDER_REVIEW`, `ACCEPTED`, or `REJECTED`
- `UNDER_REVIEW` → `ACCEPTED` or `REJECTED`

Repeated requests for the same current status are idempotent and do not queue duplicate status emails. `ACCEPTED`, `REJECTED`, and `WITHDRAWN` are terminal in this version.

## Direct opportunity invitations

An opportunity creator may invite a discoverable Student or Faculty researcher to one of that opportunity's roles. The invitee must have a non-private researcher profile and a current Admin-verified DIU affiliation. Account role and the selected opportunity role remain separate concepts.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/opportunities/{opportunityId}/invitations` | Creator sends a role-specific invitation |
| GET | `/api/v1/opportunity-invitations/me` | Invitee's paginated invitation inbox; optional `status`, `page`, `size` |
| GET | `/api/v1/opportunity-invitations/me/{invitationId}` | Invitee reads the full opportunity details attached to their invitation |
| GET | `/api/v1/opportunities/{opportunityId}/invitations` | Creator's paginated outgoing invitation list; optional `status`, `page`, `size` |
| POST | `/api/v1/opportunity-invitations/{invitationId}/decision` | Invitee accepts or rejects a pending invitation |
| POST | `/api/v1/opportunities/{opportunityId}/invitations/{invitationId}/cancel` | Creator cancels a pending invitation |

### Send invitation request

```json
{
  "inviteeUserId": "<researcher-user-uuid-from-discovery>",
  "opportunityRoleId": "<role-uuid-from-opportunity-details>",
  "invitationMessage": "Your research interests and Python experience look relevant to this role."
}
```

`invitationMessage` is optional and limited to 1500 characters. Only the owner of the opportunity can send or cancel its invitations. The invitee is derived from the authenticated account for inbox, detail and decision operations; an invitation ID alone never grants access.

### Postman request examples

Use the project's `{{baseUrl}}` variable and the authenticated session cookie. Every `POST`/`PATCH` request must also send the current CSRF header returned by `GET {{baseUrl}}/api/v1/auth/csrf` (normally `X-CSRF-TOKEN: {{csrfToken}}`).

```text
POST  {{baseUrl}}/api/v1/opportunities/{{opportunityId}}/invitations
GET   {{baseUrl}}/api/v1/opportunity-invitations/me?status=PENDING&page=0&size=20
GET   {{baseUrl}}/api/v1/opportunity-invitations/me/{{invitationId}}
POST  {{baseUrl}}/api/v1/opportunity-invitations/{{invitationId}}/decision
GET   {{baseUrl}}/api/v1/opportunities/{{opportunityId}}/invitations?status=ACCEPTED
POST  {{baseUrl}}/api/v1/opportunities/{{opportunityId}}/invitations/{{invitationId}}/cancel
PATCH {{baseUrl}}/api/v1/opportunities/{{opportunityId}}/applications/{{applicationId}}/status
```

### Invitee decision request

```json
{
  "status": "ACCEPTED"
}
```

The only allowed decisions are `ACCEPTED` and `REJECTED`. An invitation can be decided only while `PENDING`. The owner may cancel only a `PENDING` invitation. Rejected/cancelled invitation history is retained, and a later invitation may be sent again. A pending or accepted invitation blocks a parallel application to the same opportunity; an active application blocks an invitation to the same opportunity.

### Confidentiality and invitee access

Direct invitations may be used to share an opportunity with one selected researcher even when its visibility is `PRIVATE` or its confidentiality is `CONFIDENTIAL`/`RESTRICTED`. The invitation-detail endpoint checks that the authenticated user is the recorded invitee and returns the full current opportunity brief, including abstract, problem statement, tasks, deliverables, role requirements, timeline, credit expectations and data-access restrictions. The full brief is not copied into email. A person who is not the invitee cannot fetch it by guessing an invitation UUID.

An invitation does not reserve a role opening when sent. Capacity is rechecked under the opportunity and role row locks when the invitee accepts. If another applicant/invitee fills the last opening first, the later acceptance receives a conflict response and the invitation remains pending until the creator cancels it or the invitee rejects it.

## Email notifications

The system sends these email notifications through a transactional outbox:

| Event | Recipient | Email purpose |
|---|---|---|
| Application submitted | Opportunity creator | A researcher applied; review the application |
| Application status changed | Applicant | Status moved to `UNDER_REVIEW`, `ACCEPTED`, or `REJECTED` |
| Application withdrawn | Opportunity creator | Applicant withdrew their application |
| Opportunity invitation received | Invitee | Invitation received, with invitation ID and sign-in instruction |
| Invitation accepted/rejected | Opportunity creator / inviter | Invitee's decision |
| Pending invitation cancelled | Invitee | Creator cancelled the invitation |

The application/invitation transaction inserts the corresponding outbox row in the same database transaction. SMTP is performed asynchronously by `CollaborationEmailNotificationScheduler`; a temporary SMTP failure cannot roll back a committed application status or invitation decision. Emails contain minimal event context and identifiers, not private application statements, decision notes, ID-card information or confidential opportunity briefs. The authenticated invitation-detail API is the source for full invitation details.

Delivery is at-least-once, not exactly-once. If an SMTP provider accepts a message but the application loses the acknowledgement or fails before marking the outbox row `SENT`, a retry may produce a duplicate email. Failed delivery is retried after 1 minute, 5 minutes, 15 minutes, 1 hour, 6 hours, 12 hours and 24 hours. After 8 failed attempts, the row becomes `DEAD`. `SENT` and `DEAD` outbox rows are purged after 90 days; the application/invitation history remains.

### Required environment configuration

The mail worker uses the existing SMTP configuration:

- `RESEARCHGATE_MAIL_HOST`
- `RESEARCHGATE_MAIL_PORT` (default 587)
- `RESEARCHGATE_MAIL_USERNAME`
- `RESEARCHGATE_MAIL_PASSWORD`
- `RESEARCHGATE_MAIL_FROM`
- `RESEARCHCONNECT_NOTIFICATIONS_ENABLED` (default `true`)
- `RESEARCHGATE_FRONTEND_BASE_URL` (optional; enables frontend deep links in mail)

When `RESEARCHGATE_FRONTEND_BASE_URL` is blank, email still contains the event and reference ID, but does not include a clickable frontend link. Configure the frontend base URL only after the client routes match the link paths in `NotificationEmailServiceImpl` (`/my-applications/{applicationId}`, `/invitations/{invitationId}`, `/opportunities/{opportunityId}/applications`, `/opportunities/{opportunityId}/invitations`). The test profile disables scheduled delivery; tests inspect the outbox and mock SMTP dispatch.

## Eligibility and collaboration rules

- Only active Student and Faculty accounts with a current Admin-reviewed DIU affiliation may apply, invite, receive invitations or respond. Administrator accounts, including mixed-role Admin accounts, are excluded by service-level checks.
- The creator cannot apply to or invite themselves to their own opportunity.
- Public applications are accepted only for `OPEN`, `CAMPUS`, `STANDARD` opportunities before the application deadline.
- A direct invitation may explicitly share a `PRIVATE`, `CONFIDENTIAL` or `RESTRICTED` opportunity with its selected invitee; it does not make that opportunity generally discoverable.
- The exact applicant/invitee affiliation used for the operation is stored and checked again when an opening is accepted.
- The selected role must belong to the opportunity and have unfilled capacity at acceptance time.
- One application per applicant per opportunity is enforced by the V25 unique constraint, even after withdrawal. A withdrawn application cannot be resubmitted in this version.
- One active (`PENDING`/`ACCEPTED`) invitation per invitee/opportunity is enforced by a partial unique index. Rejected/cancelled records remain historical.
- An active application and an active invitation for the same user/opportunity are mutually exclusive.
- Accepting an application or invitation increments `opportunity_roles.filled_openings` in the same transaction. If all roles are full, the opportunity moves to `FILLED`.

## Locking and database protections

Application acceptance and invitation acceptance use pessimistic locks for participant accounts (stable UUID order), current affiliations, opportunity, selected role and application/invitation record. This serializes competing capacity decisions. Invitation creation also locks the opportunity and selected role before checking the active pair and capacity. Database constraints independently enforce role/opportunity ownership, invitee affiliation ownership, no self-invites, one active invite per opportunity/invitee and valid status/timestamp combinations.

Flyway migrations:

- `V25__create_opportunity_applications.sql` — application records and their composite ownership/capacity constraints.
- `V26__opportunity_invitations_and_collaboration_email_outbox.sql` — invitation records, invitation constraints/indexes and the collaboration email outbox.

## Account pseudonymization compatibility

The account-pseudonymization transaction redacts application statements and decision notes, invitation free-text messages, and identity/title snapshots in collaboration email outbox records involving the target account. Pending invitations involving a pseudonymized user are cancelled. Undelivered notification rows involving that account are marked `DEAD`; no message is sent to a tombstone email address. Application/invitation status and the structural history remain for referential integrity.

## CSRF and authorization

The existing `SecurityConfig` retains session authentication, the current CSRF token repository, and default-deny authorization. Opportunity and invitation endpoints are Student/Faculty-only. Service-level checks additionally reject any account with the `ADMIN` role (including mixed-role accounts) and verify resource ownership and current Admin-reviewed affiliations. Invitee detail/decision operations are scoped to the authenticated invitee; outgoing invitation operations are scoped to the opportunity creator.

## Tests

The backend includes PostgreSQL integration tests for applications, invitation creation/inbox/detail/accept/reject/cancel, private-profile eligibility, duplicate prevention, application/invitation mutual exclusion, and role-capacity protection, plus email composition tests and the existing HTTP authorization/CSRF suite. Integration tests verify that the selected database is `researchconnect_test` before executing.

Run the focused suites from `backend/`:

```bash
./mvnw -Dspring.profiles.active=test -Dtest=OpportunityApplicationServiceIntegrationTest,OpportunityApplicationSecurityIntegrationTest,OpportunityInvitationServiceIntegrationTest,CollaborationNotificationEmailServiceTest test
```

Then run the full test suite:

```bash
./mvnw -Dspring.profiles.active=test test
```

The updated test sources are included in this ZIP. They must be executed locally against the dedicated PostgreSQL `researchconnect_test` database. This build environment could not download the Maven distribution because DNS/network access to Maven Central was unavailable, so no new compile or test pass is claimed for this increment.
