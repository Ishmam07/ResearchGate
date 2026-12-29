# Research Gate — React/Vite + Spring Boot

Research Gate is a DIU-focused research collaboration platform. This repository contains the React/Vite frontend and Spring Boot backend. The frontend preserves the existing Research Gate visual system, English/Bangla language toggle, light/dark themes and responsive workspace layout.

## Current integration status

The frontend now uses the authenticated Spring Boot backend for the features that currently have API support:

- **Authentication:** student email-OTP signup, role-based username/password login, logout, CSRF-protected session requests and email-OTP password reset.
- **Researcher profile:** create/read/update profile, weekly availability and profile visibility.
- **Affiliation verification:** view existing DIU affiliation records, update department/program details, upload private JPEG/PNG ID-card evidence and resubmit after an eligible rejection.
- **Researcher discovery:** authenticated researcher search by keyword, focus category and focus name, with backend pagination.
- **Research Project Workspace:** private owner-scoped project create/list/details/update, lifecycle transitions, optimistic version checks and milestone management. Student/Faculty accounts use the real backend API; the local Faculty preview retains its sample workspace.
- **Opportunity recruitment:** authenticated campus opportunity discovery, detail view, role-based applications, applicant application history/withdrawal, owner posting management, draft editing, publish/pause/reopen/cancel lifecycle and owner-side application review. Opportunity owners can send role-specific invitations to discoverable researchers while an Opportunity is a draft or open, review invitations sent for each Opportunity and cancel pending invitations. Invitees can review the complete brief from Requests & applications; they may decline while it is a draft, but can accept only after it is published. Accepting an invitation for a Project-linked Opportunity reserves the selected role and creates Project membership in the same transaction. Direct Project invitations remain available from the Project Workspace for adding additional collaborators. The same page includes paginated received applications and the user's own submitted applications.
- **Project ↔ Opportunity workflow:** create a private Project and start a linked recruitment campaign from its detail view, or create a Project from one of your standalone Opportunities. Only safe context (title, research area, stage and target start date) is prefilled into the public Opportunity brief; private research goals, milestones and internal notes are not copied. Project and Opportunity ownership/affiliation are enforced by service rules and a composite database foreign key.
- **Recruitment lifecycle consistency:** at most one OPEN/PAUSED campaign can be linked to a Project at a time. Putting a Project ON_HOLD pauses open recruitment; terminal Project states cancel its draft/active campaigns. An accepted application does not automatically become Project membership. Accepting a role-specific invitation for a Project-linked Opportunity does create Project membership; direct Project invitations remain available for additional collaborators.
- **Direct Messages:** persistent one-to-one conversations for eligible accepted Opportunity applications and permitted Project team members. The app-wide authenticated STOMP/WebSocket connection delivers messages, typing indicators, online presence, read receipts, conversation previews and unread updates in real time; REST remains responsible for conversation creation/listing, paginated history and reconnect synchronization; the Messages UI performs live send and read-state writes only over STOMP.
- **Saved Items:** authenticated users can save, list, remove and reopen the exact researcher profile or opportunity they saved through `src/SavedItemsPage.jsx`; the backend rechecks target visibility on detail reads.
- **Admin verification:** backend-issued `ADMIN` role login, pending verification queue, protected private document preview, reasoned approve/reject decisions and per-verification-record affiliation audit history.
- **Collaboration Request Audit History:** the read-only Admin API and separate Admin screen search append-only state-transition events for Opportunity Applications, Opportunity Invitations and Project Invitations. This is separate from affiliation-verification and account-lifecycle audit history.
- **Admin Opportunity Moderation:** the protected Admin queue supports reasoned hide, restore and terminal soft-removal actions. Each transition records an append-only audit event with actor, state change, reason and timestamp. Moderation is separate from recruitment status; hiding/removing never hard-deletes the opportunity or its applications, memberships or history.
- **Notifications:** authenticated Student, Faculty and Admin accounts have a private paginated in-app inbox, unread count, per-item read state and mark-all-read. The topbar bell displays the unread badge and refreshes on a timer/focus; a new notification since the user's last observed inbox item triggers a one-time dismissible prompt beside the bell. Major collaboration decisions are delivered through both the existing transactional email outbox and the in-app inbox; routine descriptive edits, milestones, direct messages and Admin opportunity moderation decisions are in-app only. Email delivery remains asynchronous and SMTP failures do not remove the in-app item.

