import React, { useEffect, useRef, useState } from 'react';
import { researchGateApi as api } from './api.js';
import { createPortal } from 'react-dom';
import { ProfileEditor } from './LiveViews.jsx';
import './account-hub.css';

export function useStored(key, initial) {
  const read = () => { try { return JSON.parse(localStorage.getItem(key)) ?? initial; } catch { return initial; } };
  const [state, setState] = useState(() => ({ key, value: read() }));
  const value = state.key === key ? state.value : read();
  const save = (next) => { try { localStorage.setItem(key, JSON.stringify(next)); } catch { return false; } setState({ key, value: next }); return true; };
  return [value, save];
}

export function useAccountSync(live, id, values, apply, notify) {
  const [ready, setReady] = useState('');
  const json = JSON.stringify(values);
  useEffect(() => {
    setReady(''); if (!live) return undefined;
    let off = false;
    api.getAccountSettings().then((r) => { if (off) return; if (r.saved) apply(r.settings); setReady(id); }).catch(() => !off && notify('Could not load your account settings.'));
    return () => { off = true; };
  }, [live, id]);
  useEffect(() => {
    if (!live || ready !== id) return undefined;
    const timer = setTimeout(() => api.saveAccountSettings(JSON.parse(json)).catch((e) => notify(e?.message || 'Settings were not saved.')), 500);
    return () => clearTimeout(timer);
  }, [json, ready]);
}

// name pair, accent, background tint
const PALETTES = [['Liquid Glass','Liquid Glass Light','#5b5b63'],['Silver Grey','Silver Grey Light','#b4b8c0'],['Zinc Obsidian','Zinc Clean','#71717a'],['Slate Midnight','Slate Mist','#64748b',217],['Ocean Depths','Clear Sky','#2563eb',222],['Violet Dusk','Violet Mist','#7c3aed'],['Rose Noir','Rose Garden','#e11d48'],['Golden Hour','Sunrise','#d97706',30],['Cyber Teal','Arctic Breeze','#0891b2',215],['Ruby Night','Crimson Sun','#dc2626'],['Ember Glow','Tangerine','#ea580c',25],['Forest Night','Meadow','#16a34a'],['Indigo Deep','Indigo Air','#4f46e5',235],['Magenta Pulse','Orchid','#c026d3'],['Lime Circuit','Lime Fresh','#4d7c0f'],['Sky Abyss','Sky Day','#0284c7',205],['Mocha','Latte','#92602f',25]];
const DEFAULT = 1;
const colors = ([, , accent, hue], mode) => {
  const tone = (l) => hue === undefined ? `hsl(240 5% ${l}%)` : `hsl(${hue} 30% ${l}%)`;
  const dark = mode === 'dark';
  return { accent, bg: tone(dark ? 7 : 96), surface: tone(dark ? 12 : 100), surface2: tone(dark ? 16 : 93), line: tone(dark ? 22 : 87), text: dark ? '#f4f4f5' : '#18181b', muted: dark ? '#a1a1aa' : '#5f5f68' };
};

export function usePalette(theme) {
  const [index, setIndex] = useStored('rc-palette', DEFAULT);
  useEffect(() => {
    let tag = document.getElementById('rc-palette');
    if (!tag) { tag = document.createElement('style'); tag.id = 'rc-palette'; document.head.appendChild(tag); }
    if (index === DEFAULT || !PALETTES[index]) { tag.textContent = ''; return; }
    const c = colors(PALETTES[index], theme);
    const vars = { bg: c.bg, surface: c.surface, 'surface-2': c.surface2, line: c.line, text: c.text, muted: c.muted, brand: c.accent, 'brand-strong': c.accent, accent: c.accent, 'brand-soft': c.accent + '26', 'brand-tint': c.accent + '18' };
    const css = Object.entries(vars).map(([k, v]) => `--${k}:${v}!important`).join(';');
    const r = ':root:root:root:root:root';
    tag.textContent = `${r} .app-root .sidebar,${r} .app-root .app-topbar,${r} .app-root .panel{background:var(--surface)!important;border-color:var(--line)!important}${r} body,${r} .app-root,${r} .app-root .app-main,${r} .app-root .page-content{background:var(--bg)!important}:root:root:root,:root:root:root .app-root{${css}}`;
  }, [index, theme]);
  return [index, setIndex];
}

