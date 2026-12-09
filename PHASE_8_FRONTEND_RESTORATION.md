# Research Gate — Phase 7/8 Frontend Restoration

This overlay restores the frontend integrations that were not present on the `main` commit used by `feature/direct-messaging`, without touching backend files or deleting any Phase 7/8 code.

## Preserved and restored

- Phase 7 Project Workspace: owner projects, project details, lifecycle, milestones, linked recruitment history, and project-first recruitment.
- Phase 8.1: authenticated researcher search, send/cancel invitation, invitation inbox, accept/decline, team roster, active member removal, and Shared with you projects.
- Phase 8.2: responsibility create/update/reassign/accept/decline/status/cancel/history UI.
- Phase 8.3: task create, assignment, priority, status, blocked reason, pagination and event history UI.
- Phase 8.4: contribution records, contributor summary, owner/member review, disputes, pagination and contribution history UI.
- Phase 8.5: versioned working-agreement drafts, publishing, member acknowledgement/change requests and owner-visible acknowledgement summary.

## Opportunity → Project linking patch

Apply `OPPORTUNITY_AUTO_PROJECT_LINK.patch` separately after this overlay. New standalone Opportunity drafts now create a linked private Project first, then create the Opportunity under that Project. Saving a draft or publishing navigates to My Projects. A failed publish retains the Project/Opportunity identity so retry does not create a duplicate Project.

The change intentionally does not rewrite or convert pre-existing standalone Opportunities; those records need a separate, explicit conversion path so historical data is not mutated unexpectedly.

## Apply

From the repository root on `feature/direct-messaging`:

```bash
unzip -q "$HOME/Downloads/researchgate-phase8-restoration.zip" -d .
git apply --check OPPORTUNITY_AUTO_PROJECT_LINK.patch
```

If the patch check succeeds:

```bash
git apply OPPORTUNITY_AUTO_PROJECT_LINK.patch
git diff --check
git status --short
```

This is an overlay, not a Git reset or branch replacement. It does not contain `backend/`, `README.md`, `.env`, build output, or dependencies.

## Verification

The API contract suite in this overlay was run with Node's built-in test runner:

- Phase 8.1 project team/invitation wrappers
- Phase 8.2 responsibility wrappers
- Phase 8.3–8.5 task, contribution and working-agreement wrappers

Frontend API contract tests: 3 passed, 0 failed.

A Vite production build and browser/Postman end-to-end scenarios were not run in this packaging environment. Run `npm ci`, `npm test`, `npm run build`, then manually test invitation accept → Shared with you, owner/member controls, each Phase 8 module, and Opportunity draft/publish → My Projects.

## Messages direction

Do not apply the previous `messages-mvp.patch` as-is. Its conversation key is `applicationId`, but the agreed workflow is based on accepted Project invitations/active team membership. Messages must be reworked so conversations are created for an owner and an active Project member, and access is revoked when membership ends. That work belongs on top of this restored Phase 7/8 UI; it must not replace or remove any Phase 7/8 panel.
