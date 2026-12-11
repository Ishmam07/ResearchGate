# Project–Opportunity Unified Workflow — First Implementation Slice

## Design boundary

A Research Project is the collaboration workspace. An Opportunity linked to that Project is its recruitment campaign. A researcher accepted through an Application or a role-specific Opportunity Invitation must have one current Project membership with the recruitment role recorded on that membership.

The existing standalone Opportunity path remains available for legacy compatibility. The current frontend's Project-first create flow creates or links a Project before creating its recruitment Opportunity.

## Included in this slice

### Membership and publication

- `research_project_members` can reference the accepted Application, accepted Opportunity Invitation, and recruitment role.
- An accepted recruitment request for a Draft Project creates `WAITING_FOR_PUBLISH` membership.
- `WAITING_FOR_PUBLISH` appears in `Shared with you` and the owner Team list, but private workspace access continues to require `ACTIVE` membership.
- Publishing/activating the Project promotes all waiting memberships to `ACTIVE` in the same transaction.
- Existing active direct Project memberships can receive one recruitment role without creating a duplicate membership row.
- Legacy accepted recruitment records are backfilled to Project membership. A historical `REMOVED` membership is not revived by an accepted request that predates its removal.

### Request and capacity lifecycle

- Application acceptance and Opportunity Invitation acceptance both assign the selected role and create/reuse membership transactionally.
- Removal changes the originating accepted Application/Invitation to `REMOVED`, marks the membership `REMOVED`, releases one filled opening, and may reopen a still-valid `FILLED` campaign.
- Historical rows and audit events remain; no Application, Invitation, or Membership rows are deleted.
- A new Application is allowed after `REJECTED`, `WITHDRAWN`, or `REMOVED`; only `SUBMITTED`, `UNDER_REVIEW`, and `ACCEPTED` block another application for the same Opportunity.
- Accepting one recruitment route cancels remaining pending role-specific and direct Project invitations for that same Project/user so stale inbox actions cannot create a second membership.
- Sending a role-specific invitation cancels a legacy pending direct Project invitation; direct Project invitation creation is blocked when a role-specific invitation is already pending.

### Multi-role management

- Draft editor reconciles roles by stable UUID, preserving referenced role rows rather than deleting/recreating them.
- The Draft editor supports multiple roles.
- Published Opportunities can add a role and update each role's total openings.
- Openings cannot be reduced below filled capacity. A still-valid `FILLED` campaign reopens when new capacity is added; an `OPEN` campaign becomes `FILLED` if an owner reduces totals until no openings remain.

## Database migrations

- **V41** — application/role membership references, `WAITING_FOR_PUBLISH`, current-membership uniqueness, and safe backfill.
- **V42** — `REMOVED` source states and partial uniqueness allowing reapplication while preserving history.
- **V43** — allows `REMOVED` transitions in the append-only collaboration audit ledger. This is required so source-state changes and their audit events commit atomically.

## New owner APIs

- `POST /api/v1/opportunities/mine/{opportunityId}/roles`
  - Add a role to an OPEN/PAUSED/FILLED Opportunity while its deadline is still in the future.
- `PATCH /api/v1/opportunities/mine/{opportunityId}/roles/{roleId}/openings`
  - Update a role's total openings (1–100), never below filled openings.

Both endpoints use the authenticated owner and CSRF/session handling already used by the frontend API client.

## Verification status

- Frontend API tests: **9/9 passed**.
- Changed JSX files: TypeScript JSX transpile/parse check passed.
- Backend integration tests and Flyway execution: **not run in this packaging environment** because the Maven wrapper could not download Maven 3.10.1 from Maven Central. Run the backend test command in the project worktree after applying the update.
- Production Vite build and browser end-to-end testing have not been run for this slice.

## Explicitly not included yet

- Scheduled publication timestamp, server-side timed publication, and the Shared-with-you live countdown.
- A richer sanitized Project preview than the current limited summary card.
- Full database/browser end-to-end verification on the developer's PostgreSQL instance.
