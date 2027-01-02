import React from 'react';
import { createRoot } from 'react-dom/client';
import App from './App.jsx';
import ErrorBoundary from './ErrorBoundary.jsx';
import '@fontsource-variable/plus-jakarta-sans';
import '@fontsource-variable/noto-sans-bengali';
import './styles.css';
import './black-admin-theme.css';
import './researchconnect-theme.css';
import './reference-landing.css';
import './research-gate-refinement.css';
import './backend-integration.css';
import './backend-notifications.css';
import './dashboard-analytics.css';
import './full-ui-ux-polish.css';
import './auth-workspace-experience.css';
import './neutral-navigation-theme-motion.css';
import './discovery-card-refinement.css';
import './global-visual-system.css';
import './feature-orbit.css';
import './hero-polish.css';
import './hero-3d.css';
import './manifesto-3d.css';
import './admin-refined.css';
import './ui-controls.css';
import './theme-system.css';
import './clean-cards.css';

createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <ErrorBoundary><App /></ErrorBoundary>
  </React.StrictMode>
);

// Ctrl/Cmd + B toggles the sidebar.
window.addEventListener('keydown', (event) => {
  if ((event.ctrlKey || event.metaKey) && !event.repeat && (event.code === 'KeyB' || event.key.toLowerCase() === 'b')) {
    const toggle = document.querySelector('.sidebar-collapse-toggle');
    if (toggle) { event.preventDefault(); toggle.click(); }
  }
}, true);