export function ThemeModal({ theme, setTheme, index, setIndex, onClose }) {
  const [filter, setFilter] = useState('all');
  useEffect(() => { const esc = (e) => e.key === 'Escape' && onClose(); window.addEventListener('keydown', esc); return () => window.removeEventListener('keydown', esc); }, [onClose]);
  const cards = PALETTES.flatMap((p, i) => [{ p, i, mode: 'dark', name: p[0] }, { p, i, mode: 'light', name: p[1] }]).filter((x) => filter === 'all' || x.mode === filter);
  return createPortal(<div className="ah-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
    <section className="ah-modal" role="dialog" aria-modal="true" aria-label="Themes and colours">
      <header><h2>Themes &amp; Colours</h2><button onClick={onClose} aria-label="Close">✕</button></header>
      <div className="ah-tabs">{['all', 'dark', 'light'].map((f) => <button key={f} className={filter === f ? 'on' : ''} onClick={() => setFilter(f)}>{f[0].toUpperCase() + f.slice(1)}</button>)}<span>{cards.length} themes</span></div>
      <div className="ah-grid">{cards.map(({ p, i, mode, name }) => { const c = colors(p, mode); return <button key={name} className={`ah-theme ${index === i && theme === mode ? 'on' : ''}`} aria-pressed={index === i && theme === mode} onClick={() => { setIndex(i); setTheme(mode); }}>
        <span className="ah-preview" style={{ background: c.bg }}><i style={{ background: c.surface2 }}><b style={{ background: c.accent }} /></i><em style={{ background: c.line }} /><u style={{ background: c.accent }} /></span>
        <span>{name}{i === DEFAULT && mode === 'dark' ? ' (Default)' : ''}</span></button>; })}</div>
    </section>
  </div>, document.body);
}

export function Photo({ user }) {
  return <span className="ah-photo">{user.photo ? <img src={user.photo} alt="" /> : user.initials}</span>;
}

export function ProfileMenu({ user, email, theme, setTheme, navigate, openThemes, onSignOut, Icon }) {
  const [open, setOpen] = useState(false);
  const box = useRef(null);
  useEffect(() => {
    const close = (e) => { if (e.type === 'keydown' ? e.key === 'Escape' : !box.current?.contains(e.target)) setOpen(false); };
    document.addEventListener('mousedown', close); document.addEventListener('keydown', close);
    return () => { document.removeEventListener('mousedown', close); document.removeEventListener('keydown', close); };
  }, []);
  const go = (fn) => () => { setOpen(false); fn(); };
  const full = () => (document.fullscreenElement ? document.exitFullscreen() : document.documentElement.requestFullscreen?.());
  return <div className="ah-menu-wrap" ref={box}>
    <button className="nav-icon-control" onClick={full} aria-label="Toggle fullscreen">⛶</button>
    <button className="ah-trigger" onClick={() => setOpen(!open)} aria-expanded={open} aria-label="Open profile menu"><Photo user={user} /></button>
    {open && <div className="ah-menu">
      <div className="ah-me"><Photo user={user} /><b>{user.name}</b><small>{email}</small><mark>{user.role}</mark></div>
      <button onClick={go(() => navigate('dashboard'))}><i><Icon name="home" size={19} /></i>Dashboard</button>
      <button onClick={go(() => navigate('accounts'))}><i><Icon name="user" size={19} /></i>Accounts</button>
      <button onClick={go(() => navigate('accounts', 'report'))}><i><Icon name="help" size={19} /></i>Report an issue</button>
      <label><i><Icon name="moon" size={19} /></i>Dark theme<input type="checkbox" role="switch" checked={theme === 'dark'} onChange={(e) => setTheme(e.target.checked ? 'dark' : 'light')} /></label>
      <button onClick={go(openThemes)}><i><Icon name="sliders" size={19} /></i>Themes &amp; Colours</button>
      <button className="ah-out" onClick={go(onSignOut)}><i><Icon name="logout" size={19} /></i>Sign out</button>
    </div>}
  </div>;
}

function PasswordReset({ email: initial, notify, onDone }) {
  const [f, set] = useState({ email: initial, otp: '', password: '', token: '', step: 0, busy: false, error: '' });
  const field = (k, label, type = 'text') => <label>{label}<input type={type} required value={f[k]} minLength={k === 'password' ? 8 : undefined} onChange={(e) => set({ ...f, [k]: e.target.value })} /></label>;
  const submit = async (e) => {
    e.preventDefault(); set({ ...f, busy: true, error: '' });
    try {
      if (f.step === 0) { await api.requestPasswordResetOtp(f.email); set({ ...f, step: 1, error: '' }); }
      else if (f.step === 1) { const r = await api.verifyPasswordResetOtp(f.email, f.otp); if (r.outcome !== 'VERIFIED' || !r.passwordResetToken) throw new Error('Invalid or expired code.'); set({ ...f, step: 2, token: r.passwordResetToken, error: '' }); }
      else { await api.completePasswordReset(f.token, f.password); notify('Password changed.'); onDone(); }
    } catch (err) { set({ ...f, busy: false, error: err?.message || 'Request failed. Try again.' }); }
  };
  return <form onSubmit={submit}>{f.step === 0 && field('email', 'Account email', 'email')}{f.step === 1 && field('otp', 'Code sent to your email')}{f.step === 2 && field('password', 'New password', 'password')}{f.error && <p role="alert">{f.error}</p>}<button disabled={f.busy}>{['Send code', 'Verify code', 'Change password'][f.step]}</button></form>;
}

