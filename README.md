# Research Gate — React + Spring Boot

Research Gate is a DIU-focused research collaboration platform. This repository contains the React/Vite frontend and the Spring Boot backend source. The frontend preserves the existing Research Gate visual system, English/Bangla language toggle, light/dark themes and responsive workspace layout.

## Current integration status

The frontend now uses the authenticated Spring Boot backend for the features that currently have API support:

- **Authentication:** student email-OTP signup, role-based username/password login, logout, CSRF-protected session requests and email-OTP password reset.
- **Researcher profile:** create/read/update profile, weekly availability and profile visibility.
- **Affiliation verification:** view existing DIU affiliation records, update department/program details, upload private JPEG/PNG ID-card evidence and resubmit after an eligible rejection.
- **Researcher discovery:** authenticated researcher search by keyword, focus category and focus name, with backend pagination.
- **Admin verification:** backend-issued `ADMIN` role login, pending verification queue, protected private document preview, reasoned approve/reject decisions and per-verification-record audit history.
- **Email notifications:** Admin affiliation decisions enqueue server-managed decision emails. Delivery is handled by the backend outbox worker and SMTP configuration.

Admin sign-in is **not a local demo**. There is no Admin role selector, mock Admin credential or public Admin signup. The account must already exist and have the backend `ADMIN` role assigned by an authorized operator. Student and faculty accounts use the same sign-in form; the role returned by the backend determines the workspace.

## Backend features that do not yet have frontend/API support

The existing collaboration prototype includes screens for opportunities, smart matches, projects, collaboration requests, messages, feedback, portfolio records and saved items. The current backend source does not yet expose corresponding persistence/workflow APIs for those modules. They remain visibly labelled as local frontend prototypes for signed-in backend users; their sample data/actions are not saved to the account or database.

The current backend also does not expose a notification inbox/read-state or notification-preference API, a global audit search endpoint, user blocking/management, reports/appeals, opportunity moderation or taxonomy management. The Admin workspace therefore only presents the available affiliation-verification and per-case audit operations. It does not show fabricated Admin controls or fake server data.

Backend-only controls such as private file storage, upload rate limits, retention/deletion scheduling, transactional email outbox and database audit persistence are enforced by the backend. They do not require separate user-facing frontend actions.

## Run locally

Requirements: Node.js 20.19+ (or a supported newer Node.js release) and npm.

1. Start the Spring Boot backend with its configured development database and secrets. The backend should be available at `http://localhost:8081` by default.
2. From this project folder, install dependencies and start Vite:

```bash
npm ci
npm run dev
```

3. Open `http://localhost:5173/`.

Vite proxies `/api` requests to `http://localhost:8081`. To use another backend origin, set `RESEARCHCONNECT_API_ORIGIN` before starting Vite. For example:

```bash
RESEARCHCONNECT_API_ORIGIN=http://localhost:8081 npm run dev
```

The frontend uses same-origin `/api/v1` requests through the Vite proxy, `credentials: 'include'` for the backend session cookie, and the CSRF header returned by `/api/v1/auth/csrf`. Do not disable CSRF or weaken backend authorization to make the UI work. The old `preview.html` / `preview-standalone.html` files are static design snapshots only; they are not the current integrated application. Always use the Vite root (`http://localhost:5173/`) for the live React frontend.

## Authentication and roles

- **Student:** use the signup flow with an eligible official DIU student email, verify the email OTP, complete signup and sign in.
- **Faculty:** sign in using an existing backend-issued faculty account. The frontend does not create faculty accounts through student signup.
- **Admin:** sign in using an existing backend account with the `ADMIN` role. Admin provisioning must remain an operator-controlled backend/database task; never add a public Admin signup or client-side Admin bypass.

Email OTP verifies mailbox ownership only. It does not verify current student/faculty affiliation. An authorized Admin must review the private university ID-card evidence before the affiliation is marked verified.

## Main backend API integrations

The frontend client is in `src/api.js`; backend-connected screens are in `src/BackendFeatures.jsx` and `src/App.jsx`.

| Feature | Backend endpoints used |
|---|---|
| Signup OTP | `POST /api/v1/auth/signup/otp/request`, `POST /api/v1/auth/signup/otp/verify`, `POST /api/v1/auth/signup/complete` |
| Login/session | `GET /api/v1/auth/csrf`, `POST /api/v1/auth/login`, `POST /api/v1/auth/logout` |
| Password reset | `POST /api/v1/auth/password-reset/otp/request`, `POST /api/v1/auth/password-reset/otp/verify`, `POST /api/v1/auth/password-reset/complete` |
| Researcher profile | `GET/POST/PUT /api/v1/profiles/me` |
| Availability | `GET/PUT /api/v1/profiles/me/availability` |
| Profile visibility | `PUT /api/v1/profiles/me/visibility` |
| Affiliation | `GET /api/v1/profiles/me/affiliations`, `PUT /api/v1/profiles/me/affiliations/{affiliationId}` |
| ID-card upload | `POST /api/v1/profiles/me/affiliations/{affiliationId}/verification-document` (multipart field: `file`) |
| Researcher discovery | `GET /api/v1/researchers` |
| Admin queue | `GET /api/v1/admin/affiliation-verifications` |
| Admin private document | `GET /api/v1/admin/affiliation-verifications/{verificationRecordId}/document` |
| Admin decision | `PUT /api/v1/admin/affiliation-verifications/{verificationRecordId}/decision` |
| Per-case audit | `GET /api/v1/admin/affiliation-verifications/{verificationRecordId}/audit-events` |

## Verification and smoke-test checklist

Automated frontend validation available in this package:

```bash
npm run build
```

The build should complete successfully. The package does not currently define a dedicated frontend unit-test or lint script.

After starting the backend and frontend, verify with accounts and email addresses you control:

1. Student email-OTP signup, login, browser refresh/session restoration and logout.
2. Password-reset OTP and new-password login.
3. Researcher profile create/update, weekly availability and visibility update.
4. Affiliation record display, department/program update, private document upload, rejection reason and eligible resubmission.
5. Discovery search with keyword, focus category, focus name and pagination.
6. Admin login using the real provisioned `ADMIN` account; verify queue pagination, private image preview, approve/reject with a valid reason, audit history and decision email delivery.
7. Confirm a non-Admin user receives a backend authorization denial on Admin endpoints.

Do not use real student identity documents in screenshots, test fixtures or Git commits. The backend stores verification documents privately and serves them only through the authorized Admin endpoint.

## Source layout

- `src/App.jsx` — primary application state, role routing, login/signup/reset flows and page composition.
- `src/api.js` — authenticated API client, CSRF handling, JSON/multipart/binary requests.
- `src/BackendFeatures.jsx` — affiliation, discovery, Admin verification/audit and notification UI.
- `src/backend-integration.css` — styling for backend-connected screens and status notices.
- `src/data.js` and `src/matching.js` — local illustrative prototype data and matching demonstration used by modules whose backend APIs are not available yet.
- `backend/` — Spring Boot backend source and configuration included in this project archive.

## Production hardening remains separate

A successful Vite build does not constitute a production security review or a live integration test. Before deployment, configure HTTPS and secure cookies, production secrets, durable encrypted private-document storage, production-safe logging levels and a production database. Validate CORS/session behavior, SMTP delivery, retention scheduling, upload limits and authorization in the deployment environment.
