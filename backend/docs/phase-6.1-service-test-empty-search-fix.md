# Phase 6.1 — Service Test Empty Search Fix

The production service normalizes a null or blank search query to an empty string before calling `AdminUserDirectoryRepository`. This avoids binding a null search parameter into PostgreSQL `LOWER()` expressions, which can be inferred as `BYTEA` by PostgreSQL/Hibernate.

The service unit test for a blank query previously stubbed the repository call with a null query argument. The strict Mockito stubbing therefore rejected the actual call, which correctly uses `""`.

This patch updates only that repository stub to expect `eq("")`. It does not change production behavior, repository queries, database schema, or other tests. Strict Mockito stubbing remains enabled.
