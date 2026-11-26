# Affiliation Verification Document Retention Policy

## Scope

This policy applies to private JPEG and PNG images submitted as university affiliation evidence. It does not automatically delete verification decision metadata or the associated affiliation history.

## Reviewed documents

- Keep a submitted image available while its verification request is pending.
- After an Admin makes a final `VERIFIED` or `REJECTED` decision, retain the image bytes for 30 calendar days from `verification_records.reviewed_at`.
- After that period, the scheduled retention worker deletes the physical image from private storage and sets `verification_documents.deleted_at`.
- The document metadata, verification decision history, and related audit events remain in PostgreSQL. The image bytes are not retained by this worker after successful deletion.

## Cleanup schedule and retries

- The worker starts five minutes after application startup and runs once per hour.
- Each run processes at most 100 eligible documents.
- If physical deletion fails, `deletion_attempted_at` is recorded and the document is retried after a six-hour backoff.
- Physical deletion uses an idempotent `deleteIfExists` operation. If the file is removed but the database transaction does not commit, the next run can safely repeat the deletion and update the metadata.
- A storage deletion failure does not set `deleted_at`.

## Pending documents

Pending images remain available for Admin review. This policy does not currently expire or purge stale pending submissions. A review service-level agreement or a separate pending-request expiry workflow must be defined before production launch so a request that is never reviewed does not retain an image indefinitely.

## Operational configuration

- `RESEARCHCONNECT_DOCUMENT_RETENTION_ENABLED` (default `true`)
- `RESEARCHCONNECT_DOCUMENT_RETENTION_DAYS` (default `30`)

The cleanup batch size, schedule and deletion retry backoff are application configuration values in `application.properties`.
