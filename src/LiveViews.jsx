import React, { useEffect, useState } from 'react';
import { researchGateApi as api } from './api.js';

const LISTS = [
  ['fieldsOfInterest', 'Research interests'],
  ['workingAreas', 'Working areas'],
  ['skills', 'Skills'],
  ['researchGoals', 'Research goals'],
  ['researchMethods', 'Methods'],
  ['researchTools', 'Tools'],
];
const LINKS = [
  ['phone', 'Phone', 'tel'],
  ['github', 'GitHub URL', 'url'],
  ['linkedin', 'LinkedIn URL', 'url'],
  ['portfolio', 'Portfolio URL', 'url'],
];
const COLORS = ['#94a3b8', '#60a5fa', '#fbbf24', '#2dd4bf', '#fb7185', '#f97316'];
const nice = (value) => String(value || '').replace(/_/g, ' ').toLowerCase();

const profileStrength = (profile, info, photo) => {
  const values = [photo, profile?.biography, ...LISTS.map(([key]) => profile?.[key]?.length), info?.phone, info?.github];
  return Math.round(values.filter(Boolean).length / values.length * 100);
};

export function ProfileEditor({ profile, info, setInfo, photo, email, affiliations = [], availability, onSaved, navigate, notify }) {
  const buildForm = () => ({
    displayName: profile?.displayName || '',
    biography: profile?.biography || '',
    ...Object.fromEntries(LISTS.map(([key]) => [key, (profile?.[key] || []).join('\n')])),
    ...Object.fromEntries(LINKS.map(([key]) => [key, info?.[key] || ''])),
  });
  const [form, setForm] = useState(buildForm);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => setForm(buildForm()), [profile, JSON.stringify(info)]);
  const bind = (key) => ({
    value: form[key],
    onChange: (event) => setForm((current) => ({ ...current, [key]: event.target.value })),
  });

  const save = async (event) => {
    event.preventDefault();
    setError('');
    const lists = Object.fromEntries(LISTS.map(([key]) => [
      key,
      [...new Set(form[key].split('\n').map((item) => item.trim()).filter(Boolean))],
    ]));
    const invalid = LISTS.find(([key]) => lists[key].length > 20 || lists[key].some((item) => item.length > 120));
    if (invalid) {
      setError(`${invalid[1]}: up to 20 lines, 120 characters each.`);
      return;
    }

    setBusy(true);
    try {
      const body = {
        displayName: form.displayName.trim(),
        biography: form.biography.trim(),
        avatarUrl: profile?.avatarUrl || '',
        ...lists,
      };
      const saved = profile ? await api.updateMyProfile(body) : await api.createMyProfile(body);
      onSaved?.(saved);
      setInfo({ ...info, ...Object.fromEntries(LINKS.map(([key]) => [key, form[key].trim()])) });
      notify('Profile saved.');
    } catch (err) {
      setError(err?.message || 'Profile was not saved.');
    } finally {
      setBusy(false);
    }
  };

  const verified = affiliations.some((item) => item.current && item.verificationStatus === 'VERIFIED');
  const percent = profileStrength(profile, info, photo);
  return (
    <form className="pe" onSubmit={save}>
      <div className="pe-strength"><span>Profile strength {percent}%</span><div><i style={{ width: `${percent}%` }} /></div></div>
      <fieldset>
        <legend>Basics</legend>
        <label>Display name<input required maxLength={120} {...bind('displayName')} /></label>
        <label>Email (read only)<input readOnly value={email || ''} /></label>
        <label className="wide">Biography<textarea rows="4" maxLength={2000} {...bind('biography')} /></label>
      </fieldset>
      <fieldset>
        <legend>Research (one item per line)</legend>
        {LISTS.map(([key, label]) => <label key={key}>{label}<textarea rows="3" {...bind(key)} /></label>)}
      </fieldset>
      <fieldset>
        <legend>Contact and links</legend>
        {LINKS.map(([key, label, type]) => <label key={key}>{label}<input type={type} maxLength={key === 'phone' ? 30 : 300} {...bind(key)} /></label>)}
      </fieldset>
      <fieldset>
        <legend>Affiliation and availability</legend>
        <p className="wide">{verified ? 'DIU affiliation verified' : 'Affiliation not verified'}. {availability?.slots?.length || 0} availability slots.</p>
        <button type="button" onClick={() => navigate('profile')}>Edit affiliation and availability</button>
      </fieldset>
      {error && <p role="alert">{error}</p>}
      <div className="pe-save">
        <button disabled={busy}>{busy ? 'Saving…' : 'Save profile'}</button>
        <button type="button" onClick={() => setForm(buildForm())}>Discard changes</button>
      </div>
    </form>
  );
}

