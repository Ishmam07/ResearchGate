# Research Gate — 29 November Checklist PR Plan

> **Historical snapshot notice (12 December 2026):** This document records an earlier V40-era implementation snapshot and is retained as delivery history. Its statements that Messages, Saved Items, Notification Inbox or collaboration audit are still pending are superseded by the current root `README.md` and the merged `main` source (currently through V45). Use the root README's API integration table and smoke-test checklist for the current implementation status.


The consolidated backend archive is a review/apply snapshot. **Do not submit the entire snapshot as one pull request.** The supervisor requested one feature branch and pull request per module, with service tests and HTTP CSRF/role checks for every new endpoint.

## Current delivery status (reconciled 10 December 2026)

The current project ZIP/main snapshot contains the Direct Messages and Saved Items backend and frontend integrations. Their implementation is present; the supervisor's cross-module Messages acceptance gate is still pending because `ChecklistWorkflowPersistenceIntegrationTest` is not present in this snapshot. Notification Inbox is not implemented at application/API/UI level even though V37's table migration exists. Do not treat the presence of that migration as completion.

The Collaboration Request Audit History follow-on (item 11 in the reconciled checklist) is authored in the current update as a separate read-only Admin API + screen. It must be reviewed, tested locally and merged as its own feature PR.

## Required feature PR order and status

### PR 1 — Direct Messaging — implementation present in current main snapshot

- Branch: `feature/direct-messaging`
- Suggested title: `feat(messages): add persistent applicant-owner direct messaging`
- Migration: `V35__create_direct_messaging.sql`
- Main implementation:
  - `DirectMessageConversation`, `DirectMessage`
  - Message DTOs and repositories
  - `DirectMessageService` / `DirectMessageServiceImpl`
  - `DirectMessageController`
  - `DirectMessageSentEvent` (event contract only; no inbox dependency)
  - `/api/v1/messages/**` Student/Faculty matcher in `SecurityConfig`
  - Direct-message pseudonymization and its lifecycle test
- Tests:
  - `DirectMessageServiceImplTest`
  - `DirectMessageServiceIntegrationTest`
  - Message-specific CSRF/role/participant assertions in `OpportunityApplicationSecurityIntegrationTest`
- Depends on: existing Opportunities/Applications merged by PR #13 and their status/owner model.

The current main snapshot already contains the Messages implementation and its `DirectMessageSentEvent` contract. Preserve that event shape so the later Notification Inbox module can subscribe without coupling Messages to inbox delivery.

### PR 2 — Saved Items — implementation present in current main snapshot

- Branch: `feature/saved-items`
- Suggested title: `feat(saved): persist saved researchers and opportunities`
- Migration: `V36__create_saved_items.sql`
- Main implementation:
  - `SavedItem`, `SavedItemType`, saved-item DTOs/repository/service/controller
  - `ResearcherEndpointAccessService` and implementation (active Student/Faculty guard, explicit Admin denial)
  - Exact visibility-aware researcher lookup in `ResearcherProfileRepository` and `ResearcherDiscoveryServiceImpl`
  - `/api/v1/saved-items` Student/Faculty matcher in `SecurityConfig`
- Tests:
  - `SavedItemServiceImplTest`
  - `ResearcherEndpointAccessServiceImplTest`
  - Exact-visibility lookup cases in `ResearcherDiscoveryServiceImplTest`
  - Saved-item CSRF/role assertions in `OpportunityApplicationSecurityIntegrationTest`
- Depends on: existing Researcher Discovery PRs #7–#9 and Opportunity Discovery PR #13.

This module includes both Saved Researchers and Saved Opportunities; do not reduce it to opportunity bookmarks only.

### PR 3 — In-app Notification Inbox — still outstanding

- Branch: `feature/notification-inbox`
- Suggested title: `feat(notifications): add persistent in-app notification inbox`
- Migration: `V37__create_notification_inbox.sql`
- Main implementation:
  - `InAppNotification`, `NotificationType`, notification DTOs/repository/service/controller
  - `DirectMessageNotificationListener` listening to `DirectMessageSentEvent` from PR 1
  - Notification hooks for application submitted/status changed, opportunity invitations, project invitations and project milestones
  - `/api/v1/notifications/**` Student/Faculty matcher in `SecurityConfig`
  - Notification privacy redaction in account pseudonymization
