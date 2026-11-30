# Admin UX Polish

This update focuses on the Research Gate Admin workspace. Student/Faculty workflows outside the Admin workspace are intentionally unchanged.

## Usability changes

- Surface the most common Admin workflows first: account management, affiliation review, and audit history.
- Keep the live account/verification metrics visible near the top of the Admin dashboard.
- Keep every dashboard metric, graph, registry and operational detail visible by default. Quick-action cards improve access without collapsing or removing analytics.
- Open account details and lifecycle audit history in a focused, keyboard-accessible dialog rather than appending a large panel beneath the directory table.
- Close the dialog with its Close button, Escape (when no lifecycle action is in progress), or a backdrop click. Tab navigation stays within the dialog while it is open.
- Use layout-matched skeleton placeholders for directory rows, account details, lifecycle audit events, and affiliation-review items while requests are loading.
- Animate sidebar width, main-content offset, navigation labels, user details, role chip and collapse arrow as one coordinated desktop transition; preserve a functional mobile drawer and respect `prefers-reduced-motion`.

## Data integrity and safety

- Admin account and affiliation metrics come from protected backend endpoints; illustrative analytics remain visible and are clearly labelled as sample data.
- Existing lifecycle confirmation, reason validation, API authorization, and CSRF behavior are preserved. The frontend does not replace backend authorization.
- Do not use pseudonymization on real/live accounts as part of UI testing.

## Verification

The frontend production build was verified with:

```bash
npm run build
```

Vite completes the build successfully. It still emits a non-fatal bundle-size warning; splitting Admin-only code into lazy-loaded chunks can be a later optimization.


## Content preservation correction

No dashboard metrics, charts, or operational details are removed or hidden by default. The quick-action cards provide faster access to administrative workflows; the complete analytics and monitoring content remains rendered on the dashboard and visibly labeled where sample data is used.


## Loading-state verification notes

- Admin account directory, account details and lifecycle history show table/detail/event-shaped skeletons while their API requests are pending.
- Dashboard account metrics and affiliation queue counts, charts and recent queue rows retain their layout using animated skeleton shapes while live requests are pending.
- Affiliation review totals, pending records and case audit history use explicit skeleton placeholders. Fast responses keep these states visible for a short minimum interval to make loading feedback perceptible without meaningfully delaying longer requests.
- Skeletons are status-only placeholders; they do not represent actual account or verification values. Reduced-motion preferences disable shimmer animations.
