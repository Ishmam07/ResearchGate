# Research Gate Backend

Spring Boot 4.1.2 backend for Research Gate. The project uses Java 17, PostgreSQL, Flyway, Spring Security session authentication, CSRF protection and layered service/repository architecture.

## Local development

1. Configure the environment variables referenced by `src/main/resources/application.properties` (database URL/user/password, OTP HMAC key, rate-limit HMAC key, and SMTP settings).
2. Ensure PostgreSQL is running and the configured development database exists.
3. Start the application:

   ```bash
   ./mvnw spring-boot:run
   ```

4. The API is available on port `8081` by default.

Do not commit `.env` files, passwords, HMAC keys, private verification documents, or production database exports.

## Tests

The test profile points to the separate `researchconnect_test` database. Create that database and configure the same required environment variables before running:

```bash
./mvnw -Dspring.profiles.active=test test
```

The test profile uses `ddl-auto=validate` and Flyway migrations. Tests that write fixtures explicitly verify that the active database is `researchconnect_test`.

## Account lifecycle (Phase 6.2)

See [`docs/phase-6.2-account-lifecycle.md`](docs/phase-6.2-account-lifecycle.md) for the deactivation, reactivation, controlled pseudonymization, audit history, data-retention decisions, concurrency controls and test commands.

The deletion endpoint performs controlled pseudonymization, not a physical `DELETE` of the user row. The stable UUID and academic verification/history relationships are retained; direct login/profile identifiers are replaced or redacted and private ID-card bytes are removed.


## In-app notifications

Migration `V37__create_notification_inbox.sql` creates the per-user inbox table. Migrations `V45__complete_in_app_notification_types.sql` and `V47__owner_in_app_opportunity_moderation_notifications.sql` expand its event constraint while preserving existing notification records. The authenticated API is exposed under `/api/v1/notifications`: paginated list (`page`, `size`, `unreadOnly`), unread count, mark one read, and mark all read. Notification ownership is enforced in the repository query; a user cannot inspect or mutate another account's notification.

Major collaboration events create an in-app row in the same business transaction as the existing transactional email-outbox row. SMTP delivery remains asynchronous and independent from inbox persistence. Routine project descriptive-field edits, milestone activity, direct messages and Admin opportunity HIDE/RESTORE/REMOVE decisions create in-app notifications only. Moderation notices go only to the opportunity owner and include the required moderation reason; no moderation email-outbox event is created. Material task/responsibility status transitions remain Email + In-app. The explicit email policy is implemented by `CollaborationEmailEventType.requiresEmail()`; new event types default to email + in-app until deliberately classified as routine. OTP, signup and password-reset messages remain security emails and do not create inbox notifications.

The frontend inbox is `src/BackendNotificationsPage.jsx`; the unread bell badge is refreshed on workspace focus and periodically. `src/notification-arrival.js` compares the latest notification with a per-user last-seen marker so a small dismissible bell-side prompt appears once for a new arrival (the first fetch establishes a baseline). Frontend API contract test: `tests/notification-inbox-api.test.js`. Backend unit coverage includes `InAppNotificationServiceImplTest`, `CollaborationInAppDeliveryTest`, `AffiliationInAppDeliveryTest` and `NotificationDeliveryPolicyTest`.


## Opportunity service integration tests

`ResearchOpportunityServiceImplIntegrationTest` and `OpportunityDiscoveryServiceImplIntegrationTest` exercise the real Opportunity services and PostgreSQL repositories against `researchconnect_test`. They cover draft CRUD and patching, owner-only access, role identity preservation, version-aware status transitions, campus visibility, search filters, pagination, private creator redaction and invalid input handling.

Run only these suites with:

```bash
./mvnw -Dspring.profiles.active=test \
  -Dtest=ResearchOpportunityServiceImplIntegrationTest,OpportunityDiscoveryServiceImplIntegrationTest test
```

See [`docs/opportunity-service-test-coverage.md`](docs/opportunity-service-test-coverage.md) for the full coverage inventory. Always run the full suite before merging.

## Admin Opportunity Moderation

Migration `V46__add_admin_opportunity_moderation.sql` adds a moderation state independent of the owner's recruitment lifecycle: `VISIBLE`, `HIDDEN` or `REMOVED`. Only active Admin accounts can access the protected `/api/v1/admin/opportunities` endpoints; the service rechecks the current account status and persisted `ADMIN` role in addition to the existing Spring Security route guard.

- `GET /api/v1/admin/opportunities?moderationStatus=&query=&page=&size=` searches and paginates the Admin queue.
- `PATCH /api/v1/admin/opportunities/{opportunityId}/moderation` accepts `HIDE`, `RESTORE` or `REMOVE` with a required, meaningful reason.
- `GET /api/v1/admin/opportunities/{opportunityId}/moderation-audit-events?page=&size=` returns the append-only history.

`HIDE` transitions `VISIBLE` to `HIDDEN`; `RESTORE` transitions `HIDDEN` to `VISIBLE`; `REMOVE` transitions `VISIBLE` or `HIDDEN` to terminal `REMOVED`. Removal is a soft-removal, never a physical delete. Opportunity, application, invitation, project-membership and other history rows are retained. Moderation does not overwrite recruitment status. Hidden and removed opportunities are excluded from public discovery and cannot receive new applications/invitations; pending application/invitation acceptance and owner-side publish/reopen/role changes are rechecked against moderation state.

Audit rows include the opportunity, action, previous/next moderation state, Admin user and username snapshot, required reason and timestamp. The repository exposes insert/read operations only, entity columns are non-updatable, and a PostgreSQL trigger rejects audit-row UPDATE/DELETE.

The Admin UI is `src/AdminOpportunityModerationPage.jsx`; its API contract is covered by `tests/admin-opportunity-moderation-api.test.js`. PostgreSQL-backed integration coverage is in `AdminOpportunityModerationIntegrationTest` and the application/invitation integration suites.

Run the focused backend moderation and recruitment-guard suites:

```bash
./mvnw -Dspring.profiles.active=test \
  -Dtest=AdminOpportunityModerationIntegrationTest,OpportunityApplicationServiceIntegrationTest,OpportunityInvitationServiceIntegrationTest,OpportunityDiscoveryServiceImplIntegrationTest test
```

The test profile must use `researchconnect_test`. Never run these fixtures against development or production data.
