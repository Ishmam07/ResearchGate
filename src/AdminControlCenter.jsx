import React, { useEffect, useRef, useState } from 'react';
import { researchGateApi as api } from './api.js';
import './admin-control-center.css';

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

const ACCOUNT_COLORS = {
  ACTIVE: '#55c89a',
  DEACTIVATED: '#e8b86b',
  SUSPENDED: '#e18b9d',
  DELETED: '#94a3b8',
};

const AFFILIATION_COLORS = {
  VERIFIED: '#55c89a',
  PENDING: '#e8b86b',
  REJECTED: '#e18b9d',
  EXPIRED: '#94a3b8',
};

const OPPORTUNITY_COLORS = {
  OPEN: '#55c89a',
  DRAFT: '#8b5cf6',
  PAUSED: '#e8b86b',
  FILLED: '#65bde8',
  COMPLETED: '#14b8a6',
  CANCELLED: '#e18b9d',
  ARCHIVED: '#94a3b8',
};

function CountUp({ value, duration = 1400, suffix = '', className }) {
  const target = value === null || value === undefined ? null : Number(value);
  const [displayValue, setDisplayValue] = useState(0);
  const currentValue = useRef(0);

  useEffect(() => {
    if (target === null || !Number.isFinite(target)) return undefined;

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

function MetricCard({ icon, label, value, foot, tone, color, source = 'LIVE API', visual = 'bars', loading = false }) {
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

function DonutPanel({ title, eyebrow, total, segments, note, loading = false }) {
  const safeTotal = Math.max(Number(total) || 0, 1);
  const circumference = 2 * Math.PI * 78;
  let cursor = 0;
  const arcs = segments.map((segment, index) => {
    const fullLength = (Math.max(0, Number(segment.value) || 0) / safeTotal) * circumference;
    const arc = { ...segment, index, offset: cursor, length: Math.max(0, fullLength - 7) };
    cursor += fullLength;
    return arc;
  });

  return (
    <section className="acc-panel acc-chart-panel" aria-busy={loading || undefined}>
      <div className="acc-panel-heading"><div><span className="acc-eyebrow">{eyebrow}</span><h2>{title}</h2></div><span className="acc-sample-pill acc-live-pill">LIVE API</span></div>
      <div className="acc-donut-layout" aria-busy={loading || undefined}>
        {loading ? (
          <div className="acc-donut acc-donut-loading" role="status" aria-label={`Loading ${title.toLowerCase()} metrics`}>
            <span className="acc-donut-skeleton-ring" />
            <div className="acc-donut-hole"><span className="acc-skeleton acc-skeleton-donut-center" /><small>Total</small></div>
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
          <div className="acc-legend-skeleton" role="status" aria-label={`Loading ${title.toLowerCase()} breakdown`}>
            {segments.map((segment) => <div className="acc-legend-skeleton-row" key={segment.label}><i className="acc-skeleton acc-skeleton-dot" /><i className="acc-skeleton" /><i className="acc-skeleton acc-skeleton-value" /><i className="acc-skeleton acc-skeleton-percent" /></div>)}
          </div>
        ) : (
          <div className="acc-legend">{segments.map((segment) => <div className="acc-legend-row" key={segment.label}><span className="acc-legend-dot" style={{ background: segment.color }} /><span>{segment.label}</span><b><CountUp value={segment.value} duration={1400} /></b><small><CountUp value={Math.round(((Number(segment.value) || 0) / safeTotal) * 100)} suffix="%" duration={1400} /></small></div>)}</div>
        )}
      </div>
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

function LinePanel({ title, eyebrow, data, note, unitLabel, loading = false }) {
  const max = Math.max(...data.map((item) => Number(item.value) || 0), 1);
  const points = data.map((item, index) => ({
    ...item,
    x: 38 + (index * (394 / Math.max(1, data.length - 1))),
    y: 160 - (((Number(item.value) || 0) / max) * 116),
  }));
  const linePath = smoothLinePath(points);
  const areaPath = points.length ? `${linePath} L ${points[points.length - 1].x} 174 L ${points[0].x} 174 Z` : '';
  const periodTotal = data.reduce((sum, item) => sum + (Number(item.value) || 0), 0);
  const axisValues = [max, Math.round(max * 2 / 3), Math.round(max / 3), 0];

  return (
    <section className="acc-panel acc-chart-panel acc-line-panel" aria-busy={loading || undefined}>
      <div className="acc-panel-heading"><div><span className="acc-eyebrow">{eyebrow}</span><h2>{title}</h2></div><span className="acc-sample-pill acc-live-pill">LIVE API</span></div>
      {loading ? (
        <div className="acc-donut-layout" role="status" aria-label="Loading registration trend"><span className="acc-skeleton acc-skeleton-copy" /></div>
      ) : (
        <>
          <div className="acc-line-summary"><strong><CountUp value={periodTotal} duration={1400} /></strong><span>registrations in this period</span></div>
          <svg className="acc-line-chart" viewBox="0 0 470 190" role="img" aria-label={`${title}: ${data.map((item) => `${item.month} ${item.value}`).join(', ')}`}>
            <defs>
              <linearGradient id="acc-line-fill" x1="0" x2="0" y1="0" y2="1"><stop offset="0%" stopColor="#8b5cf6" stopOpacity=".30"/><stop offset="100%" stopColor="#8b5cf6" stopOpacity="0"/></linearGradient>
            </defs>
            {[44, 82, 120, 158].map((y, index) => <g key={y}><line className="acc-line-grid" x1="28" x2="448" y1={y} y2={y} /><g className="acc-line-axis"><text x="2" y={y + 3}>{axisValues[index]}</text></g></g>)}
            {areaPath && <path className="acc-line-area" d={areaPath} />}
            {linePath && <path className="acc-line-path" pathLength="1200" d={linePath} />}
            {points.map((point) => <g key={point.month}><circle className="acc-line-point-halo" cx={point.x} cy={point.y} r="7"/><circle className="acc-line-point" cx={point.x} cy={point.y} r="3.5"/></g>)}
          </svg>
          <div className="acc-line-data-row">{data.map((item) => <div key={item.month}><b><CountUp value={item.value} duration={1400} /></b><small>{item.month}</small></div>)}</div>
        </>
      )}
      <div className="acc-chart-unit">{unitLabel}</div>
      <p className="acc-panel-note">{note}</p>
    </section>
  );
}

function PanelHeading({ eyebrow, title, action, onAction }) {
  return <div className="acc-panel-heading"><div><span className="acc-eyebrow">{eyebrow}</span><h2>{title}</h2></div>{action && <button className="acc-text-button" type="button" onClick={onAction}>{action} <span>→</span></button>}</div>;
}

function StatusPill({ value }) {
  const tone = value === 'Verified' || value === 'Active' || value === 'Open' ? 'good' : value === 'Pending review' || value === 'Draft' || value === 'Paused' ? 'pending' : value === 'Suspended' || value === 'Rejected' || value === 'Cancelled' ? 'bad' : 'neutral';
  return <span className={`acc-status-pill acc-status-${tone}`}>{value}</span>;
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
      .then((response) => {
        if (active) setOverview(response);
      })
      .catch((requestError) => {
        if (!active) return;
        setOverview(null);
        setOverviewError(requestError?.message || 'Live institutional monitoring data could not be loaded.');
      })
      .finally(() => {
        if (!active) return;
        const remaining = Math.max(0, minSkeletonVisibleMs - (Date.now() - requestStartedAt));
        loadingTimer = window.setTimeout(() => {
          if (active) setOverviewLoading(false);
        }, remaining);
      });

    return () => {
      active = false;
      if (loadingTimer !== null) window.clearTimeout(loadingTimer);
    };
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
  const affiliationCounts = {
    VERIFIED: readCount(studentAffiliations, 'VERIFIED') + readCount(facultyAffiliations, 'VERIFIED'),
    PENDING: readCount(studentAffiliations, 'PENDING') + readCount(facultyAffiliations, 'PENDING'),
    REJECTED: readCount(studentAffiliations, 'REJECTED') + readCount(facultyAffiliations, 'REJECTED'),
    EXPIRED: readCount(studentAffiliations, 'EXPIRED') + readCount(facultyAffiliations, 'EXPIRED'),
  };
  const affiliationSegments = AFFILIATION_STATUS_ORDER.map((status) => ({
    label: AFFILIATION_STATUS_LABELS[status],
    value: affiliationCounts[status],
    color: AFFILIATION_COLORS[status],
  }));
  const opportunitySegments = makeStatusSegments(opportunities, OPPORTUNITY_STATUS_ORDER, OPPORTUNITY_STATUS_LABELS, OPPORTUNITY_COLORS);
  const monthlyRegistrations = (overview?.monthlyRegistrations || []).map((item) => ({
    month: formatMonthLabel(item.month),
    value: Number(item.registrations || 0),
  }));
  const recentAdminActions = overview?.recentAdminActions || [];
  const queuePercent = Math.min(100, Math.round((pendingCount / 20) * 100));

  return (
    <div className="acc-shell">
      <header className="acc-header">
        <div className="acc-header-copy">
          <div className="acc-kicker"><span className="acc-kicker-mark">RC</span> DIU · INSTITUTIONAL OPERATIONS</div>
          <h1>{bn ? 'কন্ট্রোল ও মনিটরিং সেন্টার' : 'Control & Monitoring Center'}</h1>
          <p>{bn ? 'Research Gate-এর account, affiliation, opportunity এবং administrative activity এক জায়গা থেকে পর্যবেক্ষণ করুন।' : 'A live institutional view of accounts, affiliations, research opportunities and administrative actions across Research Gate.'}</p>
        </div>
        <div className="acc-header-status">
          <span className="acc-status-live"><i /> {bn ? 'Authenticated backend session' : 'Authenticated backend session'}</span>
          <span className="acc-status-sample"><i /> {bn ? 'Presence tracking unavailable' : 'Online presence not tracked'}</span>
          <div className="acc-admin-chip"><span>{(adminUsername || 'AD').slice(0, 2).toUpperCase()}</span><div><b>{adminUsername || 'Administrator'}</b><small>ADMIN · signed in</small></div></div>
        </div>
      </header>

      <div className="acc-truth-banner">
        <span className="acc-truth-icon">i</span>
        <p><b>{bn ? 'ডেটা সোর্স সম্পর্কে' : 'Data-source transparency'}</b> — {bn ? 'Account, affiliation, opportunity, monthly registration এবং recent admin action একটি protected monitoring API থেকে আসে। Live online presence ও research-project registry এখনো নেই।' : 'Account, affiliation, opportunity, monthly registration and recent administrative-action metrics come from one protected monitoring API. Live online presence and a separate research-project registry are not currently available.'}</p>
      </div>

      {overviewError && <div className="acc-error" role="alert">{overviewError}</div>}
      {error && <div className="acc-error" role="alert">{error}</div>}

      <div className="acc-section-intro">
        <div><span className="acc-eyebrow">MONITORING SNAPSHOT</span><h2>{bn ? 'প্রতিষ্ঠানের বর্তমান অবস্থা' : 'Institutional snapshot'}</h2><p>{overview?.generatedAt ? `Generated ${formatDateTime(overview.generatedAt, language)}` : 'Live data from the protected Admin monitoring API.'}</p></div>
        <button className="acc-secondary-button" type="button" onClick={() => setRefreshVersion((current) => current + 1)} disabled={overviewLoading}>{overviewLoading ? 'Refreshing…' : 'Refresh metrics'} <span>↻</span></button>
      </div>

      <section className="acc-admin-quick-actions" aria-label={bn ? 'দ্রুত Admin কাজ' : 'Quick Admin actions'} aria-busy={overviewLoading || loading || undefined}>
        <button type="button" className="acc-admin-action-card" onClick={() => onNavigate('admin-users')}>
          <span className="acc-admin-action-icon acc-action-users">♙</span>
          <span className="acc-admin-action-copy"><b>{bn ? 'অ্যাকাউন্ট পরিচালনা' : 'Manage accounts'}</b><small>{bn ? 'Student ও Faculty search, status ও lifecycle' : 'Search Students/Faculty, inspect details and manage lifecycle'}</small><em>{overviewLoading ? <span className="acc-skeleton acc-skeleton-copy" role="status" aria-label="Loading account counts" /> : `${Number(students?.total || 0).toLocaleString()} Students · ${Number(faculty?.total || 0).toLocaleString()} Faculty`}</em></span>
          <span className="acc-admin-action-arrow" aria-hidden="true">↗</span>
        </button>
        <button type="button" className="acc-admin-action-card" onClick={() => onNavigate('admin-verification')}>
          <span className="acc-admin-action-icon acc-action-review">✓</span>
          <span className="acc-admin-action-copy"><b>{bn ? 'Affiliation review' : 'Review affiliations'}</b><small>{bn ? 'Private ID-card review ও approve/reject' : 'Review private ID cards and record decisions'}</small><em>{loading ? <span className="acc-skeleton acc-skeleton-copy acc-skeleton-copy-wide" role="status" aria-label="Loading queue count" /> : `${pendingCount.toLocaleString()} pending review`}</em></span>
          <span className="acc-admin-action-arrow" aria-hidden="true">↗</span>
        </button>
        <button type="button" className="acc-admin-action-card" onClick={() => onNavigate('admin-audit')}>
          <span className="acc-admin-action-icon acc-action-audit">⌁</span>
          <span className="acc-admin-action-copy"><b>{bn ? 'Audit history' : 'Audit history'}</b><small>{bn ? 'Affiliation decision-এর retained audit' : 'Inspect retained affiliation decision records'}</small><em>Read-only · protected API</em></span>
          <span className="acc-admin-action-arrow" aria-hidden="true">↗</span>
        </button>
      </section>

      <section className="acc-kpi-grid acc-kpi-grid-live" aria-label="Live institutional metrics" aria-busy={overviewLoading || undefined}>
        <MetricCard icon="♙" label="Student accounts" value={students?.total ?? null} loading={overviewLoading} foot="Role-based account count · LIVE API" tone="pink" color="#ec4899" visual="line" />
        <MetricCard icon="◉" label="Faculty accounts" value={faculty?.total ?? null} loading={overviewLoading} foot="Role-based account count · LIVE API" tone="green" color="#10b981" visual="ring" />
        <MetricCard icon="♜" label="Admin accounts" value={administrators?.total ?? null} loading={overviewLoading} foot="Separate administrator role cohort" tone="neutral" color="#94a3b8" visual="ring" />
        <MetricCard icon="⌁" label="Research opportunities" value={opportunities?.total ?? null} loading={overviewLoading} foot="Opportunity records · not research projects" tone="blue" color="#3b82f6" visual="bars" />
      </section>

      <div className="acc-section-intro"><div><span className="acc-eyebrow">INSTITUTIONAL INTELLIGENCE</span><h2>{bn ? 'Account, affiliation ও opportunity analytics' : 'Account, affiliation & opportunity analytics'}</h2></div><span className="acc-live-badge"><i /> LIVE API</span></div>
      <section className="acc-chart-grid">
        <DonutPanel
          title="Opportunity lifecycle"
          eyebrow="RESEARCH OPPORTUNITIES"
          total={opportunities?.total ?? 0}
          segments={opportunitySegments}
          loading={overviewLoading}
          note="Live opportunity records grouped by their current lifecycle status. These are collaboration opportunities, not a research-project registry."
        />
        <DonutPanel
          title="Affiliation verification"
          eyebrow="IDENTITY & TRUST"
          total={affiliationTotal}
          segments={affiliationSegments}
          loading={overviewLoading}
          note="Current Student and Faculty affiliation records grouped by verification status. Email OTP verification is a separate mailbox check."
        />
        <LinePanel
          title="New user registrations"
          eyebrow="COMMUNITY GROWTH"
          data={monthlyRegistrations}
          loading={overviewLoading}
          unitLabel="New Student/Faculty registrations · last six months"
          note="Live monthly registration counts from the monitoring API. Each account is counted once per month when it has a Student or Faculty role; a mixed Student/Faculty account is counted once."
        />
      </section>

      <div className="acc-operational-grid">
        <section className="acc-panel acc-queue-panel" aria-busy={loading || undefined}>
          <PanelHeading eyebrow="BACKEND · LIVE" title="Affiliation verification queue" action="Open verification queue" onAction={() => onNavigate('admin-verification')} />
          <div className="acc-queue-count-row"><div>{loading ? <span className="acc-skeleton acc-skeleton-queue-count" aria-hidden="true" /> : <strong><CountUp value={pendingCount} duration={1400} /></strong>}<span>pending review</span></div><span className="acc-live-badge"><i /> LIVE API</span></div>
          <div className={`acc-queue-progress ${loading ? 'is-loading' : ''}`} aria-hidden={loading || undefined}><i style={{ width: `${queuePercent}%` }} /></div>
          <p className="acc-panel-note">Queue count and listed records are read from the protected Admin API. Progress indicator is a visual guide only, not a service-level target.</p>
          {loading ? <div className="acc-queue-skeleton" aria-busy="true" role="status" aria-label={bn ? 'Verification queue লোড হচ্ছে' : 'Loading affiliation verification queue'}>
            {Array.from({ length: 3 }, (_, index) => <div className="acc-queue-skeleton-row" key={index}><i className="acc-skeleton acc-queue-skeleton-avatar" /><span className="acc-queue-skeleton-copy"><i className="acc-skeleton"/><i className="acc-skeleton"/></span><i className="acc-skeleton acc-queue-skeleton-status" /></div>)}
            <span className="rc-admin-sr-only">Review records are being fetched from the protected Admin API.</span>
          </div> : pendingItems.length ? <div className="acc-queue-list">{pendingItems.slice(0, 4).map((item) => <div className="acc-queue-row" key={item.verificationRecordId}><span className="acc-avatar">{(item.username || 'U').slice(0, 1).toUpperCase()}</span><div><b>{item.username || 'Researcher'}</b><small>{item.departmentName || item.programName || item.affiliationType || 'DIU affiliation'} · {item.institutionName || 'DIU'}</small></div><StatusPill value="Pending review" /></div>)}</div> : !error ? <div className="acc-empty">No pending affiliation submissions returned by the backend.</div> : null}
          <button className="acc-primary-button" type="button" onClick={() => onNavigate('admin-verification')}>Review verification cases <span>→</span></button>
        </section>

        <section className="acc-panel acc-activity-panel" aria-busy={overviewLoading || undefined}>
          <PanelHeading eyebrow="AUDITED · LIVE" title="Recent administrative actions" action="Open audit history" onAction={() => onNavigate('admin-audit')} />
          <span className="acc-sample-pill acc-live-pill acc-activity-label">LIVE AUDIT EVENTS</span>
          {overviewLoading ? (
            <div className="acc-queue-skeleton" role="status" aria-label="Loading administrative activity">
              {Array.from({ length: 4 }, (_, index) => <div className="acc-queue-skeleton-row" key={index}><i className="acc-skeleton acc-queue-skeleton-avatar" /><span className="acc-queue-skeleton-copy"><i className="acc-skeleton"/><i className="acc-skeleton"/></span><i className="acc-skeleton acc-queue-skeleton-status" /></div>)}
            </div>
          ) : recentAdminActions.length ? (
            <div className="acc-event-list">{recentAdminActions.map((event, index) => <div className="acc-event-row" key={`${event.category}-${event.actionType}-${event.occurredAt}-${index}`}>
              <span className={`acc-event-dot acc-event-${eventTone(event)}`} />
              <div><span className="acc-event-type">{formatActionCategory(event.category)}</span><b>{formatActionType(event.actionType)}</b><small>{event.actorUsername || 'Administrator'}</small></div>
              <time dateTime={event.occurredAt}>{formatDateTime(event.occurredAt, language)}</time>
            </div>)}</div>
          ) : <div className="acc-empty">No administrative audit events are available yet.</div>}
          <p className="acc-panel-note">Only retained account-lifecycle and affiliation-verification audit events are shown. This is not a complete platform-wide activity stream.</p>
          <button className="acc-secondary-button" type="button" onClick={() => onNavigate('admin-audit')}>Open affiliation audit history <span>→</span></button>
        </section>
      </div>

      <div className="acc-section-intro"><div><span className="acc-eyebrow">USER INTELLIGENCE</span><h2>{bn ? 'Live account directory' : 'Live account directory'}</h2><p>Counts below are role-based cohorts from the protected monitoring API. A person holding multiple roles may appear in more than one cohort.</p></div><span className="acc-live-badge"><i /> LIVE API</span></div>
      <section className="acc-panel acc-account-console" aria-busy={overviewLoading || undefined}>
        {overviewError && <div className="acc-error" role="alert">{overviewError}</div>}
        <div className="acc-account-counts">
          <div><span>Students</span><b>{overviewLoading ? <span className="acc-skeleton acc-skeleton-metric" /> : <CountUp value={students?.total ?? null} />}</b><small>{students ? accountStatusFoot(students) : 'Live directory total'}</small></div>
          <div><span>Faculty</span><b>{overviewLoading ? <span className="acc-skeleton acc-skeleton-metric" /> : <CountUp value={faculty?.total ?? null} />}</b><small>{faculty ? accountStatusFoot(faculty) : 'Live directory total'}</small></div>
          <div><span>Administrators</span><b>{overviewLoading ? <span className="acc-skeleton acc-skeleton-metric" /> : <CountUp value={administrators?.total ?? null} />}</b><small>{administrators ? accountStatusFoot(administrators) : 'Separate Admin directory'}</small></div>
        </div>
        <div className="acc-account-console-foot"><div><b>Account lifecycle controls</b><p>Search and filter live accounts, inspect profile and affiliation details, deactivate/reactivate eligible Student or Faculty accounts, pseudonymize an account, and review its lifecycle audit history. Admin accounts are separately listed read-only.</p></div><button className="acc-primary-button" type="button" onClick={() => onNavigate('admin-users')}>Open account management <span>→</span></button></div>
      </section>

      <div className="acc-lower-grid">
        <section className="acc-panel acc-session-panel">
          <PanelHeading eyebrow="PRESENCE MONITOR" title="Online presence is not available" />
          <div className="acc-session-summary"><strong>—</strong><div><b>Not tracked</b><small>No heartbeat or live session-presence feed is connected.</small></div><span className="acc-sample-pill">NOT AVAILABLE</span></div>
          <p className="acc-panel-note">Account status and last-login timestamps do not prove that a user is online now. Live presence would require a dedicated heartbeat, WebSocket or session-presence service.</p>
        </section>
      </div>

      <section className="acc-panel acc-control-notes">
        <PanelHeading eyebrow="CONTROL PLANE · CURRENT COVERAGE" title="Operational controls & data coverage" />
        <div className="acc-control-grid">
          <div><span className="acc-control-check">✓</span><b>Affiliation review</b><small>Live API · queue, private document preview, approve/reject and per-case audit.</small><button type="button" onClick={() => onNavigate('admin-verification')}>Open queue →</button></div>
          <div><span className="acc-control-check">✓</span><b>Authenticated Admin session</b><small>Live backend role and server-side authorization. Admin login uses the normal login endpoint.</small><button type="button" onClick={() => onNavigate('settings')}>Workspace settings →</button></div>
          <div><span className="acc-control-check">✓</span><b>Institutional monitoring</b><small>Live API · role-based account totals, account status, affiliation status, opportunity lifecycle, monthly registrations and retained Admin audit actions.</small><span className="acc-live-badge"><i /> LIVE API</span></div>
          <div><span className="acc-control-check">✓</span><b>User account lifecycle</b><small>Live API · searchable/paginated Student and Faculty directories, explicit reason/confirmation, deactivation, reactivation, pseudonymization and lifecycle audit history. Admin accounts remain read-only.</small><button type="button" onClick={() => onNavigate('admin-users')}>Open account management →</button></div>
          <div><span className="acc-control-sample">S</span><b>Online presence</b><small>No heartbeat/WebSocket or live session-presence API is connected.</small><span className="acc-coming-soon">FUTURE API</span></div>
          <div><span className="acc-control-sample">S</span><b>Research project registry</b><small>The current backend exposes collaboration opportunities, not a separate global research-project registry.</small><span className="acc-coming-soon">NOT IN CURRENT API</span></div>
        </div>
      </section>
    </div>
  );
}
