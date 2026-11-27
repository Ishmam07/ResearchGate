# Research Gate Phase 6.1 — Admin User Directory

## Scope

This increment adds read-only, database-backed Admin directories for Student, Faculty, and Admin accounts. It intentionally does not add account deactivation, reactivation, deletion, aggregate analytics, or active-presence tracking; those remain subsequent Phase 6 increments.

No Flyway migration is required because the implementation reads the existing `users`, `user_roles`, `roles`, `researcher_profiles`, and `affiliations` tables.

## Endpoints

All endpoints require an authenticated active Admin. Spring Security enforces `ROLE_ADMIN` for `/api/v1/admin/**`, and the service also calls `AdminAuthorizationService.requireActiveAdmin` against the current database state.

### Student/Faculty directory

`GET {{baseUrl}}/api/v1/admin/users?accountType=STUDENT&page=0&size=20`

Supported query parameters:

- `accountType` (required): `STUDENT` or `FACULTY`.
- `query` (optional): case-insensitive search over username, email, display name, department, and program. Blank values are ignored; maximum 100 characters.
- `accountStatus` (optional): `ACTIVE`, `SUSPENDED`, or `DEACTIVATED`.
- `verificationStatus` (optional): current affiliation status `PENDING`, `VERIFIED`, `REJECTED`, or `EXPIRED`.
- `page` (optional, default `0`): zero-based page index.
- `size` (optional, default `20`): values from `1` through `100`.

Results are sorted by registration time descending, then user ID ascending. The response contains `items`, the selected `accountType`, and standard page metadata (`page`, `size`, `totalElements`, `totalPages`, `first`, `last`, `hasNext`). Each item omits credentials and private-document fields.

**Admin exclusion rule:** any account with the `ADMIN` role is excluded from Student/Faculty directory results, even if that account also has a `STUDENT` or `FACULTY` role.

### Student/Faculty account details

`GET {{baseUrl}}/api/v1/admin/users/{userId}`

Returns identity/account metadata, role codes, researcher profile summary, and affiliation history. It does not return password hashes, ID-card image bytes, private storage keys, or other document secrets. An Admin account (including mixed-role accounts) is reported as not found through this endpoint and must be accessed only through the separate Admin directory.

### Separate Admin directory

`GET {{baseUrl}}/api/v1/admin/administrators?page=0&size=20`

Supported filters: optional `query`, optional `accountStatus`, optional `page` and `size`. This directory is read-only and is separate from Student/Faculty account management.

## Security and data handling

- Authorization is checked on every service call, not only at the controller layer.
- Pagination and query length are bounded.
- Search values are bound query parameters; no SQL concatenation is used.
- Admin accounts are excluded from Student/Faculty list and detail routes, including accounts with multiple roles.
- No credential, ID-card bytes, storage key, or password-reset/OTP secret is included in these DTOs.
- These endpoints are read-only; account lifecycle actions will be introduced in a separate increment with explicit reasons, audit, session invalidation, and academic-history preservation.

## Tests added

- Service unit tests for pagination mapping, input validation, separate Admin directory mapping, detail mapping, and mixed-role Admin hiding.
- PostgreSQL integration tests for actual repository queries, Admin exclusion, verification-status filtering, separate Admin listing, and mixed-role detail denial.

Run targeted tests from `backend/`:

```bash
./mvnw -Dspring.profiles.active=test -Dtest=AdminUserDirectoryServiceImplTest,AdminUserDirectoryRepositoryIntegrationTest test
```

The integration test profile expects the dedicated `researchconnect_test` PostgreSQL database. It includes a database-name guard so tests fail instead of using the development database.
