# Research Gate — 29 November Checklist Implementation

> **Historical snapshot notice (13 December 2026):** This document is retained as historical delivery context and describes an earlier V40-era snapshot. Its statements that Messages, Saved Items, Notification Inbox, collaboration audit or Admin Opportunity Moderation remain pending are superseded by the current merged `main` source (through V46) and the root `README.md`. Do not use this historical plan as the current checklist or implementation status.




**Source of scope:** the 29 November status supplied by the project owner, plus the supervisor's follow-up that explicitly calls out the in-app Notification Inbox and blocks Phase 9 until the Messages acceptance gate is satisfied and the supervisor agrees.

**Important:** the supervisor should confirm that item 10 is indeed the In-app Notification Inbox. The original 29 November text names nine areas; the tenth is inferred from the later review message. This reconciliation uses the project ZIP main snapshot at `d14763be2c18e92216c0e81397da2aa01a99c9ba` plus the Collaboration Request Audit History work authored in this update. Authored tests are not considered passed until they run locally.

## Scope reconciliation

| # | Checklist area | Existing / related phase | Current implementation state | Evidence / remaining gate |
|---:|---|---|---|---|
| 1 | Authentication and password reset | Phase 2 | **Implemented** — OTP signup, login, logout, session/CSRF and password-reset flows are present. | Existing auth service tests, security tests and current frontend API/session integration. Run the full backend suite before release sign-off. |
| 2 | Researcher profiles | Phase 3 | **Implemented** — profile CRUD, focus areas, availability, visibility and affiliation linkage are present. | `ResearcherProfileServiceImplTest`, `ResearcherProfileVisibilityServiceImplTest` and current profile UI/API. |
| 3 | Researcher discovery | Phase 4 | **Implemented** — authenticated visibility-aware keyword/focus discovery is integrated. | `ResearcherDiscoveryServiceImplTest`, `ResearcherDiscoveryPostgresIntegrationTest`; discovery frontend uses the backend endpoint. |
| 4 | Affiliation verification | Phase 3 / verification hardening | **Implemented** — private document upload, Admin review, audit, retention and decision-email outbox behavior are present. | `AdminAffiliationVerificationIntegrationTest`, `AffiliationVerificationDocumentUploadIntegrationTest`, `AdminAffiliationVerificationSecurityIntegrationTest`, `AffiliationVerificationDocumentUploadSecurityIntegrationTest`. |
| 5 | Admin account lifecycle | Phase 6 | **Implemented** — Admin directory and deactivate/reactivate/pseudonymize/delete workflows with reasoned audit and session protections are present. Transactional email outbox records are redacted during pseudonymization; in-app notification redaction is not implemented because the inbox application layer is absent. | `AdminAccountLifecycleServiceImplTest`, pseudonymization/security integration suites; `AdminAccountLifecyclePage.jsx`. |
| 6 | Opportunities | Phase 5 and Phase 7 integration | **Implemented** — owner management, discovery, applications, role-specific invitations and frontend integration are present. | `OpportunityApplicationServiceIntegrationTest`, `OpportunityInvitationServiceIntegrationTest`, security suites, `tests/opportunity-workflow-api.test.js`, `tests/opportunity-invitations-api.test.js`. |
| 7 | Collaboration requests | Phase 5 and Phase 7 integration | **Implemented** — Opportunity Applications, Opportunity Invitations and Project Invitations support their state workflows. Their state transitions write append-only audit events. | Application/invitation integration tests; V39 audit-event migration; `CollaborationRequestAuditTrailService`. Admin history read path is tracked separately in item 11. |
| 8 | Messages | New checklist module | **Backend + frontend integrated; product-facing page and global unread indicator are implemented in this branch.** Persistent applicant/owner conversations and project-member direct conversations, message history, live read handling and unread-count aggregation are implemented. | `DirectMessageServiceIntegrationTest`, `ProjectDirectMessageServiceIntegrationTest`, `OpportunityApplicationSecurityIntegrationTest`, `src/MessagesPage.jsx`, `tests/direct-messaging-api.test.js`. Supervisor's cross-module acceptance sequence must still be evidenced: discover → apply → owner accepts → exchange messages → clear/reload persistence context and verify stored rows. `ChecklistWorkflowPersistenceIntegrationTest` is absent from current source. |
| 9 | Saved Items | New checklist module | **Backend + frontend integrated in current main snapshot.** Both Saved Researchers and Saved Opportunities can be saved, listed, removed and reopened by loading their exact details; visibility is rechecked on every detail read. | `SavedItemServiceIntegrationTest`, `SavedItemServiceImplTest`, `ResearcherEndpointAccessServiceImplTest`, `src/SavedItemsPage.jsx`, `tests/saved-items-api.test.js`. |
| 10 | In-app Notification Inbox | New checklist module; inferred from follow-up | **Not implemented in current main snapshot.** V37 creates the `in_app_notifications` table, but there is no notification entity/repository/service/controller or inbox/read/unread/preference API and no integrated inbox UI. The email outbox is separate and does not satisfy this item. | Current UI component `BackendNotificationsNotice` explicitly reports that the in-app inbox is unavailable. No `NotificationInboxServiceImplTest`, `DirectMessageNotificationListenerTest` or `ChecklistWorkflowPersistenceIntegrationTest` exists in current source. Supervisor confirmation of this inferred item is still required. |
| 11 | Collaboration Request Audit History | Follow-on to Phase 5 / Admin governance | **Implemented in this update, pending fresh local verification and merge.** Read-only Admin search API and separate Admin frontend screen expose V39 audit records for Applications, Opportunity Invitations and Project Invitations. | `GET /api/v1/admin/collaboration-request-audit-events`; `AdminCollaborationRequestAuditController`, `AdminCollaborationRequestAuditServiceImpl`, paginated repository search, `AdminCollaborationRequestAuditPage`, API contract and backend security/service tests. Existing affiliation audit remains separate. |

