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
