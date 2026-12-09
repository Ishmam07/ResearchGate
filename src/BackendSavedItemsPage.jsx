import React, { useMemo, useState } from 'react';
import './saved-items.css';

const dateLabel = (value, language) => {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    dateStyle: 'medium', timeStyle: 'short',
  }).format(date);
};

export default function BackendSavedItemsPage({
  items = [], loading = false, error = '', onRetry, onRemoveItem, onNavigate, language = 'en',
}) {
  const bn = language === 'bn';
  const [filter, setFilter] = useState('ALL');
  const [removingKey, setRemovingKey] = useState('');
  const visibleItems = useMemo(() => items.filter((item) => filter === 'ALL' || item.itemType === filter), [items, filter]);

  const removeItem = async (item) => {
    const key = `${item.itemType}:${item.itemId}`;
    setRemovingKey(key);
    try { await onRemoveItem?.(item.itemType, item.itemId); }
    finally { setRemovingKey(''); }
  };

  const counts = {
    ALL: items.length,
    RESEARCHER: items.filter((item) => item.itemType === 'RESEARCHER').length,
    OPPORTUNITY: items.filter((item) => item.itemType === 'OPPORTUNITY').length,
  };

  return (
    <div className="rg-saved-page">
      <header className="rg-saved-heading">
        <div>
          <span className="rg-saved-eyebrow">PERSONAL RESEARCH SHORTLIST</span>
          <h1>{bn ? 'আপনার সংরক্ষিত আইটেম' : 'Your saved items'}</h1>
          <p>{bn ? 'আপনার সংরক্ষণ করা গবেষক ও গবেষণার সুযোগ এক জায়গায় ফিরে দেখুন।' : 'Keep researchers and research opportunities you want to revisit in one place.'}</p>
        </div>
        <div className="rg-saved-total"><b>{items.length}</b><span>{bn ? 'টি সংরক্ষিত' : 'saved items'}</span></div>
      </header>

      <nav className="rg-saved-filters" aria-label={bn ? 'সংরক্ষিত আইটেম ফিল্টার' : 'Saved item filters'}>
        {[
          ['ALL', bn ? 'সব' : 'All'],
          ['RESEARCHER', bn ? 'গবেষক' : 'Researchers'],
          ['OPPORTUNITY', bn ? 'সুযোগ' : 'Opportunities'],
        ].map(([value, label]) => (
          <button key={value} type="button" className={filter === value ? 'is-active' : ''} onClick={() => setFilter(value)} aria-pressed={filter === value}>
            {label}<span>{counts[value]}</span>
          </button>
        ))}
      </nav>

      {error && <div className="rg-saved-error" role="alert"><span>{error}</span><button type="button" onClick={onRetry}>{bn ? 'আবার চেষ্টা' : 'Retry'}</button></div>}

      {loading ? (
        <div className="rg-saved-grid" aria-label={bn ? 'লোড হচ্ছে' : 'Loading saved items'}>
          {Array.from({ length: 3 }, (_, index) => <div className="rg-saved-card rg-saved-skeleton" key={index}><i/><i/><i/></div>)}
        </div>
      ) : visibleItems.length ? (
        <div className="rg-saved-grid">
          {visibleItems.map((item) => {
            const key = `${item.itemType}:${item.itemId}`;
            const researcher = item.itemType === 'RESEARCHER';
            return (
              <article className="rg-saved-card" key={item.id}>
                <div className="rg-saved-card-top">
                  <span className={`rg-saved-kind ${researcher ? 'is-researcher' : 'is-opportunity'}`}>{researcher ? (bn ? 'গবেষক' : 'RESEARCHER') : (bn ? 'গবেষণার সুযোগ' : 'OPPORTUNITY')}</span>
                  {!item.itemAvailable && <span className="rg-saved-unavailable">{bn ? 'এখন অনুপলব্ধ' : 'Unavailable now'}</span>}
                </div>
                <h2>{item.title || (bn ? 'শিরোনাম নেই' : 'Untitled item')}</h2>
                {item.subtitle && <p className="rg-saved-subtitle">{item.subtitle}</p>}
                {item.summary && <p className="rg-saved-summary">{item.summary}</p>}
                {researcher && item.researcherFocusAreas?.length > 0 && (
                  <div className="rg-saved-focus-list">
                    {item.researcherFocusAreas.slice(0, 5).map((focus, index) => <span key={`${focus.category}-${focus.name}-${index}`}>{focus.name}</span>)}
                  </div>
                )}
                <div className="rg-saved-card-footer">
                  <small>{bn ? 'সংরক্ষণ করেছেন' : 'Saved'} · {dateLabel(item.savedAt, language)}</small>
                  <div>
                    <button type="button" className="rg-saved-browse" onClick={() => onNavigate?.(researcher ? 'discover' : 'opportunities')}>{researcher ? (bn ? 'গবেষক খুঁজুন' : 'Browse researchers') : (bn ? 'সুযোগ দেখুন' : 'Browse opportunities')}</button>
                    <button type="button" className="rg-saved-remove" disabled={removingKey === key} onClick={() => removeItem(item)}>{removingKey === key ? (bn ? 'সরানো হচ্ছে…' : 'Removing…') : (bn ? 'সরান' : 'Remove')}</button>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      ) : (
        <div className="rg-saved-empty">
          <span aria-hidden="true">⌑</span>
          <h2>{filter === 'ALL' ? (bn ? 'এখনো কিছু সংরক্ষণ করেননি' : 'Nothing saved yet') : (bn ? 'এই ধরনের কোনো সংরক্ষিত আইটেম নেই' : `No saved ${filter === 'RESEARCHER' ? 'researchers' : 'opportunities'}`)}</h2>
          <p>{bn ? 'Discover Researchers বা Opportunities থেকে bookmark চাপলে এখানে দেখা যাবে।' : 'Use the bookmark on a researcher or opportunity to keep it here.'}</p>
          <button type="button" onClick={() => onNavigate?.(filter === 'OPPORTUNITY' ? 'opportunities' : 'discover')}>{bn ? 'খুঁজে দেখুন' : 'Explore research'}</button>
        </div>
      )}
    </div>
  );
}
