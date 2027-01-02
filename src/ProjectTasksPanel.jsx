import React, { useCallback, useEffect, useMemo, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import { researchGateApi as api } from './api.js';
import ProjectAvatar from './ProjectAvatar.jsx';

const TASK_STATUSES = ['TODO', 'IN_PROGRESS', 'BLOCKED', 'IN_REVIEW', 'CHANGES_REQUESTED', 'COMPLETED', 'CANCELLED'];
const manualNextStatuses = (task, owner) => {
  const allowed = { TODO: ['IN_PROGRESS', 'BLOCKED'], IN_PROGRESS: ['TODO', 'BLOCKED'], BLOCKED: ['TODO', 'IN_PROGRESS'], CHANGES_REQUESTED: ['IN_PROGRESS', 'BLOCKED'] };
  const options = [...(allowed[task.status] || [])];
  if (owner && !['COMPLETED', 'CANCELLED'].includes(task.status)) options.push('CANCELLED');
  if (owner && ['IN_PROGRESS', 'BLOCKED', 'CHANGES_REQUESTED'].includes(task.status) && !options.includes('TODO')) options.push('TODO');
  return [...new Set(options)];
};
const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
const EMPTY_FORM = { title: '', description: '', requirements: '', deliverables: '', assigneeUserId: '', priority: 'MEDIUM', startDate: '', dueDate: '', responsibilityId: '', milestoneId: '' };
const label = (value) => String(value || '').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());

