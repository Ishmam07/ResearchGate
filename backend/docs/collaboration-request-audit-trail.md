# Collaboration Request Audit Trail

## Scope

This audit trail records state transitions for three existing request types:

- Opportunity Applications
- Opportunity Invitations
- Research Project Invitations

It records the initial submission/send event and every later status transition. It does not add an audit-history API or UI; those can be implemented in a separately authorized read feature.

## Recorded fields

Each event stores exactly one request reference, the previous state, the new state, the acting user's ID, a username snapshot, the event timestamp, and an optional note.

The previous state is `NULL` only for the initial event (`NULL -> SUBMITTED` for an application or `NULL -> PENDING` for an invitation). Later events contain both states. Application review notes and invitation messages are snapshotted; application statement content is not copied into the audit table.

Project invitations automatically cancelled when a Project enters a terminal state are also recorded. The Project owner is retained as the actor because the owner action that changed the Project lifecycle triggered those cancellations.

## Transaction guarantees

Every writer runs inside the existing request transaction. The audit writer uses `Propagation.MANDATORY`, so it cannot start an independent transaction or be called without an active request transaction.

The request state is changed and its audit row is saved before the service transaction commits. If the audit insert fails, the request state change and other changes in that transaction roll back as well.

The event entity marks its fields immutable, and the repository exposes `save` only; update and delete operations are not available through the application repository.

Foreign keys use `ON DELETE RESTRICT`, preserving request and actor references. A database check constraint also ensures exactly one of the three request references is set and that its status values belong to the corresponding workflow.

## Current limitations

There is no history-read endpoint or UI in this change. The audit rows are written and can be inspected directly in the database until a separately authorized history feature is introduced.

The existing Opportunity Application rule remains unchanged: one applicant can have only one application row per opportunity, and withdrawing does not currently permit reapplication. This audit change does not alter that rule or backfill events for historical requests created before V39.
