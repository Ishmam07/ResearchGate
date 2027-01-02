import React, { useCallback, useEffect, useState } from 'react';
import { researchGateApi as api } from './api.js';
import ProjectAvatar from './ProjectAvatar.jsx';
import './project-command-center.css';

const TABS = [['overview','Overview','সারাংশ'],['tasks','Tasks','টাস্ক'],['team','Team','টিম'],['responsibilities','Responsibilities','দায়িত্ব'],['contributions','Contributions','অবদান'],['agreement','Agreement','চুক্তি'], ["milestones", "Milestones", "মাইলস্টোন"]];
const done = (t) => t.status === 'COMPLETED';
const open = (t) => !done(t) && t.status !== 'CANCELLED';

export default function ProjectCommandCenter({ project, language = 'en', activeTab = 'overview', onJump, onOpenTask, children }) {
  const t = (en, bn) => (language === 'bn' ? bn : en);
  const [tasks, setTasks] = useState(null);
  const [error, setError] = useState('');
  const activeTabIndex = Math.max(0, TABS.findIndex(([key]) => key === activeTab));
  const [filter, setFilter] = useState('all');
  const [query, setQuery] = useState('');
  const [closed, setClosed] = useState({});

  const load = useCallback(async () => {
    setError('');
    try {
      let all = [], page = 0, pages = 1;
      while (page < pages && page < 10) {
        const r = await api.getProjectTasks(project.id, { page, size: 50 });
        all = all.concat(r?.content || r?.items || []);
        pages = r?.totalPages || 1; page += 1;
      }
      setTasks(all);
    } catch (e) { setError(e?.message || 'Could not load tasks.'); }
  }, [project.id]);
  useEffect(() => { setTasks(null); load(); }, [load]);

  const list = (tasks || []).filter((x) => x.status !== 'CANCELLED');
  const count = { all: list.length, open: list.filter(open).length, done: list.filter(done).length, overdue: list.filter((x) => x.overdue && open(x)).length };
  const percent = count.all ? Math.round((count.done / count.all) * 100) : 0;
  const match = (x) => (filter === 'all' || (filter === 'open' && open(x)) || (filter === 'done' && done(x)) || (filter === 'overdue' && x.overdue && open(x))) && x.title.toLowerCase().includes(query.toLowerCase());
  const milestones = [...(project.milestones || [])].sort((a, b) => a.displayOrder - b.displayOrder);
  const groups = [...milestones, { id: null, title: t('Not linked to a milestone', 'মাইলস্টোন ছাড়া') }]
    .map((m) => { const mine = list.filter((x) => (x.milestoneId || null) === m.id); return { ...m, mine, shown: mine.filter(match) }; })
    .filter((g) => g.shown.length || (filter === 'all' && !query && g.id));
  const next = list.filter((x) => open(x) && x.dueDate).sort((a, b) => a.dueDate.localeCompare(b.dueDate)).slice(0, 4);
  const go = (key) => { onJump?.(key); };
  const stats = [['open', t('Open', 'চলমান')], ['done', t('Completed', 'সম্পন্ন')], ['overdue', t('Overdue', 'সময় পেরিয়েছে')]];

  return (
    <section className="pcc" id="rgp-project-command-center" data-tab={activeTab}>
      <div className="pcc-nav-sticky">
      <nav className="pcc-tabs" style={{ '--i': activeTabIndex }} aria-label={t('Project workspace sections', 'প্রজেক্ট ওয়ার্কস্পেসের বিভাগ')}>
        {TABS.map(([key, en, bn], i) => <button key={key} type="button" aria-current={activeTab === key ? 'page' : undefined} onClick={() => go(key)}>{t(en, bn)}</button>)}
        <span aria-hidden="true" />
      </nav>
      </div>
      <div className="pcc-stats">
        {stats.map(([key, label]) => (
          <button key={key} type="button" className={`pcc-stat is-${key}`} aria-pressed={filter === key} onClick={() => setFilter(filter === key ? 'all' : key)}>
            <span>{label}</span><b>{tasks ? count[key] : '–'}</b>
            <i><i style={{ width: `${count.all ? (count[key] / count.all) * 100 : 0}%` }} /></i>
          </button>
        ))}
        <div className="pcc-stat pcc-ring" style={{ '--p': percent }}><span>{t('Progress', 'অগ্রগতি')}</span><b>{percent}%</b></div>
      </div>
      <div className="pcc-grid">
        <div className="pcc-panel">
          <header><h3>{t('Research trail', 'গবেষণার ধাপ')}</h3>
            <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder={t('Search tasks', 'টাস্ক খুঁজুন')} aria-label={t('Search tasks', 'টাস্ক খুঁজুন')} />
            <button type="button" onClick={load}>{t('Refresh', 'রিফ্রেশ')}</button></header>
          {error && <p role="alert">{error}</p>}
          {!tasks && !error && <p>{t('Loading tasks…', 'লোড হচ্ছে…')}</p>}
          {tasks && !groups.length && <p>{t('No tasks match. Clear the filter or add one under Tasks.', 'কোনো টাস্ক মেলেনি।')}</p>}
          <ol>
            {tasks && groups.map((g) => (
              <li key={g.id || 'none'} className={g.mine.length && g.mine.every(done) ? 'is-done' : ''}>
                <button type="button" className="pcc-mile" aria-expanded={!closed[g.id]} onClick={() => setClosed({ ...closed, [g.id]: !closed[g.id] })}>
                  <span>{g.title}</span><small>{g.mine.filter(done).length}/{g.mine.length}</small>
                </button>
                <div className="pcc-fold" data-closed={Boolean(closed[g.id])} inert={Boolean(closed[g.id])}><div>
                  {g.shown.map((x) => (
                    <div key={x.id}>
                      <button type="button" className="pcc-task" onClick={() => onOpenTask?.(x.id)} aria-label={`${t('Open task details', 'টাস্কের বিস্তারিত খুলুন')}: ${x.title}`}>
                        <span className="pcc-task-title">{x.title}<small>{x.description || x.requirements || t('Open task brief and progress', 'Task brief ও progress দেখুন')}</small></span>
                        <em data-s={x.status}>{x.status.replaceAll('_', ' ')}</em><em data-s={x.priority}>{x.priority}</em>
                        <small className={x.overdue && open(x) ? 'late' : ''}>{x.dueDate || '—'}</small>
                        <span className="pcc-assignee"><ProjectAvatar src={x.assigneeAvatarUrl} name={x.assigneeDisplayName} username={x.assigneeUsername} size="sm"/><small>{x.assigneeDisplayName || x.assigneeUsername || t('Unassigned', 'নির্ধারিত নয়')}</small></span>
                        <span className="pcc-open-arrow" aria-hidden="true">↗</span>
                      </button>
                    </div>
                  ))}
                </div></div>
              </li>
            ))}
          </ol>
        </div>
        <aside className="pcc-panel">
          <header><h3>{t('Due next', 'সামনের ডেডলাইন')}</h3></header>
          {next.map((x) => <button key={x.id} type="button" className="pcc-next" onClick={() => onOpenTask?.(x.id)}><small className={x.overdue ? 'late' : ''}>{x.dueDate}</small>{x.title}</button>)}
          {!next.length && <p>{t('No dated tasks yet.', 'তারিখসহ টাস্ক নেই।')}</p>}
          {project.researchGoal && <p className="pcc-goal">{project.researchGoal}</p>}
        </aside>
      </div>
      {children}
    </section>
  );
}