const timeAgo = (date) => {
  const timestamp = new Date(date).getTime();
  if (!Number.isFinite(timestamp)) return '';
  const minutes = Math.max(0, Math.round((Date.now() - timestamp) / 60000));
  return minutes < 60 ? `${minutes}m ago` : minutes < 1440 ? `${Math.round(minutes / 60)}h ago` : `${Math.round(minutes / 1440)}d ago`;
};

const Card = ({ title, tag, action, onAction, className = '', children }) => (
  <section className={`d-card ${className}`}>
    <header><h3>{title}</h3>{tag != null && <span>{tag}</span>}{action && <button type="button" onClick={onAction}>{action}</button>}</header>
    {children}
  </section>
);
const Bars = ({ values }) => {
  const max = Math.max(1, ...values);
  return <span className="d-mini">{values.map((value, index) => <i key={index} style={{ height: `${12 + value / max * 88}%`, background: COLORS[(index + 1) % COLORS.length] }} />)}</span>;
};
function Ring({ parts, label, size = 180 }) {
  const total = parts.reduce((sum, part) => sum + part[1], 0);
  let offset = 0;
  return (
    <svg width={size} height={size} viewBox="0 0 42 42" role="img" aria-label={parts.map((part) => `${part[0]} ${part[1]}`).join(', ') || 'No data'}>
      <circle cx="21" cy="21" r="15.9" fill="none" stroke="var(--line)" strokeWidth="6" />
      {total > 0 && parts.map(([name, count], index) => {
        const length = count / total * 100;
        const start = offset;
        offset += length;
        const visible = Math.max(length - 1, 0.5);
        return <circle key={name} cx="21" cy="21" r="15.9" fill="none" stroke={COLORS[index % COLORS.length]} strokeWidth="6" strokeDasharray={`${visible} ${100 - visible}`} strokeDashoffset={25 - start} />;
      })}
      <text x="21" y="23.5" textAnchor="middle" fill="var(--text)" fontSize="7" fontWeight="700">{label}</text>
    </svg>
  );
}

