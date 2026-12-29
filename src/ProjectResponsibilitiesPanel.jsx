import React, { useCallback, useEffect, useMemo, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import { researchGateApi as api } from './api.js';
import './phase8-responsibilities.css';

const CATEGORIES = [
  'LITERATURE_REVIEW', 'METHODOLOGY', 'DATA_COLLECTION', 'EXPERIMENTATION',
  'SOFTWARE_DEVELOPMENT', 'ANALYSIS', 'WRITING', 'PRESENTATION',
  'PROJECT_COORDINATION', 'OTHER',
];
const STATUSES = ['ASSIGNED', 'ACCEPTED', 'DECLINED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'];
const TERMINAL = new Set(['COMPLETED', 'CANCELLED']);
const WRITABLE_PROJECTS = new Set(['DRAFT', 'ACTIVE']);
const EMPTY_FORM = {
  title: '', description: '', category: 'DATA_COLLECTION', assigneeUserId: '', startDate: '', dueDate: '',
};

const CATEGORY_LABELS = {
  LITERATURE_REVIEW: 'Literature review', METHODOLOGY: 'Methodology', DATA_COLLECTION: 'Data collection',
  EXPERIMENTATION: 'Experimentation', SOFTWARE_DEVELOPMENT: 'Software development', ANALYSIS: 'Analysis',
  WRITING: 'Writing', PRESENTATION: 'Presentation', PROJECT_COORDINATION: 'Project coordination', OTHER: 'Other',
};
const STATUS_LABELS = {
  ASSIGNED: 'Assigned', ACCEPTED: 'Accepted', DECLINED: 'Declined', IN_PROGRESS: 'In progress',
  COMPLETED: 'Completed', CANCELLED: 'Cancelled',
};

function displayDate(value) {
  if (!value) return '—';
  const date = new Date(`${value}T12:00:00Z`);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeZone: 'Asia/Dhaka' }).format(date);
}

function displayDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '—' : new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Dhaka' }).format(date);
}

function eventLabel(event) {
  return String(event?.eventType || 'UPDATED').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
}

