# Phase 6.2 — Pseudonymization Test Fixture Fixes

## Fix 1: Control-character reason validation test

`normalizeReason()` rejects ISO control characters before the service performs target lookup or reads the researcher's profile display name. The unit test now verifies this early rejection and confirms that no target, pseudonymization, document, audit, or downstream persistence repository is accessed.

This preserves the production validation order and avoids fetching personal profile data for an invalid request.

## Fix 2: PostgreSQL timestamp fixture binding

The pseudonymization integration-test fixture previously passed `java.time.Instant` values directly to `JdbcTemplate`. The PostgreSQL JDBC driver may not infer a SQL type for `Instant` in `PreparedStatement.setObject`, and Spring can wrap that driver exception as `BadSqlGrammarException` even though the SQL statement itself is valid.

All `Instant` values supplied as JDBC parameters in the academic-history, verification-history, rate-limit, and notification fixtures are now converted with `Timestamp.from(instant)` before binding.

No production service or migration logic was changed by these test-fixture fixes.

## Fix 3: Mixed-role rejection preserves pre-existing audit history

The integration-test setup creates an initial `ACCOUNT_DEACTIVATED` lifecycle event to verify that pseudonymization preserves historical events and scrubs their free-text reason. The mixed-role rejection test incorrectly expected the target's total lifecycle audit count to be zero, even though that setup event already existed. The test now captures the pre-operation count, verifies that rejection leaves it unchanged, and separately asserts that no `ACCOUNT_PSEUDONYMIZED` event was appended.

No production authorization or pseudonymization logic was changed for this assertion correction.
