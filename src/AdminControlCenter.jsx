import React, { useEffect, useRef, useState } from 'react';
import { researchGateApi as api } from './api.js';
import './admin-control-center.css';

const MOCK_METRICS = {
  totalResearch: 248,
  completedResearch: 86,
  inProgressResearch: 112,
  planningResearch: 28,
  underReviewResearch: 22,
  activeUsers: 42,
};

const researchMonths = [
  { month: 'Jun', value: 18 },
  { month: 'Jul', value: 24 },
  { month: 'Aug', value: 21 },
  { month: 'Sep', value: 29 },
  { month: 'Oct', value: 34 },
  { month: 'Nov', value: 41 },
];

const userMonths = [
  { month: 'Jun', value: 112 },
  { month: 'Jul', value: 148 },
  { month: 'Aug', value: 176 },
  { month: 'Sep', value: 205 },
  { month: 'Oct', value: 238 },
  { month: 'Nov', value: 271 },
];

const sampleResearch = [
  { id: 'RC-RS-0248', title: 'Explainable AI for Early Kidney Risk Prediction', lead: 'Nadia Rahman', department: 'CSE × Pharmacy', status: 'In progress', updated: 'Today' },
  { id: 'RC-RS-0247', title: 'Bangla Research Paper Search Assistant', lead: 'Arif Hasan', department: 'CSE', status: 'Completed', updated: 'Yesterday' },
  { id: 'RC-RS-0246', title: 'Accessible Research Collaboration Tools', lead: 'Tasmia Jahan', department: 'SWE', status: 'In progress', updated: 'Nov 25' },
  { id: 'RC-RS-0245', title: 'Climate Data Quality and Visualization', lead: 'Nusrat Sultana', department: 'CSE × EEE', status: 'Under review', updated: 'Nov 24' },
  { id: 'RC-RS-0244', title: 'Responsible AI Adoption in Higher Education', lead: 'Dr. Rafiq Ahmed', department: 'Business × CSE', status: 'Planning', updated: 'Nov 23' },
];

const activeSessions = [
  { id: 's1', name: 'Arif Hasan', role: 'Student', page: 'Researcher discovery', device: 'Desktop · Chrome', location: 'Savar, Dhaka', duration: '18 min' },
  { id: 's2', name: 'Nadia Rahman', role: 'Faculty', page: 'Research workspace', device: 'Laptop · Firefox', location: 'Dhanmondi, Dhaka', duration: '42 min' },
  { id: 's3', name: 'Raihan Kabir', role: 'Student', page: 'My research profile', device: 'Mobile · Chrome', location: 'Uttara, Dhaka', duration: '6 min' },
  { id: 's4', name: 'Tasmia Jahan', role: 'Student', page: 'Research opportunities', device: 'Desktop · Chrome', location: 'Mirpur, Dhaka', duration: '11 min' },
  { id: 's5', name: 'Dr. Rafiq Ahmed', role: 'Faculty', page: 'Project overview', device: 'Laptop · Edge', location: 'Dhanmondi, Dhaka', duration: '27 min' },
];

const sampleEvents = [
  { id: 'e1', type: 'Signup', title: 'New student account registered', actor: 'Raihan Kabir', time: '2 min ago', tone: 'pink' },
  { id: 'e2', type: 'Research', title: 'Research record marked completed', actor: 'Arif Hasan', time: '18 min ago', tone: 'green' },
  { id: 'e3', type: 'Affiliation', title: 'ID-card document submitted', actor: 'Nusrat Sultana', time: '34 min ago', tone: 'amber' },
  { id: 'e4', type: 'Session', title: 'Admin session signed in', actor: 'ishmum_07', time: '1 hour ago', tone: 'blue' },
  { id: 'e5', type: 'Research', title: 'New research project created', actor: 'Nadia Rahman', time: '2 hours ago', tone: 'violet' },
];

const researchStatus = [
  { label: 'Completed', value: MOCK_METRICS.completedResearch, color: '#55c89a' },
  { label: 'In progress', value: MOCK_METRICS.inProgressResearch, color: '#a78bfa' },
  { label: 'Planning', value: MOCK_METRICS.planningResearch, color: '#65bde8' },
  { label: 'Under review', value: MOCK_METRICS.underReviewResearch, color: '#e8b86b' },
];


