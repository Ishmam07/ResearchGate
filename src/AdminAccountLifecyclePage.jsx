import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { researchGateApi as api } from './api.js';
import './admin-account-lifecycle.css';
import './ui-controls.css';

const EMPTY_PAGE = { items: [], page: 0, size: 20, totalElements: 0, totalPages: 0, first: true, last: true, hasNext: false };
const STATUS_OPTIONS = ['ACTIVE', 'SUSPENDED', 'DEACTIVATED'];
const VERIFICATION_OPTIONS = ['PENDING', 'VERIFIED', 'REJECTED', 'EXPIRED'];
const ACTIONS = {
  DEACTIVATE: { label: 'Deactivate account', confirmation: 'DEACTIVATE', description: 'Temporarily deactivate this account. The action will be recorded in the lifecycle audit history.', danger: false },
  REACTIVATE: { label: 'Reactivate account', confirmation: 'REACTIVATE', description: 'Restore an eligible deactivated account to active status. The action will be audited.', danger: false },
  DELETE: { label: 'Pseudonymize account', confirmation: 'DELETE', description: 'Irreversibly pseudonymize direct identifiers and remove private ID-card bytes. Historical relationships and audit records are retained in deidentified form.', danger: true },
};

function isBn(language) { return language === 'bn'; }
function displayDate(value, language = 'en') {
  if (!value) return isBn(language) ? 'নেই' : 'Not available';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return isBn(language) ? 'নেই' : 'Not available';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-BD', {
    dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Dhaka',
  }).format(date);
}
function prettyStatus(value) {
  return String(value || 'UNKNOWN').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
}
function initials(value) {
  return String(value || '?').trim().split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase() || '?';
}
function statusTone(value) {
  if (value === 'ACTIVE' || value === 'VERIFIED' || value === 'ACCOUNT_REACTIVATED') return 'good';
  if (value === 'PENDING' || value === 'DEACTIVATED' || value === 'ACCOUNT_DEACTIVATED') return 'pending';
  if (value === 'SUSPENDED' || value === 'REJECTED' || value === 'DELETED' || value === 'ACCOUNT_PSEUDONYMIZED') return 'danger';
  return 'neutral';
}
function StatusBadge({ value }) {
  return <span className={`ral-status ral-status-${statusTone(value)}`}>{prettyStatus(value)}</span>;
}

function DirectoryTableSkeleton({ directoryType, language }) {
  const bn = language === 'bn';
  const headers = directoryType === 'ADMIN'
    ? [bn ? 'অ্যাকাউন্ট' : 'Account', 'Status', bn ? 'বিভাগ' : 'Department', bn ? 'নিবন্ধিত' : 'Registered', bn ? 'শেষ লগইন' : 'Last login', 'Access']
    : [bn ? 'ব্যবহারকারী' : 'Account', 'Status', bn ? 'Affiliation' : 'Affiliation', bn ? 'বিভাগ / প্রোগ্রাম' : 'Department / program', bn ? 'নিবন্ধিত' : 'Registered', bn ? 'শেষ লগইন' : 'Last login', 'Action'];
  return <div className="ral-table-wrap ral-skeleton-table-wrap" aria-busy="true" role="status" aria-label={bn ? 'Account directory লোড হচ্ছে' : 'Loading account directory'}>
    <table className="ral-table"><thead><tr>{headers.map((header, index) => <th key={`${header}-${index}`}>{header}</th>)}</tr></thead><tbody>
      {Array.from({ length: 6 }, (_, row) => <tr key={row}>
        <td><div className="ral-skeleton-user"><span className="ral-skeleton-block ral-skeleton-avatar"/><span className="ral-skeleton-user-lines"><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-wide"/><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-medium"/><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-short"/></span></div></td>
        <td><i className="ral-skeleton-block ral-skeleton-pill"/></td>
        {directoryType !== 'ADMIN' && <td><i className="ral-skeleton-block ral-skeleton-pill ral-skeleton-pill-short"/></td>}
        <td><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-medium"/><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-short"/></td>
        <td><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-medium"/></td>
        <td><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-short"/></td>
        <td><i className="ral-skeleton-block ral-skeleton-button"/></td>
      </tr>)}
    </tbody></table>
    <span className="ral-sr-only">{bn ? 'নিরাপদ API থেকে account data আনা হচ্ছে।' : 'Account records are being fetched from the protected API.'}</span>
  </div>;
}

