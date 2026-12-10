# Collaboration Request Audit Trail

## Scope

This audit trail records state transitions for three existing request types:

- Opportunity Applications
- Opportunity Invitations
- Research Project Invitations

It records the initial submission/send event and every later status transition. A separate, read-only Admin history API and Admin screen now expose these records without adding update or delete operations.

## Recorded fields

Each event stores exactly one request reference, the previous state, the new state, the acting user's ID, a username snapshot, the event timestamp, and an optional note.

The previous state is `NULL` only for the initial event (`NULL -> SUBMITTED` for an application or `NULL -> PENDING` for an invitation). Later events contain both states. Application review notes and invitation messages are snapshotted; application statement content is not copied into the audit table.

Project invitations automatically cancelled when a Project enters a terminal state are also recorded. The Project owner is retained as the actor because the owner action that changed the Project lifecycle triggered those cancellations.

## Transaction guarantees

Every writer runs inside the existing request transaction. The audit writer uses `Propagation.MANDATORY`, so it cannot start an independent transaction or be called without an active request transaction.

The request state is changed and its audit row is saved before the service transaction commits. If the audit insert fails, the request state change and other changes in that transaction roll back as well.

The event entity marks its fields immutable, and the repository exposes `save` only; update and delete operations are not available through the application repository.

Foreign keys use `ON DELETE RESTRICT`, preserving request and actor references. A database check constraint also ensures exactly one of the three request references is set and that its status values belong to the corresponding workflow.

## Administrative history API

The following read-only endpoint exposes the recorded history:

`GET /api/v1/admin/collaboration-request-audit-events`

Optional query parameters:

| Parameter | Meaning |
|---|---|
| `requestType` | `OPPORTUNITY_APPLICATION`, `OPPORTUNITY_INVITATION` or `RESEARCH_PROJECT_INVITATION` |
| `requestId` | Exact request UUID |
| `actorUserId` | Exact actor user UUID |
| `actorUsername` | Case-insensitive partial match against the username snapshot (maximum 32 characters) |
| `occurredFrom` / `occurredTo` | Inclusive ISO-8601 timestamps |
| `page` / `size` | Zero-based page; default 0 / 20, maximum size 100 |

Only Admin sessions can reach the route. The service additionally checks the authenticated user's current database account status and ADMIN role before querying, so a stale session cannot retain access after role revocation or deactivation. Results are ordered newest-first and include event ID, request type/ID, from/to status, actor ID/username snapshot, note and timestamp. Invalid ranges, page values or page sizes return a client error.

The frontend screen is a separate Admin navigation item named **Collaboration audit**. It supports the same filters, pagination, loading/error/empty states and displays records as read-only. The existing per-case affiliation verification audit remains separate.

## Current limitations

The history covers only events written after V39 was deployed; it does not backfill older requests. It does not include direct messages, saved items, notification delivery or general account lifecycle events. Those remain separate audit/workflow domains.

The existing Opportunity Application rule remains unchanged: one applicant can have only one application row per opportunity, and withdrawing does not currently permit reapplication. This audit change does not alter that rule or backfill events for historical requests created before V39.
