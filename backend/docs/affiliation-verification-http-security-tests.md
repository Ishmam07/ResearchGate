# Affiliation verification HTTP security integration tests

The `AffiliationVerificationDocumentUploadSecurityIntegrationTest` suite exercises the private ID-card upload endpoint through the real Spring MVC and Spring Security filter chain.

It uses:

- the real login endpoint and authenticated HTTP sessions;
- the real CSRF endpoint and `X-CSRF-TOKEN` request header;
- multipart form-data requests with an in-memory synthetic PNG;
- `researchconnect_test` only, with an isolated temporary private-storage directory;
- real PostgreSQL persistence and Flyway migrations.

Coverage includes unauthenticated access, missing CSRF, successful owner upload, cross-user ownership denial, Admin document viewing, Admin rejection, audit-event creation, owner resubmission into a new verification attempt, and renewed Admin queue/document access.

The tests create synthetic image data in memory. They do not use or copy any real student identity-card image.
