import React, { useEffect, useState } from 'react';
import { researchGateApi as api } from './api.js';
import './workspace-deck.css';

const TABS = [['overview', 'Overview', 'সারসংক্ষেপ'], ['tasks', 'Tasks', 'টাস্ক'], ['team', 'Team', 'টিম'], ['docs', 'Docs', 'ডকস'], ['milestones', 'Milestones', 'মাইলস্টোন']];
const label = (v) => String(v || '').replace('_', ' ').toLowerCase();

export default function WorkspaceDeck({ projectId, milestones, tab, onTab, language }) {
  const bn = language === 'bn';
  const t = (en, b) => (bn ? b : en);
  const [tasks, setTasks] = useState(null);
  const [failed, setFailed] = useState(false);
  const [open, setOpen] = useState(null);

  // Reloads on return to Overview so edits made in the Tasks tab show up.
  useEffect(() => {
    if (tab !== 'overview') return undefined;
    let live = true;
    (async () => {
      try {
        const all = [];
        let page = 0, total = 1;
        while (page < total && page < 10) {
          const r = await api.getProjectTasks(projectId, { page, size: 20 });
          all.push(...(r?.content || []));
          total = r?.totalPages || 0;
          page += 1;
        }
        if (live) { setTasks(all); setFailed(false); }
      } catch { if (live) setFailed(true); }
    })();
    return () => { live = false; };
  }, [projectId, tab]);

  const list = (tasks || []).filter((x) => x.status !== 'CANCELLED');
  const today = new Date().toLocaleDateString('en-CA');
  const late = (x) => x.status !== 'COMPLETED' && x.dueDate && x.dueDate.slice(0, 10) < today;
  const done = list.filter((x) => x.status === 'COMPLETED').length;
  const overdue = list.filter(late).length;
  const pct = list.length ? Math.round((done / list.length) * 100) : 0;
  const msDone = milestones.filter((m) => m.status === 'COMPLETED').length;
  const share = (n, of) => (of ? (n / of) * 100 : 0);

  const stats = [
    [t('Open tasks', 'খোলা টাস্ক'), list.length - done, share(list.length - done, list.length), 'tasks'],
    [t('Completed', 'সম্পন্ন'), done, pct, 'tasks'],
    [t('Overdue', 'সময় পেরিয়েছে'), overdue, share(overdue, list.length), 'tasks'],
    [t('Milestones', 'মাইলস্টোন'), `${msDone}/${milestones.length}`, share(msDone, milestones.length), 'milestones'],
  ];
  const index = TABS.findIndex(([key]) => key === tab);

  return (
    <>
      <nav className="wd-tabs" style={{ '--i': index }} aria-label="Workspace sections">
        {TABS.map(([key, en, b]) => <button type="button" key={key} aria-current={tab === key ? 'page' : undefined} onClick={() => onTab(key)}>{t(en, b)}</button>)}
        <i aria-hidden="true" />
      </nav>
      {tab === 'overview' && <div className="wd-over">
        <div className="wd-stats">
          {stats.map(([name, value, fill, to], n) => <button type="button" key={name} className={n === 2 && overdue ? 'wd-late' : ''} onClick={() => onTab(to)}>
            <span>{name}</span><b>{tasks || n === 3 ? value : '–'}</b>
            <em><i style={{ width: `${fill}%` }} /></em>
          </button>)}
        </div>
        <section className="wd-card">
          <header><h3>{t('Task timeline', 'টাস্ক টাইমলাইন')}</h3><span className="wd-ring" style={{ '--p': pct }}><svg viewBox="0 0 36 36"><circle cx="18" cy="18" r="15.9" /><circle cx="18" cy="18" r="15.9" pathLength="100" /></svg>{pct}%</span></header>
          {failed && <p>{t('Tasks could not be loaded. Open the Tasks tab to retry.', 'টাস্ক লোড হয়নি। Tasks ট্যাবে আবার চেষ্টা করুন।')}</p>}
          {!failed && tasks && !list.length && <p>{t('No tasks yet.', 'এখনো কোনো টাস্ক নেই।')} <button type="button" onClick={() => onTab('tasks')}>{t('Add a task', 'টাস্ক যোগ করুন')}</button></p>}
          <ol>
            {[...list].sort((a, b) => String(a.dueDate || '9').localeCompare(String(b.dueDate || '9'))).slice(0, 6).map((x, n) => <li key={x.id} style={{ '--n': n }} data-s={x.status}>
              <button type="button" aria-expanded={open === x.id} onClick={() => setOpen(open === x.id ? null : x.id)}>
                <span>{x.title}</span><small>{label(x.priority)}</small><small>{label(x.status)}</small><small className={late(x) ? 'wd-due' : ''}>{x.dueDate?.slice(0, 10) || '—'}</small>
              </button>
              <div className={open === x.id ? 'wd-more on' : 'wd-more'}><p>{x.description || t('No description.', 'কোনো বিবরণ নেই।')}</p></div>
            </li>)}
          </ol>
        </section>
      </div>}
    </>
  );
}