export function LiveDashboard({ name, userId, navigate }) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let cancelled = false;
    const load = async () => {
      try {
        const [own, shared, notifications] = await Promise.all([
          api.getMyResearchProjects({ size: 50 }),
          api.getSharedResearchProjects({ size: 50 }),
          api.getNotifications({ size: 20 }),
        ]);
        const projects = [...(own?.content || []), ...(shared?.content || [])];
        const openProjects = projects.filter((project) => ['DRAFT', 'ACTIVE', 'ON_HOLD'].includes(project.status)).slice(0, 10);
        const taskResults = await Promise.allSettled(openProjects.map((project) => api.getProjectTasks(project.id, { size: 50 })));
        const tasks = taskResults.flatMap((result, index) => {
          if (result.status !== 'fulfilled') return [];
          const payload = result.value;
          const rows = Array.isArray(payload) ? payload : payload?.content || [];
          return rows.map((task) => ({ ...task, project: openProjects[index] }));
        });
        if (!cancelled) {
          setData({
            projects,
            openProjects,
            tasks,
            sharedCount: shared?.content?.length || 0,
            notifications: notifications?.content || [],
            partial: taskResults.some((result) => result.status === 'rejected'),
          });
          setError('');
        }
      } catch (err) {
        if (!cancelled) setError(err?.message || 'Could not load the dashboard.');
      }
    };
    load();
    const timer = window.setInterval(load, 30000);
    return () => { cancelled = true; window.clearInterval(timer); };
  }, [attempt]);

  if (!data) return <div className="d"><h1>Dashboard</h1><p role={error ? 'alert' : 'status'}>{error || 'Loading your live data…'}</p>{error && <button type="button" onClick={() => setAttempt((value) => value + 1)}>Try again</button>}</div>;

  const { projects, openProjects, tasks, notifications } = data;
  const isClosed = (task) => ['DONE', 'COMPLETED', 'CANCELLED'].includes(task.status);
  const projectStatuses = ['DRAFT', 'ACTIVE', 'ON_HOLD', 'COMPLETED', 'CANCELLED'].map((status) => projects.filter((project) => project.status === status).length);
  const taskStatuses = Object.entries(tasks.reduce((counts, task) => ({ ...counts, [task.status]: (counts[task.status] || 0) + 1 }), {}));
  const activityByDay = [6, 5, 4, 3, 2, 1, 0].map((daysAgo) => {
    const day = new Date(); day.setHours(0, 0, 0, 0); day.setDate(day.getDate() - daysAgo);
    return notifications.filter((item) => { const created = new Date(item.createdAt); return Number.isFinite(created.getTime()) && created.toDateString() === day.toDateString(); }).length;
  });
  const mine = tasks.filter((task) => String(task.assigneeUserId) === String(userId) && !isClosed(task));
  const deadlines = tasks.filter((task) => task.dueDate && !isClosed(task)).sort((a, b) => String(a.dueDate).localeCompare(String(b.dueDate))).slice(0, 5);
  const stats = [
    ['Assigned to you', mine.length, 'projects', <Bars values={[mine.length, Math.max(0, tasks.length - mine.length)]} />],
    ['Open tasks', tasks.filter((task) => !isClosed(task)).length, 'projects', <Bars values={taskStatuses.map((item) => item[1])} />],
    ['Activity this week', activityByDay.reduce((sum, count) => sum + count, 0), 'notifications', <Bars values={activityByDay} />],
    ['Active projects', projectStatuses[1], 'projects', <Ring size={54} label="" parts={[['Active', projectStatuses[1]], ['Other', projects.length - projectStatuses[1]]].filter((item) => item[1])} />],
    ['Shared with you', data.sharedCount, 'projects', <Bars values={projectStatuses} />],
  ];

  return (
    <div className="d">
      <div className="d-head"><div><h1>Dashboard</h1><p>Welcome back, {name}</p></div><button type="button" onClick={() => navigate('discover')}>Find a collaborator</button><button type="button" className="d-main" onClick={() => navigate('opportunities')}>Post an opportunity</button></div>
      {data.partial && <p role="status">Some project tasks could not be loaded.</p>}
      <div className="d-stats">{stats.map(([label, value, destination, visual], index) => <button type="button" className="d-card" key={label} style={{ borderTopColor: COLORS[index + 1] }} onClick={() => navigate(destination)}><small>{label}</small><span><b>{value}</b>{visual}</span></button>)}</div>
      <div className="d-grid">
        <Card title="Projects" tag={projects.length}><div className="d-cols">{['Plan', 'Active', 'Hold', 'Done', 'Cancel'].map((label, index) => <div key={label}><b>{projectStatuses[index]}</b><span><i style={{ height: `${Math.max(4, projectStatuses[index] / Math.max(1, ...projectStatuses) * 100)}%`, background: COLORS[index] }} /></span><small>{label}</small></div>)}</div></Card>
        <Card title="Tasks" tag={tasks.length}><div className="d-center"><Ring parts={taskStatuses} label={tasks.length} /></div><div className="d-legend">{taskStatuses.map(([status, count], index) => <span key={status}><i style={{ background: COLORS[index % COLORS.length] }} />{nice(status)} {count}</span>)}</div></Card>
        <Card title="Ongoing projects" tag={openProjects.length} action="View all" onAction={() => navigate('projects')}>
          {openProjects.slice(0, 5).map((project) => { const rows = tasks.filter((task) => task.project.id === project.id); const done = rows.filter((task) => ['DONE', 'COMPLETED'].includes(task.status)).length; return <button type="button" className="d-row" key={project.id} onClick={() => navigate('projects')}><span><b>{project.title}</b><small>{nice(project.status)}, {done}/{rows.length} tasks done</small><em><i style={{ width: `${rows.length ? done / rows.length * 100 : 0}%` }} /></em></span></button>; })}
          {!openProjects.length && <p>No ongoing projects yet.</p>}
        </Card>
        <Card title="Upcoming deadlines" tag={deadlines.length}>{deadlines.map((task) => <div className="d-row" key={task.id}><span><b>{task.title}</b><small>{task.project.title}</small></span><time>{task.dueDate}</time></div>)}{!deadlines.length && <p>No dated open tasks.</p>}</Card>
        <Card title="Activity" tag={<><i className="d-dot" />Live</>} action="History" onAction={() => navigate('notifications')} className="d-wide">
          {notifications.slice(0, 7).map((item) => <div className="d-row" key={item.id}><i className="d-who">{(item.actorUsername || 'R')[0].toUpperCase()}</i><span><b>{item.title}</b><small>{item.body}</small></span><time>{timeAgo(item.createdAt)}</time></div>)}
          {!notifications.length && <p>No activity yet.</p>}
        </Card>
      </div>
    </div>
  );
}
