# Affiliation Verification Decision Email Notifications

## Behavior

When an Admin approves or rejects a submitted DIU ID-card verification, the backend inserts one email notification outbox row in the same database transaction as the verification decision, affiliation status update, and audit event. A unique constraint on `verification_record_id` prevents more than one notification from being queued for a decision attempt.

The HTTP decision request does not wait for SMTP delivery. A scheduled worker dispatches pending outbox rows approximately every 15 seconds. Each message is addressed to the email address and username captured from the verified account when the decision is made. The email includes the institution, affiliation type, APPROVED/REJECTED result, review timestamp, and Admin's decision reason. It does not include the ID-card image, ID number, storage key, or a public document URL.

Each resubmission creates a new verification record, so its later decision creates a separate notification.

## Delivery and retry policy

- Delivery is asynchronous through the transactional outbox.
- A mail delivery failure never rolls back an already committed verification decision.
- Failed delivery is retried after 1 minute, 5 minutes, 15 minutes, 1 hour, 6 hours, 12 hours, and 24 hours.
- After 8 failed attempts, the row is moved to `DEAD` for operational investigation.
- Delivery is at-least-once, not exactly-once. If an SMTP provider accepts a message but the application loses the acknowledgement or fails before marking the outbox row SENT, a retry may produce a duplicate email.
- SENT and DEAD outbox rows are purged after 90 days. The separate affiliation verification record and Admin audit history remain.

## Configuration

The feature uses the existing SMTP environment variables:

- `RESEARCHGATE_MAIL_HOST`
- `RESEARCHGATE_MAIL_PORT`
- `RESEARCHGATE_MAIL_USERNAME`
- `RESEARCHGATE_MAIL_PASSWORD`
- `RESEARCHGATE_MAIL_FROM`

`RESEARCHCONNECT_NOTIFICATIONS_ENABLED` controls the scheduled worker and defaults to `true`. Automated tests disable the scheduler and test dispatch directly using a mocked `NotificationEmailService`.

SMTP connection, read, and write timeouts are set to 5 seconds so the background worker cannot remain blocked indefinitely.

## Database

Flyway V21 creates `affiliation_verification_email_outbox`. V1-V20 are not modified. The decision email is queued in the same transaction as the Admin's status update and audit event.