export default function ProjectTasksPanel({ projectId, projectStatus, currentUserId, language = 'en', onOpenTask }) {
  const bn = language === 'bn';
  const [team, setTeam] = useState(null);
  const [tasks, setTasks] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 });
  const [statusFilter, setStatusFilter] = useState('');
  const [priorityFilter, setPriorityFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [formOpen, setFormOpen] = useState(false);
  const [editingTask, setEditingTask] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [history, setHistory] = useState({});
  const [historyBusy, setHistoryBusy] = useState('');
  const owner = Boolean(team?.ownerUserId && currentUserId && team.ownerUserId === currentUserId);
  const writable = ['DRAFT', 'ACTIVE'].includes(projectStatus);
  const assignees = useMemo(() => [
    ...(team?.ownerUserId ? [{ userId: team.ownerUserId, username: team.ownerUsername, displayName: team.ownerDisplayName, avatarUrl: team.ownerAvatarUrl, status: 'OWNER' }] : []),
    ...(team?.members || []).filter((member) => member.status === 'ACTIVE'),
  ], [team]);

  const load = useCallback(async (silent = false) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const [teamResult, taskResult] = await Promise.all([
        api.getProjectTeam(projectId),
        api.getProjectTasks(projectId, { status: statusFilter || undefined, priority: priorityFilter || undefined, page, size: 20 }),
      ]);
      setTeam(teamResult);
      setTasks(taskResult || { content: [], page: 0, totalPages: 0, totalElements: 0 });
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Task load করা যায়নি।' : 'Tasks could not be loaded.'));
    } finally { if (!silent) setLoading(false); }
  }, [projectId, statusFilter, priorityFilter, page, bn]);
  useEffect(() => { load(); }, [load]);

  const createTask = async (event) => {
    event.preventDefault();
    setBusy('create'); setError(''); setNotice('');
    try {
      if (editingTask) {
        await api.updateProjectTask(projectId, editingTask.id, {
          title: form.title.trim(), description: form.description.trim() || null, requirements: form.requirements.trim(), deliverables: form.deliverables.trim(),
          priority: form.priority, startDate: form.startDate || null, dueDate: form.dueDate || null,
          expectedVersion: editingTask.version,
        });
      } else {
        await api.createProjectTask(projectId, {
          title: form.title.trim(), description: form.description.trim() || null, requirements: form.requirements.trim() || null, deliverables: form.deliverables.trim() || null,
          assigneeUserId: form.assigneeUserId, priority: form.priority,
          startDate: form.startDate || null, dueDate: form.dueDate || null,
          responsibilityId: form.responsibilityId || null, milestoneId: form.milestoneId || null,
        });
      }
      setForm(EMPTY_FORM); setEditingTask(null); setFormOpen(false); setNotice(editingTask ? 'Task updated.' : (bn ? 'Task তৈরি হয়েছে।' : 'Task created.')); await load(true);
    } catch (requestError) { setError(requestError?.message || 'Could not save this task.'); }
    finally { setBusy(''); }
  };

  const beginEdit = (task) => {
    setEditingTask(task);
    setForm({ title: task.title || '', description: task.description || '', requirements: task.requirements || '', deliverables: task.deliverables || '', assigneeUserId: task.assigneeUserId || '', priority: task.priority || 'MEDIUM', startDate: task.startDate || '', dueDate: task.dueDate || '', responsibilityId: task.responsibilityId || '', milestoneId: task.milestoneId || '' });
    setFormOpen(true); setError(''); setNotice('');
  };

  const changeStatus = async (task, status) => {
    let blockedReason = null;
    if (status === 'BLOCKED') {
      blockedReason = window.prompt(bn ? 'Blocked হওয়ার কারণ লিখুন' : 'Describe why this task is blocked.');
      if (blockedReason === null) return;
      if (!blockedReason.trim()) { setError(bn ? 'Blocked reason প্রয়োজন।' : 'A blocked reason is required.'); return; }
    }
    setBusy(task.id); setError(''); setNotice('');
    try {
      await api.updateProjectTaskStatus(projectId, task.id, { status, blockedReason, expectedVersion: task.version });
      setNotice(`${label(task.title)} · ${label(status)}`); await load(true);
    } catch (requestError) { setError(requestError?.message || 'Could not update task status.'); }
    finally { setBusy(''); }
  };

  const reassign = async (task, assigneeUserId) => {
    if (!assigneeUserId || assigneeUserId === task.assigneeUserId) return;
    setBusy(task.id); setError('');
    try { await api.reassignProjectTask(projectId, task.id, { assigneeUserId, expectedVersion: task.version }); await load(true); }
    catch (requestError) { setError(requestError?.message || 'Could not reassign task.'); }
    finally { setBusy(''); }
  };

  const toggleHistory = async (task) => {
    if (history[task.id]) { setHistory((current) => ({ ...current, [task.id]: null })); return; }
    setHistoryBusy(task.id);
    try { const result = await api.getProjectTaskHistory(projectId, task.id); setHistory((current) => ({ ...current, [task.id]: result || [] })); }
    catch (requestError) { setError(requestError?.message || 'Could not load task history.'); }
    finally { setHistoryBusy(''); }
  };

  return <section className="rgp-detail-section phase8-module" aria-labelledby={`tasks-${projectId}`}>
    <div className="rgp-section-title"><div><h3 id={`tasks-${projectId}`}>{bn ? 'Task Tracking' : 'Task tracking'}</h3><small>{tasks.totalElements || 0} {bn ? 'টি task' : 'tasks'} · {bn ? 'assignment, progress ও history' : 'Assignments, progress and event history'}</small></div>{owner && writable && <button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => { setEditingTask(null); setForm({ ...EMPTY_FORM, assigneeUserId: assignees[0]?.userId || '' }); setFormOpen((value) => !value); }}>{formOpen ? (bn ? 'বন্ধ' : 'Close') : (bn ? 'Task যোগ করুন' : 'Add task')}</button>}</div>
    {error && <div className="rgp-alert rgp-alert-error" role="alert">{error}</div>}{notice && <div className="rgp-alert rgp-alert-success" role="status">{notice}</div>}
    <div className="phase8-toolbar"><label><span>{bn ? 'Status' : 'Status'}</span><select value={statusFilter} onChange={(event) => { setStatusFilter(event.target.value); setPage(0); }}><option value="">All statuses</option>{TASK_STATUSES.map((value) => <option key={value} value={value}>{label(value)}</option>)}</select></label><label><span>{bn ? 'Priority' : 'Priority'}</span><select value={priorityFilter} onChange={(event) => { setPriorityFilter(event.target.value); setPage(0); }}><option value="">All priorities</option>{PRIORITIES.map((value) => <option key={value} value={value}>{label(value)}</option>)}</select></label></div>
    {formOpen && <form className="phase8-form" onSubmit={createTask}><label>Task title<input required minLength={3} maxLength={180} value={form.title} onChange={(event) => setForm({ ...form, title: event.target.value })}/></label><label>Description<textarea maxLength={4000} rows={2} value={form.description} onChange={(event) => setForm({ ...form, description: event.target.value })}/></label><label>Requirements<textarea maxLength={10000} rows={3} value={form.requirements} onChange={(event) => setForm({ ...form, requirements: event.target.value })} placeholder="What needs to be done and what constraints apply?"/></label><label>Expected deliverables<textarea maxLength={5000} rows={3} value={form.deliverables} onChange={(event) => setForm({ ...form, deliverables: event.target.value })} placeholder="What should the assignee submit?"/></label><div className="phase8-grid"><label>Assignee<select required value={form.assigneeUserId} onChange={(event) => setForm({ ...form, assigneeUserId: event.target.value })}><option value="">Select a team member</option>{assignees.map((person) => <option key={person.userId} value={person.userId}>@{person.username}</option>)}</select></label><label>Priority<select value={form.priority} onChange={(event) => setForm({ ...form, priority: event.target.value })}>{PRIORITIES.map((value) => <option key={value} value={value}>{label(value)}</option>)}</select></label><label>Start date<input type="date" value={form.startDate} onChange={(event) => setForm({ ...form, startDate: event.target.value })}/></label><label>Due date<input type="date" value={form.dueDate} onChange={(event) => setForm({ ...form, dueDate: event.target.value })}/></label></div><div className="phase8-actions"><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setFormOpen(false)}>Cancel</button><button type="submit" className="rgp-button rgp-button-primary" disabled={busy === 'create' || (!editingTask && !form.assigneeUserId)}>{busy === 'create' ? 'Saving…' : editingTask ? 'Save changes' : 'Create task'}</button></div></form>}
    {loading ? <Skeleton variant="list" rows={2} label={bn ? 'Task লোড হচ্ছে…' : 'Loading tasks…'}/> : tasks.content?.length ? <div className="phase8-list">{tasks.content.map((task) => <article className="phase8-card" key={task.id}><div className="phase8-card-head"><div className="phase8-task-person"><ProjectAvatar src={task.assigneeAvatarUrl} name={task.assigneeDisplayName} username={task.assigneeUsername} size="md"/><div><b>{task.title}</b><small>{task.assigneeDisplayName || task.assigneeUsername || 'Unassigned'} · {label(task.priority)} priority</small></div></div><span className={`phase8-pill phase8-${String(task.status).toLowerCase()}`}>{label(task.status)}</span></div>{task.description && <p>{task.description}</p>}{task.requirements && <p><b>Requirements:</b> {task.requirements}</p>}{task.deliverables && <p><b>Deliverables:</b> {task.deliverables}</p>}<small>{task.startDate || 'No start'} → {task.dueDate || 'No due date'} {task.overdue ? ' · Overdue' : ''}</small>{task.blockedReason && <p className="phase8-warning">Blocked: {task.blockedReason}</p>}
      <div className="phase8-actions">{manualNextStatuses(task, owner).length > 0 && <select aria-label="Update task status" value={task.status} disabled={busy === task.id} onChange={(event) => changeStatus(task, event.target.value)}><option value={task.status}>{label(task.status)}</option>{manualNextStatuses(task, owner).map((value) => <option key={value} value={value}>{label(value)}</option>)}</select>}<button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => onOpenTask?.(task.id)}>{bn ? 'বিস্তারিত খুলুন' : 'Open details'}</button>{owner && <><select aria-label="Reassign task" value={task.assigneeUserId} disabled={busy === task.id || task.status === 'IN_REVIEW'} onChange={(event) => reassign(task, event.target.value)}>{assignees.map((person) => <option key={person.userId} value={person.userId}>@{person.username}</option>)}</select><button type="button" disabled={busy === task.id || task.status === 'IN_REVIEW'} onClick={() => beginEdit(task)}>Edit</button></>}<button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => toggleHistory(task)} disabled={historyBusy === task.id}>{historyBusy === task.id ? '…' : history[task.id] ? 'Hide history' : 'History'}</button></div>
      {history[task.id] && <ol className="phase8-history">{history[task.id].map((event) => <li key={event.id}><b>{label(event.eventType)}</b><span>{event.actorUsername ? `@${event.actorUsername}` : 'User'} · {event.detail || `${label(event.fromStatus)} → ${label(event.toStatus)}`}</span></li>)}</ol>}
    </article>)}</div> : <div className="rgp-inline-empty"><b>{bn ? 'এখনো কোনো task নেই' : 'No tasks yet'}</b><p>{bn ? 'Team-এর কাজগুলো track করতে task তৈরি করুন।' : 'Create tasks to track work assigned to project members.'}</p></div>}
    {tasks.totalPages > 1 && <div className="phase8-pagination"><button disabled={page <= 0} onClick={() => setPage((value) => value - 1)}>Previous</button><span>{page + 1} / {tasks.totalPages}</span><button disabled={page + 1 >= tasks.totalPages} onClick={() => setPage((value) => value + 1)}>Next</button></div>}
  </section>;
}
