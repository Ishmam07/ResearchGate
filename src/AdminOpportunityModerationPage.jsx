import React, { useCallback, useEffect, useRef, useState } from 'react';
import { researchGateApi as api } from './api.js';
import './admin-opportunity-moderation.css';

const PAGE_SIZE = 20;
const isBn = (language) => language === 'bn';
const pretty = (value) => String(value || '—').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
const dateTime = (value, language = 'en') => {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '—' : new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Dhaka',
  }).format(date);
};

const ACTIONS = {
  HIDE: { confirmation: 'HIDE', title: 'Hide opportunity', description: 'This opportunity will disappear from public discovery and cannot receive new applications or invitations. The owner, recruitment status and existing history remain preserved.' },
  RESTORE: { confirmation: 'RESTORE', title: 'Restore opportunity', description: 'This opportunity will become visible again, subject to its existing recruitment status and eligibility rules.' },
  REMOVE: { confirmation: 'REMOVE', title: 'Remove opportunity', description: 'This is a terminal moderation action. The opportunity will be removed from public and owner workflows, but its record, applications, memberships and audit history will be retained.' },
};

function StateBadge({ value }) {
  return <span className={`aom-state aom-state-${String(value || 'unknown').toLowerCase()}`}>{pretty(value)}</span>;
}

function SkeletonRows() {
  return <div className="aom-skeleton-list" aria-busy="true" role="status" aria-label="Loading opportunity moderation queue">
    {Array.from({ length: 5 }, (_, index) => <div className="aom-skeleton-row" key={index}><i/><span><b/><small/></span><em/></div>)}
    <span className="aom-sr-only">Loading the protected opportunity moderation queue.</span>
  </div>;
}

