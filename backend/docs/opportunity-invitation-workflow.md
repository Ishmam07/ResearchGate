# Opportunity Invitation Workflow

## Purpose

Opportunity invitations are owner-issued, role-specific recruitment offers. They are distinct from direct Project invitations.

## Draft and publication lifecycle

- An Opportunity owner may invite a discoverable researcher while the Opportunity is `DRAFT` or `OPEN`.
- An invitee may decline a pending invitation at any time.
- An invitee may accept only after the Opportunity is `OPEN` and its application deadline is still in the future.
- A pending invitation sent during the draft stage remains pending until it is accepted, declined, cancelled, or the Opportunity becomes unavailable.

## Linked Project membership

- Accepting an invitation for an Opportunity linked to a Research Project reserves the selected role and creates an `ACTIVE` Project membership in the same database transaction.
- The Project membership row stores the accepted Opportunity invitation as its origin. The role invitation and its audit event remain the recruitment record.
- If the Opportunity is standalone and has no linked Project, accepting the role invitation reserves the role but creates no Project membership.
- If a Project is later created from an Opportunity that already has accepted invitations, those accepted invitees are added to the new Project team during the conversion transaction.
- An existing active Project membership is never duplicated.

## Direct Project invitations remain separate

Project owners can still send direct Project invitations from the Project Workspace. This path is intended for adding further collaborators without creating or using an Opportunity recruitment campaign. An accepted direct Project invitation creates Project membership as before.

## Transaction and integrity rules

- Role capacity, Opportunity invitation status, Project membership and the invitation audit event are committed or rolled back together.
- The Project is locked before its linked Opportunity, matching the Project lifecycle service's lock order.
- Database constraints ensure that a Project membership originates from exactly one invitation path and that an Opportunity-origin membership references an Opportunity linked to that same Project, invitee and affiliation. The foreign keys do not inspect invitation status; the transactional service creates the membership only after changing the Opportunity invitation to `ACCEPTED`, with both writes committed or rolled back together.
- The existing append-only collaboration request audit trail records the Opportunity invitation transition.

## Validation

Frontend API contracts cover invitation routes, payloads, session cookies and CSRF. Backend integration tests cover draft invitation creation, acceptance gating before publication, automatic membership for linked Opportunities, role-capacity enforcement and the existing direct Project-invitation path.
