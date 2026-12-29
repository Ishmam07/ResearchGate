# Frontend ↔ Backend Integration Notes

## Role-based entry

The login form submits the username and password to the backend. It does not ask the user to select a role. The `roles` returned by `POST /api/v1/auth/login` control routing:

- `ADMIN` → Admin overview, verification queue, per-case audit and settings.
- `FACULTY` → Researcher workspace.
- Student account → Researcher workspace.

Admin role provisioning remains server/operator-controlled. The Faculty preview remains an explicitly local preview and is not a substitute for a backend Faculty account.

## Security-sensitive behavior

- Session cookies are sent using `credentials: 'include'`.
- Mutating API requests first obtain and attach the backend CSRF token/header.
- The CSRF cache is cleared after login/session rotation and whenever the local authenticated session is cleared.
- ID-card upload sends `multipart/form-data` with field name `file`; the browser supplies the multipart boundary.
- Admin ID-card preview downloads a protected image using the authenticated Admin session. The frontend creates a temporary object URL and revokes it when the preview closes or changes. It does not construct a public document URL.
- A student's OTP verifies access to the email mailbox only. Affiliation state is changed to verified only through the Admin workflow.
- Student-side visibility offers `CAMPUS` only when a current affiliation is verified; the backend remains the authority and enforces the same policy.

## Scope boundaries

Backend-connected modules: authentication and password reset, researcher profile, weekly availability, profile visibility, affiliation metadata, private verification document upload/resubmission, researcher discovery, the owner-scoped Phase 7 Research Project Workspace (project CRUD, lifecycle transitions and milestones), Admin Student/Faculty and Admin directories, account lifecycle controls, Admin verification queue, Admin document viewing, Admin decisions and per-case audit.

Prototype-only modules because the current backend does not expose the full matching persistence/workflow endpoints: smart matching, direct collaboration requests, feedback and portfolio items. Messages are available in the product-facing `src/MessagesPage.jsx` with a global unread badge backed by `GET /api/v1/messages/unread-count`. Saved items are available in the product-facing `src/SavedItemsPage.jsx`; users can reopen the exact saved researcher profile or opportunity through the authenticated detail endpoints. Opportunity applications are a separate backend-backed recruitment workflow and appear in Requests & applications. Team membership, invitations into an existing project, responsibilities, task assignment and contribution tracking are deferred to Phase 8. The authenticated Projects page uses the backend Project Workspace API and does not display sample project rows.

The Notifications page uses the backend notification inbox/read-state API. Notification preferences remain outside the current backend scope. There is also no global audit feed; audit history is loaded by verification-record ID from cases present in the Admin session.

## Admin control and monitoring center

The Admin overview is designed as a broad institutional control/monitoring dashboard. It includes:

- Research total, completed, in-progress, planning and under-review counts.
- Registered users, affiliation-verified users, pending/unverified users and a sample active-now presence count.
- Research lifecycle and user-verification segmented donut charts, monthly research submission bars and a smooth monthly user-registration trend line.
- KPI micro-visuals (bar/ring/line indicators) and smooth count-up animation for dashboard metrics, chart totals, legend values and monthly labels. Count animation respects the user's reduced-motion setting.
- A representative research registry, searchable/filterable representative user directory, Admin directory, sample active-session list and sample activity stream.
- The live affiliation-verification queue with protected Admin API data and links to the review and per-case audit workflows.

**Live backend data:** authenticated Admin session/role and pending affiliation-verification queue total/items.

**Sample/illustrative data:** research portfolio totals and lifecycle, user registration/verification totals, monthly trends, the representative research/user/Admin directories, Admin account count, current active-user count/session rows and global activity stream. These are visibly labelled as sample data and are not presented as live institutional data.

The current backend does not expose aggregate research analytics, a global cross-owner project registry, live-presence/heartbeat data or a global platform activity/audit feed. The Admin dashboard therefore remains read-only for those illustrative analytics and does not represent them as live data. Separate Student/Faculty and Admin directories, account deactivation/reactivation/pseudonymization, account lifecycle audit history and the affiliation review workflow use protected backend APIs. Admin role provisioning remains operator-controlled; it is not a public or self-service action.
