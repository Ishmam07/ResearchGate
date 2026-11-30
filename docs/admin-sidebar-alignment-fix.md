# Admin sidebar alignment fix

The collapsed desktop sidebar had two alignment conflicts:

1. `scrollbar-gutter: stable` reserved space on the inline-end side of the navigation viewport. The resulting content box was asymmetrical and centered navigation controls left of the floating rail's visual center.
2. An earlier `.app-root > .sidebar.is-collapsed .nav-item` rule set `justify-content: flex-start !important`, which overrode the Kinetic Rail stylesheet's non-important `justify-content: center` declaration.

The final desktop collapsed-state override switches the gutter back to `auto`, hides only the scrollbar track, applies `justify-content: center !important`, and centers the SVG within the 48px control.

The navigation remains scrollable. Mobile drawer styles and all dashboard data/analytics/loading components remain unchanged.
