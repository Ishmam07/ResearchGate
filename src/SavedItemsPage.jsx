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

const listValues = (value) => Array.isArray(value) ? value.filter(Boolean) : [];

function SavedItemDetailsDialog({ selected, language, onClose }) {
  const bn = language === 'bn';
  const { item, details } = selected;
  const researcher = item.itemType === 'RESEARCHER';
  const focusAreas = researcher ? listValues(details?.focusAreas) : [];
  const roles = researcher ? [] : listValues(details?.roles);
  const title = details?.displayName || details?.title || item.title;
  const subtitle = researcher
    ? (details?.username ? `@${details.username}` : item.subtitle)
    : (details?.researchArea || item.subtitle);
  const summary = researcher
    ? (details?.biography || item.summary)
    : (details?.summary || details?.problemStatement || item.summary);

  return (
    <div className="rg-saved-detail-backdrop" role="presentation" onMouseDown={(event) => {
      if (event.target === event.currentTarget) onClose();
    }}>
      <section className="rg-saved-detail-dialog" role="dialog" aria-modal="true" aria-labelledby="rg-saved-detail-title">
        <header className="rg-saved-detail-header">
          <div>
            <span className="rg-saved-eyebrow">{researcher ? (bn ? 'গবেষক প্রোফাইল' : 'RESEARCHER PROFILE') : (bn ? 'গবেষণার সুযোগ' : 'RESEARCH OPPORTUNITY')}</span>
            <h2 id="rg-saved-detail-title">{title || (bn ? 'শিরোনাম নেই' : 'Untitled item')}</h2>
            {subtitle && <p>{subtitle}</p>}
          </div>
          <button type="button" className="rg-saved-detail-close" onClick={onClose} aria-label={bn ? 'বন্ধ করুন' : 'Close details'}>×</button>
        </header>

        {summary && <section className="rg-saved-detail-section"><h3>{researcher ? (bn ? 'জীবনবৃত্তান্ত' : 'Biography') : (bn ? 'সারসংক্ষেপ' : 'Summary')}</h3><p>{summary}</p></section>}

        {focusAreas.length > 0 && (
          <section className="rg-saved-detail-section">
            <h3>{bn ? 'গবেষণার ক্ষেত্র' : 'Research focus'}</h3>
            <div className="rg-saved-detail-tags">{focusAreas.map((focus, index) => <span key={`${focus.category || 'focus'}-${focus.name || focus}-${index}`}>{focus.name || String(focus)}</span>)}</div>
          </section>
        )}

        {!researcher && (
          <>
            {details?.abstractText && <section className="rg-saved-detail-section"><h3>{bn ? 'প্রেক্ষাপট' : 'Abstract / context'}</h3><p>{details.abstractText}</p></section>}
            {details?.expectedTasks && <section className="rg-saved-detail-section"><h3>{bn ? 'প্রত্যাশিত কাজ' : 'Expected tasks'}</h3><p>{details.expectedTasks}</p></section>}
            {details?.expectedDeliverables && <section className="rg-saved-detail-section"><h3>{bn ? 'প্রত্যাশিত deliverables' : 'Expected deliverables'}</h3><p>{details.expectedDeliverables}</p></section>}
            {roles.length > 0 && <section className="rg-saved-detail-section"><h3>{bn ? 'খোলা role' : 'Open roles'}</h3><div className="rg-saved-detail-role-list">{roles.map((role) => <article key={role.id || role.roleName}><b>{role.roleName}</b>{role.description && <p>{role.description}</p>}<small>{Math.max(0, Number(role.openingsTotal || 0) - Number(role.filledOpenings || 0))} {bn ? 'টি opening' : 'openings'}</small></article>)}</div></section>}
            <dl className="rg-saved-detail-meta">
              {details?.creator?.displayName && <div><dt>{bn ? 'প্রকল্পের lead' : 'Project lead'}</dt><dd>{details.creator.displayName}</dd></div>}
              {details?.projectStage && <div><dt>{bn ? 'ধাপ' : 'Project stage'}</dt><dd>{String(details.projectStage).replaceAll('_', ' ')}</dd></div>}
              {details?.durationWeeks != null && <div><dt>{bn ? 'সময়কাল' : 'Duration'}</dt><dd>{details.durationWeeks} {bn ? 'সপ্তাহ' : 'weeks'}</dd></div>}
              {details?.expectedCommitmentHoursPerWeek != null && <div><dt>{bn ? 'সাপ্তাহিক commitment' : 'Weekly commitment'}</dt><dd>{details.expectedCommitmentHoursPerWeek} {bn ? 'ঘণ্টা' : 'hours'}</dd></div>}
              {details?.applicationDeadlineAt && <div><dt>{bn ? 'আবেদনের শেষ সময়' : 'Application deadline'}</dt><dd>{dateLabel(details.applicationDeadlineAt, language)}</dd></div>}
            </dl>
          </>
        )}

        <footer className="rg-saved-detail-footer">
          <span>{bn ? 'সংরক্ষণ করেছেন' : 'Saved'} · {dateLabel(item.savedAt, language)}</span>
          <button type="button" onClick={onClose}>{bn ? 'বন্ধ করুন' : 'Close'}</button>
        </footer>
      </section>
    </div>
  );
}

