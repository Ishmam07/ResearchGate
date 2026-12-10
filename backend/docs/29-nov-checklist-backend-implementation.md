# 29 November Checklist Backend Update

This short file is retained as a stable entry point. The consolidated checklist scope, APIs, security, migration order, test evidence and verification limitation are documented in:

- `29-nov-checklist-implementation.md`
- `29-nov-module-pr-plan.md`

Important corrections versus the earlier draft: Saved Items supports both Researchers and Opportunities; the cross-module acceptance test is `ChecklistWorkflowPersistenceIntegrationTest`; Messages, Saved Items and Notification Inbox are intended to be delivered through separate feature PRs; tests in this archive have not been freshly executed in the packaging environment.


## 10 December 2026 reconciliation

The current main snapshot includes Messages and Saved Items backend/frontend integrations. The cross-module `ChecklistWorkflowPersistenceIntegrationTest` required by the supervisor is absent, so Messages acceptance remains pending. V37 creates the notification table only; the notification application/API/UI is missing. Phase 9 remains blocked until the Messages acceptance gate and the Notification Inbox requirement are satisfied or formally descoped by the supervisor.

Collaboration Request Audit History is added as checklist item 11 in the current update: Admin-only read endpoint, paginated/filtered repository query, separate Admin screen, and service/security/API contract tests are authored. Fresh local tests and merge remain pending.
