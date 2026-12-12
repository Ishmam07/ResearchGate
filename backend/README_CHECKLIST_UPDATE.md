# Research Gate — 29 November Checklist Backend Update

> **Historical snapshot notice (12 December 2026):** This document records an earlier V40-era implementation snapshot and is retained as delivery history. Its statements that Messages, Saved Items, Notification Inbox or collaboration audit are still pending are superseded by the current root `README.md` and the merged `main` source (currently through V45). Use the root README's API integration table and smoke-test checklist for the current implementation status.


This checklist entry point is reconciled against the current project ZIP main snapshot `d14763be2c18e92216c0e81397da2aa01a99c9ba` (schema V40) and the Collaboration Request Audit History follow-on authored in this update. The supervisor checklist has nine original areas; item 10 (Notification Inbox) is inferred from the later follow-up and should be confirmed with the supervisor. Do not treat a migration-only table as a delivered feature.

## Current module status

1. **Direct Messages (V35 + V38)** — backend and frontend integration are present for accepted-application and permitted Project-member conversations. Supervisor acceptance gate remains pending because the current source has no `ChecklistWorkflowPersistenceIntegrationTest`.
2. **Saved Items (V36)** — backend and frontend save/list/remove for both researchers and opportunities are present, with visibility rechecked on reads.
3. **In-app Notification Inbox (V37)** — only the database table migration is present in the current main snapshot. Notification entity/service/controller, read/unread APIs, event hooks and connected inbox UI remain outstanding. The email outbox is separate.
4. **Collaboration Request Audit History (V39)** — the original append-only audit write path is present; this update adds read-only Admin search API, separate Admin UI and tests (fresh backend test execution still pending).
5. **Auth/Profile test coverage** — existing focused tests cover signup completion, login, password reset, OTP cryptography and researcher profile flows.

Existing Opportunity/Application/Invitation and Project services are retained. The current main snapshot does not contain the Notification Inbox application layer; V37 is schema only.

## Important security and privacy rules

- Existing session authentication and CSRF protection remain enabled.
- Student/Faculty feature endpoints use the existing role matchers; the new audit endpoint is restricted to active Admins. Unmatched routes remain denied.
- Services explicitly reject Admin accounts even if they also have a Student/Faculty role.
- Messages are visible only to the accepted applicant and opportunity owner.
- Saved items are user-owned; researcher/opportunity visibility is rechecked before data is returned.
- The V37 table is reserved for recipient-owned notification data; no notification inbox service or endpoint currently exposes it.
- Account pseudonymization redacts direct-message content authored by the target and relevant transactional email outbox content. In-app notification privacy handling remains outstanding with the Inbox implementation.

## PR separation

Follow `docs/29-nov-module-pr-plan.md` for the reconciled feature PR plan. Messages and Saved Items are present in current main; Notification Inbox remains outstanding; Collaboration Request Audit History is a separate follow-on PR. The Inbox depends on the `DirectMessageSentEvent` contract from Messages.

## Verification status

Frontend contract tests pass **9/9**, including the new audit wrapper, and the Vite production build succeeds (the existing large-bundle warning remains). Backend service/security tests are authored, but **a fresh Maven compile/test run could not be completed here** because the wrapper could not download Maven 3.10.1 from Maven Central and no system Maven is installed. Do not treat backend tests as passed until you run them locally.

From the backend directory, with PostgreSQL test database `researchconnect_test` available:

```bash
./mvnw clean test
```

The cross-module persistence acceptance test is a supervisor requirement, but it is not present in the current main snapshot. Run it after it is added:

```bash
./mvnw -Dtest=ChecklistWorkflowPersistenceIntegrationTest test
```

The test profile points to `jdbc:postgresql://127.0.0.1:5432/researchconnect_test`. Confirm that database name before running tests. Never run the test profile against development or production data.

## API inventory

See `docs/29-nov-checklist-implementation.md` for the updated status of all checklist items, the outstanding Notification Inbox scope, Messages acceptance gate and Collaboration Request Audit History API details.
