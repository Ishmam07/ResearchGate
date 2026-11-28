# Phase 6.2 — Account Lifecycle Management

## Scope

This phase adds administrative lifecycle operations for Student and Faculty accounts:

- Temporary deactivation.
- Reactivation of previously deactivated accounts.
- Controlled permanent account removal through pseudonymization (not a SQL `DELETE`).
- Paginated lifecycle audit history.

Only a user whose persisted roles include `STUDENT` or `FACULTY` and do **not** include `ADMIN` is eligible. Mixed-role accounts containing `ADMIN` are excluded even if they also have a researcher role. An Admin cannot pseudonymize their own account. Admin accounts are not targets for these ordinary account-management operations.

## API endpoints

All endpoints require an authenticated active Admin session and the existing CSRF protection for state-changing requests. The Admin user ID is derived from the authenticated server-side principal; it is never accepted from the request body.

### Deactivate

`PUT /api/v1/admin/users/{userId}/deactivation`

```json
{
  "confirmation": "DEACTIVATE",
  "reason": "Repeated violation of platform participation policy"
}
```

The target must currently be `ACTIVE`. The operation changes it to `DEACTIVATED`, increments `credential_version`, and appends an `ACCOUNT_DEACTIVATED` audit event in the same database transaction.

### Reactivate

`PUT /api/v1/admin/users/{userId}/reactivation`

```json
{
  "confirmation": "REACTIVATE",
  "reason": "Temporary restriction has been reviewed and cleared"
}
```

The target must currently be `DEACTIVATED`. `SUSPENDED` and `DELETED` accounts cannot be reactivated through this endpoint. The operation changes the status to `ACTIVE`, increments `credential_version`, and appends an `ACCOUNT_REACTIVATED` event in the same database transaction.

### Controlled deletion / pseudonymization

`DELETE /api/v1/admin/users/{userId}`

```json
{
  "confirmation": "DELETE",
  "reason": "Approved permanent account removal request"
}
```

The target may be `ACTIVE`, `SUSPENDED`, or `DEACTIVATED`, but not already `DELETED`. The operation returns `204 No Content` when committed.

This endpoint deliberately does **not** physically delete the `users` row. V22/V23 enforce a terminal `DELETED` tombstone and UUID-derived, non-deliverable username/email pseudonyms. Retaining the user UUID and role relationships protects foreign-key integrity and future research authorship/history references.

### Lifecycle audit history

`GET /api/v1/admin/users/{userId}/lifecycle-audit-events?page=0&size=20`

- Requires an active Admin.
- Supports page numbers starting at zero.
- Page size must be between 1 and 100.
- Deleted researcher tombstones remain eligible for audit lookup.
- Admin and mixed-role accounts are not exposed as researcher audit targets.

## Deletion data handling

On a successful pseudonymization transaction:

- `users.username` becomes `deleted_<first-24-hex-characters-of-user-UUID>`.
- `users.email` becomes `deleted+<canonical-user-UUID>@deleted.invalid`.
- `password_hash` is replaced with a hash of a generated, discarded random value.
- `account_status` becomes `DELETED`; `deleted_at` is set; `last_login_at` is cleared; `credential_version` increments.
- `email_verified_at`, creation timestamps, the immutable user UUID and existing role links remain as historical provenance. The account cannot authenticate because its status is terminal and its credentials are replaced.
- Researcher profile is retained as a neutral `Deleted Researcher` private profile; biography is cleared, visibility becomes `PRIVATE`, timezone is reset to `UTC`, and availability/focus-area rows are removed.
- Department/program details are cleared from affiliation rows; affiliations become historical (`is_current = false`). Pending affiliation verification is marked `EXPIRED`. Previous verification outcomes, institution-level history, reviewer and verification timestamps remain.
- Pending verification records become `EXPIRED`; free-text verification decision reasons are redacted.
- Private ID-card file bytes are removed through the existing private storage service. The verification-document metadata row remains. Any still-present file is physically removed and marked deleted; rows whose bytes were removed earlier by the normal retention worker are also covered. Every retained document checksum is overwritten with a zero value so the deleted image cannot be matched by its old SHA-256 fingerprint. The random storage key and non-identifying format metadata remain for the institutional review/audit relationship.
- OTP challenges for the former email are closed/superseded, their email is replaced by the non-deliverable pseudonym and their verifier is overwritten. Unconsumed signup/password-reset tokens are revoked.
- Account-specific HMAC rate-limit buckets (former-email OTP buckets, challenge-ID buckets, and per-user upload buckets) are removed. Shared IP buckets are intentionally retained because they aggregate multiple users. A future anonymous request containing the former email can create a generic anti-abuse bucket again; this does not restore the deleted account or its authentication artifacts.
- Pending affiliation-decision email outbox entries become `DEAD` and their recipient/reason/error fields are redacted. Historical `SENT` outbox entries also have stored recipient identifiers redacted. An email already delivered externally cannot be recalled.
- Verification audit actor username snapshots that refer to the deleted researcher are replaced with the pseudonym; decision free text containing the old username/email is redacted.
- All earlier free-text lifecycle reasons and all free-text affiliation-verification audit reasons for the target's verification records are redacted, while action/event types, actors, status transitions and timestamps remain. The new deletion reason is rejected if it contains the target's username, email, or stored profile display name; operators should avoid entering other personal identifiers or secrets in free text. Application, reverse-proxy, SMTP-provider and infrastructure logs are outside this database transaction and must follow their own retention/redaction policies.
- An `ACCOUNT_PSEUDONYMIZED` lifecycle audit event is appended in the same DB transaction.