Admin sign-in is **not a local demo**. There is no Admin role selector, mock Admin credential or public Admin signup. The account must already exist and have the backend `ADMIN` role assigned by an authorized operator. Student and faculty accounts use the same sign-in form; the role returned by the backend determines the workspace.

## Backend features that do not yet have frontend/API support

Smart matching, automated matching explanations, feedback, portfolio records and taxonomy management remain prototype/deferred areas for signed-in backend users. Project team membership and invitations are implemented in the backend; Responsibilities, Tasks, Contribution Ledger and Working Agreements remain distinct Phase 8 modules. Accepted Opportunity applications do not silently create Project membership.

The notification inbox is implemented on the V37 `in_app_notifications` table; V45 and V47 expand the allowed notification types without deleting existing rows. Admin opportunity HIDE/RESTORE/REMOVE decisions create owner-facing in-app notices only, with the moderation reason and opportunity link; they do not enqueue email. The in-app inbox and transactional email outboxes are separate delivery channels. Direct Messages use authenticated STOMP over WebSocket for live delivery, typing, presence and read receipts; notification preferences and general-purpose WebSocket push for unrelated inbox events remain separate future work. User blocking and reports/appeals remain outside the current backend workflow. Admin Opportunity Moderation is implemented separately from owner recruitment status: active Admins can hide, restore or soft-remove an opportunity with a required reason and immutable audit history. Hidden and removed opportunities are excluded from discovery and new recruitment; existing records and collaboration history are retained.

Backend-only controls such as private file storage, upload rate limits, retention/deletion scheduling, transactional email outbox and database audit persistence are enforced by the backend. They do not require separate user-facing frontend actions.

## Run locally

Requirements: Node.js 20.19+ (or a supported newer Node.js release) and npm.

1. Start the Spring Boot backend with its configured development database and secrets. The backend should be available at `http://localhost:8081` by default.
2. From this project folder, install dependencies and start Vite:

```bash
npm ci
npm run dev
```

3. Open `http://localhost:5173/`.

Vite proxies `/api` requests to `http://localhost:8081`. To use another backend origin, set `RESEARCHCONNECT_API_ORIGIN` before starting Vite. For example:

```bash
RESEARCHCONNECT_API_ORIGIN=http://localhost:8081 npm run dev
```

The frontend uses same-origin `/api/v1` requests through the Vite proxy, `credentials: 'include'` for the backend session cookie, and the CSRF header returned by `/api/v1/auth/csrf`. Do not disable CSRF or weaken backend authorization to make the UI work. Always use the Vite root (`http://localhost:5173/`) for the live React frontend.

## Authentication and roles

- **Student:** use the signup flow with an eligible official DIU student email, verify the email OTP, complete signup and sign in.
- **Faculty:** sign in using an existing backend-issued faculty account. The frontend does not create faculty accounts through student signup.
- **Admin:** sign in using an existing backend account with the `ADMIN` role. Admin provisioning must remain an operator-controlled backend/database task; never add a public Admin signup or client-side Admin bypass.

Email OTP verifies mailbox ownership only. It does not verify current student/faculty affiliation. An authorized Admin must review the private university ID-card evidence before the affiliation is marked verified.

## Main backend API integrations

The frontend client is in `src/api.js`; backend-connected screens are in `src/BackendFeatures.jsx`, `src/ResearchProjectsPage.jsx`, `src/BackendOpportunitiesPage.jsx`, `src/BackendRequestsPage.jsx`, `src/AdminOpportunityModerationPage.jsx` and `src/App.jsx`.

