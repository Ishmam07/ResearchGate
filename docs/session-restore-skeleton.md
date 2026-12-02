# Secure Session Restore Skeleton

The previous full-screen session restore view used a centered circular spinner. It has been replaced with a responsive, content-shaped workspace skeleton.

## Behaviour

- The skeleton is displayed only while the frontend is restoring the session represented in `sessionStorage`.
- A stored backend session with the `ADMIN` role receives an Admin workspace skeleton with navigation, KPI cards, an analytics chart, activity rows, and a directory table.
- Other backend sessions receive a researcher workspace skeleton with navigation, KPI cards, profile content, and activity rows.
- The server-side HttpOnly session cookie remains the authentication authority. This visual state does not grant access or bypass any API authorization check.
- The skeleton is accessible as a live status and respects `prefers-reduced-motion`.
- The old `.rg-session-spinner` and `.rg-session-restoring` elements/styles are removed from the active session-restore path.

## Files changed

- `src/App.jsx` — adds `SessionRestoreSkeleton` and renders it for `sessionRestoring`.
- `src/backend-integration.css` — styles the responsive shimmer skeleton.
- `src/cse-theme.css` — removes a now-obsolete spinner color override.

## Verification

`npm run build` passed. Source checks confirmed that the old session spinner classes are no longer referenced and the new Admin/researcher variants and shimmer animation are present.