/** Count up smoothly whenever a metric first appears or its value changes. */
function CountUp({ value, duration = 1400, suffix = '', className }) {
  const target = value === null || value === undefined ? null : Number(value);
  const [displayValue, setDisplayValue] = useState(0);
  const currentValue = useRef(0);

  useEffect(() => {
    if (!Number.isFinite(target)) return undefined;

    const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (reduceMotion) {
      currentValue.current = target;
      setDisplayValue(target);
      return undefined;
    }

    const from = currentValue.current;
    const startedAt = performance.now();
    let frameId = 0;

    const animate = (now) => {
      const progress = Math.min(1, (now - startedAt) / duration);
      const eased = 1 - Math.pow(1 - progress, 3);
      const nextValue = from + ((target - from) * eased);
      currentValue.current = nextValue;
      setDisplayValue(nextValue);

      if (progress < 1) {
        frameId = window.requestAnimationFrame(animate);
      } else {
        currentValue.current = target;
        setDisplayValue(target);
      }
    };

    frameId = window.requestAnimationFrame(animate);
    return () => window.cancelAnimationFrame(frameId);
  }, [target, duration]);

  if (target === null || !Number.isFinite(target)) return <span className={className}>—</span>;
  return <span className={className}>{Math.round(displayValue).toLocaleString('en-US')}{suffix}</span>;
}

function MetricMicroVisual({ variant = 'bars', color = '#8b5cf6' }) {
  const heights = [38, 64, 49, 82, 58, 94, 72, 88];
  if (variant === 'ring') {
    return <span className="acc-kpi-micro acc-kpi-micro-ring" style={{ '--micro-color': color }} aria-hidden="true"><i /></span>;
  }
  if (variant === 'line') {
    return <svg className="acc-kpi-micro acc-kpi-micro-line" viewBox="0 0 76 42" aria-hidden="true"><path pathLength="130" d="M2 31 C12 29 15 15 25 19 S39 33 48 14 S63 15 74 5" /></svg>;
  }
  return (
    <span className={`acc-kpi-micro ${variant === 'single' ? 'acc-kpi-micro-single' : 'acc-kpi-micro-bars'}`} style={{ '--micro-color': color }} aria-hidden="true">
      {(variant === 'single' ? [72] : heights).map((height, index) => <i key={index} style={{ height: `${height}%`, animationDelay: `${index * 45}ms` }} />)}
    </span>
  );
}

function MetricCard({ icon, label, value, foot, tone, color, source = 'SAMPLE', visual = 'bars', loading = false }) {
  return (
    <article className={`acc-kpi acc-kpi-${tone}`} style={{ '--kpi-accent': color }} aria-busy={loading || undefined}>
      <div className="acc-kpi-top">
        <span className="acc-kpi-heading"><span className="acc-kpi-icon">{icon}</span><small>{label}</small></span>
        <span className={`acc-kpi-source ${source === 'LIVE API' ? 'acc-kpi-source-live' : ''}`}>{source}</span>
      </div>
      <strong>{loading ? <span className="acc-skeleton acc-skeleton-metric" aria-hidden="true" /> : <CountUp value={value} />}</strong>
      <span className="acc-kpi-foot">{foot}</span>
      <MetricMicroVisual variant={visual} color={color} />
    </article>
  );
}