| Feature | Backend endpoints used |
|---|---|
| Signup OTP | `POST /api/v1/auth/signup/otp/request`, `POST /api/v1/auth/signup/otp/verify`, `POST /api/v1/auth/signup/complete` |
| Login/session | `GET /api/v1/auth/csrf`, `POST /api/v1/auth/login`, `POST /api/v1/auth/logout` |
| Password reset | `POST /api/v1/auth/password-reset/otp/request`, `POST /api/v1/auth/password-reset/otp/verify`, `POST /api/v1/auth/password-reset/complete` |
| Researcher profile | `GET/POST/PUT /api/v1/profiles/me` |
| Availability | `GET/PUT /api/v1/profiles/me/availability` |
| Profile visibility | `PUT /api/v1/profiles/me/visibility` |
| Affiliation | `GET /api/v1/profiles/me/affiliations`, `PUT /api/v1/profiles/me/affiliations/{affiliationId}` |
| ID-card upload | `POST /api/v1/profiles/me/affiliations/{affiliationId}/verification-document` (multipart field: `file`) |
| Researcher discovery | `GET /api/v1/researchers`, `GET /api/v1/researchers/{researcherUserId}` |
| Research projects | `GET/POST /api/v1/research-projects`, `GET /api/v1/research-projects/shared`, `GET/PUT /api/v1/research-projects/{projectId}`, `PATCH /api/v1/research-projects/{projectId}/status` |
| Project milestones | `POST /api/v1/research-projects/{projectId}/milestones`, `PUT /api/v1/research-projects/{projectId}/milestones/{milestoneId}` |
| Project-linked recruitment draft | `POST /api/v1/research-projects/{projectId}/opportunities/drafts` |
| Opportunity drafts & publishing | `POST /api/v1/opportunities/drafts`, `GET/PUT/PATCH /api/v1/opportunities/drafts/{opportunityId}`, `POST /api/v1/opportunities/drafts/{opportunityId}/publish` |
| Opportunity owner management | `GET /api/v1/opportunities/mine`, `GET /api/v1/opportunities/mine/{opportunityId}`, `PATCH /api/v1/opportunities/mine/{opportunityId}/status`, `POST /api/v1/opportunities/mine/{opportunityId}/roles`, `PATCH /api/v1/opportunities/mine/{opportunityId}/roles/{roleId}/openings` |
| Opportunity discovery | `GET /api/v1/opportunities`, `GET /api/v1/opportunities/{opportunityId}` |
| Opportunity applications | `POST /api/v1/opportunities/{opportunityId}/applications`, `GET /api/v1/opportunities/{opportunityId}/applications`, `PATCH /api/v1/opportunities/{opportunityId}/applications/{applicationId}/status`, `GET /api/v1/opportunity-applications/me`, `GET /api/v1/opportunity-applications/received/me`, `POST /api/v1/opportunity-applications/{applicationId}/withdraw` |
| Opportunity invitations | `POST /api/v1/opportunities/{opportunityId}/invitations`, `GET /api/v1/opportunities/{opportunityId}/invitations`, `GET /api/v1/opportunity-invitations/me`, `GET /api/v1/opportunity-invitations/me/{invitationId}`, `POST /api/v1/opportunity-invitations/{invitationId}/decision`, `POST /api/v1/opportunities/{opportunityId}/invitations/{invitationId}/cancel` |
| Project invitations and team | `POST /api/v1/research-projects/{projectId}/invitations`, `GET /api/v1/project-invitations/me`, `GET /api/v1/project-invitations/sent`, `GET /api/v1/research-projects/{projectId}/invitations`, `POST /api/v1/project-invitations/{invitationId}/decision`, `POST /api/v1/research-projects/{projectId}/invitations/{invitationId}/cancel`, `GET /api/v1/research-projects/{projectId}/team`, `DELETE /api/v1/research-projects/{projectId}/members/{memberId}` |
| Project collaboration workspace | Under `/api/v1/research-projects/{projectId}`: `/responsibilities/**`, `/tasks/**`, `/contributions/**`, `/working-agreement`, `/working-agreements/**` (including assignment/decision/status/history, review/dispute and acknowledgement actions) |
| Admin user directory and lifecycle | `GET /api/v1/admin/users`, `GET /api/v1/admin/users/{userId}`, `GET /api/v1/admin/administrators`, `PUT /api/v1/admin/users/{userId}/deactivation`, `PUT /api/v1/admin/users/{userId}/reactivation`, `DELETE /api/v1/admin/users/{userId}`, `GET /api/v1/admin/users/{userId}/lifecycle-audit-events` |
| Admin monitoring | `GET /api/v1/admin/monitoring/overview` |
| Admin opportunity moderation | `GET /api/v1/admin/opportunities?moderationStatus=&query=&page=&size=`, `PATCH /api/v1/admin/opportunities/{opportunityId}/moderation` (action + required reason), `GET /api/v1/admin/opportunities/{opportunityId}/moderation-audit-events?page=&size=` |
| Admin queue | `GET /api/v1/admin/affiliation-verifications` |
| Admin private document | `GET /api/v1/admin/affiliation-verifications/{verificationRecordId}/document` |
| Admin decision | `PUT /api/v1/admin/affiliation-verifications/{verificationRecordId}/decision` |
| Per-case affiliation audit | `GET /api/v1/admin/affiliation-verifications/{verificationRecordId}/audit-events` |
| Direct Messages | Authenticated STOMP endpoint `GET /ws`; client sends to `/app/messages/{conversationId}/send`, `/typing` and `/read`, plus `/app/messages/presence/sync`; user queues: `/user/queue/messages`, `/typing`, `/read-receipts`, `/presence`, `/errors`. REST `POST/GET /api/v1/messages/conversations`, `GET /api/v1/messages/conversations/{conversationId}`, `GET /api/v1/messages/conversations/{conversationId}/messages?page=&size=`, and `GET /api/v1/messages/unread-count` remain for conversation creation, paginated history, reconnect sync and the global unread badge. |
| Notification inbox | `GET /api/v1/notifications?page=0&size=20&unreadOnly=false`, `GET /api/v1/notifications/unread-count`, `PATCH /api/v1/notifications/{notificationId}/read`, `PATCH /api/v1/notifications/read-all` |
| Saved Items | `POST/GET /api/v1/saved-items`, `DELETE /api/v1/saved-items/{savedItemId}`; saved researcher/opportunity details reopen through the corresponding discovery detail route |
| Collaboration request audit search (Admin) | `GET /api/v1/admin/collaboration-request-audit-events` with request type/ID, actor and timestamp filters plus pagination |