export default function ProjectResponsibilitiesPanel({ projectId, projectStatus, currentUserId, language = 'en' }) {
  const bn = language === 'bn';
  const [team, setTeam] = useState(null);
  const [pageData, setPageData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 });
  const [statusFilter, setStatusFilter] = useState('');
  const [assigneeFilter, setAssigneeFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');
  const [notice, setNotice] = useState('');
  const [busyId, setBusyId] = useState('');
  const [editorOpen, setEditorOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [history, setHistory] = useState({});
  const [historyBusy, setHistoryBusy] = useState('');

  const isOwner = Boolean(team?.ownerUserId && currentUserId && team.ownerUserId === currentUserId);
  const writable = WRITABLE_PROJECTS.has(projectStatus);
  const activeMembers = useMemo(() => (team?.members || []).filter((member) => member.status === 'ACTIVE'), [team]);
  const assigneeOptions = useMemo(() => [
    ...(team?.ownerUserId ? [{ userId: team.ownerUserId, username: team.ownerUsername, displayName: team.ownerDisplayName || team.ownerUsername, status: 'OWNER' }] : []),
    ...activeMembers.map((member) => ({ userId: member.userId, username: member.username, displayName: member.displayName || member.username, status: member.status })),
  ], [team, activeMembers]);

  const loadData = useCallback(async (silent = false) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const [teamResult, responsibilitiesResult] = await Promise.all([
        api.getProjectTeam(projectId),
        api.getProjectResponsibilities(projectId, {
          status: statusFilter || undefined,
          assigneeId: assigneeFilter || undefined,
          page,
          size: 20,
        }),
      ]);
      setTeam(teamResult);
      setPageData(responsibilitiesResult || { content: [], page: 0, totalPages: 0, totalElements: 0 });
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Responsibility লোড করা যায়নি।' : 'Responsibilities could not be loaded.'));
    } finally {
      if (!silent) setLoading(false);
    }
  }, [projectId, statusFilter, assigneeFilter, page, bn]);

  useEffect(() => { loadData(); }, [loadData]);

  const beginCreate = () => {
    setEditing(null);
    setForm({ ...EMPTY_FORM, assigneeUserId: activeMembers[0]?.userId || team?.ownerUserId || '' });
    setEditorOpen(true);
    setActionError('');
    setNotice('');
  };

  const beginEdit = (item) => {
    setEditing(item);
    setForm({
      title: item.title || '', description: item.description || '', category: item.category || 'OTHER',
      assigneeUserId: item.assigneeUserId || '', startDate: item.startDate || '', dueDate: item.dueDate || '',
    });
    setEditorOpen(true);
    setActionError('');
    setNotice('');
  };

  const updateForm = (key, value) => setForm((current) => ({ ...current, [key]: value }));

  const saveResponsibility = async (event) => {
    event.preventDefault();
    const title = form.title.trim();
    const description = form.description.trim();
    if (title.length < 3 || title.length > 180) {
      setActionError(bn ? 'Title ৩–১৮০ অক্ষরের হতে হবে।' : 'Title must contain between 3 and 180 characters.');
      return;
    }
    if (description.length > 3000 || !form.assigneeUserId) {
      setActionError(bn ? 'Description অথবা assignee যাচাই করুন।' : 'Check the description and select an assignee.');
      return;
    }
    if (form.startDate && form.dueDate && form.dueDate < form.startDate) {
      setActionError(bn ? 'Due date, start date-এর আগে হতে পারবে না।' : 'Due date cannot be earlier than the start date.');
      return;
    }

    const payload = {
      title,
      description: description || null,
      category: form.category,
      startDate: form.startDate || null,
      dueDate: form.dueDate || null,
    };
    const actionKey = editing?.id || 'create';
    setBusyId(actionKey);
    setActionError('');
    setNotice('');
    try {
      if (editing) {
        const updated = await api.updateProjectResponsibility(projectId, editing.id, {
          ...payload,
          expectedVersion: editing.version,
        });
        if (form.assigneeUserId !== editing.assigneeUserId) {
          await api.reassignProjectResponsibility(projectId, editing.id, {
            assigneeUserId: form.assigneeUserId,
            expectedVersion: updated.version,
          });
        }
        setNotice(bn ? 'Responsibility আপডেট হয়েছে।' : 'Responsibility updated successfully.');
      } else {
        await api.createProjectResponsibility(projectId, { ...payload, assigneeUserId: form.assigneeUserId });
        setNotice(bn ? 'নতুন Responsibility তৈরি হয়েছে।' : 'Responsibility created successfully.');
      }
      setEditorOpen(false);
      setEditing(null);
      await loadData(true);
    } catch (requestError) {
      setActionError(requestError?.message || (bn ? 'পরিবর্তন সংরক্ষণ করা যায়নি।' : 'The change could not be saved.'));
      if (requestError?.status === 409) {
        await loadData(true);
        setEditorOpen(false);
        setEditing(null);
      }
    } finally {
      setBusyId('');
    }
  };

  const runAction = async (item, key, successMessage, action) => {
    setBusyId(`${item.id}:${key}`);
    setActionError('');
    setNotice('');
    try {
      await action();
      setNotice(successMessage);
      await loadData(true);
    } catch (requestError) {
      setActionError(requestError?.message || (bn ? 'Action সম্পন্ন হয়নি।' : 'The action could not be completed.'));
      if (requestError?.status === 409) await loadData(true);
    } finally {
      setBusyId('');
    }
  };

  const decide = (item, decision) => runAction(
    item,
    decision,
    decision === 'ACCEPTED' ? (bn ? 'Responsibility গ্রহণ করেছেন।' : 'Responsibility accepted.') : (bn ? 'Responsibility প্রত্যাখ্যান করেছেন।' : 'Responsibility declined.'),
    () => api.decideProjectResponsibility(projectId, item.id, { decision, comment: null }),
  );

  const changeStatus = (item, status) => runAction(
    item,
    status,
    status === 'IN_PROGRESS' ? (bn ? 'কাজ শুরু হয়েছে।' : 'Progress started.') : (bn ? 'Responsibility সম্পন্ন হয়েছে।' : 'Responsibility completed.'),
    () => api.updateProjectResponsibilityStatus(projectId, item.id, { status, expectedVersion: item.version, comment: null }),
  );

  const cancelResponsibility = (item) => {
    const confirmed = window.confirm(bn
      ? `“${item.title}” বাতিল করবেন? এর সঙ্গে যুক্ত open Tasks-ও বাতিল হবে।`
      : `Cancel “${item.title}”? Any open Tasks linked to it will also be cancelled.`);
    if (!confirmed) return;
    runAction(item, 'CANCEL', bn ? 'Responsibility বাতিল হয়েছে।' : 'Responsibility cancelled.', () => api.cancelProjectResponsibility(projectId, item.id));
  };

  const toggleHistory = async (item) => {
    if (history[item.id]) {
      setHistory((current) => ({ ...current, [item.id]: null }));
      return;
    }
    setHistoryBusy(item.id);
    setActionError('');
    try {
      const result = await api.getProjectResponsibilityHistory(projectId, item.id);
      setHistory((current) => ({ ...current, [item.id]: Array.isArray(result) ? result : [] }));
    } catch (requestError) {
      setActionError(requestError?.message || (bn ? 'History লোড করা যায়নি।' : 'Responsibility history could not be loaded.'));
    } finally {
      setHistoryBusy('');
    }
  };

  const responsibilities = Array.isArray(pageData?.content) ? pageData.content : [];
  const totalPages = Math.max(Number(pageData?.totalPages || 0), 1);

  return (
    <section className="rgp-detail-section rgp-phase82-responsibilities" aria-labelledby="rgp-phase82-title">
      <div className="rgp-section-title rgp-phase82-heading">
        <div>
          <h3 id="rgp-phase82-title">{bn ? 'Responsibilities' : 'Responsibilities'}</h3>
          <small>{bn ? 'প্রজেক্টের দায়িত্ব নির্ধারণ, গ্রহণ এবং অগ্রগতি ট্র্যাক করুন।' : 'Assign ownership, record acceptance and track responsibility progress.'}</small>
        </div>
        <div className="rgp-phase82-heading-actions">
          <span className="rgp-recruitment-count">{pageData?.totalElements ?? responsibilities.length}</span>
          {isOwner && <button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={beginCreate} disabled={!writable || loading || Boolean(busyId)}>{bn ? '+ দায়িত্ব দিন' : '+ Add responsibility'}</button>}
        </div>
      </div>

      {!writable && <p className="rgp-phase82-note">{bn ? 'Project DRAFT বা ACTIVE হলে Responsibility-তে পরিবর্তন করা যাবে।' : 'Responsibilities can only be changed while the Project is DRAFT or ACTIVE.'}</p>}
      {error && <div className="rgp-alert rgp-alert-error" role="alert">{error}<button type="button" onClick={() => loadData()}>{bn ? 'আবার চেষ্টা' : 'Retry'}</button></div>}
      {actionError && <div className="rgp-alert rgp-alert-error" role="alert">{actionError}</div>}
      {notice && <div className="rgp-phase82-success" role="status">{notice}</div>}

      {editorOpen && (
        <form className="rgp-phase82-editor" onSubmit={saveResponsibility}>
          <div className="rgp-phase82-editor-head">
            <b>{editing ? (bn ? 'Responsibility সম্পাদনা' : 'Edit responsibility') : (bn ? 'নতুন Responsibility' : 'New responsibility')}</b>
            <button type="button" className="rgp-icon-button" onClick={() => { setEditorOpen(false); setEditing(null); }} disabled={Boolean(busyId)} aria-label="Close">×</button>
          </div>
          <label className="rgp-field"><span>{bn ? 'Title' : 'Title'} *</span><input value={form.title} onChange={(event) => updateForm('title', event.target.value)} minLength={3} maxLength={180} required placeholder="e.g. Bangla speech dataset collection"/></label>
          <label className="rgp-field"><span>{bn ? 'Description' : 'Description'}</span><textarea value={form.description} onChange={(event) => updateForm('description', event.target.value)} maxLength={3000} rows={3} placeholder={bn ? 'দায়িত্বের বিস্তারিত লিখুন' : 'Describe the expected work and outcome'}/></label>
          <div className="rgp-phase82-form-grid">
            <label className="rgp-field"><span>{bn ? 'Category' : 'Category'} *</span><select value={form.category} onChange={(event) => updateForm('category', event.target.value)} required>{CATEGORIES.map((category) => <option value={category} key={category}>{CATEGORY_LABELS[category]}</option>)}</select></label>
            <label className="rgp-field"><span>{bn ? 'Assignee' : 'Assignee'} *</span><select value={form.assigneeUserId} onChange={(event) => updateForm('assigneeUserId', event.target.value)} required><option value="">{bn ? 'গবেষক নির্বাচন করুন' : 'Select a researcher'}</option>{assigneeOptions.map((person) => <option value={person.userId} key={person.userId}>{person.displayName} (@{person.username}){person.status === 'OWNER' ? ' · Owner' : ''}</option>)}</select></label>
          </div>
          <div className="rgp-phase82-form-grid">
            <label className="rgp-field"><span>{bn ? 'Start date' : 'Start date'}</span><input type="date" value={form.startDate} onChange={(event) => updateForm('startDate', event.target.value)}/></label>
            <label className="rgp-field"><span>{bn ? 'Due date' : 'Due date'}</span><input type="date" value={form.dueDate} min={form.startDate || undefined} onChange={(event) => updateForm('dueDate', event.target.value)}/></label>
          </div>
          <div className="rgp-phase82-editor-actions"><button type="button" className="rgp-button rgp-button-quiet" onClick={() => { setEditorOpen(false); setEditing(null); }} disabled={Boolean(busyId)}>{bn ? 'Cancel' : 'Cancel'}</button><button type="submit" className="rgp-button rgp-button-primary" disabled={Boolean(busyId) || !writable}>{busyId ? (bn ? 'Saving…' : 'Saving…') : (bn ? 'Save responsibility' : 'Save responsibility')}</button></div>
        </form>
      )}

      <div className="rgp-phase82-filters">
        <label><span>{bn ? 'Status' : 'Status'}</span><select value={statusFilter} onChange={(event) => { setStatusFilter(event.target.value); setPage(0); }}><option value="">{bn ? 'সব status' : 'All statuses'}</option>{STATUSES.map((status) => <option key={status} value={status}>{STATUS_LABELS[status]}</option>)}</select></label>
        <label><span>{bn ? 'Assignee' : 'Assignee'}</span><select value={assigneeFilter} onChange={(event) => { setAssigneeFilter(event.target.value); setPage(0); }}><option value="">{bn ? 'সব সদস্য' : 'All assignees'}</option>{assigneeOptions.map((person) => <option key={person.userId} value={person.userId}>{person.displayName}</option>)}</select></label>
        <button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => loadData()} disabled={loading}>{bn ? 'Refresh' : 'Refresh'}</button>
      </div>

      {loading ? <Skeleton variant="list" rows={2} label={bn ? 'Responsibilities লোড হচ্ছে…' : 'Loading responsibilities…'}/> : responsibilities.length ? (
        <div className="rgp-phase82-list">
          {responsibilities.map((item) => {
            const isAssignee = Boolean(currentUserId && item.assigneeUserId === currentUserId);
            const canDecide = writable && isAssignee && item.status === 'ASSIGNED';
            const canProgress = writable && (isOwner || isAssignee) && ['ACCEPTED', 'IN_PROGRESS'].includes(item.status);
            const canEdit = writable && isOwner && !TERMINAL.has(item.status);
            const canCancel = writable && isOwner && !TERMINAL.has(item.status);
            const busy = busyId.startsWith(`${item.id}:`) || busyId === item.id;
            return (
              <article className="rgp-phase82-card" key={item.id}>
                <div className="rgp-phase82-card-main">
                  <div className="rgp-phase82-card-title"><h4>{item.title}</h4><span className={`rgp-phase82-status rgp-phase82-status-${String(item.status).toLowerCase().replaceAll('_', '-')}`}>{STATUS_LABELS[item.status] || item.status}</span></div>
                  <div className="rgp-phase82-meta"><span>{CATEGORY_LABELS[item.category] || item.category}</span><i/> <span>@{item.assigneeUsername || assigneeOptions.find((person) => person.userId === item.assigneeUserId)?.username || 'researcher'}</span></div>
                  {item.description && <p className="rgp-phase82-description">{item.description}</p>}
                  <div className="rgp-phase82-dates"><span>{bn ? 'Start' : 'Start'}: {displayDate(item.startDate)}</span><span>{bn ? 'Due' : 'Due'}: {displayDate(item.dueDate)}</span><span>v{item.version}</span></div>
                </div>
                <div className="rgp-phase82-card-actions">
                  {canDecide && <><button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => decide(item, 'ACCEPTED')} disabled={busy}>{bn ? 'Accept' : 'Accept'}</button><button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => decide(item, 'DECLINED')} disabled={busy}>{bn ? 'Decline' : 'Decline'}</button></>}
                  {canProgress && item.status === 'ACCEPTED' && <button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => changeStatus(item, 'IN_PROGRESS')} disabled={busy}>{bn ? 'Start progress' : 'Start progress'}</button>}
                  {canProgress && item.status === 'IN_PROGRESS' && <button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => changeStatus(item, 'COMPLETED')} disabled={busy}>{bn ? 'Complete' : 'Complete'}</button>}
                  {canEdit && <button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => beginEdit(item)} disabled={busy}>{bn ? 'Edit / reassign' : 'Edit / reassign'}</button>}
                  {canCancel && <button type="button" className="rgp-button rgp-button-quiet rgp-button-small rgp-phase82-danger" onClick={() => cancelResponsibility(item)} disabled={busy}>{bn ? 'Cancel' : 'Cancel'}</button>}
                  <button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => toggleHistory(item)} disabled={historyBusy === item.id}>{historyBusy === item.id ? (bn ? 'Loading…' : 'Loading…') : history[item.id] ? (bn ? 'Hide history' : 'Hide history') : (bn ? 'History' : 'History')}</button>
                </div>
                {history[item.id] && <div className="rgp-phase82-history"><b>{bn ? 'Activity history' : 'Activity history'}</b>{history[item.id].length ? history[item.id].map((event) => <div className="rgp-phase82-event" key={event.id}><span className="rgp-phase82-event-dot"/><div><b>{eventLabel(event)}</b><small>{event.actorUsername ? `@${event.actorUsername}` : 'Researcher'} · {displayDateTime(event.createdAt)}</small>{event.fromStatus && event.toStatus && <small>{STATUS_LABELS[event.fromStatus] || event.fromStatus} → {STATUS_LABELS[event.toStatus] || event.toStatus}</small>}{event.detail && <p>{event.detail}</p>}</div></div>) : <p className="rgp-phase82-muted">{bn ? 'কোনো event পাওয়া যায়নি।' : 'No activity events found.'}</p>}</div>}
                {busy && <span className="rgp-phase82-card-busy">{bn ? 'Updating…' : 'Updating…'}</span>}
              </article>
            );
          })}
        </div>
      ) : <div className="rgp-phase82-empty"><b>{bn ? 'এখনো কোনো Responsibility নেই' : 'No responsibilities yet'}</b><p>{isOwner ? (bn ? 'Team member-কে কাজ দিতে Add responsibility ব্যবহার করুন।' : 'Use Add responsibility to assign work to yourself or an active team member.') : (bn ? 'Project owner দায়িত্ব নির্ধারণ করলে এখানে দেখা যাবে।' : 'Responsibilities assigned by the project owner will appear here.')}</p></div>}

      {totalPages > 1 && <nav className="rgp-pagination rgp-phase82-pagination" aria-label="Responsibility pages"><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page <= 0 || loading}>{bn ? 'আগের' : 'Previous'}</button><span>{bn ? 'পৃষ্ঠা' : 'Page'} <b>{page + 1}</b> / <b>{totalPages}</b></span><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setPage((current) => Math.min(totalPages - 1, current + 1))} disabled={page + 1 >= totalPages || loading}>{bn ? 'পরের' : 'Next'}</button></nav>}
    </section>
  );
}