## New migrations

The historical supervisor package started from Flyway schema version **V34**. The current main snapshot has migrations through **V40**. Relevant checklist migrations include:

- **V35 — Direct Messaging:** one conversation per accepted opportunity application, with persistent messages and read timestamps.
- **V38 — Project-member Direct Messaging:** extends permitted one-to-one conversations to eligible Project members.
- **V36 — Saved Items:** user-owned opportunity and researcher bookmarks, with target constraints and duplicate protection.
- **V37 — Notification Inbox schema only in current main:** recipient-owned notification table and unread indexing exist, but application-layer inbox behavior is not present in the current main snapshot.

Do not reorder these migrations. The PR dependency order below follows V35 → V36 → V37.

## Direct Messaging design

The conversation is keyed by an accepted `OpportunityApplication`; the applicant and opportunity creator are its only participants. A conversation cannot be opened before the application status is `ACCEPTED`. A unique constraint on `application_id` prevents duplicate conversations.

Endpoints (all under `/api/v1`):

| Method | Path | Purpose |
|---|---|---|
| POST | `/messages/conversations` | Create or retrieve the conversation for `{ "applicationId": "..." }` |
| GET | `/messages/conversations?page=0&size=20` | Current user's conversations |
| GET | `/messages/conversations/{conversationId}/messages?page=0&size=50` | Participant-only message history |
| POST | `/messages/conversations/{conversationId}/messages` | Send `{ "content": "..." }` (1–5000 characters) |
| PATCH | `/messages/conversations/{conversationId}/read` | Mark incoming messages as read |

Only active Student/Faculty users with a current Admin-verified DIU affiliation may use messaging. Admin is explicitly denied, including accounts that also have a Student or Faculty role. Conversation lookups are participant-scoped; a non-participant receives NOT_FOUND. Every mutation remains CSRF-protected by the existing session security configuration.

