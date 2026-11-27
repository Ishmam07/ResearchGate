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

Backend-connected modules: authentication and password reset, researcher profile, weekly availability, profile visibility, affiliation metadata, private verification document upload/resubmission, researcher discovery, Admin verification queue, Admin document viewing, Admin decisions and per-case audit.

Prototype-only modules because the current backend does not expose matching persistence/workflow endpoints: opportunities, applications, smart matching, projects, requests, messaging, feedback, portfolio items and saved items. These pages receive an explicit prototype notice for signed-in backend users.

There is no backend notification inbox/read-state/preferences API. The Notifications page describes the server-managed affiliation decision email and does not show fabricated backend notifications. There is also no global audit feed; audit history is loaded by verification-record ID from cases present in the Admin session.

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

The current backend does not expose aggregate research analytics, a research/project registry, an aggregate user directory, an Admin directory/role-management API, a live-presence/heartbeat API or a global platform activity/audit feed. It also does not expose user suspension/restore controls. The dashboard is therefore read-only for those sample areas; it does not simulate administrative mutations. The affiliation review queue and existing verification workflow remain fully backend-connected.
