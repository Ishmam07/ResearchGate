# Frontend navigation and theme interactions

- Sidebar selection uses a single shared indicator positioned from the active navigation item. It animates between items instead of independently switching branded active backgrounds.
- Dark mode uses a translucent silver/white/gray gradient for selected navigation items.
- Light mode uses a silver-gray gradient with dark neutral text and icons.
- Workspace quick links and the public navigation use the same selected-state palette and eased transitions.
- Theme changes originate at the clicked theme control. In browsers supporting the View Transition API, the new theme is revealed with a circular clip-path ripple centered on that click location; a small ring animation also appears on the button.
- In browsers without View Transition API support, the theme still changes normally. The user's `prefers-reduced-motion` setting disables the transition animations.
