import React, { useEffect, useState } from 'react';
import { researchGateApi as api } from './api.js';
import './portfolio-view.css';

export default function PortfolioView({ user, profile, live, demoProjects = [], verified, notify, onEdit, onSettings, onOpenProjects }) {
  const [projects, setProjects] = useState(live ? null : demoProjects);
  useEffect(() => {
    if (!live) return undefined;
    let on = true;
    Promise.all([api.getMyResearchProjects({ size: 50 }), api.getSharedResearchProjects({ size: 50 })])
      .then((all) => on && setProjects(all.flatMap((r) => r?.content || [])))
      .catch(() => on && setProjects(false));
    return () => { on = false; };
  }, [live]);

  const list = (v) => (Array.isArray(v) ? v : []);
  const interests = list(profile?.fieldsOfInterest), skills = list(profile?.skills), tools = list(profile?.researchTools);
  const done = (projects || []).filter((p) => p.status === 'COMPLETED').length;
  const chips = (title, items) => <div className="pv-group"><h3>{title}</h3>{items.length
    ? <div className="pv-chips">{items.map((x) => <span key={x}>{x}</span>)}</div>
    : <p>Nothing added yet. <button type="button" className="pv-link" onClick={onEdit}>Add in profile</button></p>}</div>;

  return (
    <div className="pv">
      <section className="pv-hero">
        <span className="pv-avatar">{profile?.avatarUrl ? <img src={profile.avatarUrl} alt="" /> : user.initials}</span>
        <div>
          <h1>{profile?.displayName || user.name}</h1>
          <p>{user.role} · {user.dept}</p>
          <small className={verified ? 'ok' : ''}>{verified ? '✓ University affiliation verified' : 'Affiliation not verified'}</small>
          {profile?.biography && <p className="pv-bio">{profile.biography}</p>}
          <div className="pv-actions">
            <button type="button" className="main" onClick={onEdit}>Edit profile</button>
            <button type="button" onClick={onSettings}>Visibility</button>
            <button type="button" onClick={() => notify('Portfolio export is not available yet.')}>Export</button>
          </div>
        </div>
      </section>
      <div className="pv-stats">
        {[['Projects', projects ? projects.length : '–'], ['Completed', projects ? done : '–'], ['Skills', skills.length], ['Interests', interests.length]].map(([n, v]) => <div key={n}><b>{v}</b><span>{n}</span></div>)}
      </div>
      <div className="pv-grid">
        <section>{chips('Research interests', interests)}{chips('Skills', skills)}{chips('Tools', tools)}</section>
        <section>
          <h3>Projects</h3>
          {projects === null && <p>Loading…</p>}
          {projects === false && <p>Projects could not be loaded.</p>}
          {projects && !projects.length && <p>No projects yet.</p>}
          {(projects || []).map((p) => <button type="button" className="pv-project" key={p.id} onClick={onOpenProjects}>
            <b>{p.title}</b><span>{p.researchArea || p.topic}</span><small>{String(p.status || 'In progress').toLowerCase()}</small>
          </button>)}
        </section>
      </div>
    </div>
  );
}
