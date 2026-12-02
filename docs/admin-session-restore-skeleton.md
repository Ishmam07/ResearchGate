# Admin session-restoration skeleton

The global secure-session restoration state now uses the same application shell and Admin dashboard layout hierarchy as the signed-in Admin overview. It remains a presentation-only loading state; session verification, CSRF handling, and role authorization are unchanged.

## Layout correspondence

The Admin skeleton deliberately reuses the production class names from `App.jsx`, `AdminControlCenter.jsx`, `admin-control-center.css`, and `admin-usability-polish.css`. It keeps the same section order and grid containers:

1. Application shell: sidebar, Admin quick-access topbar, connected strip, and page-content container.
2. Admin overview header and data-source transparency banner.
3. Three quick-action cards: account management, affiliation review, and audit history.
4. Four protected/live KPI cards.
5. The `acc-secondary-analytics-body acc-all-analytics` wrapper containing all remaining dashboard detail.
6. Four research/operations KPI cards.
7. Research & user analytics section intro and four chart panels: research lifecycle donut, research submissions bars, affiliation verification donut, and new-registration line chart.
8. Research registry intro and a six-column, five-row table skeleton.
9. Two-column operations layout: affiliation queue with three loading rows and recent platform events with five rows.
10. Live account-directory intro and the three account counts plus lifecycle-controls description/action.
11. Currently-active-users panel with its summary and five session rows.
12. Operational-controls panel with four capability cards.

The real AdminControlCenter has no page-footer child, so the skeleton does not add one.

## Chart loading treatment

- The research lifecycle donut keeps the same SVG track/segment, center-hole, and four-row legend structure as the sample chart.
- The affiliation donut follows the actual asynchronous loading branch: skeleton ring, center placeholder, and three affiliation-legend rows.
- The submissions chart retains the four-axis-label and six-column bar-chart structure.
- The registrations chart retains its summary, SVG gradient, four grid lines, axis labels, area, line path, six point groups, six-item data row, and note.

All data placeholders are neutral and do not display fabricated live values. Existing sample/live labels remain represented by skeleton badges in their original positions.

## Verification

`npm run build` is the required local production-build check. The Admin skeleton was also checked against the real Admin component source for the expected action, metric, chart, registry, event, account-count, active-session, and control-card counts. Browser-level screenshot comparison remains a local verification step; this environment blocks the local app URL in its browser.
