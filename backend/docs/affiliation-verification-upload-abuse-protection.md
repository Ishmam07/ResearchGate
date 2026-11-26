# Affiliation Verification Upload Abuse Protection

## Per-account request limits

The application reuses the existing PostgreSQL-backed `rate_limit_buckets` table. Upload subjects are authenticated user UUIDs normalized and HMAC-SHA256 digested by the existing `RateLimitDigestService`; raw user identifiers are not stored in rate-limit rows.

Default policies:

- Maximum 5 eligible ID-card upload requests per authenticated account per fixed 1-hour window.
- Maximum 10 eligible ID-card upload requests per authenticated account per fixed 24-hour window.
- Both counters are persistent and continue to apply across application restarts and application instances that share the same database and HMAC key.
- An eligible upload attempt consumes quota before file validation/storage. Invalid image submissions and requests that later roll back still consume quota, preventing repeated expensive image-decoding attempts.
- Ownership and affiliation-state checks run before consuming quota, so a user cannot consume another user's allowance by submitting someone else's affiliation ID.
- A rejected request returns HTTP 429 and includes the window reset time in the response reason.

## Verification-cycle attempt cap

- Maximum 5 successful ID-card document submissions in one verification cycle, including the initial upload. Therefore, at most 4 resubmissions are possible after the first upload.
- A verification cycle remains open across rejections and user-side academic-detail edits. It closes only after a successful Admin approval, which resets the counter for a later legitimate re-verification cycle.
- The counter is stored on the affiliation row and is incremented in the same transaction as document metadata. It survives image retention cleanup and database restarts.
- The upload service locks the current affiliation row before checking or incrementing the counter. Concurrent uploads for the same affiliation therefore cannot bypass the cap.
- After the fifth attempt is rejected, the upload API returns HTTP 409 and `canResubmitVerification` becomes `false`. Academic-detail edits that would otherwise create a new pending request are also blocked, preventing a user from bypassing the cap by repeatedly editing their affiliation. The user must contact ResearchConnect support for manual assistance; there is no self-service counter reset.
- A successful Admin approval closes the current verification cycle and resets the counter to zero. A future legitimate profile change that requires re-verification can then start a fresh cycle. A rejection never resets the counter.

## Configuration

- `RESEARCHGATE_AFFILIATION_DOCUMENT_UPLOAD_USER_HOURLY_MAX_REQUESTS` (default 5)
- `RESEARCHGATE_AFFILIATION_DOCUMENT_UPLOAD_USER_HOURLY_WINDOW` (default `PT1H`)
- `RESEARCHGATE_AFFILIATION_DOCUMENT_UPLOAD_USER_DAILY_MAX_REQUESTS` (default 10)
- `RESEARCHGATE_AFFILIATION_DOCUMENT_UPLOAD_USER_DAILY_WINDOW` (default `PT24H`)
- `RESEARCHCONNECT_AFFILIATION_VERIFICATION_MAX_DOCUMENT_ATTEMPTS` (default 5; allowed range 1–20)

The HMAC secret remains the existing `RESEARCHGATE_RATE_LIMIT_HMAC_KEY`; no additional secret is introduced.