function DonutPanel({ title, eyebrow, total, segments, note, source = 'SAMPLE', loading = false }) {
  const safeTotal = Math.max(Number(total) || 0, 1);
  const circumference = 2 * Math.PI * 78;
  let cursor = 0;
  const arcs = segments.map((segment, index) => {
    const fullLength = (Math.max(0, segment.value) / safeTotal) * circumference;
    const arc = { ...segment, index, offset: cursor, length: Math.max(0, fullLength - 7) };
    cursor += fullLength;
    return arc;
  });
  return (
    <section className="acc-panel acc-chart-panel" aria-busy={loading || undefined}>
      <div className="acc-panel-heading"><div><span className="acc-eyebrow">{eyebrow}</span><h2>{title}</h2></div><span className={`acc-sample-pill ${source === 'LIVE API' ? 'acc-live-pill' : ''}`}>{source}</span></div>
      <div className="acc-donut-layout" aria-busy={loading || undefined}>
        {loading ? (
          <div className="acc-donut acc-donut-loading" role="status" aria-label={`Loading ${title.toLowerCase()} metrics`}>
            <span className="acc-donut-skeleton-ring" aria-hidden="true" />
            <div className="acc-donut-hole"><span className="acc-skeleton acc-skeleton-donut-center" aria-hidden="true" /><small>Total</small></div>
          </div>
        ) : (
          <div className="acc-donut" role="img" aria-label={`${title}: ${segments.map((segment) => `${segment.label} ${segment.value}`).join(', ')}`}>
            <svg className="acc-donut-svg" viewBox="0 0 220 220" aria-hidden="true">
              <circle className="acc-donut-track" cx="110" cy="110" r="78" />
              {arcs.map((arc) => arc.length > 0 && <circle
                className="acc-donut-segment"
                key={arc.label}
                cx="110"
                cy="110"
                r="78"
                stroke={arc.color}
                strokeDashoffset={-arc.offset}
                style={{ '--arc-length': `${arc.length}`, '--arc-circumference': `${circumference}`, animationDelay: `${arc.index * 90}ms` }}
              />)}
            </svg>
            <div className="acc-donut-hole"><strong><CountUp value={total} duration={1400} /></strong><small>Total</small></div>
          </div>
        )}
        {loading ? (
          <div className="acc-legend-skeleton" role="status" aria-label="Loading affiliation breakdown">
            {segments.map((segment) => <div className="acc-legend-skeleton-row" key={segment.label}><i className="acc-skeleton acc-skeleton-dot" aria-hidden="true" /><i className="acc-skeleton" aria-hidden="true" /><i className="acc-skeleton acc-skeleton-value" aria-hidden="true" /><i className="acc-skeleton acc-skeleton-percent" aria-hidden="true" /></div>)}
          </div>
        ) : (
          <div className="acc-legend">{segments.map((segment) => <div className="acc-legend-row" key={segment.label}><span className="acc-legend-dot" style={{ background: segment.color }} /><span>{segment.label}</span><b><CountUp value={segment.value} duration={1400} /></b><small><CountUp value={Math.round((segment.value / safeTotal) * 100)} suffix="%" duration={1400} /></small></div>)}</div>
        )}
      </div>
      <p className="acc-panel-note">{note}</p>
    </section>
  );
}

function BarPanel({ title, eyebrow, data, note, unitLabel }) {
  const max = Math.max(...data.map((item) => item.value), 1);
  return (
    <section className="acc-panel acc-chart-panel">
      <div className="acc-panel-heading"><div><span className="acc-eyebrow">{eyebrow}</span><h2>{title}</h2></div><span className="acc-sample-pill">SAMPLE</span></div>
      <div className="acc-bar-plot" role="img" aria-label={`${title}: ${data.map((item) => `${item.month} ${item.value}`).join(', ')}`}>
        <div className="acc-bar-axis"><span>{max}</span><span>{Math.round(max * .66)}</span><span>{Math.round(max * .33)}</span><span>0</span></div>
        <div className="acc-bar-chart">
          {data.map((item, index) => <div className="acc-bar-column" key={item.month}>
            <div className="acc-bar-value"><CountUp value={item.value} duration={1400} /></div>
            <div className="acc-bar-track"><i style={{ height: `${Math.max(7, (item.value / max) * 100)}%`, animationDelay: `${index * 75}ms`, '--bar-color': item.color || ['#8b5cf6', '#3b82f6', '#06b6d4', '#10b981', '#f59e0b', '#8b5cf6'][index % 6] }} /></div>
            <small>{item.month}</small>
          </div>)}
        </div>
      </div>
      <div className="acc-chart-unit">{unitLabel}</div>
      <p className="acc-panel-note">{note}</p>
    </section>
  );
}

function smoothLinePath(points) {
  if (!points.length) return '';
  return points.reduce((path, point, index) => {
    if (index === 0) return `M ${point.x} ${point.y}`;
    const previous = points[index - 1];
    const middleX = (previous.x + point.x) / 2;
    return `${path} C ${middleX} ${previous.y}, ${middleX} ${point.y}, ${point.x} ${point.y}`;
  }, '');
}

