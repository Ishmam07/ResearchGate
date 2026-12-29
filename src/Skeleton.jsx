import React from 'react';

const Line = ({ className = '' }) => <i className={`rg-skel-block rg-skel-line ${className}`} />;

/** Placeholder shown while data or a page chunk loads. `page` adds a heading and cards; `list` shows rows. */
export default function Skeleton({ variant = 'list', rows = 3, label = 'Loading…' }) {
  const items = Array.from({ length: rows }, (_, index) => index);
  return (
    <div className="rg-skel" role="status" aria-busy="true">
      <span className="rg-skel-sr">{label}</span>
      {variant === 'page' ? <>
        <i className="rg-skel-block rg-skel-title" aria-hidden="true" />
        <div aria-hidden="true"><Line /></div>
        <div className="rg-skel-cards" aria-hidden="true">
          {items.map((item) => <div className="rg-skel-card" key={item}><i className="rg-skel-block" /><Line /><Line /></div>)}
        </div>
      </> : items.map((item) => (
        <div className="rg-skel-row" key={item} aria-hidden="true"><i className="rg-skel-block" /><span><Line /><Line /></span></div>
      ))}
    </div>
  );
}
