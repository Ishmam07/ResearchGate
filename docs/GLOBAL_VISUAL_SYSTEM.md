# ResearchConnect Global Visual System

The site-wide visual layer is implemented in `src/global-visual-system.css` and imported last from `src/main.jsx` so it can consistently style the public site, student/faculty workspaces, backend-powered discovery, and the Admin console.

## Typography

- Display/headings: Sora
- Body/UI: Space Grotesk
- Bengali fallback: Noto Sans Bengali
- If Google Fonts cannot be reached, the CSS falls back to system sans-serif fonts.

## Visual language

- Controlled violet, cyan, emerald, amber, rose, and blue accents for cards, research signals, metrics, and charts.
- Existing silver/gray selected navigation treatment remains intentionally neutral.
- Light mode keeps silver-gray neutral surfaces; dark mode uses charcoal surfaces with restrained accent tints.
- Researcher cards use a wider two-column desktop layout and collapse to one column on narrow screens.

## Synchronized metric motion

`src/AnimatedMetric.jsx` exports:

- `AnimatedNumber` for count-up metrics.
- `AnimatedProgress` for progress indicators.

Both default to a 1,400 ms cubic ease-out animation. Admin dashboard chart animations use the same duration/easing. All components respect `prefers-reduced-motion`.

## Data integrity

This visual system does not change API contracts or turn sample data into live data. Backend-powered affiliation and directory information remains backend-sourced. Prototype analytics and sample workspace data must continue to be labelled as sample/mock data until aggregate endpoints exist.