## Verification and smoke-test checklist

Automated validation available in this package:

```bash
# Frontend contract tests and production bundle
npm ci
npm test
npm run build

# Backend integration/regression suite (Java 17)
cd backend
./mvnw -Dspring.profiles.active=test test
```

`npm test` runs the built-in Node contract tests for the Project Workspace, Opportunity workflow/invitation, Direct Messages, STOMP messaging destinations/subscriptions, Saved Items, Notification Inbox, Admin collaboration-audit and Admin opportunity-moderation API wrappers. The tests assert routes, payloads, session-cookie handling and CSRF headers. `npm run build` verifies that Vite can compile and bundle the full frontend.

The backend test profile must point to the dedicated `researchconnect_test` database. Flyway validates and applies the repository's checked-in migrations (currently through V47) during backend test-context initialization. Do not point the test profile at a development or production database. PostgreSQL-backed service integration tests cover opportunity draft CRUD/update/patch, owner isolation, version-aware lifecycle transitions, campus discovery visibility, filtering, pagination and privacy-safe creator details; application/invitation acceptance is rechecked against moderation state; Admin moderation tests cover reason validation, active-Admin authorization, hide/restore/remove transitions, append-only audit and soft-removal. A live browser end-to-end test additionally requires a running Spring Boot backend, test database and Student/Faculty/Admin accounts. The configured Spring simple broker is in-memory and intended for the current single-instance deployment; a multi-instance deployment must use an external STOMP broker relay (for example, RabbitMQ) so sessions on different application instances share destinations and presence.

After starting the backend and frontend, verify with accounts and email addresses you control:

