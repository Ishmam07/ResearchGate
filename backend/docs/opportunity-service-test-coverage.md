# Opportunity service integration-test coverage

The Opportunity module has two service entry points with PostgreSQL query and ownership behavior that must be verified against the dedicated `researchconnect_test` database:

- `ResearchOpportunityServiceImplIntegrationTest` covers draft creation, normalized response data, role/requirement persistence, owner-scoped listing and pagination, full update, role identity preservation, partial update, unknown patch-field rejection, owner isolation, lifecycle transitions, optimistic version conflicts, and Student/Faculty/Admin/account-status eligibility.
- `OpportunityDiscoveryServiceImplIntegrationTest` covers keyword matching against role and requirement names, research-area and project-stage filters, pagination, campus/open/standard visibility, hidden-opportunity detail protection, private creator identity redaction, verified-DIU viewer eligibility, and search input/pagination validation.

Both classes use `@SpringBootTest`, the `test` profile and a database-name guard. They exercise the real Spring services, repositories and PostgreSQL queries; they are not Mockito-only tests.

Run the focused suites:

```bash
cd backend
./mvnw -Dspring.profiles.active=test \
  -Dtest=ResearchOpportunityServiceImplIntegrationTest,OpportunityDiscoveryServiceImplIntegrationTest test
```

Then run the full backend regression suite:

```bash
./mvnw -Dspring.profiles.active=test test
```

The `test` profile must resolve to `researchconnect_test`. Do not run integration tests against development or production databases.
