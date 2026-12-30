import React from 'react';

const Block = ({ className = '' }) => <i className={`rg-skel-block ${className}`} />;
const times = (count, render) => Array.from({ length: count }, (_, index) => render(index));

const Header = ({ action = true }) => (
  <div className="rg-skel-header">
    <div><Block className="rg-skel-eyebrow" /><Block className="rg-skel-title" /><Block className="rg-skel-line" /></div>
    {action && <Block className="rg-skel-button" />}
  </div>
);
const Rows = ({ count }) => times(count, (i) => (
  <div className="rg-skel-row" key={i}><Block className="rg-skel-icon" /><span><Block className="rg-skel-line" /><Block className="rg-skel-line short" /></span></div>
));
const Cards = ({ count }) => (
  <div className="rg-skel-cards">
    {times(count, (i) => (
      <div className="rg-skel-card" key={i}>
        <div className="rg-skel-between"><Block className="rg-skel-icon" /><Block className="rg-skel-chip" /></div>
        <Block className="rg-skel-heading" /><Block className="rg-skel-line" /><Block className="rg-skel-line short" />
        <div className="rg-skel-between"><Block className="rg-skel-chip" /><Block className="rg-skel-button" /></div>
      </div>
    ))}
  </div>
);
const Search = ({ filters = 1 }) => (
  <div className="rg-skel-search"><Block className="grow" />{times(filters, (i) => <Block key={i} />)}<Block className="rg-skel-button" /></div>
);
const Tabs = () => <div className="rg-skel-tabs">{times(3, (i) => <Block key={i} className="rg-skel-tab" />)}</div>;

/** Each variant follows the layout of the page it stands in for. */
const LAYOUTS = {
  opportunities: () => <><Header /><Tabs /><Search filters={2} /><Cards count={6} /></>,
  projects: () => <><Header /><Search /><Cards count={6} /></>,
  requests: () => <><Header /><Tabs /><Block className="rg-skel-bar" /><Rows count={4} /></>,
  saved: () => <><Header action={false} /><Tabs /><Cards count={3} /></>,
  messages: () => <>
    <Header />
    <div className="rg-skel-chat">
      <div className="rg-skel-chat-list"><Block className="rg-skel-bar" /><Rows count={5} /></div>
      <div className="rg-skel-chat-thread">
        <Rows count={1} />
        <div className="rg-skel-bubbles">{times(5, (i) => <Block key={i} />)}</div>
        <Block className="rg-skel-bar" />
      </div>
    </div>
  </>,
};

export default function Skeleton({ variant = 'list', rows = 3, label = 'Loading…' }) {
  const Layout = LAYOUTS[variant];
  return (
    <div className="rg-skel" role="status" aria-busy="true">
      <span className="rg-skel-sr">{label}</span>
      <div className="rg-skel-body" aria-hidden="true">{Layout ? <Layout /> : <Rows count={rows} />}</div>
    </div>
  );
}
