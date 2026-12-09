# Research Gate — Phase 8.2 Frontend Integration

This package extends the Phase 8.1 frontend integration with the Project Responsibilities module.

## Files included

### Updated
- `src/api.js` — adds the Phase 8.2 responsibility API wrappers.
- `src/ResearchProjectsPage.jsx` — mounts the responsibilities panel in the existing Project Workspace and updates the outdated private-workspace note.

### New
- `src/ProjectResponsibilitiesPanel.jsx` — responsibility list, filters, create/edit/reassign, accept/decline, progress, completion, cancellation and history UI.
- `src/phase8-responsibilities.css` — responsive panel styling.
- `tests/project-responsibilities-api.test.js` — verifies endpoint paths, payloads, session cookies and CSRF handling.

Phase 8.1 files are preserved and are not repeated in this package. Apply this package on top of the previously applied Phase 8.1 integration.

## Backend contract used

All routes are under `/api/v1/research-projects/{projectId}/responsibilities`:
- `GET /responsibilities` with optional `status`, `assigneeId`, `page`, `size`
- `GET /responsibilities/{responsibilityId}`
- `POST /responsibilities`
- `PUT /responsibilities/{responsibilityId}`
- `PATCH /responsibilities/{responsibilityId}/assignee`
- `POST /responsibilities/{responsibilityId}/decision`
- `PATCH /responsibilities/{responsibilityId}/status`
- `POST /responsibilities/{responsibilityId}/cancel`
- `GET /responsibilities/{responsibilityId}/history`

The backend enforces the authoritative role and state rules. The frontend only renders controls appropriate to the current owner/assignee role and project state.

## Apply and verify

Extract at the frontend repository root, replacing the two updated files and adding the new files. Then run:

```bash
npm test
npm run build
```

Live browser/Postman verification is still required after applying the package. In particular, completion must return a backend `409 Conflict` while any linked Task remains open; after all linked Tasks are completed/cancelled, completion should succeed.
