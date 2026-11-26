# Affiliation Verification Audit Trail

## Scope

The audit trail records privileged Admin interactions with private affiliation ID-card images and final review decisions. It stores references and event metadata only; it never stores image bytes, image contents, storage paths, or checksums.

## Recorded events

- `DOCUMENT_VIEWED`: an active Admin passed authorization, the server successfully read the private image and verified its SHA-256 checksum, and the application persisted the audit event before returning the image response.
- `DECISION_APPROVED`: an Admin approved the verification record and the corresponding affiliation in the same database transaction.
- `DECISION_REJECTED`: an Admin rejected the verification record and the corresponding affiliation in the same database transaction.

Decision reasons are copied into the audit event so the historical decision record remains available independently of later changes to the current verification record. Actor ID and a username snapshot are retained.

## Transaction guarantees

- A private image is not returned if its successful retrieval event cannot be persisted.
- A review decision cannot commit unless its matching audit event is persisted.
- Audit events are append-only through the application: no update or delete endpoint or repository operation is exposed.
- Foreign keys restrict physical deletion of referenced users, verification records, or document metadata. The retention worker only deletes image bytes and sets `deleted_at`; it does not delete the document metadata row.

## Admin history API

`GET /api/v1/admin/affiliation-verifications/{verificationRecordId}/audit-events?page=0&size=20`

Requires an authenticated, active Admin session. Page size is limited to 100. Results are returned newest first.

## Interpretation and limitations

A `DOCUMENT_VIEWED` event means the application authorized and successfully retrieved the image bytes for an Admin request. It cannot prove that a human actually looked at the image on their screen.

The initial implementation does not record failed authorization attempts, IP addresses, or browser user-agent values. Those fields are intentionally omitted to limit collection of personal data. Access to the audit history itself is Admin-only. A separate retention period for audit metadata must be agreed before production launch; these events currently remain with the verification history.