A sent message publishes a small application event. The Messages module does not depend on the Notification Inbox; the later Inbox module listens to the event. This keeps the Messages PR independently mergeable.

## Saved Items design

The prototype's Saved page has **Saved Researchers** and **Saved Opportunities**. Both are represented in the backend:

| Method | Path | Purpose |
|---|---|---|
| POST | `/saved-items` | Save `{ "itemType": "OPPORTUNITY" | "RESEARCHER", "itemId": "..." }` |
| GET | `/saved-items?page=0&size=20` | List the authenticated user's saved items |
| DELETE | `/saved-items/{savedItemId}` | Remove only an item owned by the authenticated user |

Self-profile saves are rejected. Saving first verifies that the opportunity/researcher is discoverable to the caller. The list rechecks visibility on each read; when a profile/opportunity later becomes private or unavailable, the entry is returned as unavailable without exposing hidden profile data. The exact researcher lookup uses the same PUBLIC/CAMPUS and verified-affiliation policy as discovery.

## In-app Notification Inbox — remaining work

The current main snapshot contains `V37__create_notification_inbox.sql`, which creates the `in_app_notifications` table and its recipient/recent and unread indexes. However, the following application components are absent from the current source:

- Notification entity, type enum, DTOs, repository, service and controller.
- Recipient-only inbox, unread-count, mark-one-read and mark-all-read endpoints.
- Event listeners/hooks for messages, applications, invitations and project milestones.
- Student/Faculty authorization rules and CSRF/security integration tests.
- Notification pseudonymization coverage and a cross-module persistence acceptance test.
- Frontend Notification Inbox and read/unread interaction.

The current `BackendNotificationsNotice` accurately says the in-app inbox is not implemented. The transactional email outbox and affiliation decision emails are separate; they do not complete this checklist item.

The V37 migration should remain immutable if it has been applied. Complete the missing behavior with a new forward migration only if the final implementation requires schema changes.

## Privacy and account lifecycle

Account pseudonymization in the current source:

- Replaces direct-message content authored by the pseudonymized account.
- Redacts relevant transactional email outbox/verification-notification content and identity snapshots.
- Redacts request and collaboration records where implemented by the account-lifecycle pseudonymization workflow.
- Does not yet redact `in_app_notifications`; no notification entity or inbox service is present in the current source. Add corresponding recipient/actor privacy handling when the inbox is implemented.

## Automated workflow evidence and acceptance gate

The current snapshot contains focused Messages and Saved Items integration suites, but it does **not** contain `ChecklistWorkflowPersistenceIntegrationTest`. Therefore the supervisor's end-to-end persistence sequence is not yet proven by the current source package.

Required sequence before Messages is treated as supervisor-accepted:

1. A verified student discovers an eligible Opportunity and saves a researcher/opportunity item.
2. The student applies; the Opportunity owner accepts.
3. The applicant and owner open their permitted conversation and exchange messages.
4. Read state/unread behavior is checked.
5. Clear/reload the persistence context and verify the message, conversation and saved-item rows are still stored in PostgreSQL.
6. Remove saved items and verify the database state.

The in-app Notification Inbox checks become part of this acceptance flow after item 10 is implemented. Do not mark Phase 9 unblocked merely because V37's table exists.


## Verification status for the current update

- The collaboration audit read API, repository search, Admin page, API contract test and backend service/security tests are authored in this update.
- Frontend `npm test`: **9/9 pass**, including the new collaboration-audit API contract test.
- Frontend Vite production build: **successful**; the existing large JavaScript bundle warning (>500 KB) remains.
- Backend Maven compile/test: **not run successfully in this environment**. The Maven wrapper could not download Maven 3.10.1, and no system Maven is installed. Backend tests are authored but remain unverified until run locally against the dedicated `researchconnect_test` database.

Command:

```bash
./mvnw clean test
```