function DetailsSkeleton({ language }) {
  const bn = language === 'bn';
  return <div className="ral-details-skeleton" aria-busy="true" role="status" aria-label={bn ? 'Account details লোড হচ্ছে' : 'Loading account details'}>
    <div className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-wide" />
    <div className="ral-detail-grid">{Array.from({ length: 6 }, (_, index) => <div key={index}><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-short"/><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-medium"/></div>)}</div>
    <div className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-wide" />
    <div className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-full" />
    <div className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-full" />
    <div className="ral-details-skeleton-actions">{Array.from({ length: 3 }, (_, index) => <i key={index} className="ral-skeleton-block ral-skeleton-button"/>)}</div>
    <span className="ral-sr-only">{bn ? 'Account details আনা হচ্ছে।' : 'Account details are being loaded.'}</span>
  </div>;
}

function AuditSkeleton({ language }) {
  const bn = language === 'bn';
  return <div className="ral-audit-skeleton" aria-busy="true" role="status" aria-label={bn ? 'Audit history লোড হচ্ছে' : 'Loading audit history'}>
    {Array.from({ length: 4 }, (_, index) => <div className="ral-audit-skeleton-event" key={index}><div><i className="ral-skeleton-block ral-skeleton-pill"/><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-short"/></div><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-medium"/><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-full"/><i className="ral-skeleton-block ral-skeleton-line ral-skeleton-line-short"/></div>)}
    <span className="ral-sr-only">{bn ? 'Audit history আনা হচ্ছে।' : 'Audit events are being loaded.'}</span>
  </div>;
}

export default function AdminAccountLifecyclePage({ language = 'en' }) {
  const bn = isBn(language);
  const [directoryType, setDirectoryType] = useState('STUDENT');
  const [queryDraft, setQueryDraft] = useState('');
  const [query, setQuery] = useState('');
  const [accountStatus, setAccountStatus] = useState('');
  const [verificationStatus, setVerificationStatus] = useState('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [refreshKey, setRefreshKey] = useState(0);
  const [keepDeletedAuditId, setKeepDeletedAuditId] = useState('');
  const [auditLookupId, setAuditLookupId] = useState('');
  const [auditLookup, setAuditLookup] = useState(null);
  const [auditLookupLoading, setAuditLookupLoading] = useState(false);
  const [auditLookupError, setAuditLookupError] = useState('');
  const [directory, setDirectory] = useState(EMPTY_PAGE);
  const [administratorDirectory, setAdministratorDirectory] = useState(EMPTY_PAGE);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedUser, setSelectedUser] = useState(null);
  const [details, setDetails] = useState(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState('');
  const [auditPage, setAuditPage] = useState(null);
  const [auditLoading, setAuditLoading] = useState(false);
  const [actionType, setActionType] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [reason, setReason] = useState('');
  const [actionBusy, setActionBusy] = useState(false);
  const [actionError, setActionError] = useState('');
  const [notice, setNotice] = useState('');

  const closeSelectedUser = useCallback(() => {
    if (actionBusy) return;
    setSelectedUser(null); setDetails(null); setAuditPage(null); setActionType(''); setConfirmation(''); setReason(''); setActionError('');
  }, [actionBusy]);

  useEffect(() => {
    if (!selectedUser) return undefined;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const onKeyDown = (event) => {
      if (event.key === 'Escape' && !actionBusy) {
        closeSelectedUser();
        return;
      }
      if (event.key === 'Tab') {
        const dialog = document.querySelector('.ral-details-overlay');
        const focusable = Array.from(dialog?.querySelectorAll('button:not([disabled]), input:not([disabled]), textarea:not([disabled]), select:not([disabled]), a[href], [tabindex]:not([tabindex="-1"])') || []).filter((element) => element.getClientRects().length > 0);
        if (!focusable.length) return;
        const first = focusable[0];
        const last = focusable[focusable.length - 1];
        if (event.shiftKey && document.activeElement === first) {
          event.preventDefault();
          last.focus();
        } else if (!event.shiftKey && document.activeElement === last) {
          event.preventDefault();
          first.focus();
        }
      }
    };
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('keydown', onKeyDown);
      document.body.style.overflow = previousOverflow;
    };
  }, [selectedUser, actionBusy, closeSelectedUser]);

  const loadSelectedUser = useCallback(async (user) => {
    if (!user?.userId) return;
    const requestStartedAt = Date.now();
    const minSkeletonVisibleMs = 280;
    setSelectedUser(user);
    setDetails(null);
    setAuditPage(null);
    setDetailsError('');
    setDetailsLoading(user.accountStatus !== 'DELETED');
    setAuditLoading(true);
    const detailPromise = user.accountStatus === 'DELETED'
      ? Promise.resolve(null)
      : api.getAdminUserDetails(user.userId).catch((err) => { setDetailsError(err?.message || 'Unable to load account details.'); return null; });
    const auditPromise = api.getAdminAccountLifecycleAuditHistory(user.userId, { page: 0, size: 10 })
      .catch((err) => { setDetailsError((previous) => previous || err?.message || 'Unable to load lifecycle audit history.'); return null; });
    try {
      const [nextDetails, nextAudit] = await Promise.all([detailPromise, auditPromise]);
      setDetails(nextDetails);
      setAuditPage(nextAudit);
    } finally {
      const remaining = Math.max(0, minSkeletonVisibleMs - (Date.now() - requestStartedAt));
      if (remaining > 0) await new Promise((resolve) => window.setTimeout(resolve, remaining));
      setDetailsLoading(false);
      setAuditLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    let loadingTimer = null;
    const requestStartedAt = Date.now();
    const minSkeletonVisibleMs = 300;
    setLoading(true);
    setError('');
    const params = { query, accountStatus: accountStatus || undefined, page, size };
    const request = directoryType === 'ADMIN'
      ? api.getAdminAdministratorDirectory(params)
      : api.getAdminUserDirectory({ ...params, accountType: directoryType, verificationStatus: verificationStatus || undefined });
    request.then((result) => {
      if (!active) return;
      const normalized = result || EMPTY_PAGE;
      if (directoryType === 'ADMIN') setAdministratorDirectory(normalized);
      else setDirectory(normalized);
      if (selectedUser && (normalized.items || []).every((item) => item.userId !== selectedUser.userId) && !(selectedUser.accountStatus === 'DELETED' && selectedUser.userId === keepDeletedAuditId)) {
        setSelectedUser(null); setDetails(null); setAuditPage(null); setActionType('');
      }
    }).catch((err) => {
      if (!active) return;
      setError(err?.message || 'Could not load the protected account directory.');
      if (err?.status === 401 || err?.status === 403) setError('Your Admin session is not authorized to access this directory. Sign in again with an active Admin account.');
      if (directoryType === 'ADMIN') setAdministratorDirectory(EMPTY_PAGE); else setDirectory(EMPTY_PAGE);
    }).finally(() => {
      if (!active) return;
      const remaining = Math.max(0, minSkeletonVisibleMs - (Date.now() - requestStartedAt));
      loadingTimer = window.setTimeout(() => { if (active) setLoading(false); }, remaining);
    });
    return () => { active = false; if (loadingTimer !== null) window.clearTimeout(loadingTimer); };
    // selectedUser is intentionally omitted: selecting a row must not refetch the directory.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [directoryType, query, accountStatus, verificationStatus, page, size, refreshKey, keepDeletedAuditId]);

  const activeDirectory = directoryType === 'ADMIN' ? administratorDirectory : directory;
  const rows = activeDirectory?.items || [];
  const actionConfig = ACTIONS[actionType];
  const normalizedReason = reason.trim().replace(/\s+/g, ' ');
  const userIdentifierTokens = useMemo(() => {
    const values = [selectedUser?.username, selectedUser?.email, selectedUser?.displayName, details?.profile?.displayName];
    return values.map((value) => String(value || '').trim().toLocaleLowerCase()).filter((value) => value.length >= 3);
  }, [selectedUser, details]);
  const reasonContainsIdentifier = actionType === 'DELETE' && normalizedReason.length > 0 && userIdentifierTokens.some((value) => normalizedReason.toLocaleLowerCase().includes(value));
  const actionReady = Boolean(actionConfig && confirmation.trim() === actionConfig.confirmation && normalizedReason.length >= 10 && normalizedReason.length <= 1000 && !reasonContainsIdentifier && !actionBusy);

  const changeDirectoryType = (nextType) => {
    setDirectoryType(nextType);
    setPage(0);
    setAccountStatus('');
    setVerificationStatus('');
    setQueryDraft('');
    setQuery('');
    setSelectedUser(null); setDetails(null); setAuditPage(null); setActionType('');
    setNotice(''); setError(''); setKeepDeletedAuditId(''); setAuditLookup(null); setAuditLookupId(''); setAuditLookupError('');
  };

  const runSearch = (event) => {
    event.preventDefault();
    setPage(0);
    setQuery(queryDraft.trim());
    setNotice('');
  };

  const openAction = (nextAction) => {
    setActionType(nextAction);
    setConfirmation('');
    setReason('');
    setActionError('');
    setNotice('');
  };

  const submitAction = async (event) => {
    event.preventDefault();
    if (!selectedUser || !actionConfig || !actionReady) return;
    setActionBusy(true); setActionError(''); setNotice('');
    try {
      if (actionType === 'DEACTIVATE') await api.deactivateAdminUser(selectedUser.userId, confirmation.trim(), normalizedReason);
      else if (actionType === 'REACTIVATE') await api.reactivateAdminUser(selectedUser.userId, confirmation.trim(), normalizedReason);
      else if (actionType === 'DELETE') await api.pseudonymizeAdminUser(selectedUser.userId, confirmation.trim(), normalizedReason);
      const successMessages = {
        DEACTIVATE: 'Account deactivated successfully. The lifecycle event was recorded.',
        REACTIVATE: 'Account reactivated successfully. The lifecycle event was recorded.',
        DELETE: 'Account pseudonymized successfully. Direct identifiers were redacted and the historical record was retained.',
      };
      setNotice(successMessages[actionType]);
      setActionType(''); setConfirmation(''); setReason('');
      if (actionType === 'DELETE') {
        const tombstoneId = selectedUser.userId;
        setKeepDeletedAuditId(tombstoneId);
        setSelectedUser({ userId: tombstoneId, username: '[redacted]', displayName: 'Pseudonymized account', email: '[redacted]', accountStatus: 'DELETED' });
        setDetails(null);
        const retainedAudit = await api.getAdminAccountLifecycleAuditHistory(tombstoneId, { page: 0, size: 10 }).catch(() => null);
        setAuditPage(retainedAudit);
      } else {
        const [nextDetails, nextAudit] = await Promise.all([
          api.getAdminUserDetails(selectedUser.userId).catch(() => null),
          api.getAdminAccountLifecycleAuditHistory(selectedUser.userId, { page: 0, size: 10 }).catch(() => null),
        ]);
        setDetails(nextDetails); setAuditPage(nextAudit);
        setSelectedUser((current) => current ? { ...current, accountStatus: actionType === 'DEACTIVATE' ? 'DEACTIVATED' : 'ACTIVE' } : current);
      }
      setRefreshKey((value) => value + 1);
    } catch (err) {
      setActionError(err?.message || 'The account action could not be completed.');
    } finally {
      setActionBusy(false);
    }
  };

  const loadAuditByUserId = async (event) => {
    event.preventDefault();
    const targetId = auditLookupId.trim();
    setAuditLookupError(''); setAuditLookup(null);
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(targetId)) {
      setAuditLookupError('Enter a valid user UUID. This lookup returns lifecycle history only, not account profile details.');
      return;
    }
    const requestStartedAt = Date.now();
    const minSkeletonVisibleMs = 280;
    setAuditLookupLoading(true);
    try { setAuditLookup(await api.getAdminAccountLifecycleAuditHistory(targetId, { page: 0, size: 20 })); }
    catch (err) { setAuditLookupError(err?.message || 'Lifecycle audit history could not be found for this UUID.'); }
    finally {
      const remaining = Math.max(0, minSkeletonVisibleMs - (Date.now() - requestStartedAt));
      if (remaining > 0) await new Promise((resolve) => window.setTimeout(resolve, remaining));
      setAuditLookupLoading(false);
    }
  };

  const clearFilters = () => {
    setQueryDraft(''); setQuery(''); setAccountStatus(''); setVerificationStatus(''); setPage(0); setNotice('');
  };

  return (
    <div className="ral-shell">
      <header className="ral-header">
        <div>
          <span className="ral-eyebrow">ADMINISTRATION · LIVE BACKEND</span>
          <h1>{bn ? 'অ্যাকাউন্ট ম্যানেজমেন্ট' : 'Account management'}</h1>
          <p>{bn ? 'Student ও Faculty account directory, lifecycle actions এবং audit history পরিচালনা করুন। Admin accounts আলাদা read-only directory-তে রাখা হয়েছে।' : 'Search the real Student and Faculty directories, manage account lifecycle actions, and inspect audit history. Administrator accounts stay in a separate read-only directory.'}</p>
        </div>
        <div className="ral-live"><span />{bn ? 'Protected API' : 'Protected API'}</div>
      </header>

      <div className="ral-policy-note"><strong>{bn ? 'নিরাপত্তা ও audit' : 'Safety & audit'}</strong><span>{bn ? 'প্রতিটি পরিবর্তনে reason ও explicit confirmation লাগে এবং backend audit event লেখে। Delete মানে physical row delete নয়—এটি irreversible pseudonymization।' : 'Every change requires an explicit typed confirmation and a reason. The backend records the action. Delete is irreversible pseudonymization, not a physical database-row delete.'}</span></div>

      <div className="ral-tabs" role="tablist" aria-label="Account directories">
        <button type="button" role="tab" aria-selected={directoryType === 'STUDENT'} className={directoryType === 'STUDENT' ? 'is-active' : ''} onClick={() => changeDirectoryType('STUDENT')}>{bn ? 'শিক্ষার্থী' : 'Students'}</button>
        <button type="button" role="tab" aria-selected={directoryType === 'FACULTY'} className={directoryType === 'FACULTY' ? 'is-active' : ''} onClick={() => changeDirectoryType('FACULTY')}>{bn ? 'শিক্ষক' : 'Faculty'}</button>
        <button type="button" role="tab" aria-selected={directoryType === 'ADMIN'} className={directoryType === 'ADMIN' ? 'is-active' : ''} onClick={() => changeDirectoryType('ADMIN')}>{bn ? 'অ্যাডমিন ডিরেক্টরি' : 'Administrator directory'} <span className="ral-readonly-tag">READ ONLY</span></button>
      </div>

      <section className="ral-panel">
        <div className="ral-directory-heading">
          <div><span className="ral-eyebrow">{directoryType === 'ADMIN' ? 'PRIVILEGED ACCOUNTS' : 'REGISTERED ACCOUNTS'}</span><h2>{directoryType === 'ADMIN' ? (bn ? 'অ্যাডমিন অ্যাকাউন্ট' : 'Administrator accounts') : `${directoryType === 'STUDENT' ? (bn ? 'শিক্ষার্থী' : 'Student') : (bn ? 'শিক্ষক' : 'Faculty')} ${bn ? 'ডিরেক্টরি' : 'directory'}`}</h2><p>{loading ? (bn ? 'Backend থেকে রেকর্ড আনা হচ্ছে…' : 'Loading records from the backend…') : `${Number(activeDirectory?.totalElements || 0).toLocaleString()} ${bn ? 'টি রেকর্ড' : 'records returned for these filters'}`}</p></div>
          <button data-ico="refresh" type="button" className="ral-button ral-button-secondary" onClick={() => setRefreshKey((value) => value + 1)} disabled={loading}>{bn ? 'রিফ্রেশ' : 'Refresh'}</button>
        </div>
        <form className="ral-filters" onSubmit={runSearch}>
          <label className="ral-search-field"><span>{bn ? 'নাম, username, email বা department' : 'Search name, username, email or department'}</span><div className="ral-search-shell"><svg className="ui-search-svg" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><circle cx="10.8" cy="10.8" r="6.8"/><path d="m16 16 4 4"/></svg><input value={queryDraft} onChange={(event) => setQueryDraft(event.target.value)} maxLength={120} placeholder={bn ? 'ডিরেক্টরি খুঁজুন…' : 'Search the directory…'} />{queryDraft&&<button type="button" className="ui-search-clear" aria-label={bn ? 'মুছুন' : 'Clear search'} onClick={() => setQueryDraft('')}><svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18"/></svg></button>}</div></label>
          <label><span>{bn ? 'Account status' : 'Account status'}</span><select value={accountStatus} onChange={(event) => { setAccountStatus(event.target.value); setPage(0); }}><option value="">{bn ? 'সব status' : 'All statuses'}</option>{STATUS_OPTIONS.map((value) => <option value={value} key={value}>{prettyStatus(value)}</option>)}</select></label>
          {directoryType !== 'ADMIN' && <label><span>{bn ? 'Affiliation verification' : 'Affiliation verification'}</span><select value={verificationStatus} onChange={(event) => { setVerificationStatus(event.target.value); setPage(0); }}><option value="">{bn ? 'সব verification' : 'All verification states'}</option>{VERIFICATION_OPTIONS.map((value) => <option value={value} key={value}>{prettyStatus(value)}</option>)}</select></label>}
          <button data-ico="search" className="ral-button ral-button-primary" type="submit">{bn ? 'খুঁজুন' : 'Search'}</button>
          <button data-ico="x" className="ral-text-button" type="button" onClick={clearFilters}>{bn ? 'ফিল্টার মুছুন' : 'Clear filters'}</button>
        </form>

        {error && <div className="ral-error" role="alert">{error}</div>}
        {notice && <div className="ral-success" role="status">{notice}</div>}
        {loading ? <DirectoryTableSkeleton directoryType={directoryType} language={language} /> : (
          <div className="ral-table-wrap"><table className="ral-table"><thead><tr><th>{bn ? 'ব্যবহারকারী' : 'Account'}</th><th>{bn ? 'Status' : 'Status'}</th>{directoryType !== 'ADMIN' && <th>{bn ? 'Affiliation' : 'Affiliation'}</th>}<th>{bn ? 'বিভাগ / প্রোগ্রাম' : 'Department / program'}</th><th>{bn ? 'নিবন্ধিত' : 'Registered'}</th><th>{bn ? 'শেষ লগইন' : 'Last login'}</th><th>{bn ? 'Action' : 'Action'}</th></tr></thead>
            <tbody>
              {rows.map((user) => <tr key={user.userId}>
                <td><div className="ral-user"><span className="ral-avatar">{initials(user.displayName || user.username)}</span><span><b>{user.displayName || user.username || '—'}</b><small>@{user.username || '—'}</small><small>{user.email || '—'}</small></span></div></td>
                <td><StatusBadge value={user.accountStatus} /></td>
                {directoryType !== 'ADMIN' && <td><StatusBadge value={user.affiliationVerificationStatus || 'UNKNOWN'} /></td>}
                <td><span>{user.departmentName || '—'}</span><small className="ral-table-subtext">{user.programName || ''}</small></td>
                <td>{displayDate(user.registeredAt, language)}</td><td>{displayDate(user.lastLoginAt, language)}</td>
                <td>{directoryType === 'ADMIN' ? <span className="ral-readonly-tag">READ ONLY</span> : <button data-arrow="right" type="button" className="ral-button ral-button-secondary ral-manage-button" onClick={() => loadSelectedUser(user)}>{selectedUser?.userId === user.userId ? (bn ? 'নির্বাচিত' : 'Manage') : (bn ? 'Manage' : 'Manage')}</button>}</td>
              </tr>)}
              {!rows.length && <tr><td colSpan={directoryType === 'ADMIN' ? 6 : 7} className="ral-empty">{bn ? 'এই filter-এ কোনো account পাওয়া যায়নি।' : 'No accounts were returned for these filters.'}</td></tr>}
            </tbody></table></div>
        )}

        <div className="ral-pagination"><span>{bn ? `Page ${Number(activeDirectory?.page || 0) + 1} of ${Math.max(1, Number(activeDirectory?.totalPages || 0))}` : `Page ${Number(activeDirectory?.page || 0) + 1} of ${Math.max(1, Number(activeDirectory?.totalPages || 0))}`}</span><label><span>{bn ? 'প্রতি পেজ' : 'Rows per page'}</span><select value={size} onChange={(event) => { setSize(Number(event.target.value)); setPage(0); }}><option value={10}>10</option><option value={20}>20</option><option value={50}>50</option></select></label><div><button data-arrow="left" type="button" className="ral-button ral-button-secondary" disabled={loading || page <= 0} onClick={() => setPage((value) => Math.max(0, value - 1))}>{bn ? 'আগের' : 'Previous'}</button><button data-arrow="right" type="button" className="ral-button ral-button-secondary" disabled={loading || !activeDirectory?.hasNext} onClick={() => setPage((value) => value + 1)}>{bn ? 'পরের' : 'Next'}</button></div></div>
      </section>

      {directoryType !== 'ADMIN' && <section className="ral-panel ral-audit-lookup"><div className="ral-directory-heading"><div><span className="ral-eyebrow">AUDIT LOOKUP · INCLUDING PSEUDONYMIZED ACCOUNTS</span><h2>{bn ? 'UUID দিয়ে lifecycle history খুঁজুন' : 'Look up lifecycle history by UUID'}</h2><p>{bn ? 'Directory থেকে pseudonymized account লুকানো থাকে। পুরোনো account UUID জানা থাকলে শুধু তার retained lifecycle audit history দেখুন।' : 'Pseudonymized accounts are hidden from the ordinary directory. If you know the old account UUID, you can retrieve its retained lifecycle audit history only.'}</p></div></div><form className="ral-audit-lookup-form" onSubmit={loadAuditByUserId}><label><span>Account UUID</span><input value={auditLookupId} onChange={(event) => setAuditLookupId(event.target.value)} maxLength={36} placeholder="xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx" required /></label><button data-ico="search" className="ral-button ral-button-primary" type="submit" disabled={auditLookupLoading}>{auditLookupLoading ? 'Loading…' : 'Load audit history'}</button></form>{auditLookupLoading && !auditLookup && <div className="ral-lookup-audit-skeleton"><AuditSkeleton language={language} /></div>}{auditLookupError && <div className="ral-error" role="alert">{auditLookupError}</div>}{auditLookup && <div className="ral-lookup-results"><b>{auditLookup.totalElements || 0} audit event(s)</b>{auditLookup.items?.length ? auditLookup.items.map((event, index) => <article className="ral-audit-event" key={`${event.occurredAt || 'event'}-${event.actionType}-${index}`}><div><StatusBadge value={event.actionType} /><time>{displayDate(event.occurredAt, language)}</time></div><b>{prettyStatus(event.previousStatus || 'UNKNOWN')} → {prettyStatus(event.newStatus || 'UNKNOWN')}</b><p>{event.reason || 'No reason returned.'}</p><small>Performed by @{event.actorUsername || 'redacted'}</small></article>) : <p className="ral-muted">No lifecycle events were returned for this UUID.</p>}{auditLookup.totalPages > 1 && !auditLookup.last && <button data-arrow="down" type="button" className="ral-button ral-button-secondary" disabled={auditLookupLoading} onClick={async () => { setAuditLookupLoading(true); try { const next = await api.getAdminAccountLifecycleAuditHistory(auditLookupId.trim(), { page: (auditLookup.page || 0) + 1, size: 20 }); setAuditLookup((current) => current ? ({ ...next, items: [...current.items, ...next.items] }) : next); } catch (err) { setAuditLookupError(err?.message || 'Unable to load more audit events.'); } finally { setAuditLookupLoading(false); } }}>{auditLookupLoading ? 'Loading…' : 'Load more events'}</button>}</div>}</section>}

      {directoryType !== 'ADMIN' && selectedUser && <div className="ral-details-overlay" role="dialog" aria-modal="true" aria-label={bn ? 'Account details and lifecycle actions' : 'Account details and lifecycle actions'} onMouseDown={(event) => { if (event.target === event.currentTarget) closeSelectedUser(); }}>
        <section className="ral-details-grid" onMouseDown={(event) => event.stopPropagation()}>
        <article className="ral-panel ral-details-panel">
          <div className="ral-directory-heading"><div><span className="ral-eyebrow">ACCOUNT DETAILS</span><h2 id="ral-account-details-title">{selectedUser.displayName || selectedUser.username}</h2><p>{selectedUser.userId}</p></div><button data-ico="x" type="button" className="ral-text-button" onClick={closeSelectedUser} disabled={actionBusy} autoFocus>{bn ? 'বন্ধ করুন' : 'Close'}</button></div>
          {detailsLoading ? <DetailsSkeleton language={language} /> : details ? <>
            <div className="ral-detail-grid"><div><span>Username</span><b>{details.username || '—'}</b></div><div><span>Email</span><b>{details.email || '—'}</b></div><div><span>Roles</span><b>{(details.roles || []).join(', ') || '—'}</b></div><div><span>Email verified</span><b>{displayDate(details.emailVerifiedAt, language)}</b></div><div><span>Last updated</span><b>{displayDate(details.updatedAt, language)}</b></div><div><span>Last login</span><b>{displayDate(details.lastLoginAt, language)}</b></div></div>
            {details.profile && <div className="ral-profile-summary"><div><span className="ral-eyebrow">RESEARCHER PROFILE</span><StatusBadge value={details.profile.visibility || 'PRIVATE'} /></div><h3>{details.profile.displayName || details.username}</h3><p>{details.profile.biography || (bn ? 'কোনো biography সংরক্ষিত নেই।' : 'No biography is stored.')}</p></div>}
            <div className="ral-affiliations"><h3>{bn ? 'Affiliations' : 'Affiliations'}</h3>{(details.affiliations || []).length ? (details.affiliations || []).map((affiliation) => <div className="ral-affiliation-row" key={affiliation.affiliationId}><div><b>{affiliation.institutionName || affiliation.institutionCode || 'Institution'}</b><small>{[affiliation.departmentName, affiliation.programName, affiliation.affiliationType].filter(Boolean).join(' · ')}</small><small>Submitted {displayDate(affiliation.submittedAt, language)}{affiliation.verifiedAt ? ` · Verified ${displayDate(affiliation.verifiedAt, language)}` : ''}</small></div><StatusBadge value={affiliation.verificationStatus} /></div>) : <p className="ral-muted">{bn ? 'কোনো affiliation record নেই।' : 'No affiliation records returned.'}</p>}</div>
          </> : selectedUser.accountStatus === 'DELETED' ? <div className="ral-info-note"><b>{bn ? 'Pseudonymized account' : 'Pseudonymized account'}</b><p>{bn ? 'সুরক্ষার জন্য সাধারণ profile details আর দেখানো হয় না। নিচে retained lifecycle audit history রয়েছে।' : 'Ordinary profile details are no longer exposed for a pseudonymized account. The retained lifecycle audit history is shown below.'}</p></div> : <p className="ral-muted">{detailsError || (bn ? 'Account details পাওয়া যায়নি।' : 'Account details are unavailable.')}</p>}

          {selectedUser.accountStatus !== 'DELETED' && <div className="ral-actions"><h3>{bn ? 'Account lifecycle actions' : 'Account lifecycle actions'}</h3><div className="ral-action-buttons">
            {selectedUser.accountStatus === 'ACTIVE' && <button type="button" className="ral-button ral-button-secondary" onClick={() => openAction('DEACTIVATE')}>{bn ? 'Deactivate' : 'Deactivate account'}</button>}
            {selectedUser.accountStatus === 'DEACTIVATED' && <button type="button" className="ral-button ral-button-primary" onClick={() => openAction('REACTIVATE')}>{bn ? 'Reactivate' : 'Reactivate account'}</button>}
            <button type="button" className="ral-button ral-button-danger" onClick={() => openAction('DELETE')}>{bn ? 'Pseudonymize' : 'Pseudonymize account'}</button>
          </div><p className="ral-muted">{bn ? 'Admin account এবং mixed-role account-এ এই actions দেখানো হয় না। Suspended account সরাসরি Reactivate করা যাবে না।' : 'These controls are only shown for Student/Faculty accounts. Administrator and mixed-role accounts are excluded; suspended accounts cannot be directly reactivated here.'}</p></div>}

          {actionConfig && <form className={`ral-action-form ${actionConfig.danger ? 'ral-action-form-danger' : ''}`} onSubmit={submitAction}>
            <div><span className="ral-eyebrow">EXPLICIT CONFIRMATION REQUIRED</span><h3>{actionConfig.label}</h3><p>{actionConfig.description}</p></div>
            {actionType === 'DELETE' && <div className="ral-danger-note"><b>{bn ? 'এটি undo করা যাবে না' : 'This cannot be undone'}</b><span>{bn ? 'ব্যবহারকারীর সরাসরি পরিচয় pseudonymize হবে, private ID-card bytes মুছে ফেলা হবে এবং original account ফিরিয়ে আনা যাবে না। reason-এ target-এর username/email/name লিখবেন না।' : 'Direct identifiers will be pseudonymized, private ID-card bytes will be removed, and the original account cannot be restored. Do not include the target username, email, or display name in the reason.'}</span></div>}
            <label><span>Reason (10–1000 characters)</span><textarea value={reason} onChange={(event) => setReason(event.target.value)} minLength={10} maxLength={1000} rows={3} required placeholder={actionType === 'DELETE' ? 'Explain the administrative basis without naming the target account…' : 'Explain the administrative basis for this action…'} /></label>
            {reasonContainsIdentifier && <p className="ral-inline-validation">The reason contains the target account username, email, or display name. Remove those identifiers before continuing.</p>}
            <label><span>Type <b>{actionConfig.confirmation}</b> to confirm</span><input value={confirmation} onChange={(event) => setConfirmation(event.target.value)} autoComplete="off" spellCheck="false" required /></label>
            {actionError && <div className="ral-error" role="alert">{actionError}</div>}
            <div className="ral-form-actions"><button type="button" className="ral-button ral-button-secondary" onClick={() => { setActionType(''); setConfirmation(''); setReason(''); setActionError(''); }} disabled={actionBusy}>{bn ? 'Cancel' : 'Cancel'}</button><button type="submit" className={`ral-button ${actionConfig.danger ? 'ral-button-danger' : 'ral-button-primary'}`} disabled={!actionReady}>{actionBusy ? (bn ? 'প্রক্রিয়া চলছে…' : 'Processing…') : actionConfig.label}</button></div>
          </form>}
        </article>

        <aside className="ral-panel ral-audit-panel"><div className="ral-directory-heading"><div><span className="ral-eyebrow">IMMUTABLE ADMIN RECORD</span><h2>{bn ? 'Lifecycle audit history' : 'Lifecycle audit history'}</h2><p>{auditPage ? `${auditPage.totalElements || 0} ${bn ? 'টি event' : 'recorded event(s)'}` : (bn ? 'Audit history' : 'Audit history')}</p></div><span className="ral-audit-icon">↳</span></div>
          {auditLoading ? <AuditSkeleton language={language} /> : auditPage?.items?.length ? <div className="ral-audit-list">{auditPage.items.map((event, index) => <article className="ral-audit-event" key={`${event.occurredAt || 'event'}-${event.actionType}-${index}`}><div><StatusBadge value={event.actionType} /><time>{displayDate(event.occurredAt, language)}</time></div><b>{prettyStatus(event.previousStatus || 'UNKNOWN')} → {prettyStatus(event.newStatus || 'UNKNOWN')}</b><p>{event.reason || (bn ? 'কারণ সংরক্ষিত নেই।' : 'No reason returned.')}</p><small>Performed by @{event.actorUsername || 'redacted'}</small></article>)}</div> : <div className="ral-empty ral-audit-empty">{bn ? 'এই account-এর lifecycle action এখনো পাওয়া যায়নি।' : 'No lifecycle audit events were returned for this account yet.'}</div>}
          {auditPage?.totalPages > 1 && <button data-arrow="down" className="ral-button ral-button-secondary" type="button" disabled={auditPage.last} onClick={async () => { setAuditLoading(true); try { const next = await api.getAdminAccountLifecycleAuditHistory(selectedUser.userId, { page: (auditPage.page || 0) + 1, size: 10 }); setAuditPage((current) => current ? ({ ...next, items: [...current.items, ...next.items] }) : next); } catch (err) { setDetailsError(err?.message || 'Unable to load more audit history.'); } finally { setAuditLoading(false); } }}>{bn ? 'আরও audit দেখুন' : 'Load more audit events'}</button>}
          <div className="ral-audit-footnote">{bn ? 'Audit record backend থেকে আসে। Browser এখানে কোনো audit event তৈরি বা পরিবর্তন করে না।' : 'Audit records are read from the backend. The browser does not create or modify audit history.'}</div>
        </aside>
        </section>
      </div>}
    </div>
  );
}