- Tests:
  - `NotificationInboxServiceImplTest`
  - `DirectMessageNotificationListenerTest`
  - Notification persistence/event assertions in `ResearchProjectInvitationServiceIntegrationTest`
  - Notification CSRF/role assertions in `OpportunityApplicationSecurityIntegrationTest`
  - Notification pseudonymization assertions in `AdminAccountLifecyclePseudonymizationIntegrationTest`
  - `ChecklistWorkflowPersistenceIntegrationTest` — cross-module checklist definition-of-done test; belongs after PRs 1 and 2 are merged.
- Depends on: PR 1 (`DirectMessageSentEvent`) and PR 2 (`ResearcherEndpointAccessService`), plus existing opportunity/project services.

### PR 4 — Collaboration Request Audit History (follow-on, authored in this update)

- Branch: `feature/collaboration-request-audit-history`
- Suggested title: `feat(admin): add collaboration request audit history search`
- Scope: read-only Admin endpoint `GET /api/v1/admin/collaboration-request-audit-events`, filtered/paginated repository query, active-Admin database recheck, separate Admin page and API contract coverage.
- Audit types: Opportunity Applications, Opportunity Invitations and Research Project Invitations.
- Preserve append-only repository constraints: `save` plus read-only search only; no update/delete API, endpoint or repository method.
- Tests added: service-level filtering/pagination/role protection and HTTP Admin/Student/anonymous access checks.
- Frontend contract test (9/9) and Vite build have passed. Fresh backend compile/integration test execution is pending; do not merge on the basis of authored backend test classes alone.

## Existing-module test-evidence follow-ups

The Auth and Profile implementations already exist. The uploaded source did not show sufficient dedicated service-test evidence for the complete workflows, so this package adds tests without rewriting those production features.

### Auth service-test coverage

- Branch: `test/auth-service-coverage`
- Suggested title: `test(auth): cover signup, login, OTP cryptography and password reset services`
- Test classes: `SignupCompletionServiceImplTest`, `LoginServiceImplTest`, `OtpCryptographyServiceImplTest`, `PasswordResetServiceImplTest`.

### Researcher Profile service-test coverage

- Branch: `test/profile-service-coverage`
- Suggested title: `test(profiles): cover researcher profile create and update service`
- Test classes: `ResearcherProfileServiceImplTest` plus existing `ResearcherProfileVisibilityServiceImplTest`.

These two test-only PRs can be reviewed independently of the feature modules described above. Keep Auth and Profile production code unchanged unless a new failing test exposes an actual defect.

## Security rule for all feature PRs

- Use the existing session authentication and CSRF token repository; do not disable CSRF.
- Add explicit Student/Faculty request matchers for each module.
- Retain `.anyRequest().denyAll()`.
- Service-level checks must enforce record ownership/participant access. URL role checks alone do not prove ownership.
- Explicitly deny Admin accounts even if they also carry a Student or Faculty role.
- Test missing CSRF on every state-changing endpoint.
- Test forbidden role/owner/participant access and ensure no other user's records are returned or modified.

## Local integration commands

Run on each feature branch before creating its PR:

```bash
./mvnw clean test
```

The test profile expects PostgreSQL database `researchconnect_test`. Never point the test profile at the development/production database.

For the final cross-module acceptance test after Messages and Saved Items are integrated and before Phase 9 sign-off:

```bash
./mvnw -Dtest=ChecklistWorkflowPersistenceIntegrationTest test
```

## Completion gate

Do not mark Messages delivered until the verified-student workflow passes end-to-end: discover opportunity → submit application → owner accepts → applicant and owner exchange messages → reload data after persistence-context clear/refresh and verify messages exist in PostgreSQL. Do not start Phase 9 until the Messages acceptance gate has been met, the In-app Notification Inbox has been delivered (or explicitly descoped by the supervisor), and the supervisor agrees the reconciled checklist is satisfied.