export default function SavedItemsPage({
  items = [], loading = false, error = '', onRetry, onRemoveItem, onOpenItem, onNavigate, language = 'en',
}) {
  const bn = language === 'bn';
  const [filter, setFilter] = useState('ALL');
  const [removingKey, setRemovingKey] = useState('');
  const [openingKey, setOpeningKey] = useState('');
  const [openError, setOpenError] = useState('');
  const [selectedDetail, setSelectedDetail] = useState(null);
  const visibleItems = useMemo(() => items.filter((item) => filter === 'ALL' || item.itemType === filter), [items, filter]);

  const removeItem = async (item) => {
    const key = `${item.itemType}:${item.itemId}`;
    setRemovingKey(key);
    try {
      await onRemoveItem?.(item.itemType, item.itemId);
    } finally {
      setRemovingKey('');
    }
  };

  const openItem = async (item) => {
    if (!item.itemAvailable || openingKey) return;
    const key = `${item.itemType}:${item.itemId}`;
    setOpeningKey(key);
    setOpenError('');
    try {
      const details = await onOpenItem?.(item);
      if (!details) throw new Error(bn ? 'এই আইটেমের বিস্তারিত পাওয়া যায়নি।' : 'Could not load this saved item.');
      setSelectedDetail({ item, details });
    } catch (requestError) {
      setOpenError(requestError?.message || (bn ? 'আইটেমটি খোলা যায়নি।' : 'Could not open this saved item.'));
    } finally {
      setOpeningKey('');
    }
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
          <p>{bn ? 'আপনার সংরক্ষণ করা গবেষক ও গবেষণার সুযোগ এক জায়গায় ফিরে দেখুন।' : 'Reopen the researcher profiles and research opportunities you have saved.'}</p>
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
      {openError && <div className="rg-saved-error" role="alert"><span>{openError}</span><button type="button" onClick={() => setOpenError('')}>{bn ? 'বন্ধ' : 'Dismiss'}</button></div>}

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
                    <button type="button" className="rg-saved-open" disabled={!item.itemAvailable || openingKey === key} onClick={() => openItem(item)}>
                      {openingKey === key ? (bn ? 'খোলা হচ্ছে…' : 'Opening…') : (bn ? 'বিস্তারিত দেখুন' : 'View details')}
                    </button>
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
          <p>{bn ? 'Discover Researchers বা Opportunities থেকে bookmark চাপলে এখানে দেখা যাবে।' : 'Bookmark a researcher or opportunity to keep it here and reopen it later.'}</p>
          <button type="button" onClick={() => onNavigate?.(filter === 'OPPORTUNITY' ? 'opportunities' : 'discover')}>{bn ? 'খুঁজে দেখুন' : 'Explore research'}</button>
        </div>
      )}

      {selectedDetail && <SavedItemDetailsDialog selected={selectedDetail} language={language} onClose={() => setSelectedDetail(null)} />}
    </div>
  );
}
