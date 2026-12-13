import React, { useEffect, useRef, useState } from 'react';
import { researchGateApi as api } from './api.js';
import './admin-overview.css';
import './ui-controls.css';

const ACCOUNT_STATUS_ORDER = ['ACTIVE', 'DEACTIVATED', 'SUSPENDED', 'DELETED'];
const AFFILIATION_STATUS_ORDER = ['VERIFIED', 'PENDING', 'REJECTED', 'EXPIRED'];
const OPPORTUNITY_STATUS_ORDER = ['OPEN', 'DRAFT', 'PAUSED', 'FILLED', 'COMPLETED', 'CANCELLED', 'ARCHIVED'];

const ACCOUNT_STATUS_LABELS = {
  ACTIVE: 'Active',
  DEACTIVATED: 'Deactivated',
  SUSPENDED: 'Suspended',
  DELETED: 'Deleted',
};

const AFFILIATION_STATUS_LABELS = {
  VERIFIED: 'Verified',
  PENDING: 'Pending review',
  REJECTED: 'Rejected',
  EXPIRED: 'Expired',
};

const OPPORTUNITY_STATUS_LABELS = {
  OPEN: 'Open',
  DRAFT: 'Draft',
  PAUSED: 'Paused',
  FILLED: 'Filled',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
  ARCHIVED: 'Archived',
};

const ACCOUNT_COLORS = { ACTIVE: '#35b58c', DEACTIVATED: '#8a93a6', SUSPENDED: '#e2a94a', DELETED: '#e0657b' };

const AFFILIATION_COLORS = { VERIFIED: '#35b58c', PENDING: '#e2a94a', REJECTED: '#e0657b', EXPIRED: '#8a93a6' };

const OPPORTUNITY_COLORS = { OPEN: '#35b58c', DRAFT: '#8a93a6', PAUSED: '#e2a94a', FILLED: '#7480f0', COMPLETED: '#4ea8de', CANCELLED: '#e0657b', ARCHIVED: '#a98af0' };

/* Fires once when the element first scrolls into view, so counts and charts animate when they can be seen. */

/* ── Hooks & primitives ─────────────────────────────────────────────── */
function useInView(threshold = 0.25) {
  const ref = useRef(null);
  const [seen, setSeen] = useState(false);
  useEffect(() => {
    const el = ref.current;
    if (!el || seen) return undefined;
    if (typeof IntersectionObserver === 'undefined') { setSeen(true); return undefined; }
    const io = new IntersectionObserver(([entry]) => { if (entry.isIntersecting) { setSeen(true); io.disconnect(); } }, { threshold });
    io.observe(el);
    return () => io.disconnect();
  }, [seen, threshold]);
  return [ref, seen];
}

function spotlight(event) {
  const card = event.target.closest?.('.adm-card, .adm-action');
  if (!card) return;
  const box = card.getBoundingClientRect();
  card.style.setProperty('--sx', `${event.clientX - box.left}px`);
  card.style.setProperty('--sy', `${event.clientY - box.top}px`);
}

const easeOutExpo = (p) => (p >= 1 ? 1 : 1 - Math.pow(2, -10 * p));

function CountUp({ value, duration = 1700, suffix = '', className }) {
  const target = value === null || value === undefined ? null : Number(value);
  const [ref, seen] = useInView(0.2);
  const [display, setDisplay] = useState(0);
  const current = useRef(0);
  useEffect(() => {
    if (!seen || target === null || !Number.isFinite(target)) return undefined;
    if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) { current.current = target; setDisplay(target); return undefined; }
    const from = current.current;
    const started = performance.now();
    let frame = 0;
    const tick = (now) => {
      const p = Math.min(1, (now - started) / duration);
      current.current = from + ((target - from) * easeOutExpo(p));
      setDisplay(current.current);
      if (p < 1) frame = window.requestAnimationFrame(tick);
      else { current.current = target; setDisplay(target); }
    };
    frame = window.requestAnimationFrame(tick);
    return () => window.cancelAnimationFrame(frame);
  }, [seen, target, duration]);
  if (target === null || !Number.isFinite(target)) return <span ref={ref} className={className}>—</span>;
  return <span ref={ref} className={`adm-num ${className || ''}`.trim()}>{Math.round(display).toLocaleString('en-US')}{suffix}</span>;
}