1. Student email-OTP signup, login, browser refresh/session restoration and logout.
2. Password-reset OTP and new-password login.
3. Researcher profile create/update, weekly availability and visibility update.
4. Affiliation record display, department/program update, private document upload, rejection reason and eligible resubmission.
5. Researcher discovery: search by keyword, focus category and focus name; verify pagination and visibility rules.
6. Project Workspace: list/search/filter/paginate own projects, create using a current DIU affiliation, view details, update with the expected version, exercise allowed lifecycle transitions, create/update milestones and verify another account cannot access the owner’s project.
7. Opportunity owner management: create a draft, read it, perform full and partial updates, list by status/project with pagination, and add a role/update its openings after publication. Verify only the owner can read/edit/close it, stale expected versions return a conflict, and invalid status transitions are rejected.
8. Opportunity discovery: search by keyword (including role and requirement names), research area and project stage; verify pagination. Confirm PRIVATE, CONFIDENTIAL and non-OPEN opportunities are excluded and a private creator's identity is not exposed.
9. Opportunity applications: submit as a verified researcher, review as the owner, test accept/reject rules, and withdraw only while SUBMITTED or UNDER_REVIEW. Confirm withdrawal persists, appears in request history/audit and is unavailable after acceptance.
10. Recruitment-first path: create a standalone Opportunity draft, complete/publish it after affiliation verification, then create a Project from that Opportunity. Confirm the source Opportunity is shown in Project recruitment history and remains linked to that Project.
11. Project-first path: open a Project, choose “Find collaborators / Post an opportunity”, save a linked draft, complete the brief and publish it. Confirm only the Opportunity brief is discoverable, not Project milestones or private workspace details.
12. Opportunity/Project lifecycle: move a Project to ON_HOLD and verify OPEN recruitment pauses; return Project to ACTIVE and manually reopen only after checking a future deadline. Verify terminal Project states cancel draft/active linked campaigns. An accepted applicant must not appear as a Project member automatically.
13. Admin login using the real provisioned `ADMIN` account; verify affiliation-verification queue pagination, private image preview, approve/reject with a valid reason, audit history and decision email delivery.
14. Confirm a non-Admin user receives a backend authorization denial on Admin endpoints.
15. As an active Admin, open **Collaboration audit**, filter by request type/ID, actor and time range, verify pagination and confirm the page is read-only.
16. Verify the Notifications page, topbar bell and sidebar show the backend unread count; new items appear after refresh/focus, the All/Unread filters paginate correctly, opening an item marks it read, and Mark all read clears the unread count.
17. Submit an Opportunity application, send/decide/cancel Opportunity and Project invitations, perform affiliation verification, key assignments/decisions, contribution review/dispute and agreement changes; verify each major event creates both an email outbox entry and an in-app notification for the intended recipient.
18. Update a task/responsibility/contribution's routine fields/status, create/update a milestone and send a direct message; verify these create in-app notifications only (no additional collaboration email outbox row). Confirm message notification text does not expose message content and one user cannot read or mark another user's notification as read.
19. As Admin, HIDE, RESTORE and REMOVE a disposable opportunity with a reason; verify each successful transition creates an in-app notification for the owner with the reason and opportunity resource, but no collaboration email-outbox row. Verify the bell-side new-notification prompt appears once for a new item, dismisses or opens the inbox, and does not reappear on the next poll/reload for the same item.
20. As an active Admin, open **Opportunity moderation** from the Admin workspace. Search/filter the queue, open an opportunity and inspect its moderation history. Try to hide it with an empty/short reason and confirm the action is blocked; submit a valid reason and verify the HIDDEN state plus actor/reason/timestamp audit event. Restore it and verify the VISIBLE state and a second audit event. Soft-remove a test opportunity and confirm it becomes terminal, disappears from discovery/new recruitment, remains in the database, and retains its applications, memberships and audit history. Verify a non-Admin receives 403 for queue/history/actions and a write without CSRF is rejected.
21. While an opportunity is HIDDEN or REMOVED, verify public discovery omits it; new applications and invitations are rejected; pending application/invitation acceptance is rejected; and the owner cannot edit, publish, reopen or change recruitment roles. Verify a hidden opportunity can be restored without changing its underlying recruitment status, while a removed opportunity cannot be restored.
22. Sign in as two eligible, verified DIU researchers with an accepted Opportunity or active Project conversation. Verify the authenticated `/ws` STOMP connection, instant message delivery while the recipient is on another workspace page, typing animation, online/offline presence, live conversation preview/unread count and read receipts. Switch away from Messages, receive a message, return and verify REST history sync; interrupt/recover the network and verify automatic reconnect plus persisted missed-message history. Confirm a non-participant cannot send, type or mark the conversation read through STOMP.

Do not use real student identity documents in screenshots, test fixtures or Git commits. The backend stores verification documents privately and serves them only through the authorized Admin endpoint.

## Source layout