export default function AdminOpportunityModerationPage({ language = 'en' }) {
  const bn = isBn(language);
  const [queryDraft, setQueryDraft] = useState('');
  const [query, setQuery] = useState('');
  const [moderationStatusDraft, setModerationStatusDraft] = useState('');
  const [moderationStatus, setModerationStatus] = useState('');
  const [page, setPage] = useState(0);
  const [refreshKey, setRefreshKey] = useState(0);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selected, setSelected] = useState(null);
  const selectedPanelRef = useRef(null);
  const selectedHeadingRef = useRef(null);
  const [selectionScrollRequest, setSelectionScrollRequest] = useState(0);
  const [auditPage, setAuditPage] = useState(null);
  const [auditLoading, setAuditLoading] = useState(false);
  const [auditError, setAuditError] = useState('');
  const [auditPageNumber, setAuditPageNumber] = useState(0);
  const [actionType, setActionType] = useState('');
  const [reason, setReason] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [actionBusy, setActionBusy] = useState(false);
  const [actionError, setActionError] = useState('');
  const [notice, setNotice] = useState('');

  const loadAudit = useCallback(async (opportunityId, auditPageIndex = 0) => {
    if (!opportunityId) return;
    setAuditLoading(true);
    setAuditError('');
    try {
      const next = await api.getAdminOpportunityModerationAuditHistory(opportunityId, {
        page: auditPageIndex, size: 10,
      });
      setAuditPage(next);
    } catch (requestError) {
      setAuditPage(null);
      setAuditError(requestError?.message || 'Could not load moderation audit history.');
    } finally {
      setAuditLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    const startedAt = Date.now();
    setLoading(true);
    setError('');
    api.getAdminOpportunityModerationQueue({
      moderationStatus: moderationStatus || undefined,
      query: query || undefined,
      page,
      size: PAGE_SIZE,
    }).then((next) => {
      if (!active) return;
      setResult(next || null);
      const lastAvailablePage = Math.max(0, (next?.totalPages || 1) - 1);
      if (page > lastAvailablePage) {
        setPage(lastAvailablePage);
        return;
      }
      if (selected && !(next?.items || []).some((item) => item.opportunityId === selected.opportunityId)) {
        setSelected(null);
        setAuditPage(null);
        setActionType('');
      }
    }).catch((requestError) => {
      if (!active) return;
      setResult(null);
      setError(requestError?.message || 'The protected Admin moderation queue could not be loaded.');
    }).finally(() => {
      if (!active) return;
      const delay = Math.max(0, 300 - (Date.now() - startedAt));
      window.setTimeout(() => { if (active) setLoading(false); }, delay);
    });
    return () => { active = false; };
    // Selecting a row intentionally does not reload the directory.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [moderationStatus, query, page, refreshKey]);

  useEffect(() => {
    if (!selectionScrollRequest) return undefined;

    let firstFrame = 0;
    let secondFrame = 0;
    let cancelled = false;

    firstFrame = window.requestAnimationFrame(() => {
      secondFrame = window.requestAnimationFrame(() => {
        if (cancelled) return;

        const panel = selectedPanelRef.current;
        if (!panel?.isConnected) return;

        const prefersReducedMotion = window.matchMedia?.(
          '(prefers-reduced-motion: reduce)',
        ).matches;
        const behavior = prefersReducedMotion ? 'auto' : 'smooth';

        // Find the nearest independently scrollable Admin content container.
        let scrollContainer = panel.parentElement;

        while (
          scrollContainer &&
          scrollContainer !== document.body &&
          scrollContainer !== document.documentElement
        ) {
          const overflowY = window.getComputedStyle(scrollContainer).overflowY;
          const canScroll = /(auto|scroll|overlay)/.test(overflowY)
            && scrollContainer.scrollHeight > scrollContainer.clientHeight + 1;

          if (canScroll) break;
          scrollContainer = scrollContainer.parentElement;
        }

        const panelTop = panel.getBoundingClientRect().top;

        if (
          scrollContainer &&
          scrollContainer !== document.body &&
          scrollContainer !== document.documentElement
        ) {
          const containerTop = scrollContainer.getBoundingClientRect().top;
          const targetTop = scrollContainer.scrollTop
            + panelTop
            - containerTop
            - scrollContainer.clientTop
            - 24;

          scrollContainer.scrollTo({
            top: Math.max(0, targetTop),
            behavior,
          });
        } else {
          window.scrollTo({
            top: Math.max(0, window.scrollY + panelTop - 24),
            behavior,
          });
        }

        selectedHeadingRef.current?.focus({ preventScroll: true });
      });
    });

    return () => {
      cancelled = true;
      window.cancelAnimationFrame(firstFrame);
      window.cancelAnimationFrame(secondFrame);
    };
  }, [selectionScrollRequest]);

  const rows = result?.items || [];
  const selectedIsCurrent = selected && selected.opportunityId;
  const actionConfig = actionType ? ACTIONS[actionType] : null;
  const normalizedReason = reason.trim();
  const actionReady = Boolean(actionConfig && confirmation.trim() === actionConfig.confirmation
    && normalizedReason.length >= 10 && normalizedReason.length <= 1000 && !actionBusy);

  const selectOpportunity = (item) => {
    setSelected(item);
    setSelectionScrollRequest((request) => request + 1);
    setActionType('');
    setReason('');
    setConfirmation('');
    setActionError('');
    setAuditPageNumber(0);
    setNotice('');
    loadAudit(item.opportunityId, 0);
  };

  const applyFilters = (event) => {
    event.preventDefault();
    setPage(0);
    setQuery(queryDraft.trim());
    setModerationStatus(moderationStatusDraft);
    setSelected(null);
    setAuditPage(null);
    setNotice('');
  };

  const resetFilters = () => {
    setQueryDraft('');
    setQuery('');
    setModerationStatusDraft('');
    setModerationStatus('');
    setPage(0);
    setSelected(null);
    setAuditPage(null);
    setNotice('');
  };

  const openAction = (nextAction) => {
    setActionType(nextAction);
    setReason('');
    setConfirmation('');
    setActionError('');
    setNotice('');
  };

  const submitAction = async (event) => {
    event.preventDefault();
    if (!selected || !actionConfig || !actionReady) return;
    setActionBusy(true);
    setActionError('');
    setNotice('');
    try {
      const updated = await api.moderateAdminOpportunity(selected.opportunityId, actionType, normalizedReason);
      setSelected(updated);
      setActionType('');
      setReason('');
      setConfirmation('');
      setNotice(actionType === 'HIDE'
        ? (bn ? 'Opportunity লুকানো হয়েছে এবং audit record সংরক্ষিত হয়েছে।' : 'Opportunity hidden. The moderation event was recorded.')
        : actionType === 'RESTORE'
          ? (bn ? 'Opportunity পুনরায় দৃশ্যমান হয়েছে।' : 'Opportunity restored. The moderation event was recorded.')
          : (bn ? 'Opportunity remove করা হয়েছে; history সংরক্ষিত আছে।' : 'Opportunity removed from normal workflows; its history is preserved.'));
      setRefreshKey((value) => value + 1);
      await loadAudit(selected.opportunityId, auditPageNumber);
    } catch (requestError) {
      setActionError(requestError?.message || 'The moderation action could not be completed.');
    } finally {
      setActionBusy(false);
    }
  };

  const changeAuditPage = (nextPage) => {
    setAuditPageNumber(nextPage);
    loadAudit(selected?.opportunityId, nextPage);
  };

  const formatStatus = (value) => pretty(value);
  const formatAction = (value) => ({ HIDE: bn ? 'লুকান' : 'Hide', RESTORE: bn ? 'পুনরুদ্ধার' : 'Restore', REMOVE: bn ? 'সরান' : 'Remove' })[value] || pretty(value);

  return <div className="aom-page">
    <header className="aom-header">
      <div>
        <span className="aom-eyebrow">ADMIN · TRUST & SAFETY</span>
        <h1>{bn ? 'Opportunity moderation' : 'Opportunity moderation'}</h1>
        <p>{bn ? 'কারণসহ Opportunity hide, restore বা remove করুন। প্রতিটি পরিবর্তনের immutable audit history সংরক্ষিত হয়।' : 'Hide, restore or remove research opportunities with a required reason. Every transition is recorded in immutable audit history.'}</p>
      </div>
      <span className="aom-live"><i/> {bn ? 'Protected Admin API' : 'Protected Admin API'}</span>
    </header>

    <section className="aom-policy" role="note">
      <span aria-hidden="true">◆</span>
      <div><b>{bn ? 'History is preserved' : 'Moderation preserves research history'}</b><p>{bn ? 'Remove কোনো hard delete নয়। Original opportunity, applications, project memberships ও audit history database-এ অক্ষত থাকে। Hidden opportunity public discovery ও নতুন recruitment থেকে বাদ থাকে।' : 'Remove is a soft-removal state, not a hard delete. The opportunity, applications, project memberships and existing audit history remain intact. Hidden opportunities are excluded from discovery and new recruitment.'}</p></div>
    </section>

    {notice && <div className="aom-alert aom-alert-success" role="status">{notice}</div>}
    {error && <div className="aom-alert aom-alert-error" role="alert">{error}<button type="button" onClick={() => setRefreshKey((value) => value + 1)}>{bn ? 'আবার চেষ্টা' : 'Retry'}</button></div>}

    <section className="aom-filters">
      <div className="aom-section-heading"><div><span className="aom-eyebrow">SEARCH & FILTER</span><h2>{bn ? 'Opportunity queue' : 'Opportunity queue'}</h2></div><button type="button" className="aom-quiet-button" onClick={resetFilters}>{bn ? 'Filter মুছুন' : 'Clear filters'}</button></div>
      <form className="aom-filter-form" onSubmit={applyFilters}>
        <label><span>{bn ? 'Title, owner বা research area' : 'Title, owner or research area'}</span><input value={queryDraft} onChange={(event) => setQueryDraft(event.target.value)} maxLength={120} placeholder={bn ? 'Search opportunity / username' : 'Search opportunity or owner username'} /></label>
        <label><span>{bn ? 'Moderation state' : 'Moderation state'}</span><select value={moderationStatusDraft} onChange={(event) => setModerationStatusDraft(event.target.value)}><option value="">{bn ? 'সব state' : 'All states'}</option><option value="VISIBLE">Visible</option><option value="HIDDEN">Hidden</option><option value="REMOVED">Removed</option></select></label>
        <button type="submit" className="aom-primary-button">{bn ? 'Search' : 'Apply filters'}</button>
      </form>
      <div className="aom-queue-meta"><span>{bn ? 'মোট record' : 'Total records'} <b>{result?.totalElements ?? '—'}</b></span><span>{bn ? 'প্রতি page' : 'Page size'} <b>{PAGE_SIZE}</b></span></div>
      {loading ? <SkeletonRows/> : rows.length ? <div className="aom-table-wrap"><table className="aom-table"><thead><tr><th>{bn ? 'Opportunity' : 'Opportunity'}</th><th>{bn ? 'Owner' : 'Owner'}</th><th>{bn ? 'Recruitment' : 'Recruitment'}</th><th>{bn ? 'Moderation' : 'Moderation'}</th><th>{bn ? 'Updated' : 'Updated'}</th><th>{bn ? 'Action' : 'Action'}</th></tr></thead><tbody>
        {rows.map((item) => <tr key={item.opportunityId} className={selected?.opportunityId === item.opportunityId ? 'is-selected' : ''}>
          <td><b>{item.title}</b><small>{item.researchArea || '—'}</small><code>{item.opportunityId}</code></td>
          <td><b>{item.ownerUsername}</b><small>{String(item.ownerUserId || '').slice(0, 8)}</small></td>
          <td><StateBadge value={item.opportunityStatus}/><small>{pretty(item.visibility)} · {pretty(item.confidentialityLevel)}</small></td>
          <td><StateBadge value={item.moderationStatus}/><small>{item.moderatedAt ? dateTime(item.moderatedAt, language) : '—'}</small></td>
          <td><small>{dateTime(item.updatedAt, language)}</small></td>
          <td><button type="button" className="aom-quiet-button" onClick={() => selectOpportunity(item)}>{selected?.opportunityId === item.opportunityId ? (bn ? 'Selected' : 'Selected') : (bn ? 'Review' : 'Review')}</button></td>
        </tr>)}
      </tbody></table></div> : <div className="aom-empty"><b>{bn ? 'কোনো Opportunity পাওয়া যায়নি' : 'No opportunities found'}</b><p>{bn ? 'Search বা filter পরিবর্তন করে আবার চেষ্টা করুন।' : 'Change the search or moderation-state filter and try again.'}</p></div>}
      <div className="aom-pagination"><button type="button" className="aom-quiet-button" onClick={() => setPage((value) => Math.max(0, value - 1))} disabled={loading || page <= 0}>{bn ? 'আগের' : 'Previous'}</button><span>{bn ? `Page ${page + 1} / ${Math.max(1, result?.totalPages || 1)}` : `Page ${page + 1} of ${Math.max(1, result?.totalPages || 1)}`}</span><button type="button" className="aom-quiet-button" onClick={() => setPage((value) => value + 1)} disabled={loading || !result || result.last}>{bn ? 'পরের' : 'Next'}</button></div>
    </section>

    {selectedIsCurrent && <section
      ref={selectedPanelRef}
      className="aom-selected-layout"
      tabIndex={-1}
      aria-labelledby="aom-selected-heading"
    >
      <article className="aom-panel aom-selected-card">
        <div className="aom-section-heading"><div><span className="aom-eyebrow">SELECTED OPPORTUNITY</span><h2 id="aom-selected-heading" ref={selectedHeadingRef} tabIndex={-1}>{selected.title}</h2></div><StateBadge value={selected.moderationStatus}/></div>
        <p className="aom-selected-summary">{selected.summary || selected.researchArea || 'No summary provided.'}</p>
        <dl className="aom-details-grid"><div><dt>Owner</dt><dd>{selected.ownerUsername}</dd></div><div><dt>Recruitment status</dt><dd>{formatStatus(selected.opportunityStatus)}</dd></div><div><dt>Visibility</dt><dd>{formatStatus(selected.visibility)}</dd></div><div><dt>Confidentiality</dt><dd>{formatStatus(selected.confidentialityLevel)}</dd></div><div><dt>Published</dt><dd>{dateTime(selected.publishedAt, language)}</dd></div><div><dt>Updated</dt><dd>{dateTime(selected.updatedAt, language)}</dd></div></dl>
        <div className="aom-action-buttons">
          {selected.moderationStatus === 'VISIBLE' && <button type="button" className="aom-warning-button" onClick={() => openAction('HIDE')}>{bn ? 'Hide opportunity' : 'Hide opportunity'}</button>}
          {selected.moderationStatus === 'HIDDEN' && <button type="button" className="aom-primary-button" onClick={() => openAction('RESTORE')}>{bn ? 'Restore visibility' : 'Restore visibility'}</button>}
          {selected.moderationStatus !== 'REMOVED' && <button type="button" className="aom-danger-button" onClick={() => openAction('REMOVE')}>{bn ? 'Remove opportunity' : 'Remove opportunity'}</button>}
          {selected.moderationStatus === 'REMOVED' && <span className="aom-terminal-note">{bn ? 'এই record-এর moderation state terminal।' : 'This opportunity is in a terminal removed state.'}</span>}
        </div>
        {actionConfig && <form className={`aom-action-form ${actionType === 'REMOVE' ? 'is-danger' : ''}`} onSubmit={submitAction}>
          <div><span className="aom-eyebrow">REASONED MODERATION</span><h3>{actionConfig.title}</h3><p>{actionConfig.description}</p></div>
          <label><span>{bn ? 'কারণ (অন্তত ১০ অক্ষর)' : 'Required reason (10–1000 characters)'}</span><textarea value={reason} onChange={(event) => setReason(event.target.value)} minLength={10} maxLength={1000} rows={4} placeholder={bn ? 'কেন এই action নেওয়া হচ্ছে তা লিখুন…' : 'Describe the policy or evidence-based reason for this action…'} required /></label>
          <label><span>{bn ? `নিশ্চিত করতে ${actionConfig.confirmation} লিখুন` : `Type ${actionConfig.confirmation} to confirm`}</span><input value={confirmation} onChange={(event) => setConfirmation(event.target.value)} autoComplete="off" /></label>
          <div className="aom-form-help"><span>{normalizedReason.length}/1000</span><span>{bn ? 'নিশ্চিতকরণ শব্দটি হুবহু লিখতে হবে।' : 'The confirmation word must match exactly.'}</span></div>
          {actionError && <p className="aom-inline-error" role="alert">{actionError}</p>}
          <div className="aom-form-actions"><button type="button" className="aom-quiet-button" disabled={actionBusy} onClick={() => { setActionType(''); setReason(''); setConfirmation(''); setActionError(''); }}>{bn ? 'Cancel' : 'Cancel'}</button><button type="submit" className={actionType === 'REMOVE' ? 'aom-danger-button' : 'aom-primary-button'} disabled={!actionReady}>{actionBusy ? (bn ? 'সংরক্ষণ হচ্ছে…' : 'Saving…') : (bn ? 'Submit audited action' : 'Submit audited action')}</button></div>
        </form>}
      </article>

      <article className="aom-panel aom-audit-panel">
        <div className="aom-section-heading"><div><span className="aom-eyebrow">APPEND-ONLY HISTORY</span><h2>{bn ? 'Moderation audit' : 'Moderation audit'}</h2></div><span className="aom-audit-count">{auditPage?.totalElements ?? '—'}</span></div>
        <p className="aom-audit-intro">{bn ? 'প্রতিটি transition-এর actor, state, reason ও timestamp immutable audit record-এ থাকে।' : 'Each state transition retains its actor, previous and next state, reason and timestamp in immutable audit history.'}</p>
        {auditError && <div className="aom-alert aom-alert-error" role="alert">{auditError}<button type="button" onClick={() => loadAudit(selected.opportunityId, auditPageNumber)}>Retry</button></div>}
        {auditLoading ? <SkeletonRows/> : auditPage?.items?.length ? <div className="aom-audit-list">{auditPage.items.map((event) => <article className="aom-audit-event" key={event.auditEventId}><div className="aom-audit-event-head"><StateBadge value={event.action}/><time>{dateTime(event.occurredAt, language)}</time></div><div className="aom-audit-transition"><span>{formatStatus(event.fromStatus)}</span><b aria-hidden="true">→</b><strong>{formatStatus(event.toStatus)}</strong></div><b>{event.actorUsername}</b><p>{event.reason}</p><small>Event ID · {event.auditEventId}</small></article>)}</div> : !auditError ? <div className="aom-empty-inline">{bn ? 'এই Opportunity-এর কোনো moderation event নেই।' : 'No moderation events have been recorded for this opportunity.'}</div> : null}
        <div className="aom-pagination"><button type="button" className="aom-quiet-button" onClick={() => changeAuditPage(Math.max(0, auditPageNumber - 1))} disabled={auditLoading || auditPageNumber <= 0}>{bn ? 'আগের' : 'Previous'}</button><span>{bn ? `Page ${auditPageNumber + 1} / ${Math.max(1, auditPage?.totalPages || 1)}` : `Page ${auditPageNumber + 1} of ${Math.max(1, auditPage?.totalPages || 1)}`}</span><button type="button" className="aom-quiet-button" onClick={() => changeAuditPage(auditPageNumber + 1)} disabled={auditLoading || !auditPage || auditPage.last}>{bn ? 'পরের' : 'Next'}</button></div>
      </article>
    </section>}
  </div>;
}