const ICONS = {
  users: 'M16 19v-1.5a3.5 3.5 0 0 0-3.5-3.5h-5A3.5 3.5 0 0 0 4 17.5V19M10 11a3.2 3.2 0 1 0 0-6.4A3.2 3.2 0 0 0 10 11Zm9 8v-1.4a3.4 3.4 0 0 0-2.6-3.3M15.4 4.8a3.2 3.2 0 0 1 0 6.1',
  cap: 'M3 9l9-4.5L21 9l-9 4.5L3 9Zm4 2.6V16c0 1.2 2.2 2.5 5 2.5s5-1.3 5-2.5v-4.4M21 9v5',
  shield: 'M12 3l7 2.8v5.4c0 4.2-2.7 7.5-7 9.3-4.3-1.8-7-5.1-7-9.3V5.8L12 3Zm-3 8.5l2.2 2.2L15.5 9.5',
  layers: 'M12 3l9 4.5-9 4.5-9-4.5L12 3ZM3 12l9 4.5 9-4.5M3 16.5L12 21l9-4.5',
  check: 'M5 12.5l4.2 4.2L19 7',
  clock: 'M12 7v5l3 2m6-2a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z',
  refresh: 'M20 11a8 8 0 0 0-14.4-4.2L4 9M4 4v5h5M4 13a8 8 0 0 0 14.4 4.2L20 15M20 20v-5h-5',
  arrow: 'M5 12h14M13 6l6 6-6 6',
  info: 'M12 11v5M12 8h.01M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z',
  pulse: 'M3 12h4l2.5-6 4 12 2.5-6H21',
  key: 'M14.5 9.5a4 4 0 1 1-1.2-2.9L21 14.2V17h-3v-2h-2.2l-3.5-3.5',
};
function Ico({ name, size = 18 }) {
  return <svg viewBox="0 0 24 24" width={size} height={size} fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={ICONS[name]} /></svg>;
}
function Skel({ w = 80, h = 14, r = 8 }) { return <span className="adm-skel" style={{ width: w, height: h, borderRadius: r }} aria-hidden="true" />; }
function LiveChip() { return <span className="adm-chip adm-chip-live"><i />Live API</span>; }
function Note({ children }) {
  return <details className="adm-note"><summary><Ico name="info" size={14} />Data note</summary><p>{children}</p></details>;
}
function CardHead({ eyebrow, title, right }) {
  return <div className="adm-card-head"><div><span className="adm-eyebrow">{eyebrow}</span><h3>{title}</h3></div>{right}</div>;
}
function SectionHead({ eyebrow, title, desc, right }) {
  return <div className="adm-section-head"><div><span className="adm-eyebrow">{eyebrow}</span><h2>{title}</h2>{desc && <p>{desc}</p>}</div>{right}</div>;
}

/* ── KPI card ───────────────────────────────────────────────────────── */
function Kpi({ icon, label, value, foot, color, share, shareLabel, loading }) {
  const [ref, seen] = useInView(0.2);
  const pct = share === null || share === undefined ? null : Math.max(0, Math.min(100, share));
  return (
    <article ref={ref} className={`adm-card adm-kpi ${seen ? 'is-in' : ''}`} style={{ '--c': color, '--p': `${pct ?? 0}%` }} aria-busy={loading || undefined}>
      <div className="adm-kpi-top"><span className="adm-ico"><Ico name={icon} /></span><span className="adm-kpi-label">{label}</span></div>
      <div className="adm-kpi-value">{loading ? <Skel w={110} h={42} r={10} /> : <CountUp value={value} />}</div>
      <p className="adm-kpi-foot">{foot}</p>
      <div className="adm-kpi-share">{pct === null ? <span className="adm-bar adm-bar-empty"><i /></span> : <span className="adm-bar"><i /></span>}<b>{loading ? '' : pct === null ? 'Not a share metric' : shareLabel}</b></div>
    </article>
  );
}