function LinePanel({ title, eyebrow, data, note, unitLabel }) {
  const max = Math.max(...data.map((item) => item.value), 1);
  const points = data.map((item, index) => ({
    ...item,
    x: 38 + (index * (394 / Math.max(1, data.length - 1))),
    y: 160 - ((item.value / max) * 116),
  }));
  const linePath = smoothLinePath(points);
  const areaPath = `${linePath} L ${points[points.length - 1]?.x || 432} 174 L ${points[0]?.x || 38} 174 Z`;
  const periodTotal = data.reduce((sum, item) => sum + item.value, 0);

  return (
    <section className="acc-panel acc-chart-panel acc-line-panel">
      <div className="acc-panel-heading"><div><span className="acc-eyebrow">{eyebrow}</span><h2>{title}</h2></div><span className="acc-sample-pill">SAMPLE</span></div>
      <div className="acc-line-summary"><strong><CountUp value={periodTotal} duration={1400} /></strong><span>registrations in this period</span></div>
      <svg className="acc-line-chart" viewBox="0 0 470 190" role="img" aria-label={`${title}: ${data.map((item) => `${item.month} ${item.value}`).join(', ')}`}>
        <defs>
          <linearGradient id="acc-line-fill" x1="0" x2="0" y1="0" y2="1"><stop offset="0%" stopColor="#8b5cf6" stopOpacity=".30"/><stop offset="100%" stopColor="#8b5cf6" stopOpacity="0"/></linearGradient>
        </defs>
        {[44, 82, 120, 158].map((y) => <line key={y} className="acc-line-grid" x1="28" x2="448" y1={y} y2={y} />)}
        <g className="acc-line-axis"><text x="2" y="47">300</text><text x="2" y="85">200</text><text x="2" y="123">100</text><text x="10" y="161">0</text></g>
        <path className="acc-line-area" d={areaPath} />
        <path className="acc-line-path" pathLength="1200" d={linePath} />
        {points.map((point, index) => <g key={point.month}><circle className="acc-line-point-halo" style={{ animationDelay: '0ms' }} cx={point.x} cy={point.y} r="7"/><circle className="acc-line-point" style={{ animationDelay: '0ms' }} cx={point.x} cy={point.y} r="3.5"/></g>)}
      </svg>
      <div className="acc-line-data-row">{data.map((item) => <div key={item.month}><b><CountUp value={item.value} duration={1400} /></b><small>{item.month}</small></div>)}</div>
      <div className="acc-chart-unit">{unitLabel}</div>
      <p className="acc-panel-note">{note}</p>
    </section>
  );
}

function PanelHeading({ eyebrow, title, action, onAction }) {
  return <div className="acc-panel-heading"><div><span className="acc-eyebrow">{eyebrow}</span><h2>{title}</h2></div>{action && <button className="acc-text-button" type="button" onClick={onAction}>{action} <span>→</span></button>}</div>;
}

function StatusPill({ value }) {
  const tone = value === 'Verified' || value === 'Active' || value === 'Completed' ? 'good' : value === 'Pending verification' || value === 'Invited' || value === 'Under review' ? 'pending' : value === 'Suspended' || value === 'Not verified' ? 'bad' : 'neutral';
  return <span className={`acc-status-pill acc-status-${tone}`}>{value}</span>;
}

