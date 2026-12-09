# Phase 8.3–8.5 Frontend modules

`ProjectTasksPanel`, `ProjectContributionsPanel`, and `ProjectWorkingAgreementPanel` are mounted inside each Project detail workspace alongside the existing Phase 8.1 team and Phase 8.2 responsibilities panels.

The panels call the already-merged backend controller routes under `/api/v1/research-projects/{projectId}`. Backend services remain the source of truth for project membership, ownership, status transitions, optimistic versions and audit events. Client-side button visibility is convenience only; it is not the authorization boundary.
