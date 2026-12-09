# Research Gate — Phase 8.1 Frontend Integration

This package contains the first merge-ready frontend increment for Phase 8: **Team Membership & Invitations**.

## Included functionality

- Project owner can search the authenticated researcher directory and invite an eligible researcher by user ID.
- The invitee can review, accept, or decline pending invitations.
- Project owners can view and cancel pending invitations they have sent.
- Project team roster shows the owner and active members.
- Project owners can remove an active member; the UI warns that open responsibilities/tasks are reassigned to the owner by the backend.
- After accepting an invitation, the project appears under **Shared with you** through `GET /api/v1/research-projects/shared`.
- Shared members can open project details and view the team, but owner-only project editing, lifecycle, milestone, invitation, and member-removal controls remain restricted in the UI. Backend authorization remains authoritative.
- Mutating API calls reuse the existing session-cookie and CSRF handling.

## Files

### Updated existing files

- `src/api.js`
- `src/App.jsx`
- `src/ResearchProjectsPage.jsx`

### New files

- `src/ProjectTeamPanel.jsx`
- `src/ProjectInvitationsInbox.jsx`
- `src/phase8-team.css`
- `tests/project-team-api.test.js`

## Backend contract used

The UI maps to the Phase 8.1 backend routes:

- `GET /api/v1/research-projects/shared`
- `GET /api/v1/research-projects/{projectId}/team`
- `POST /api/v1/research-projects/{projectId}/invitations`
- `GET /api/v1/research-projects/{projectId}/invitations`
- `POST /api/v1/research-projects/{projectId}/invitations/{invitationId}/cancel`
- `DELETE /api/v1/research-projects/{projectId}/members/{memberId}`
- `GET /api/v1/project-invitations/me`
- `POST /api/v1/project-invitations/{invitationId}/decision`
- `GET /api/v1/project-invitations/sent`

The invitation-create payload uses `inviteeUserId` and optional `invitationMessage`. Accept/decline uses `{ "status": "ACCEPTED" | "REJECTED" }`.

The backend requires invitees to have a discoverable profile and a current, Admin-verified DIU affiliation. The UI displays backend errors when these or other server-side requirements are not met.

## Apply

Extract this package into the repository root (`researchconnect-ui/`) and allow the three existing source files to be replaced. The package does not include `backend/`, `dist/`, `.idea/`, dependencies, secrets, or build artifacts.

Alternatively, use the accompanying `phase8-team-frontend-integration.patch` with `git apply` from the repository root. That patch was generated against the exact `researchconnect-ui.zip` supplied for this task.

## Verification performed on the supplied frontend source

- `npm test`: 3 tests passed, 0 failed.
- `npm run build`: successful.
- Vite still reports the existing large main-chunk advisory (>500 kB); the build itself succeeds.

## Scope boundary

This is **Phase 8.1 frontend integration only**. Responsibilities (8.2), Tasks (8.3), Contribution Ledger (8.4), and Working Agreements (8.5) remain backend-complete but require their own frontend implementation increments.