export default function AdminControlCenter({ queue, loading, error, onNavigate, adminUsername, language = 'en' }) {
  const bn = language === 'bn';
  const [accountMetrics, setAccountMetrics] = useState({ students: null, faculty: null, studentsVerified: null, facultyVerified: null, studentsPending: null, facultyPending: null, admins: null });
  const [accountMetricsLoading, setAccountMetricsLoading] = useState(true);
  const [accountMetricsError, setAccountMetricsError] = useState('');
  const pendingCount = Number(queue?.totalElements || 0);
  const pendingItems = queue?.items || [];

  useEffect(() => {
    let active = true;
    let loadingTimer = null;
    const requestStartedAt = Date.now();
    const minSkeletonVisibleMs = 340;
    setAccountMetricsLoading(true);
    setAccountMetricsError('');
    const directoryRequest = (accountType, verificationStatus) => api.getAdminUserDirectory({ accountType, verificationStatus, page: 0, size: 1 });
    Promise.all([
      directoryRequest('STUDENT'),
      directoryRequest('FACULTY'),
      directoryRequest('STUDENT', 'VERIFIED'),
      directoryRequest('FACULTY', 'VERIFIED'),
      directoryRequest('STUDENT', 'PENDING'),
      directoryRequest('FACULTY', 'PENDING'),
      api.getAdminAdministratorDirectory({ page: 0, size: 1 }),
    ]).then(([students, faculty, studentsVerified, facultyVerified, studentsPending, facultyPending, admins]) => {
      if (!active) return;
      setAccountMetrics({
        students: Number(students?.totalElements || 0),
        faculty: Number(faculty?.totalElements || 0),
        studentsVerified: Number(studentsVerified?.totalElements || 0),
        facultyVerified: Number(facultyVerified?.totalElements || 0),
        studentsPending: Number(studentsPending?.totalElements || 0),
        facultyPending: Number(facultyPending?.totalElements || 0),
        admins: Number(admins?.totalElements || 0),
      });
    }).catch((err) => {
      if (!active) return;
      setAccountMetricsError(err?.message || 'Live account metrics could not be loaded.');
      setAccountMetrics({ students: null, faculty: null, studentsVerified: null, facultyVerified: null, studentsPending: null, facultyPending: null, admins: null });
    }).finally(() => {
      if (!active) return;
      const remaining = Math.max(0, minSkeletonVisibleMs - (Date.now() - requestStartedAt));
      loadingTimer = window.setTimeout(() => { if (active) setAccountMetricsLoading(false); }, remaining);
    });
    return () => { active = false; if (loadingTimer !== null) window.clearTimeout(loadingTimer); };
  }, []);

  const registeredUsers = accountMetrics.students === null || accountMetrics.faculty === null ? null : accountMetrics.students + accountMetrics.faculty;
  const verifiedUsers = accountMetrics.studentsVerified === null || accountMetrics.facultyVerified === null ? null : accountMetrics.studentsVerified + accountMetrics.facultyVerified;
  const pendingUsers = accountMetrics.studentsPending === null || accountMetrics.facultyPending === null ? null : accountMetrics.studentsPending + accountMetrics.facultyPending;
  const usersWithoutVerifiedAffiliation = registeredUsers === null || verifiedUsers === null || pendingUsers === null ? null : Math.max(0, registeredUsers - verifiedUsers - pendingUsers);
  const userStatus = [
    { label: 'Verified affiliation', value: verifiedUsers ?? 0, color: '#55c89a' },
    { label: 'Pending review', value: pendingUsers ?? 0, color: '#e8b86b' },
    { label: 'Other / not verified', value: usersWithoutVerifiedAffiliation ?? 0, color: '#e18b9d' },
  ];
  const activeUserCount = MOCK_METRICS.activeUsers;
  const queuePercent = Math.min(100, Math.round((pendingCount / 20) * 100));

  return (
    <div className="acc-shell">
      <header className="acc-header">
        <div className="acc-header-copy">
          <div className="acc-kicker"><span className="acc-kicker-mark">RC</span> DIU · INSTITUTIONAL OPERATIONS</div>
          <h1>{bn ? 'কন্ট্রোল ও মনিটরিং সেন্টার' : 'Control & Monitoring Center'}</h1>
          <p>{bn ? 'Research Gate-এর research activity, user identity, administrator access এবং platform operations এক জায়গা থেকে পর্যবেক্ষণ করুন।' : 'A central view of research activity, user identity, administrator access and platform operations across Research Gate.'}</p>
        </div>
        <div className="acc-header-status">
          <span className="acc-status-live"><i /> {bn ? 'Authenticated backend session' : 'Authenticated backend session'}</span>
          <span className="acc-status-sample"><i /> {bn ? 'অন্যান্য analytics: sample data' : 'Other analytics: sample data'}</span>
          <div className="acc-admin-chip"><span>{(adminUsername || 'AD').slice(0, 2).toUpperCase()}</span><div><b>{adminUsername || 'Administrator'}</b><small>ADMIN · signed in</small></div></div>
        </div>
      </header>

      <div className="acc-truth-banner"><span className="acc-truth-icon">i</span><p><b>{bn ? 'ডেটা সোর্স সম্পর্কে' : 'Data-source transparency'}</b> — {bn ? 'User ও Admin account totals এবং affiliation verification count protected directory API থেকে আসে। Research analytics, monthly registration trend, global activity feed এবং online presence API এখনও নেই; সেগুলো sample হিসেবে চিহ্নিত।' : 'Student/Faculty/Admin account totals and Student/Faculty affiliation-status account counts come from protected directory APIs. Research analytics, monthly registration trends, global activity feed and live online presence do not have backend endpoints yet and remain clearly labeled sample data.'}</p></div>

      {error && <div className="acc-error" role="alert">{error}</div>}

      <section className="acc-admin-quick-actions" aria-label={bn ? 'দ্রুত Admin কাজ' : 'Quick Admin actions'} aria-busy={accountMetricsLoading || loading || undefined}>
        <button type="button" className="acc-admin-action-card" onClick={() => onNavigate('admin-users')}>
          <span className="acc-admin-action-icon acc-action-users">♙</span>
          <span className="acc-admin-action-copy"><b>{bn ? 'অ্যাকাউন্ট পরিচালনা' : 'Manage accounts'}</b><small>{bn ? 'Student ও Faculty search, status ও lifecycle' : 'Search Students/Faculty, inspect details and manage lifecycle'}</small><em>{accountMetricsLoading ? <span className="acc-skeleton acc-skeleton-copy" role="status" aria-label="Loading account counts" /> : `${Number(accountMetrics.students || 0).toLocaleString()} Students · ${Number(accountMetrics.faculty || 0).toLocaleString()} Faculty`}</em></span>
          <span className="acc-admin-action-arrow" aria-hidden="true">↗</span>
        </button>
        <button type="button" className="acc-admin-action-card" onClick={() => onNavigate('admin-verification')}>
          <span className="acc-admin-action-icon acc-action-review">✓</span>
          <span className="acc-admin-action-copy"><b>{bn ? 'Affiliation review' : 'Review affiliations'}</b><small>{bn ? 'Private ID-card review ও approve/reject' : 'Review private ID cards and record decisions'}</small><em>{loading ? <span className="acc-skeleton acc-skeleton-copy acc-skeleton-copy-wide" role="status" aria-label="Loading queue count" /> : `${pendingCount.toLocaleString()} pending review`}</em></span>
          <span className="acc-admin-action-arrow" aria-hidden="true">↗</span>
        </button>
        <button type="button" className="acc-admin-action-card" onClick={() => onNavigate('admin-audit')}>
          <span className="acc-admin-action-icon acc-action-audit">⌁</span>
          <span className="acc-admin-action-copy"><b>{bn ? 'Audit history' : 'Audit history'}</b><small>{bn ? 'Affiliation decision-এর retained audit' : 'Inspect retained affiliation decision records'}</small><em>{bn ? 'Read-only · protected API' : 'Read-only · protected API'}</em></span>
          <span className="acc-admin-action-arrow" aria-hidden="true">↗</span>
        </button>
      </section>

      <section className="acc-kpi-grid acc-kpi-grid-live" aria-label={bn ? 'Live institutional metrics' : 'Live institutional metrics'}>
        <MetricCard icon="♙" label={bn ? 'Student + Faculty users' : 'Registered users'} value={registeredUsers} loading={accountMetricsLoading || registeredUsers === null} foot="Student + Faculty · protected directory API" tone="pink" color="#ec4899" source="LIVE API" visual="line" />
        <MetricCard icon="◉" label={bn ? 'Verified affiliation' : 'Verified affiliation'} value={verifiedUsers} loading={accountMetricsLoading || verifiedUsers === null} foot={<><CountUp value={registeredUsers && verifiedUsers !== null ? Math.round(verifiedUsers / registeredUsers * 100) : null} suffix="%" /> of Student/Faculty directory</>} tone="green" color="#10b981" source="LIVE API" visual="ring" />
        <MetricCard icon="⏳" label={bn ? 'অপেক্ষমাণ review' : 'Awaiting review'} value={pendingCount} loading={loading} foot="Pending private ID-card submissions" tone="yellow" color="#eab308" source="LIVE API" visual="line" />
        <MetricCard icon="♜" label={bn ? 'Admin accounts' : 'Admin accounts'} value={accountMetrics.admins} loading={accountMetricsLoading || accountMetrics.admins === null} foot="Separate protected read-only directory" tone="neutral" color="#94a3b8" source="LIVE API" visual="ring" />
      </section>

      {/* Keep every metric, chart and operational detail visible. Quick actions improve access without hiding existing information. */}
      <div className="acc-secondary-analytics-body acc-all-analytics">
          <section className="acc-kpi-grid" aria-label="Detailed metrics">
            <MetricCard icon="⌘" label="Total research" value={MOCK_METRICS.totalResearch} foot="Sample · research registry API unavailable" tone="lilac" color="#8b5cf6" visual="bars" />
            <MetricCard icon="✓" label="Completed research" value={MOCK_METRICS.completedResearch} foot={<><CountUp value={Math.round(MOCK_METRICS.completedResearch / MOCK_METRICS.totalResearch * 100)} suffix="%" /> of sample records</>} tone="green" color="#10b981" visual="single" />
            <MetricCard icon="◷" label="In-progress research" value={MOCK_METRICS.inProgressResearch} foot="Sample · research registry API unavailable" tone="blue" color="#3b82f6" visual="bars" />
            <MetricCard icon="⌁" label="Active now" value={activeUserCount} foot="Illustrative · presence API unavailable" tone="orange" color="#f59e0b" visual="bars" />
          </section>
          <div className="acc-section-intro"><div><span className="acc-eyebrow">INSTITUTIONAL INTELLIGENCE</span><h2>{bn ? 'Research ও user analytics' : 'Research & user analytics'}</h2></div><span className="acc-sample-note">Research trends: sample · affiliation counts: live API</span></div>
      <section className="acc-chart-grid">
        <DonutPanel title="Research lifecycle" eyebrow="RESEARCH PORTFOLIO" total={MOCK_METRICS.totalResearch} segments={researchStatus} note="Distribution across completed, in-progress, planning and review stages." />
        <BarPanel title="Research submissions" eyebrow="RESEARCH GROWTH" data={researchMonths} unitLabel="New research records · last six months" note="Monthly sample submission volume." />
        <DonutPanel title="Affiliation verification" eyebrow="IDENTITY & TRUST" total={registeredUsers ?? 0} segments={userStatus} source="LIVE API" loading={accountMetricsLoading || registeredUsers === null} note="Live Student/Faculty directory counts. Other / not verified includes rejected, expired or no verified affiliation; email OTP is a separate mailbox check." />
        <LinePanel title="New user registrations" eyebrow="COMMUNITY GROWTH" data={userMonths} unitLabel="New registered users · last six months" note="Monthly sample registration trend, drawn as a smooth line graph." />
      </section>

      <div className="acc-section-intro"><div><span className="acc-eyebrow">RESEARCH OPERATIONS</span><h2>{bn ? 'Research registry' : 'Research registry'}</h2><p>Representative sample records only. The backend does not yet expose a global research registry or lifecycle analytics API.</p></div><span className="acc-sample-note">Sample records · <CountUp value={sampleResearch.length} /> shown</span></div>
      <section className="acc-panel acc-table-panel">
        <PanelHeading eyebrow="RECENT RESEARCH" title="Research portfolio overview" />
        <div className="acc-table-scroll"><table className="acc-table"><thead><tr><th>Research ID</th><th>Research title</th><th>Research lead</th><th>Department</th><th>Status</th><th>Updated</th></tr></thead><tbody>{sampleResearch.map((research) => <tr key={research.id}><td className="acc-mono">{research.id}</td><td><b>{research.title}</b></td><td>{research.lead}</td><td>{research.department}</td><td><StatusPill value={research.status} /></td><td>{research.updated}</td></tr>)}</tbody></table></div>
        <div className="acc-table-footnote">This is a sample research register. No research/project CRUD or aggregate endpoint is currently connected here.</div>
      </section>

      <div className="acc-operational-grid">
        <section className="acc-panel acc-queue-panel" aria-busy={loading || undefined}>
          <PanelHeading eyebrow="BACKEND · LIVE" title="Affiliation verification queue" action="Open verification queue" onAction={() => onNavigate('admin-verification')} />
          <div className="acc-queue-count-row"><div>{loading ? <span className="acc-skeleton acc-skeleton-queue-count" aria-hidden="true" /> : <strong><CountUp value={pendingCount} duration={1400} /></strong>}<span>pending review</span></div><span className="acc-live-badge"><i /> LIVE API</span></div>
          <div className={`acc-queue-progress ${loading ? 'is-loading' : ''}`} aria-hidden={loading || undefined}><i style={{ width: `${queuePercent}%` }} /></div>
          <p className="acc-panel-note">Queue count and listed records are read from the protected Admin API. Progress indicator is a visual guide only, not a service-level target.</p>
          {loading ? <div className="acc-queue-skeleton" aria-busy="true" role="status" aria-label={bn ? 'Verification queue লোড হচ্ছে' : 'Loading affiliation verification queue'}>
            {Array.from({ length: 3 }, (_, index) => <div className="acc-queue-skeleton-row" key={index}><i className="acc-skeleton acc-queue-skeleton-avatar" aria-hidden="true" /><span className="acc-queue-skeleton-copy"><i className="acc-skeleton"/><i className="acc-skeleton"/></span><i className="acc-skeleton acc-queue-skeleton-status" aria-hidden="true" /></div>)}
            <span className="rc-admin-sr-only">{bn ? 'নিরাপদ Admin API থেকে review records আনা হচ্ছে।' : 'Review records are being fetched from the protected Admin API.'}</span>
          </div> : pendingItems.length ? <div className="acc-queue-list">{pendingItems.slice(0, 4).map((item) => <div className="acc-queue-row" key={item.verificationRecordId}><span className="acc-avatar">{(item.username || 'U').slice(0, 1).toUpperCase()}</span><div><b>{item.username || 'Researcher'}</b><small>{item.departmentName || item.programName || item.affiliationType || 'DIU affiliation'} · {item.institutionName || 'DIU'}</small></div><StatusPill value="Pending verification" /></div>)}</div> : !error ? <div className="acc-empty">No pending affiliation submissions returned by the backend.</div> : null}
          <button className="acc-primary-button" type="button" onClick={() => onNavigate('admin-verification')}>Review verification cases <span>→</span></button>
        </section>

        <section className="acc-panel acc-activity-panel">
          <PanelHeading eyebrow="ACTIVITY STREAM" title="Recent platform events" />
          <span className="acc-sample-pill acc-activity-label">SAMPLE EVENT FEED</span>
          <div className="acc-event-list">{sampleEvents.map((event) => <div className="acc-event-row" key={event.id}><span className={`acc-event-dot acc-event-${event.tone}`} /><div><span className="acc-event-type">{event.type}</span><b>{event.title}</b><small>{event.actor}</small></div><time>{event.time}</time></div>)}</div>
          <p className="acc-panel-note">A sample activity feed. The backend currently has per-verification-case audit history, not a global platform event stream.</p>
          <button className="acc-secondary-button" type="button" onClick={() => onNavigate('admin-audit')}>Open affiliation audit history <span>→</span></button>
        </section>
      </div>

      <div className="acc-section-intro"><div><span className="acc-eyebrow">USER INTELLIGENCE</span><h2>{bn ? 'Live account directory' : 'Live account directory'}</h2><p>Student, Faculty and Administrator counts below are supplied by the protected directory APIs. Full pagination, filters and lifecycle actions are available in the account console.</p></div><span className="acc-live-badge"><i /> LIVE API</span></div>
      <section className="acc-panel acc-account-console">
        {accountMetricsError && <div className="acc-error" role="alert">{accountMetricsError}</div>}
        <div className="acc-account-counts">
          <div><span>Students</span><b><CountUp value={accountMetricsLoading ? null : accountMetrics.students} /></b><small>Live directory total</small></div>
          <div><span>Faculty</span><b><CountUp value={accountMetricsLoading ? null : accountMetrics.faculty} /></b><small>Live directory total</small></div>
          <div><span>Administrators</span><b><CountUp value={accountMetricsLoading ? null : accountMetrics.admins} /></b><small>Separate read-only directory</small></div>
        </div>
        <div className="acc-account-console-foot"><div><b>Account lifecycle controls</b><p>Search and filter live accounts, inspect profile and affiliation details, deactivate/reactivate eligible Student or Faculty accounts, pseudonymize an account, and review its lifecycle audit history. Admin accounts never appear in the ordinary account-action directory.</p></div><button className="acc-primary-button" type="button" onClick={() => onNavigate('admin-users')}>Open account management <span>→</span></button></div>
      </section>

      <div className="acc-lower-grid">
        <section className="acc-panel acc-session-panel">
          <PanelHeading eyebrow="PRESENCE MONITOR" title="Currently active users" />
          <div className="acc-session-summary"><strong><CountUp value={activeUserCount} duration={1400} /></strong><div><b>Active now</b><small>Illustrative sessions · not live presence</small></div><span className="acc-sample-pill">SAMPLE</span></div>
          <div className="acc-session-list">{activeSessions.map((session) => <div className="acc-session-row" key={session.id}><span className="acc-presence-dot" /><div className="acc-session-user"><b>{session.name}</b><small>{session.role} · {session.location}</small></div><div className="acc-session-context"><b>{session.page}</b><small>{session.device} · {session.duration}</small></div></div>)}</div>
          <div className="acc-table-footnote">Showing {activeSessions.length} illustrative sessions. Real online status requires a heartbeat/WebSocket or session-presence API.</div>
        </section>
      </div>

      <section className="acc-panel acc-control-notes">
        <PanelHeading eyebrow="CONTROL PLANE · CURRENT COVERAGE" title="Operational controls & missing APIs" />
        <div className="acc-control-grid">
          <div><span className="acc-control-check">✓</span><b>Affiliation review</b><small>Live API · queue, private document preview, approve/reject and per-case audit.</small><button type="button" onClick={() => onNavigate('admin-verification')}>Open queue →</button></div>
          <div><span className="acc-control-check">✓</span><b>Authenticated Admin session</b><small>Live backend role and server-side authorization. Admin login uses the normal login endpoint.</small><button type="button" onClick={() => onNavigate('settings')}>Workspace settings →</button></div>
          <div><span className="acc-control-sample">S</span><b>Research & user analytics</b><small>Sample only · aggregate research/user statistics and global event feed APIs are not available yet.</small><span className="acc-coming-soon">BACKEND API NEEDED</span></div>
          <div><span className="acc-control-check">✓</span><b>User account lifecycle</b><small>Live API · searchable/paginated Student and Faculty directories, explicit reason/confirmation, deactivation, reactivation, pseudonymization and lifecycle audit history. Admin accounts are separately listed read-only.</small><button type="button" onClick={() => onNavigate('admin-users')}>Open account management →</button></div>
        </div>
      </section>
      </div>
    </div>
  );
}