- `src/App.jsx` — primary application state, role routing, login/signup/reset flows and page composition.
- `src/api.js` — authenticated API client, CSRF handling, JSON/multipart/binary requests.
- `src/realtime-messaging.js` / `src/realtime-messaging-contract.js` — app-wide `@stomp/stompjs` client, session-cookie WebSocket connection, user-queue subscriptions, heartbeat/reconnect and realtime event routing.
- `src/BackendFeatures.jsx` / `src/collaboration-audit.css` — affiliation, discovery, Admin verification/audit and collaboration request audit.
- `src/BackendNotificationsPage.jsx` / `src/backend-notifications.css` — bilingual in-app notification inbox, unread filters, read actions, pagination, bell badge and one-time bell-side arrival prompt.
- `src/notification-arrival.js` — per-user last-notification marker comparison used to avoid repeating the arrival prompt.
- `src/AdminOpportunityModerationPage.jsx` / `src/admin-opportunity-moderation.css` — Admin-only moderation queue, reasoned hide/restore/soft-remove actions, confirmation and append-only audit history.
- `src/ResearchProjectsPage.jsx` / `src/research-projects.css` — API-connected Phase 7 Project Workspace, lifecycle, milestone UI and recruitment entry points.
- `src/BackendOpportunitiesPage.jsx` / `src/backend-opportunities.css` — Opportunity discovery, posting, draft/publish lifecycle, applications and owner review.
- `src/OpportunityInvitations.jsx` / `src/opportunity-invitations.css` — incoming Opportunity invitation inbox and owner-side role-specific invitation management.
- `backend/src/main/resources/db/migration/V28__link_projects_and_opportunities.sql` — owner/affiliation-safe Project–Opportunity relationship and one-active-campaign database constraint.
- `backend/src/main/resources/db/migration/V39__create_collaboration_request_audit_events.sql` — append-only application/invitation state-transition history.
- `backend/src/main/resources/db/migration/V45__complete_in_app_notification_types.sql` and `V47__owner_in_app_opportunity_moderation_notifications.sql` — forward-only notification type expansions that preserve existing inbox rows.
- `backend/src/main/resources/db/migration/V46__add_admin_opportunity_moderation.sql` — separate opportunity moderation state, actor metadata, audited transitions and database-enforced append-only audit history.
- `backend/src/test/java/com/researchconnect/service/impl/ResearchOpportunityServiceImplIntegrationTest.java` / `OpportunityDiscoveryServiceImplIntegrationTest.java` — PostgreSQL-backed owner-management and campus-discovery service coverage.
- `backend/src/test/java/com/researchconnect/service/impl/AdminOpportunityModerationIntegrationTest.java` — Admin authorization, required reason, state transitions, soft-removal and immutable audit integration coverage.
- `backend/docs/opportunity-service-test-coverage.md` — focused Opportunity service test scope and commands.
- `tests/research-project-api.test.js` — Project API route, payload, session-cookie and CSRF contract test.
- `tests/opportunity-workflow-api.test.js` — Opportunity discovery, draft/publish, applications and Project-link API contract test.
- `tests/opportunity-invitations-api.test.js` — Opportunity invitation endpoint, payload, session-cookie and CSRF contract test.
- `tests/direct-messaging-api.test.js` / `tests/saved-items-api.test.js` — Messages and Saved Items frontend API contracts.
- `tests/notification-inbox-api.test.js` — notification inbox, unread count, per-item read and mark-all-read API/CSRF contract.
- `tests/notification-arrival.test.js` — first-fetch baseline, new-arrival detection, duplicate suppression and out-of-order response handling.
- `tests/collaboration-audit-api.test.js` — Admin collaboration audit history filter/pagination API contract.
- `tests/admin-opportunity-moderation-api.test.js` — Admin moderation queue, action/reason payload, session, CSRF and audit-history API contract.
- `src/backend-integration.css` — styling for backend-connected screens and status notices.
- `src/data.js` and `src/matching.js` — local illustrative prototype data and matching demonstration used by modules whose backend APIs are not available yet.
- `backend/` — Spring Boot API, Flyway schema migrations, service/repository layers and integration tests.
- `backend/src/main/java/com/researchconnect/configs/DirectMessagingWebSocketConfig.java` and `security/DirectMessagingInboundChannelInterceptor.java` — authenticated `/ws` STOMP broker, origin allowlist and restricted inbound destinations.

## Production hardening remains separate

A successful Vite build does not constitute a production security review or a live integration test. Before deployment, configure HTTPS and secure cookies, production secrets, durable encrypted private-document storage, production-safe logging levels and a production database. Validate CORS/session behavior, SMTP delivery, retention scheduling, upload limits and authorization in the deployment environment.
