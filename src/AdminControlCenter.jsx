import React, { useEffect, useMemo, useRef, useState } from 'react';
import { seedAdminUsers } from './data.js';
import './admin-control-center.css';

const MOCK_METRICS = {
  totalResearch: 248,
  completedResearch: 86,
  inProgressResearch: 112,
  planningResearch: 28,
  underReviewResearch: 22,
  registeredUsers: 1284,
  verifiedUsers: 936,
  pendingUsers: 214,
  unverifiedUsers: 134,
  activeUsers: 42,
  adminAccounts: 8,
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

const sampleUsers = [
  ...seedAdminUsers.map((user, index) => ({
    id: user.id,
    name: user.name,
    email: user.email,
    role: user.role,
    department: user.dept,
    status: user.status === 'Verified' ? 'Verified' : 'Pending verification',
    joined: user.joined,
    lastActive: ['Now', '4 min ago', '18 min ago', 'Yesterday', '2 hours ago'][index] || 'Yesterday',
  })),
  { id: 'u6', name: 'Tasmia Jahan', email: 'tasmia.j@example.edu', role: 'Student', department: 'SWE', status: 'Verified', joined: 'Apr 2026', lastActive: '12 min ago' },
  { id: 'u7', name: 'Nusrat Sultana', email: 'nusrat.s@example.edu', role: 'Student', department: 'CSE', status: 'Pending verification', joined: 'May 2026', lastActive: 'Yesterday' },
  { id: 'u8', name: 'Dr. Sharmeen Akter', email: 'sharmeen.a@example.edu', role: 'Faculty', department: 'Public Health', status: 'Verified', joined: 'Jun 2026', lastActive: '31 min ago' },
  { id: 'u9', name: 'Mahin Rahman', email: 'mahin.r@example.edu', role: 'Student', department: 'EEE', status: 'Not verified', joined: 'Jul 2026', lastActive: '3 days ago' },
  { id: 'u10', name: 'Dr. Tanvir Hossain', email: 'tanvir.h@example.edu', role: 'Faculty', department: 'EEE', status: 'Verified', joined: 'Aug 2026', lastActive: '1 hour ago' },
  { id: 'u11', name: 'Raihan Kabir', email: 'raihan.k@example.edu', role: 'Student', department: 'CSE', status: 'Pending verification', joined: 'Nov 2026', lastActive: 'Now' },
  { id: 'u12', name: 'Samira Ahmed', email: 'samira.a@example.edu', role: 'Student', department: 'Pharmacy', status: 'Verified', joined: 'Nov 2026', lastActive: 'Yesterday' },
];

const sampleAdmins = [
  { id: 'ad1', name: 'Platform Administrator', username: 'admin_sample_01', email: 'admin.one@example.edu', role: 'ADMIN', scope: 'Platform administration', status: 'Active', lastSignIn: 'Now' },
  { id: 'ad2', name: 'Nadia Rahman', username: 'nadia_ops', email: 'nadia.ops@researchconnect.local', role: 'ADMIN', scope: 'Affiliation review', status: 'Active', lastSignIn: 'Today, 10:42 AM' },
  { id: 'ad3', name: 'Arif Hasan', username: 'arif_admin', email: 'arif.admin@researchconnect.local', role: 'ADMIN', scope: 'Research operations', status: 'Active', lastSignIn: 'Yesterday' },
  { id: 'ad4', name: 'Dr. Rafiq Ahmed', username: 'rafiq_admin', email: 'rafiq.admin@researchconnect.local', role: 'ADMIN', scope: 'Institutional oversight', status: 'Invited', lastSignIn: 'Not signed in' },
  { id: 'ad5', name: 'Tasmia Jahan', username: 'tasmia_mod', email: 'tasmia.mod@researchconnect.local', role: 'ADMIN', scope: 'Community moderation', status: 'Active', lastSignIn: '2 days ago' },
  { id: 'ad6', name: 'Dr. Sharmeen Akter', username: 'sharmeen_admin', email: 'sharmeen.admin@researchconnect.local', role: 'ADMIN', scope: 'Affiliation review', status: 'Active', lastSignIn: 'Nov 25, 2026' },
  { id: 'ad7', name: 'Tanvir Hossain', username: 'tanvir_admin', email: 'tanvir.admin@researchconnect.local', role: 'ADMIN', scope: 'Research operations', status: 'Suspended', lastSignIn: 'Nov 20, 2026' },
  { id: 'ad8', name: 'Nusrat Sultana', username: 'nusrat_admin', email: 'nusrat.admin@researchconnect.local', role: 'ADMIN', scope: 'Institutional oversight', status: 'Active', lastSignIn: 'Nov 19, 2026' },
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
const userStatus = [
  { label: 'Verified', value: MOCK_METRICS.verifiedUsers, color: '#55c89a' },
  { label: 'Pending verification', value: MOCK_METRICS.pendingUsers, color: '#e8b86b' },
  { label: 'Not verified', value: MOCK_METRICS.unverifiedUsers, color: '#e18b9d' },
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
    <article className={`acc-kpi acc-kpi-${tone}`} style={{ '--kpi-accent': color }}>
      <div className="acc-kpi-top">
        <span className="acc-kpi-heading"><span className="acc-kpi-icon">{icon}</span><small>{label}</small></span>
        <span className={`acc-kpi-source ${source === 'LIVE API' ? 'acc-kpi-source-live' : ''}`}>{source}</span>
      </div>
      <strong><CountUp value={loading ? null : value} /></strong>
      <span className="acc-kpi-foot">{foot}</span>
      <MetricMicroVisual variant={visual} color={color} />
    </article>
  );
}

function DonutPanel({ title, eyebrow, total, segments, note }) {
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
    <section className="acc-panel acc-chart-panel">
      <div className="acc-panel-heading"><div><span className="acc-eyebrow">{eyebrow}</span><h2>{title}</h2></div><span className="acc-sample-pill">SAMPLE</span></div>
      <div className="acc-donut-layout">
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
        <div className="acc-legend">{segments.map((segment) => <div className="acc-legend-row" key={segment.label}><span className="acc-legend-dot" style={{ background: segment.color }} /><span>{segment.label}</span><b><CountUp value={segment.value} duration={1400} /></b><small><CountUp value={Math.round((segment.value / safeTotal) * 100)} suffix="%" duration={1400} /></small></div>)}</div>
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
  const [userSearch, setUserSearch] = useState('');
  const [userRole, setUserRole] = useState('All');
  const [userStatusFilter, setUserStatusFilter] = useState('All');
  const [adminSearch, setAdminSearch] = useState('');
  const pendingCount = Number(queue?.totalElements || 0);
  const pendingItems = queue?.items || [];

  const filteredUsers = useMemo(() => sampleUsers.filter((user) => {
    const query = userSearch.trim().toLowerCase();
    const matchesQuery = !query || `${user.name} ${user.email} ${user.department}`.toLowerCase().includes(query);
    const matchesRole = userRole === 'All' || user.role === userRole;
    const matchesStatus = userStatusFilter === 'All' || user.status === userStatusFilter;
    return matchesQuery && matchesRole && matchesStatus;
  }), [userSearch, userRole, userStatusFilter]);

  const filteredAdmins = useMemo(() => sampleAdmins.filter((admin) => {
    const query = adminSearch.trim().toLowerCase();
    return !query || `${admin.name} ${admin.username} ${admin.email} ${admin.scope}`.toLowerCase().includes(query);
  }), [adminSearch]);

  const activeUserCount = MOCK_METRICS.activeUsers;
  const queuePercent = Math.min(100, Math.round((pendingCount / 20) * 100));

  return (
    <div className="acc-shell">
      <header className="acc-header">
        <div className="acc-header-copy">
          <div className="acc-kicker"><span className="acc-kicker-mark">RC</span> DIU · INSTITUTIONAL OPERATIONS</div>
          <h1>{bn ? 'কন্ট্রোল ও মনিটরিং সেন্টার' : 'Control & Monitoring Center'}</h1>
          <p>{bn ? 'ResearchConnect-এর research activity, user identity, administrator access এবং platform operations এক জায়গা থেকে পর্যবেক্ষণ করুন।' : 'A central view of research activity, user identity, administrator access and platform operations across ResearchConnect.'}</p>
        </div>
        <div className="acc-header-status">
          <span className="acc-status-live"><i /> {bn ? 'Authenticated backend session' : 'Authenticated backend session'}</span>
          <span className="acc-status-sample"><i /> {bn ? 'অন্যান্য analytics: sample data' : 'Other analytics: sample data'}</span>
          <div className="acc-admin-chip"><span>{(adminUsername || 'AD').slice(0, 2).toUpperCase()}</span><div><b>{adminUsername || 'Administrator'}</b><small>ADMIN · signed in</small></div></div>
        </div>
      </header>

      <div className="acc-truth-banner"><span className="acc-truth-icon">i</span><p><b>{bn ? 'ডেটা সোর্স সম্পর্কে' : 'Data-source transparency'}</b> — {bn ? 'Affiliation verification queue live backend data। Research, user totals, verified totals, active sessions এবং directory rows আপাতত illustrative sample data; এগুলো production database বা real-time traffic থেকে আসছে না।' : 'The affiliation-verification queue is live backend data. Research totals, user totals, verified counts, active sessions and directory rows are illustrative sample data—not production database counts or real-time traffic.'}</p></div>

      {error && <div className="acc-error" role="alert">{error}</div>}

      <section className="acc-kpi-grid" aria-label="Institutional metrics">
        <MetricCard icon="⌘" label="Total research" value={MOCK_METRICS.totalResearch} foot="All registered research records" tone="lilac" color="#8b5cf6" visual="bars" />
        <MetricCard icon="✓" label="Completed research" value={MOCK_METRICS.completedResearch} foot={<><CountUp value={Math.round(MOCK_METRICS.completedResearch / MOCK_METRICS.totalResearch * 100)} suffix="%" /> of total research</>} tone="green" color="#10b981" visual="single" />
        <MetricCard icon="◷" label="In-progress research" value={MOCK_METRICS.inProgressResearch} foot="Active research projects" tone="blue" color="#3b82f6" visual="bars" />
        <MetricCard icon="♙" label="Registered users" value={MOCK_METRICS.registeredUsers} foot="Student and faculty accounts" tone="pink" color="#ec4899" visual="line" />
        <MetricCard icon="◉" label="Verified users" value={MOCK_METRICS.verifiedUsers} foot={<><CountUp value={Math.round(MOCK_METRICS.verifiedUsers / MOCK_METRICS.registeredUsers * 100)} suffix="%" /> of registered users</>} tone="green" color="#10b981" visual="ring" />
        <MetricCard icon="⌁" label="Active now" value={activeUserCount} foot="Illustrative current visitors" tone="orange" color="#f59e0b" visual="bars" />
        <MetricCard icon="⏳" label="Affiliations awaiting review" value={pendingCount} loading={loading} foot="Pending private ID-card submissions" tone="yellow" color="#eab308" source="LIVE API" visual="line" />
        <MetricCard icon="♜" label="Admin accounts" value={MOCK_METRICS.adminAccounts} foot="Illustrative admin directory size" tone="neutral" color="#94a3b8" visual="ring" />
      </section>

      <div className="acc-section-intro"><div><span className="acc-eyebrow">INSTITUTIONAL INTELLIGENCE</span><h2>{bn ? 'Research ও user analytics' : 'Research & user analytics'}</h2></div><span className="acc-sample-note">Sample analytics · illustrative only</span></div>
      <section className="acc-chart-grid">
        <DonutPanel title="Research lifecycle" eyebrow="RESEARCH PORTFOLIO" total={MOCK_METRICS.totalResearch} segments={researchStatus} note="Distribution across completed, in-progress, planning and review stages." />
        <BarPanel title="Research submissions" eyebrow="RESEARCH GROWTH" data={researchMonths} unitLabel="New research records · last six months" note="Monthly sample submission volume." />
        <DonutPanel title="User verification" eyebrow="IDENTITY & TRUST" total={MOCK_METRICS.registeredUsers} segments={userStatus} note="Illustrative breakdown of verified, pending and not-verified accounts." />
        <LinePanel title="New user registrations" eyebrow="COMMUNITY GROWTH" data={userMonths} unitLabel="New registered users · last six months" note="Monthly sample registration trend, drawn as a smooth line graph." />
      </section>

      <div className="acc-section-intro"><div><span className="acc-eyebrow">RESEARCH OPERATIONS</span><h2>{bn ? 'Research registry' : 'Research registry'}</h2><p>Representative sample records only. The backend does not yet expose a global research registry or lifecycle analytics API.</p></div><span className="acc-sample-note">Sample records · <CountUp value={sampleResearch.length} /> shown</span></div>
      <section className="acc-panel acc-table-panel">
        <PanelHeading eyebrow="RECENT RESEARCH" title="Research portfolio overview" />
        <div className="acc-table-scroll"><table className="acc-table"><thead><tr><th>Research ID</th><th>Research title</th><th>Research lead</th><th>Department</th><th>Status</th><th>Updated</th></tr></thead><tbody>{sampleResearch.map((research) => <tr key={research.id}><td className="acc-mono">{research.id}</td><td><b>{research.title}</b></td><td>{research.lead}</td><td>{research.department}</td><td><StatusPill value={research.status} /></td><td>{research.updated}</td></tr>)}</tbody></table></div>
        <div className="acc-table-footnote">This is a sample research register. No research/project CRUD or aggregate endpoint is currently connected here.</div>
      </section>

      <div className="acc-operational-grid">
        <section className="acc-panel acc-queue-panel">
          <PanelHeading eyebrow="BACKEND · LIVE" title="Affiliation verification queue" action="Open verification queue" onAction={() => onNavigate('admin-verification')} />
          <div className="acc-queue-count-row"><div><strong><CountUp value={loading ? null : pendingCount} duration={1400} /></strong><span>pending review</span></div><span className="acc-live-badge"><i /> LIVE API</span></div>
          <div className="acc-queue-progress"><i style={{ width: `${queuePercent}%` }} /></div>
          <p className="acc-panel-note">Queue count and listed records are read from the protected Admin API. Progress indicator is a visual guide only, not a service-level target.</p>
          {loading ? <div className="acc-inline-loading">Loading protected queue…</div> : pendingItems.length ? <div className="acc-queue-list">{pendingItems.slice(0, 4).map((item) => <div className="acc-queue-row" key={item.verificationRecordId}><span className="acc-avatar">{(item.username || 'U').slice(0, 1).toUpperCase()}</span><div><b>{item.username || 'Researcher'}</b><small>{item.departmentName || item.programName || item.affiliationType || 'DIU affiliation'} · {item.institutionName || 'DIU'}</small></div><StatusPill value="Pending verification" /></div>)}</div> : !error ? <div className="acc-empty">No pending affiliation submissions returned by the backend.</div> : null}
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

      <div className="acc-section-intro"><div><span className="acc-eyebrow">USER INTELLIGENCE</span><h2>{bn ? 'User directory ও active sessions' : 'User directory & active sessions'}</h2><p>These records are sample data until Admin user-directory and presence APIs are implemented.</p></div><span className="acc-sample-note">Sample directory · read-only</span></div>
      <section className="acc-panel acc-directory-panel">
          <PanelHeading eyebrow="REGISTERED COMMUNITY" title={<>Users directory · <CountUp value={MOCK_METRICS.registeredUsers} /></>} />
        <div className="acc-directory-toolbar"><input aria-label="Search sample users" placeholder="Search name, email or department…" value={userSearch} onChange={(event) => setUserSearch(event.target.value)} /><select aria-label="Filter sample users by role" value={userRole} onChange={(event) => setUserRole(event.target.value)}><option value="All">All roles</option><option value="Student">Students</option><option value="Faculty">Faculty</option></select><select aria-label="Filter sample users by status" value={userStatusFilter} onChange={(event) => setUserStatusFilter(event.target.value)}><option value="All">All verification states</option><option value="Verified">Verified</option><option value="Pending verification">Pending verification</option><option value="Not verified">Not verified</option></select></div>
        <div className="acc-table-scroll"><table className="acc-table"><thead><tr><th>User</th><th>Role</th><th>Department</th><th>Affiliation status</th><th>Joined</th><th>Last seen</th></tr></thead><tbody>{filteredUsers.map((user) => <tr key={user.id}><td><div className="acc-person-cell"><span className="acc-avatar">{user.name.split(/\s+/).map((part) => part[0]).slice(0, 2).join('').toUpperCase()}</span><span><b>{user.name}</b><small>{user.email}</small></span></div></td><td>{user.role}</td><td>{user.department}</td><td><StatusPill value={user.status} /></td><td>{user.joined}</td><td>{user.lastActive}</td></tr>)}</tbody></table>{filteredUsers.length === 0 && <div className="acc-empty">No sample users match these filters.</div>}</div>
        <div className="acc-table-footnote">Showing <CountUp value={filteredUsers.length} /> of {sampleUsers.length} representative sample users. Search and filters apply to these sample rows only—not the full {MOCK_METRICS.registeredUsers.toLocaleString('en-US')} user count.</div>
      </section>

      <div className="acc-lower-grid">
        <section className="acc-panel acc-session-panel">
          <PanelHeading eyebrow="PRESENCE MONITOR" title="Currently active users" />
          <div className="acc-session-summary"><strong><CountUp value={activeUserCount} duration={1400} /></strong><div><b>Active now</b><small>Illustrative sessions · not live presence</small></div><span className="acc-sample-pill">SAMPLE</span></div>
          <div className="acc-session-list">{activeSessions.map((session) => <div className="acc-session-row" key={session.id}><span className="acc-presence-dot" /><div className="acc-session-user"><b>{session.name}</b><small>{session.role} · {session.location}</small></div><div className="acc-session-context"><b>{session.page}</b><small>{session.device} · {session.duration}</small></div></div>)}</div>
          <div className="acc-table-footnote">Showing {activeSessions.length} sample sessions out of {activeUserCount}. Real online status requires a heartbeat/WebSocket or session-presence API.</div>
        </section>

        <section className="acc-panel acc-admin-directory">
          <PanelHeading eyebrow="PRIVILEGED ACCESS" title={<>Admin directory · <CountUp value={MOCK_METRICS.adminAccounts} /></>} />
          <div className="acc-directory-toolbar acc-admin-search"><input aria-label="Search sample administrators" placeholder="Search admin name, username or scope…" value={adminSearch} onChange={(event) => setAdminSearch(event.target.value)} /></div>
          <div className="acc-admin-list">{filteredAdmins.map((admin) => <div className="acc-admin-row" key={admin.id}><span className="acc-admin-avatar">{admin.name.split(/\s+/).map((part) => part[0]).slice(0, 2).join('').toUpperCase()}</span><div className="acc-admin-person"><b>{admin.name}</b><small>@{admin.username} · {admin.scope}</small><small>{admin.email}</small></div><div className="acc-admin-state"><StatusPill value={admin.status} /><small>{admin.lastSignIn}</small></div></div>)}</div>
          <div className="acc-table-footnote">All administrator rows and scopes are sample data. Actual authorization is enforced by the backend ADMIN role; no admin-management API is connected.</div>
        </section>
      </div>

      <section className="acc-panel acc-control-notes">
        <PanelHeading eyebrow="CONTROL PLANE · CURRENT COVERAGE" title="Operational controls & missing APIs" />
        <div className="acc-control-grid">
          <div><span className="acc-control-check">✓</span><b>Affiliation review</b><small>Live API · queue, private document preview, approve/reject and per-case audit.</small><button type="button" onClick={() => onNavigate('admin-verification')}>Open queue →</button></div>
          <div><span className="acc-control-check">✓</span><b>Authenticated Admin session</b><small>Live backend role and server-side authorization. Admin login uses the normal login endpoint.</small><button type="button" onClick={() => onNavigate('settings')}>Workspace settings →</button></div>
          <div><span className="acc-control-sample">S</span><b>Research & user analytics</b><small>Sample only · aggregate research/user statistics and global event feed APIs are not available yet.</small><span className="acc-coming-soon">BACKEND API NEEDED</span></div>
          <div><span className="acc-control-sample">S</span><b>User/Admin management</b><small>Sample only · user list, admin list, suspend/restore, role management and online presence APIs are not available yet.</small><span className="acc-coming-soon">BACKEND API NEEDED</span></div>
        </div>
      </section>
    </div>
  );
}