export function AccountsPage({ profileData = {}, user, email, id, live, section, setSection, theme, lang, setLang, compactMode, setCompactMode, info, setInfo, sidebarCollapsed, setSidebarCollapsed, photo, setPhoto, openThemes, navigate, notify }) {
  const [draft, setDraft] = useState({ ...info, issue: '' });
  useEffect(() => setDraft((d) => ({ ...info, issue: d.issue })), [JSON.stringify(info)]);
  const upload = (e) => {
    const file = e.target.files?.[0]; e.target.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/') || file.size > 5e6) return notify('Choose an image under 5 MB.');
    const url = URL.createObjectURL(file), img = new Image();
    img.onload = () => { const c = document.createElement('canvas'), s = Math.min(img.width, img.height); c.width = c.height = 256; c.getContext('2d').drawImage(img, (img.width - s) / 2, (img.height - s) / 2, s, s, 0, 0, 256, 256); URL.revokeObjectURL(url); notify(setPhoto(c.toDataURL('image/jpeg', 0.85)) ? 'Photo updated.' : 'Browser storage is full.'); };
    img.onerror = () => { URL.revokeObjectURL(url); notify('That image could not be read.'); };
    img.src = url;
  };
  const inputs = (...list) => <form onSubmit={(e) => { e.preventDefault(); const { issue, ...next } = draft; setInfo(next); notify(live ? 'Saved.' : 'Saved in this browser.'); }}>{list.map(([k, label, type]) => <label key={k}>{label}<input type={type || 'text'} value={draft[k]} onChange={(e) => setDraft({ ...draft, [k]: e.target.value })} /></label>)}<button>Save</button></form>;
  const check = (label, value, change) => <label className="ah-check">{label}<input type="checkbox" checked={value} onChange={(e) => change(e.target.checked)} /></label>;
  const overview = live ? <ProfileEditor {...profileData} info={info} setInfo={setInfo} photo={user.photo} email={email} navigate={navigate} notify={notify} /> : null;
  const groups = [
    ['Profile & identity', [
      ['profile', 'Profile', `${user.name}, ${user.role}`, <div className="ah-upload"><Photo user={user} /><label className="ah-file">Upload photo<input type="file" accept="image/*" onChange={upload} /></label>{photo && <button onClick={() => setPhoto('')}>Remove</button>}<small>{live ? 'Saved to your account.' : 'Demo mode: saved in this browser.'}</small>{overview}</div>],
      ['contact', 'Contact & social links', info.phone || 'No phone set', inputs(['phone', 'Phone', 'tel'], ['github', 'GitHub URL', 'url'], ['linkedin', 'LinkedIn URL', 'url'])],
      ['skills', 'Skills & portfolio', info.skills || 'No skills added', inputs(['skills', 'Skills (comma separated)'], ['portfolio', 'Portfolio URL', 'url'])]]],
    ['Appearance', [
      ['theme', 'Theme & mode', theme === 'dark' ? 'Dark' : 'Light', <button onClick={openThemes}>Choose theme</button>],
      ['layout', 'Layout & sidebar', sidebarCollapsed ? 'Collapsed' : 'Full', <>{check('Collapse sidebar', sidebarCollapsed, setSidebarCollapsed)}{check('Compact interface', compactMode, setCompactMode)}</>],
      ['alerts', 'Notifications', 'Inbox', <button onClick={() => navigate('notifications')}>Open inbox</button>],
      ['language', 'Language', lang === 'bn' ? 'বাংলা' : 'English', <select value={lang} onChange={(e) => setLang(e.target.value)}><option value="en">English</option><option value="bn">বাংলা</option></select>]]],
    ['Security & sign-in', [
      ['devices', 'Devices & sessions', 'This browser', <p>{navigator.userAgent}<br />Listing other sessions needs a backend endpoint.</p>],
      ['email', 'Account email', email || 'Not signed in', <p>{email || 'Sign in to see your email.'} Changing it needs backend support.</p>],
      ['passkeys', 'Passkeys', 'Not available yet', <p>Passkey sign-in needs WebAuthn support on the server.</p>],
      ['password', 'Password & security', 'Change with an email code', live ? <PasswordReset email={email} notify={notify} onDone={() => setSection('')} /> : <p>Sign in with a real account to change the password.</p>]]],
    ['Support', [['report', 'Report an issue', 'Tell us what broke', <form onSubmit={async (e) => { e.preventDefault(); if (!live) return notify('Sign in to send a report.'); try { await api.reportIssue(draft.issue); setDraft({ ...draft, issue: '' }); notify('Report sent.'); } catch (err) { notify(err?.message || 'Report was not sent.'); } }}><label>What went wrong?<textarea required maxLength={2000} rows="4" value={draft.issue} onChange={(e) => setDraft({ ...draft, issue: e.target.value })} /></label><button>Send report</button></form>]]]];
  const current = groups.flatMap(([, rows]) => rows).find(([key]) => key === section);
  if (current) return <div className="ah-page"><button className="ah-back" onClick={() => setSection('')}>‹ Accounts</button><h1>{current[1]}</h1><div className="ah-row ah-body">{current[3]}</div></div>;
  return <div className="ah-page"><h1>Accounts</h1>{groups.map(([title, rows]) => <section key={title}><h3>{title}</h3>{rows.map(([key, label, sub]) => <div className="ah-row" key={key}><button onClick={() => { setSection(key); window.scrollTo(0, 0); }}><b>{label}</b><small>{sub}</small><span>›</span></button></div>)}</section>)}</div>;
}