/* ── Donut ──────────────────────────────────────────────────────────── */
function DonutCard({ title, eyebrow, total, segments, note, loading }) {
  const [ref, seen] = useInView(0.25);
  const [active, setActive] = useState(null);
  const R = 86;
  const C = 2 * Math.PI * R;
  const GAP = 5;
  const safe = Math.max(Number(total) || 0, 1);
  let cursor = 0;
  const arcs = segments.map((segment, i) => {
    const full = (Math.max(0, Number(segment.value) || 0) / safe) * C;
    const arc = { ...segment, i, off: cursor, len: Math.max(0, full - GAP) };
    cursor += full;
    return arc;
  });
  const focus = active === null ? null : segments[active];
  const hold = (i) => ({ onMouseEnter: () => setActive(i), onMouseLeave: () => setActive(null), onFocus: () => setActive(i), onBlur: () => setActive(null) });
  return (
    <section ref={ref} className={`adm-card adm-chart ${seen ? 'is-in' : ''}`} aria-busy={loading || undefined}>
      <CardHead eyebrow={eyebrow} title={title} right={<LiveChip />} />
      <div className="adm-donut-wrap">
        <div className={`adm-donut ${loading ? 'is-loading' : ''}`} data-active={active === null ? undefined : active} role="img" aria-label={`${title}: ${segments.map((s) => `${s.label} ${s.value}`).join(', ')}`}>
          <svg viewBox="0 0 240 240" aria-hidden="true">
            <g className="adm-donut-rot">
              <circle className="adm-donut-halo" cx="120" cy="120" r="109" />
              <circle className="adm-donut-inner" cx="120" cy="120" r="66" />
              <circle className="adm-donut-track" cx="120" cy="120" r={R} />
              {!loading && arcs.map((arc) => arc.len > 0 && (
                <circle key={arc.label} className={`adm-donut-seg ${active === arc.i ? 'is-active' : ''}`} cx="120" cy="120" r={R} stroke={arc.color}
                  strokeDashoffset={-arc.off} style={{ '--len': arc.len, '--circ': C, '--d': `${arc.i * 120}ms` }} {...hold(arc.i)} />
              ))}
            </g>
          </svg>
          <div className="adm-donut-center">
            <strong>{loading ? <Skel w={70} h={34} r={9} /> : <CountUp value={focus ? focus.value : total} duration={650} />}</strong>
            <small>{focus ? focus.label : 'Total records'}</small>
          </div>
        </div>
        <ul className="adm-legend">
          {segments.map((s, i) => {
            const pct = Math.round(((Number(s.value) || 0) / safe) * 100);
            return (
              <li key={s.label} className={active === i ? 'is-active' : ''} tabIndex={0} style={{ '--i': i, '--c': s.color }} {...hold(i)}>
                <i />
                <span>{s.label}</span>
                <b>{loading ? <Skel w={26} h={14} r={6} /> : <CountUp value={s.value} duration={1500} />}</b>
                <em>{loading ? '' : `${pct}%`}</em>
              </li>
            );
          })}
        </ul>
      </div>
      <Note>{note}</Note>
    </section>
  );
}

/* ── Line chart ─────────────────────────────────────────────────────── */
function smoothLinePath(points) {
  return points.reduce((path, p, i) => {
    if (i === 0) return `M ${p.x} ${p.y}`;
    const q = points[i - 1];
    const mx = (q.x + p.x) / 2;
    return `${path} C ${mx} ${q.y}, ${mx} ${p.y}, ${p.x} ${p.y}`;
  }, '');
}

