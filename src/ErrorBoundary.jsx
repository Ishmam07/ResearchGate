import React from 'react';

// Keeps one failing view from blanking the whole app.
export default class ErrorBoundary extends React.Component {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  componentDidCatch(error) { console.error(error); }
  render() {
    if (!this.state.failed) return this.props.children;
    return (
      <div role="alert" style={{ padding: '48px 20px', textAlign: 'center' }}>
        <h2>Something went wrong</h2>
        <p>This page could not be shown. · পেজটি দেখানো যায়নি।</p>
        <button type="button" onClick={() => window.location.reload()}>Reload</button>
      </div>
    );
  }
}
