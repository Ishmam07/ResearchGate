import React, { useCallback, useEffect, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import { researchGateApi as api } from './api.js';

const CATEGORIES = ['CONCEPTUALIZATION', 'METHODOLOGY', 'DATA_COLLECTION', 'DATA_CURATION', 'SOFTWARE_DEVELOPMENT', 'EXPERIMENTATION', 'ANALYSIS', 'VALIDATION', 'VISUALIZATION', 'WRITING', 'PROJECT_COORDINATION', 'PRESENTATION', 'OTHER'];
const label = (value) => String(value || '').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());

export default function ProjectContributionsPanel({ projectId, currentUserId, language = 'en' }) {
  const bn = language === 'bn';
  const [team, setTeam] = useState(null);
  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 });
  const [summary, setSummary] = useState([]);
  const [status, setStatus] = useState('');
  const [category, setCategory] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState('');
  const [formOpen, setFormOpen] = useState(false);
  const [form, setForm] = useState({ category: 'DATA_COLLECTION', title: '', description: '', contributionDate: new Date().toISOString().slice(0, 10), evidenceReference: '' });
  const [history, setHistory] = useState({});
  const owner = Boolean(team?.ownerUserId && currentUserId && team.ownerUserId === currentUserId);

  const load = useCallback(async () => {
    setLoading(true); setError('');
    try {
      const [teamResult, listResult, summaryResult] = await Promise.all([
        api.getProjectTeam(projectId),
        api.getProjectContributions(projectId, { status: status || undefined, category: category || undefined, page, size: 20 }),
        api.getProjectContributionSummary(projectId),
      ]);
      setTeam(teamResult); setData(listResult || { content: [], totalPages: 0 }); setSummary(summaryResult || []);
    } catch (requestError) { setError(requestError?.message || 'Contribution ledger could not be loaded.'); }
    finally { setLoading(false); }
  }, [projectId, status, category, page]);
  useEffect(() => { load(); }, [load]);

  const create = async (event) => {
    event.preventDefault(); setBusy('create'); setError(''); setNotice('');
    try {
      await api.createProjectContribution(projectId, { ...form, title: form.title.trim(), description: form.description.trim(), evidenceReference: form.evidenceReference.trim() || null, taskId: null, responsibilityId: null, milestoneId: null });
      setFormOpen(false); setForm({ category: 'DATA_COLLECTION', title: '', description: '', contributionDate: new Date().toISOString().slice(0, 10), evidenceReference: '' }); setNotice('Contribution submitted.'); await load();
    } catch (requestError) { setError(requestError?.message || 'Contribution could not be submitted.'); }
    finally { setBusy(''); }
  };

  const review = async (item, nextStatus) => {
    const reviewComment = window.prompt(bn ? 'Review comment (ঐচ্ছিক)' : 'Review comment (optional)', '') ;
    if (reviewComment === null) return;
    setBusy(item.id); setError(''); setNotice('');
    try { await api.reviewProjectContribution(projectId, item.id, { status: nextStatus, reviewComment: reviewComment.trim() || null, expectedVersion: item.version }); setNotice(`Contribution ${label(nextStatus).toLowerCase()}.`); await load(); }
    catch (requestError) { setError(requestError?.message || 'Contribution review failed.'); }
    finally { setBusy(''); }
  };

  const editContribution = async (item) => {
    const title = window.prompt(bn ? 'Contribution title' : 'Contribution title', item.title);
    if (title === null) return;
    const description = window.prompt(bn ? 'Contribution details' : 'Contribution details', item.description);
    if (description === null) return;
    if (title.trim().length < 3 || description.trim().length < 10) { setError('Title must be 3+ characters and description 10+ characters.'); return; }
    setBusy(item.id); setError('');
    try {
      await api.updateProjectContribution(projectId, item.id, {
        category: item.category, title: title.trim(), description: description.trim(),
        contributionDate: item.contributionDate, evidenceReference: item.evidenceReference || null,
        expectedVersion: item.version,
      });
      setNotice('Contribution updated.'); await load();
    } catch (requestError) { setError(requestError?.message || 'Could not update contribution.'); }
    finally { setBusy(''); }
  };

  const dispute = async (item) => {
    const reason = window.prompt(bn ? 'Dispute-এর কারণ (কমপক্ষে ১০ অক্ষর)' : 'Reason for dispute (at least 10 characters)');
    if (reason === null) return;
    if (reason.trim().length < 10) { setError('Please provide at least 10 characters.'); return; }
    setBusy(item.id); setError('');
    try { await api.disputeProjectContribution(projectId, item.id, { reason: reason.trim(), expectedVersion: item.version }); await load(); }
    catch (requestError) { setError(requestError?.message || 'Could not dispute contribution.'); }
    finally { setBusy(''); }
  };

  const toggleHistory = async (item) => {
    if (history[item.id]) { setHistory((current) => ({ ...current, [item.id]: null })); return; }
    setBusy(`history-${item.id}`);
    try { const result = await api.getProjectContributionHistory(projectId, item.id); setHistory((current) => ({ ...current, [item.id]: result || [] })); }
    catch (requestError) { setError(requestError?.message || 'Could not load contribution history.'); }
    finally { setBusy(''); }
  };

  return <section className="rgp-detail-section phase8-module" aria-labelledby={`contributions-${projectId}`}>
    <div className="rgp-section-title"><div><h3 id={`contributions-${projectId}`}>{bn ? 'Contribution Ledger' : 'Contribution ledger'}</h3><small>{data.totalElements || 0} {bn ? 'টি record' : 'records'} · {bn ? 'review ও dispute history' : 'Review and dispute history'}</small></div><button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => setFormOpen((value) => !value)}>{formOpen ? 'Close' : (bn ? 'Contribution যোগ করুন' : 'Record contribution')}</button></div>
    {error && <div className="rgp-alert rgp-alert-error" role="alert">{error}</div>}{notice && <div className="rgp-alert rgp-alert-success" role="status">{notice}</div>}
    {summary.length > 0 && <div className="phase8-summary-grid">{summary.map((item) => <article key={item.contributorUserId}><b>@{item.contributorUsername}</b><strong>{item.total}</strong><small>{item.acknowledged} acknowledged · {item.submitted} submitted · {item.disputed} disputed</small></article>)}</div>}
    <div className="phase8-toolbar"><label><span>Status</span><select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }}><option value="">All statuses</option>{['SUBMITTED', 'ACKNOWLEDGED', 'REJECTED', 'DISPUTED'].map((v) => <option key={v} value={v}>{label(v)}</option>)}</select></label><label><span>Category</span><select value={category} onChange={(event) => { setCategory(event.target.value); setPage(0); }}><option value="">All categories</option>{CATEGORIES.map((v) => <option key={v} value={v}>{label(v)}</option>)}</select></label></div>
    {formOpen && <form className="phase8-form" onSubmit={create}><div className="phase8-grid"><label>Category<select value={form.category} onChange={(event) => setForm({ ...form, category: event.target.value })}>{CATEGORIES.map((v) => <option key={v} value={v}>{label(v)}</option>)}</select></label><label>Contribution date<input type="date" required value={form.contributionDate} onChange={(event) => setForm({ ...form, contributionDate: event.target.value })}/></label></div><label>Title<input required minLength={3} maxLength={180} value={form.title} onChange={(event) => setForm({ ...form, title: event.target.value })}/></label><label>Description<textarea required minLength={10} maxLength={5000} rows={3} value={form.description} onChange={(event) => setForm({ ...form, description: event.target.value })}/></label><label>Evidence reference (optional)<input maxLength={500} value={form.evidenceReference} onChange={(event) => setForm({ ...form, evidenceReference: event.target.value })}/></label><div className="phase8-actions"><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setFormOpen(false)}>Cancel</button><button type="submit" className="rgp-button rgp-button-primary" disabled={busy === 'create'}>{busy === 'create' ? 'Saving…' : 'Submit contribution'}</button></div></form>}
    {loading ? <Skeleton variant="list" rows={2} label="Loading contributions…"/> : data.content?.length ? <div className="phase8-list">{data.content.map((item) => { const mine = item.contributorUserId === currentUserId; return <article className="phase8-card" key={item.id}><div className="phase8-card-head"><div><b>{item.title}</b><small>@{item.contributorUsername} · {label(item.category)} · {item.contributionDate}</small></div><span className={`phase8-pill phase8-${String(item.status).toLowerCase()}`}>{label(item.status)}</span></div><p>{item.description}</p>{item.reviewComment && <p className="phase8-muted">Review: {item.reviewComment}</p>}{item.disputeReason && <p className="phase8-warning">Dispute: {item.disputeReason}</p>}<div className="phase8-actions">{((owner && item.contributorUserId !== currentUserId) || (!owner && item.contributorUserId === team?.ownerUserId)) && ['SUBMITTED', 'DISPUTED'].includes(item.status) && <><button type="button" disabled={busy === item.id} onClick={() => review(item, 'ACKNOWLEDGED')}>Acknowledge</button><button type="button" disabled={busy === item.id} onClick={() => review(item, 'REJECTED')}>Reject</button></>}{mine && item.status === 'SUBMITTED' && <button type="button" disabled={busy === item.id} onClick={() => editContribution(item)}>Edit</button>}{mine && ['ACKNOWLEDGED', 'REJECTED'].includes(item.status) && <button type="button" disabled={busy === item.id} onClick={() => dispute(item)}>Dispute</button>}<button type="button" className="rgp-button rgp-button-quiet rgp-button-small" disabled={busy === `history-${item.id}`} onClick={() => toggleHistory(item)}>History</button></div>{history[item.id] && <ol className="phase8-history">{history[item.id].map((event) => <li key={event.id}><b>{label(event.eventType)}</b><span>@{event.actorUsername || 'user'} · {event.detail || `${label(event.fromStatus)} → ${label(event.toStatus)}`}</span></li>)}</ol>}</article>; })}</div> : <div className="rgp-inline-empty"><b>No contributions recorded</b><p>Team members can record substantive contributions and link evidence.</p></div>}
    {data.totalPages > 1 && <div className="phase8-pagination"><button disabled={page <= 0} onClick={() => setPage((v) => v - 1)}>Previous</button><span>{page + 1} / {data.totalPages}</span><button disabled={page + 1 >= data.totalPages} onClick={() => setPage((v) => v + 1)}>Next</button></div>}
  </section>;
}
