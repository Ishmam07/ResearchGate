# Discovery UI refinement

This update refines researcher discovery without changing the backend API contract.

## Researcher result cards

- Reuses the shared `ResearcherCard` component across Smart Matches, the prototype directory and Saved items.
- Groups verified status and role beside the avatar, then separates identity, biography, research areas, methods/skills, availability and collaboration history.
- Aligns the research-fit score/progress indicator and Connect action in a consistent footer.
- Keeps Save/Unsave and the expandable “Why this fit?” explanation interactive.
- Uses the same neutral surface and border tokens in light and dark themes.

## Smart Matches search toolbar

- Search remains a live client-side filter across name, title, department, interests and skills.
- Student/Faculty role chips and sort options remain controlled by the existing React state.
- Adds clearer grouping, a result hint, a visible clear action and a consistent sort selector.
- Applies the same search/sort treatment to the opportunities section.

## Backend researcher discovery

- Preserves the existing authenticated discovery API request parameters (`keyword`, `focusName`, `category`, `page`, `size`).
- Adds clear actions for keyword and focus text without introducing filters unsupported by the backend.
- Keeps result cards bound to live API response data.

## Validation

- JSX syntax checked with the TypeScript JSX transpiler.
- CSS parsed with `tinycss2`; no syntax errors reported.
- A complete Vite build was not run because `npm ci` timed out in this environment. Run `npm ci` and `npm run build` in the local project before deployment.