function LineCard({ title, eyebrow, data, note, unit, loading }) {
  const [ref, seen] = useInView(0.25);
  const [hover, setHover] = useState(null);
  const W = 420, H = 290, L = 42, R = 16, T = 28, B = 44;
  const iw = W - L - R, ih = H - T - B;
  const max = Math.max(...data.map((d) => Number(d.value) || 0), 1);
  const top = Math.max(4, Math.ceil(max / 4) * 4);
  const pts = data.map((d, i) => ({ ...d, x: L + (data.length > 1 ? (i * iw) / (data.length - 1) : iw / 2), y: T + ih - ((Number(d.value) || 0) / top) * ih }));
  const line = smoothLinePath(pts);
  const area = pts.length ? `${line} L ${pts[pts.length - 1].x} ${T + ih} L ${pts[0].x} ${T + ih} Z` : '';
  const sum = data.reduce((s, d) => s + (Number(d.value) || 0), 0);
  const hp = hover === null ? null : pts[hover];
  const tw = 100, th = 52;
  const tx = hp ? Math.min(Math.max(hp.x - tw / 2, L - 8), W - R - tw + 8) : 0;
  const ty = hp ? Math.max(hp.y - th - 18, 2) : 0;
  const move = (e) => {
    const box = e.currentTarget.getBoundingClientRect();
    const x = ((e.clientX - box.left) / box.width) * W;
    let best = 0, dist = Infinity;
    pts.forEach((p, i) => { const d = Math.abs(p.x - x); if (d < dist) { dist = d; best = i; } });
    setHover(best);
  };
  return (
    <section ref={ref} className={`adm-card adm-chart adm-line ${seen ? 'is-in' : ''}`} aria-busy={loading || undefined}>
      <CardHead eyebrow={eyebrow} title={title} right={<LiveChip />} />
      <div className="adm-line-sum">
        <strong>{loading ? <Skel w={90} h={38} r={10} /> : <CountUp value={sum} />}</strong>
        <span>new registrations<br />in this period</span>
      </div>
      {loading ? <div className="adm-line-skel"><Skel w="100%" h={190} r={16} /></div> : (
        <svg className="adm-line-svg" viewBox={`0 0 ${W} ${H}`} role="img" aria-label={`${title}: ${data.map((d) => `${d.month} ${d.value}`).join(', ')}`} onPointerMove={move} onPointerLeave={() => setHover(null)}>
          <defs>
            <linearGradient id="adm-area" x1="0" x2="0" y1="0" y2="1"><stop offset="0%" style={{ stopColor: 'var(--adm-accent)', stopOpacity: 0.28 }} /><stop offset="100%" style={{ stopColor: 'var(--adm-accent)', stopOpacity: 0 }} /></linearGradient>
          </defs>
          {[0, 1, 2, 3, 4].map((k) => { const y = T + ih - (k * ih) / 4; return <g key={k}><line className="adm-grid" x1={L} x2={W - R} y1={y} y2={y} /><text className="adm-axis" x={L - 12} y={y + 4} textAnchor="end">{(top / 4) * k}</text></g>; })}
          {area && <path className="adm-area" d={area} />}
          <line className="adm-guide" data-on={hp ? 1 : 0} x1="0" x2="0" y1={T} y2={T + ih} style={{ transform: `translateX(${hp ? hp.x : 0}px)` }} />
          {line && <path className="adm-stroke" pathLength="1200" d={line} />}
          {pts.map((p, i) => (
            <g key={p.month} className={`adm-pt ${hover === i ? 'is-active' : ''}`} style={{ '--i': i }}>
              <circle className="adm-pt-halo" cx={p.x} cy={p.y} r="9" />
              <circle className="adm-pt-dot" cx={p.x} cy={p.y} r="4.5" />
              {hover !== i && <text className="adm-pt-val" x={p.x} y={p.y - 16} textAnchor="middle">{p.value}</text>}
              <text className="adm-axis adm-axis-x" x={p.x} y={H - 14} textAnchor="middle">{p.month}</text>
            </g>
          ))}
          <g className="adm-tip" data-on={hp ? 1 : 0} style={{ transform: `translate(${tx}px, ${ty}px)` }}>
            <rect width={tw} height={th} rx="12" />
            <text className="adm-tip-m" x={tw / 2} y="21">{hp ? hp.month : ''}</text>
            <text className="adm-tip-v" x={tw / 2} y="43">{hp ? Number(hp.value).toLocaleString('en-US') : ''}</text>
          </g>
        </svg>
      )}
      <p className="adm-unit">{unit}</p>
      <Note>{note}</Note>
    </section>
  );
}


function readCount(summary, key) {
  return Number(summary?.byStatus?.[key] || 0);
}

function makeStatusSegments(summary, order, labels, colors) {
  return order.map((status) => ({
    label: labels[status] || status,
    value: readCount(summary, status),
    color: colors[status] || '#94a3b8',
  }));
}

function formatMonthLabel(month) {
  if (!/^\d{4}-\d{2}$/.test(String(month || ''))) return String(month || '');
  const date = new Date(`${month}-01T12:00:00`);
  return new Intl.DateTimeFormat('en', { month: 'short' }).format(date) + ` '${String(month).slice(2, 4)}`;
}

function formatActionType(actionType) {
  return String(actionType || 'ADMIN ACTION')
    .split('_')
    .map((part) => part.charAt(0) + part.slice(1).toLowerCase())
    .join(' ');
}

function formatActionCategory(category) {
  if (category === 'ACCOUNT_LIFECYCLE') return 'Account lifecycle';
  if (category === 'AFFILIATION_VERIFICATION') return 'Affiliation verification';
  return String(category || 'Platform action').replaceAll('_', ' ').toLowerCase();
}

function formatDateTime(value, language) {
  if (!value) return 'Time unavailable';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return 'Time unavailable';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
}

function accountStatusFoot(summary) {
  return ACCOUNT_STATUS_ORDER
    .map((status) => `${ACCOUNT_STATUS_LABELS[status]} ${readCount(summary, status)}`)
    .join(' · ');
}

