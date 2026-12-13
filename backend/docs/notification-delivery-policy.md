# Notification delivery policy

Research Gate sends major user-facing collaboration events through **Email + In-app**. Routine activity is **In-app only**. The in-app notification row is persisted in the same business transaction as the state change; major-event email delivery remains asynchronous through the existing email outbox. SMTP failure therefore does not remove an in-app notification.

## Email + in-app

- Opportunity application received, status changed and withdrawn.
- Opportunity invitation received, decided and cancelled.
- Direct Project invitation received, decided and cancelled.
- Affiliation verification approved/rejected.
- Project responsibility assigned, decided, reassigned or cancelled.
- Project task assigned, reassigned or cancelled.
- Project contribution submitted, reviewed, disputed or dispute resolved.
- Working Agreement published, acknowledged or change requested.
- Project member removed.

## In-app only

- New direct message (the notification contains no message text).
- Project milestone created or updated.
- Routine responsibility description/title edits.
- Routine task description/title edits.
- Routine contribution record edits.
- Admin opportunity moderation actions (HIDE, RESTORE and REMOVE). The opportunity owner receives the moderation action and reason in the in-app inbox only; no email-outbox event is created.

Material responsibility/task status transitions remain Email + In-app because they communicate assignment progress or completion.

The explicit policy is in `CollaborationEmailEventType.requiresEmail()`. All event enum values default to email + in-app; only the routine event types listed above are excluded from the email outbox. When adding a new event, add the database notification type (if distinct), user-facing title/body/resource mapping, event call site, and tests. Only classify an event as in-app-only when its routine nature is intentional.

OTP, signup verification and password-reset messages remain security/transactional emails and are not copied into the inbox.

## API

- `GET /api/v1/notifications?page=0&size=20&unreadOnly=false` — current user's inbox.
- `GET /api/v1/notifications/unread-count` — current user's unread count.
- `PATCH /api/v1/notifications/{notificationId}/read` — mark one owned item read.
- `PATCH /api/v1/notifications/read-all` — mark all current-user items read.

All endpoints require the authenticated session. Mutating endpoints require the normal session CSRF header. A notification is looked up by both notification ID and authenticated recipient ID; unauthorized IDs return 404. Page size is limited to 50. Notification titles are limited to 160 characters and bodies to 1,200 characters so an owner-facing moderation notice can retain the full 1,000-character reason.

## UI behavior

The topbar bell displays the unread count (`99+` for larger totals), opens the Notifications page, and refreshes the count when the workspace regains focus and periodically while signed in. When a notification newer than the per-user last-seen marker is detected, a small dismissible prompt appears beside the bell once. On the first login after this prompt feature is introduced, existing unread activity also triggers one prompt, while read history does not. The marker is stored per authenticated user; clicking the prompt opens the inbox. The page supports All/Unread filters, pagination, single-item read state and Mark all read. Opening a message notification resolves the participant-authorized conversation and opens that exact thread.