## Concurrency and rollback controls

- Target rows are selected with a pessimistic write lock and server-side role/status predicates.
- Deactivation/reactivation/delete all update `credential_version`. Existing sessions fail the existing credential-version validation on their next authenticated request; already-running requests are not interrupted mid-flight.
- Profile/affiliation/upload/review paths use row locks to serialize user-owned changes with deletion. Password-reset completion locks the active user before reset-token/challenge rows. Login locks the active user before writing last-login metadata.
- Password-reset challenge creation and password-reset email delivery lock the active user before the challenge row, matching deletion's user-then-challenge lock order. Delivery holds the user row lock during SMTP send so a password-reset email is either sent before deletion proceeds or is not sent after deletion commits.
- Both signup and password-reset email delivery re-lock and re-check the prepared OTP challenge before sending. If deletion or a resend has already superseded the challenge, the stale OTP is not sent. Signup delivery locks only the challenge row; password-reset delivery locks the active user first and then the challenge. SMTP timeouts must remain finite because these checks intentionally hold a database row lock during the send.
- Database updates and lifecycle audit insertion run in one transaction. If audit persistence fails, account status/identity updates and related database scrubbing roll back.
- Private file deletion is an external filesystem side effect and cannot be rolled back by PostgreSQL. The storage service uses idempotent `deleteIfExists`; if a later DB operation fails, a retry can safely complete using the retained document metadata. If any storage deletion fails, the database transaction is not committed and the API returns `503`.

## Important limitation

Pseudonymization is not the same as irreversible mathematical anonymization: the stable UUID and selected institutional/research history are retained to protect relational integrity and academic attribution. This implementation removes direct login/profile identifiers and private ID-card bytes, but retained institutional history remains linked to a pseudonymous tombstone. Retention policy and applicable institutional/legal requirements should be reviewed before production rollout.

## Tests added/covered

- `AdminAccountLifecycleAuditEventRepositoryIntegrationTest`
- `AdminAccountLifecycleRepositoryIntegrationTest`
- `AdminAccountLifecycleServiceImplTest`
- `AdminAccountLifecycleDeactivationIntegrationTest`
- `AdminAccountLifecycleReactivationIntegrationTest`
- `AdminAccountLifecyclePseudonymizationServiceTest`
- `AdminAccountLifecyclePseudonymizationIntegrationTest`
- `AdminAccountLifecycleSecurityIntegrationTest`
- `AdminAccountLifecycleDeletionSecurityIntegrationTest`

The pseudonymization integration suite covers identity replacement, profile/affiliation cleanup, pending verification expiry, private-document metadata, OTP challenge/token cleanup, rate-limit digest cleanup, notification outbox cancellation/redaction, verification-audit snapshot redaction, retained history and DB rollback on audit failure. HTTP security tests cover Admin authorization, CSRF, unauthenticated/non-Admin rejection, audit retrieval and invalidation of a target's previous session.

Run the targeted deletion and lifecycle tests:

```bash
./mvnw -Dspring.profiles.active=test \
  -Dtest=AdminAccountLifecycleServiceImplTest,AdminAccountLifecyclePseudonymizationServiceTest,AdminAccountLifecycleAuditEventRepositoryIntegrationTest,AdminAccountLifecycleRepositoryIntegrationTest,AdminAccountLifecycleDeactivationIntegrationTest,AdminAccountLifecycleReactivationIntegrationTest,AdminAccountLifecyclePseudonymizationIntegrationTest,AdminAccountLifecycleSecurityIntegrationTest,AdminAccountLifecycleDeletionSecurityIntegrationTest \
  test
```

Then run the full backend suite:

```bash
./mvnw -Dspring.profiles.active=test test
```