function eventTone(event) {
  if (event?.category === 'ACCOUNT_LIFECYCLE') return 'blue';
  if (event?.actionType === 'DECISION_APPROVED') return 'green';
  if (event?.actionType === 'DECISION_REJECTED') return 'amber';
  return 'violet';
}

export default function AdminControlCenter({ queue, loading, error, onNavigate, adminUsername, language = 'en' }) {
  const bn = language === 'bn';
  const [overview, setOverview] = useState(null);
  const [overviewLoading, setOverviewLoading] = useState(true);
  const [overviewError, setOverviewError] = useState('');
  const [refreshVersion, setRefreshVersion] = useState(0);
  const pendingCount = Number(queue?.totalElements || 0);
  const pendingItems = queue?.items || [];

  useEffect(() => {
    let active = true;
    let loadingTimer = null;
    const requestStartedAt = Date.now();
    const minSkeletonVisibleMs = 340;
    setOverviewLoading(true);
    setOverviewError('');
    api.getAdminMonitoringOverview()
      .then((response) => { if (active) setOverview(response); })
      .catch((requestError) => {
        if (!active) return;
        setOverview(null);
        setOverviewError(requestError?.message || 'Live institutional monitoring data could not be loaded.');
      })
      .finally(() => {
        if (!active) return;
        const remaining = Math.max(0, minSkeletonVisibleMs - (Date.now() - requestStartedAt));
        loadingTimer = window.setTimeout(() => { if (active) setOverviewLoading(false); }, remaining);
      });
    return () => { active = false; if (loadingTimer !== null) window.clearTimeout(loadingTimer); };
  }, [refreshVersion]);

  const accounts = overview?.accounts;
  const students = accounts?.students;
  const faculty = accounts?.faculty;
  const administrators = accounts?.administrators;
  const opportunities = overview?.opportunities;
  const affiliations = overview?.affiliations;
  const studentAffiliations = affiliations?.students;
  const facultyAffiliations = affiliations?.faculty;
  const affiliationTotal = Number(studentAffiliations?.total || 0) + Number(facultyAffiliations?.total || 0);
  const affiliationSegments = AFFILIATION_STATUS_ORDER.map((status) => ({
    label: AFFILIATION_STATUS_LABELS[status],
    value: readCount(studentAffiliations, status) + readCount(facultyAffiliations, status),
    color: AFFILIATION_COLORS[status],
  }));
  const opportunitySegments = makeStatusSegments(opportunities, OPPORTUNITY_STATUS_ORDER, OPPORTUNITY_STATUS_LABELS, OPPORTUNITY_COLORS);
  const monthlyRegistrations = (overview?.monthlyRegistrations || []).map((item) => ({ month: formatMonthLabel(item.month), value: Number(item.registrations || 0) }));
  const recentAdminActions = overview?.recentAdminActions || [];
  const queuePercent = Math.min(100, Math.round((pendingCount / 20) * 100));

  const sTotal = Number(students?.total || 0), fTotal = Number(faculty?.total || 0), aTotal = Number(administrators?.total || 0);
  const accountSum = sTotal + fTotal + aTotal;
  const share = (n) => (accountSum ? Math.round((n / accountSum) * 100) : 0);
  const oppTotal = Number(opportunities?.total || 0);
  const openShare = oppTotal ? Math.round((readCount(opportunities, 'OPEN') / oppTotal) * 100) : 0;

  return (
    <div className="adm" onPointerMove={spotlight}>
      <header className="adm-header">
        <div className="adm-header-copy">
          <span className="adm-eyebrow"><i className="adm-live-dot" />DIU · Institutional operations</span>
          <h1>{bn ? 'কন্ট্রোল ও মনিটরিং সেন্টার' : 'Control & Monitoring Center'}</h1>
          <p>{bn ? 'Research Gate-এর account, affiliation, opportunity এবং administrative activity এক জায়গা থেকে পর্যবেক্ষণ করুন।' : 'A live institutional view of accounts, affiliations, research opportunities and administrative actions across Research Gate.'}</p>
        </div>
        <div className="adm-header-side">
          <div className="adm-admin"><span className="adm-avatar">{(adminUsername || 'AD').slice(0, 2).toUpperCase()}</span><div><b>{adminUsername || 'Administrator'}</b><small>Administrator · signed in</small></div></div>
          <button className="adm-btn" type="button" onClick={() => setRefreshVersion((current) => current + 1)} disabled={overviewLoading}><Ico name="refresh" size={16} />{overviewLoading ? 'Refreshing…' : 'Refresh metrics'}</button>
        </div>
      </header>

      <div className="adm-notice">
        <Ico name="info" size={18} />
        <p><b>{bn ? 'ডেটা সোর্স সম্পর্কে' : 'Data-source transparency'}</b>{bn ? ' — Account, affiliation, opportunity, monthly registration এবং recent admin action একটি protected monitoring API থেকে আসে। Live online presence ও research-project registry এখনো নেই।' : ' — Account, affiliation, opportunity, monthly registration and recent administrative-action metrics come from one protected monitoring API. Live online presence and a separate research-project registry are not currently available.'}</p>
      </div>
      {overviewError && <div className="adm-alert" role="alert">{overviewError}</div>}
      {error && <div className="adm-alert" role="alert">{error}</div>}

      <section className="adm-actions" aria-label={bn ? 'দ্রুত Admin কাজ' : 'Quick Admin actions'}>
        <button type="button" className="adm-action" onClick={() => onNavigate('admin-users')} style={{ '--c': '#7480f0' }}>
          <span className="adm-ico"><Ico name="users" /></span>
          <span className="adm-action-copy"><b>{bn ? 'অ্যাকাউন্ট পরিচালনা' : 'Manage accounts'}</b><small>{bn ? 'Student ও Faculty search, status ও lifecycle' : 'Search Students and Faculty, inspect details, manage lifecycle'}</small><em>{overviewLoading ? <Skel w={150} h={12} r={6} /> : `${sTotal.toLocaleString()} Students · ${fTotal.toLocaleString()} Faculty`}</em></span>
          <Ico name="arrow" size={18} />
        </button>
        <button type="button" className="adm-action" onClick={() => onNavigate('admin-verification')} style={{ '--c': '#35b58c' }}>
          <span className="adm-ico"><Ico name="shield" /></span>
          <span className="adm-action-copy"><b>{bn ? 'Affiliation review' : 'Review affiliations'}</b><small>{bn ? 'Private ID-card review ও approve/reject' : 'Review private ID cards and record decisions'}</small><em>{loading ? <Skel w={120} h={12} r={6} /> : `${pendingCount.toLocaleString()} pending review`}</em></span>
          <Ico name="arrow" size={18} />
        </button>
        <button type="button" className="adm-action" onClick={() => onNavigate('admin-audit')} style={{ '--c': '#e2a94a' }}>
          <span className="adm-ico"><Ico name="clock" /></span>
          <span className="adm-action-copy"><b>Audit history</b><small>{bn ? 'Affiliation decision-এর retained audit' : 'Inspect retained affiliation decision records'}</small><em>Read-only · protected API</em></span>
          <Ico name="arrow" size={18} />
        </button>
        <button type="button" className="adm-action" onClick={() => onNavigate('admin-opportunities')} style={{ '--c': '#e0657b' }}>
          <span className="adm-ico"><Ico name="shield" /></span>
          <span className="adm-action-copy"><b>{bn ? 'Opportunity moderation' : 'Moderate opportunities'}</b><small>{bn ? 'কারণসহ hide, restore বা soft-remove' : 'Reasoned hide, restore and soft-removal with immutable audit'}</small><em>Protected Admin API · append-only history</em></span>
          <Ico name="arrow" size={18} />
        </button>
      </section>

      <SectionHead eyebrow="Monitoring snapshot" title={bn ? 'প্রতিষ্ঠানের বর্তমান অবস্থা' : 'Institutional snapshot'} desc={overview?.generatedAt ? `Generated ${formatDateTime(overview.generatedAt, language)}` : 'Live data from the protected Admin monitoring API.'} />
      <section className="adm-kpis" aria-label="Live institutional metrics" aria-busy={overviewLoading || undefined}>
        <Kpi icon="users" label="Student accounts" value={students?.total ?? null} loading={overviewLoading} color="#7480f0" foot="Role-based account count" share={accountSum ? share(sTotal) : 0} shareLabel={`${share(sTotal)}% of all accounts`} />
        <Kpi icon="cap" label="Faculty accounts" value={faculty?.total ?? null} loading={overviewLoading} color="#35b58c" foot="Role-based account count" share={accountSum ? share(fTotal) : 0} shareLabel={`${share(fTotal)}% of all accounts`} />
        <Kpi icon="key" label="Admin accounts" value={administrators?.total ?? null} loading={overviewLoading} color="#a98af0" foot="Separate administrator cohort" share={accountSum ? share(aTotal) : 0} shareLabel={`${share(aTotal)}% of all accounts`} />
        <Kpi icon="layers" label="Research opportunities" value={opportunities?.total ?? null} loading={overviewLoading} color="#e2a94a" foot="Opportunity records, not projects" share={oppTotal ? openShare : 0} shareLabel={`${openShare}% currently open`} />
      </section>

      <SectionHead eyebrow="Institutional intelligence" title={bn ? 'Account, affiliation ও opportunity analytics' : 'Account, affiliation & opportunity analytics'} right={<LiveChip />} />
      <section className="adm-charts">
        <DonutCard title="Opportunity lifecycle" eyebrow="Research opportunities" total={opportunities?.total ?? 0} segments={opportunitySegments} loading={overviewLoading}
          note="Live opportunity records grouped by their current lifecycle status. These are collaboration opportunities, not a research-project registry." />
        <DonutCard title="Affiliation verification" eyebrow="Identity & trust" total={affiliationTotal} segments={affiliationSegments} loading={overviewLoading}
          note="Current Student and Faculty affiliation records grouped by verification status. Email OTP verification is a separate mailbox check." />
        <LineCard title="New user registrations" eyebrow="Community growth" data={monthlyRegistrations} loading={overviewLoading} unit="New Student/Faculty registrations · last six months"
          note="Live monthly registration counts from the monitoring API. Each account is counted once per month when it has a Student or Faculty role; a mixed Student/Faculty account is counted once." />
      </section>

      <SectionHead eyebrow="Operations" title="Queue & recent activity" desc="Work waiting for an administrator, and the latest audited actions." />
      <section className="adm-ops">
        <div className="adm-card adm-queue" aria-busy={loading || undefined}>
          <CardHead eyebrow="Backend · live" title="Affiliation verification queue" right={<button className="adm-link" type="button" onClick={() => onNavigate('admin-verification')}>Open queue<Ico name="arrow" size={15} /></button>} />
          <div className="adm-queue-count">
            <strong>{loading ? <Skel w={80} h={44} r={10} /> : <CountUp value={pendingCount} />}</strong>
            <span>pending review</span>
          </div>
          <div className={`adm-progress ${loading ? 'is-loading' : ''}`} aria-hidden="true"><i style={{ width: `${queuePercent}%` }} /></div>
          {loading ? (
            <div className="adm-list" role="status" aria-label={bn ? 'Verification queue লোড হচ্ছে' : 'Loading affiliation verification queue'}>
              {[0, 1, 2].map((n) => <div className="adm-row" key={n}><Skel w={42} h={42} r={14} /><div className="adm-row-copy"><Skel w="55%" h={14} /><Skel w="80%" h={12} /></div><Skel w={96} h={28} r={14} /></div>)}
            </div>
          ) : pendingItems.length ? (
            <div className="adm-list">{pendingItems.slice(0, 4).map((item) => (
              <div className="adm-row" key={item.verificationRecordId}>
                <span className="adm-avatar adm-avatar-soft">{(item.username || 'U').slice(0, 1).toUpperCase()}</span>
                <div className="adm-row-copy"><b>{item.username || 'Researcher'}</b><small>{item.departmentName || item.programName || item.affiliationType || 'DIU affiliation'} · {item.institutionName || 'DIU'}</small></div>
                <span className="adm-pill adm-pill-amber">Pending review</span>
              </div>))}
            </div>
          ) : !error ? <div className="adm-empty">No pending affiliation submissions returned by the backend.</div> : null}
          <button className="adm-btn adm-btn-solid" type="button" onClick={() => onNavigate('admin-verification')}>Review verification cases<Ico name="arrow" size={16} /></button>
          <Note>Queue count and listed records are read from the protected Admin API. The progress bar is a visual guide only, not a service-level target.</Note>
        </div>

        <div className="adm-card adm-activity" aria-busy={overviewLoading || undefined}>
          <CardHead eyebrow="Audited · live" title="Recent administrative actions" right={<button className="adm-link" type="button" onClick={() => onNavigate('admin-audit')}>Open audit history<Ico name="arrow" size={15} /></button>} />
          {overviewLoading ? (
            <div className="adm-list" role="status" aria-label="Loading administrative activity">
              {[0, 1, 2, 3].map((n) => <div className="adm-row" key={n}><Skel w={12} h={12} r={6} /><div className="adm-row-copy"><Skel w="45%" h={12} /><Skel w="70%" h={14} /></div><Skel w={110} h={12} /></div>)}
            </div>
          ) : recentAdminActions.length ? (
            <ol className="adm-timeline">{recentAdminActions.map((event, index) => (
              <li key={`${event.category}-${event.actionType}-${event.occurredAt}-${index}`} className={`adm-tone-${eventTone(event)}`}>
                <i className="adm-tl-dot" />
                <div className="adm-row-copy"><span className="adm-eyebrow">{formatActionCategory(event.category)}</span><b>{formatActionType(event.actionType)}</b><small>by {event.actorUsername || 'Administrator'}</small></div>
                <time dateTime={event.occurredAt}>{formatDateTime(event.occurredAt, language)}</time>
              </li>))}
            </ol>
          ) : <div className="adm-empty">No administrative audit events are available yet.</div>}
          <Note>Only retained account-lifecycle and affiliation-verification audit events are shown. This is not a complete platform-wide activity stream.</Note>
        </div>
      </section>

      <SectionHead eyebrow="User intelligence" title="Live account directory" desc="Counts are role-based cohorts from the protected monitoring API. A person holding multiple roles may appear in more than one cohort." right={<LiveChip />} />
      <section className="adm-card adm-accounts" aria-busy={overviewLoading || undefined}>
        <div className="adm-account-grid">
          {[['Students', students, '#7480f0', 'Live directory total'], ['Faculty', faculty, '#35b58c', 'Live directory total'], ['Administrators', administrators, '#a98af0', 'Separate Admin directory']].map(([name, data, color, fallback]) => (
            <div className="adm-account" key={name} style={{ '--c': color }}>
              <span className="adm-account-name"><i />{name}</span>
              <strong>{overviewLoading ? <Skel w={90} h={40} r={10} /> : <CountUp value={data?.total ?? null} />}</strong>
              <small>{data ? accountStatusFoot(data) : fallback}</small>
            </div>))}
        </div>
        <div className="adm-account-foot">
          <div><b>Account lifecycle controls</b><p>Search and filter live accounts, inspect profile and affiliation details, deactivate or reactivate eligible Student and Faculty accounts, pseudonymize an account, and review its lifecycle audit history. Admin accounts are listed read-only.</p></div>
          <button className="adm-btn adm-btn-solid" type="button" onClick={() => onNavigate('admin-users')}>Open account management<Ico name="arrow" size={16} /></button>
        </div>
      </section>

      <SectionHead eyebrow="Control plane" title="Operational controls & data coverage" desc="What is live today and what is not connected yet." />
      <section className="adm-coverage">
        {[
          ['Affiliation review', 'Live API · queue, private document preview, approve/reject and per-case audit.', 'Open queue', 'admin-verification', true],
          ['Authenticated Admin session', 'Live backend role and server-side authorization. Admin login uses the normal login endpoint.', 'Workspace settings', 'settings', true],
          ['Institutional monitoring', 'Live API · role-based totals, account and affiliation status, opportunity lifecycle, monthly registrations and retained Admin audit actions.', null, null, true],
          ['User account lifecycle', 'Live API · searchable Student and Faculty directories, reasoned deactivation, reactivation, pseudonymization and lifecycle audit. Admin accounts stay read-only.', 'Open account management', 'admin-users', true],
          ['Opportunity moderation', 'Live API · required-reason hide, restore and soft-remove actions with immutable audit history.', 'Open moderation queue', 'admin-opportunities', true],
          ['Online presence', 'No heartbeat, WebSocket or live session-presence API is connected.', null, null, false, 'Future API'],
          ['Research project registry', 'The current backend exposes collaboration opportunities, not a separate global research-project registry.', null, null, false, 'Not in current API'],
        ].map(([name, text, action, page, live, tag]) => (
          <article className={`adm-card adm-cover ${live ? 'is-live' : 'is-off'}`} key={name}>
            <span className="adm-cover-mark">{live ? <Ico name="check" size={16} /> : <Ico name="clock" size={16} />}</span>
            <h4>{name}</h4>
            <p>{text}</p>
            {action ? <button className="adm-link" type="button" onClick={() => onNavigate(page)}>{action}<Ico name="arrow" size={15} /></button> : live ? <LiveChip /> : <span className="adm-chip">{tag}</span>}
          </article>
        ))}
      </section>
    </div>
  );
}
