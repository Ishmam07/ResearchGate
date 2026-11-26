# HTTP Security Test Jackson 3 import fix

This patch replaces the Jackson 2 `com.fasterxml.jackson.databind` imports in
`AffiliationVerificationDocumentUploadSecurityIntegrationTest` with the
Jackson 3 `tools.jackson.databind` package used by this Spring Boot 4 project.

No production source, dependency declaration, or database migration changes.

After merging, run:

```bash
./mvnw -Dtest=AffiliationVerificationDocumentUploadSecurityIntegrationTest test
./mvnw -Dspring.profiles.active=test test
```
