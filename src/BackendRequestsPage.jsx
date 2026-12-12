import React, { useCallback, useEffect, useState } from 'react';
import { researchGateApi as api } from './api.js';
import { OpportunityInvitationsInbox } from './OpportunityInvitations.jsx';
import './backend-requests.css';
import './ui-controls.css';

const PAGE_SIZE = 20;
const APPLICATION_STATUSES = ['SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN'];

const prettyStatus = (value) => String(value || 'UNKNOWN')
  .replaceAll('_', ' ')
  .toLowerCase()
  .replace(/(^|\s)\S/g, (match) => match.toUpperCase());

const dateTime = (value, language) => {
  if (!value) return '—';
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return '—';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(parsed);
};

function StatusBadge({ value }) {
  return <span className={`rgi-status rgi-status-${String(value || 'unknown').toLowerCase().replaceAll('_', '-')}`}>{prettyStatus(value)}</span>;
}

function Pagination({ page, totalPages, onChange, language }) {
  if (totalPages <= 1) return null;
  const bn = language === 'bn';
  return (
    <div className="rgi-pagination">
      <button data-arrow="left" type="button" disabled={page <= 0} onClick={() => onChange(page - 1)}>{bn ? 'আগের পৃষ্ঠা' : 'Previous'}</button>
      <span>{bn ? `পৃষ্ঠা ${page + 1} / ${totalPages}` : `Page ${page + 1} of ${totalPages}`}</span>
      <button data-arrow="right" type="button" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>{bn ? 'পরের পৃষ্ঠা' : 'Next'}</button>
    </div>
  );
}

export default function BackendRequestsPage({ language = 'en', onOpenMessage, initialTab = 'received' }) {
  const bn = language === 'bn';
  const [tab, setTab] = useState(['received', 'sent', 'invitations'].includes(initialTab) ? initialTab : 'received');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [received, setReceived] = useState(null);
  const [sent, setSent] = useState(null);
  const [loading, setLoading] = useState(false);
  const [busyApplicationId, setBusyApplicationId] = useState('');
  const [busyMessageApplicationId, setBusyMessageApplicationId] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const load = useCallback(async (targetTab = tab, targetPage = page, targetStatus = status) => {
    setLoading(true);
    setError('');
    try {
      const filters = { status: targetStatus || undefined, page: targetPage, size: PAGE_SIZE };
      const result = targetTab === 'received'
        ? await api.getReceivedOpportunityApplications(filters)
        : await api.getMyApplications(filters);
      if (targetTab === 'received') setReceived(result);
      else setSent(result);
      return result;
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Request load করা যায়নি।' : 'Could not load applications.'));
      return null;
    } finally {
      setLoading(false);
    }
  }, [tab, page, status, bn]);

  useEffect(() => {
    if (tab !== 'invitations') load(tab, page, status);
  }, [tab, page, status, load]);

  const changeTab = (nextTab) => {
    setTab(nextTab);
    setPage(0);
    setStatus('');
    setError('');
    setNotice('');
  };

  const updateApplication = async (application, nextStatus) => {
    const promptText = bn ? 'সিদ্ধান্তের নোট (ঐচ্ছিক)' : 'Decision note (optional)';
    const decisionNote = window.prompt(promptText, '');
    if (decisionNote === null) return;
    if (decisionNote.trim().length > 1000) {
      setError(bn ? 'নোট সর্বোচ্চ ১০০০ অক্ষর হতে পারবে।' : 'Decision note cannot exceed 1,000 characters.');
      return;
    }

    setBusyApplicationId(application.id);
    setError('');
    setNotice('');
    try {
      await api.updateOpportunityApplicationStatus(
        application.opportunityId,
        application.id,
        { status: nextStatus, decisionNote: decisionNote.trim() || null },
      );
      await load('received', page, status);
      setNotice(nextStatus === 'ACCEPTED'
        ? (bn ? 'Application গ্রহণ করা হয়েছে। Applicant এখনো Project member নয়; Phase 8-এ team invitation প্রয়োজন হবে।' : 'Application accepted. The applicant is not a Project member; Phase 8 requires an explicit team invitation.')
        : (bn ? 'Application review সংরক্ষণ করা হয়েছে।' : 'Application review saved.'));
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Application review করা যায়নি।' : 'Could not update this application.'));
    } finally {
      setBusyApplicationId('');
    }
  };

  const withdrawApplication = async (application) => {
    const confirmed = window.confirm(
      bn
        ? 'আপনি কি এই application প্রত্যাহার করতে চান?'
        : 'Are you sure you want to withdraw this application?',
    );
    if (!confirmed) return;

    setBusyApplicationId(application.id);
    setError('');
    setNotice('');
    try {
      await api.withdrawOpportunityApplication(application.id);
      const refreshed = await load('sent', page, status);
      if (!refreshed) return;

      if (!refreshed.content?.length && page > 0) {
        setPage(Math.max(0, (refreshed.totalPages || 1) - 1));
      }

      setNotice(bn
        ? 'আপনার application সফলভাবে প্রত্যাহার করা হয়েছে।'
        : 'Your application has been withdrawn successfully.');
    } catch (requestError) {
      setError(requestError?.message || (bn
        ? 'Application প্রত্যাহার করা যায়নি।'
        : 'Could not withdraw this application.'));
    } finally {
      setBusyApplicationId('');
    }
  };

  const openApplicationConversation = async (application) => {
    if (application.status !== 'ACCEPTED') return;
    setBusyMessageApplicationId(application.id);
    setError('');
    setNotice('');
    try {
      const conversation = await api.startMessageConversation({ applicationId: application.id });
      onOpenMessage?.(conversation);
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'এই application-এর conversation খোলা যায়নি।' : 'Could not open this application conversation.'));
    } finally {
      setBusyMessageApplicationId('');
    }
  };

  const data = tab === 'received' ? received : sent;
  const applications = data?.content || [];

  return (
    <section className="rgi-page">
      <header className="rgi-heading">
        <div>
          <span className="rgi-eyebrow">RESEARCH COLLABORATION</span>
          <h1>{bn ? 'অনুরোধ, আবেদন ও আমন্ত্রণ' : 'Requests, applications & invitations'}</h1>
          <p>{bn ? 'Opportunity-তে পাওয়া আবেদন পর্যালোচনা করুন, নিজের আবেদন track করুন এবং সরাসরি পাওয়া role invitation-এর উত্তর দিন।' : 'Review applications, track your submissions and respond to role-specific Opportunity invitations.'}</p>
        </div>
        <button data-ico="refresh" type="button" className="rgi-refresh" onClick={() => load(tab, page, status)} disabled={loading || tab === 'invitations'} hidden={tab === 'invitations'}>
          {loading ? (bn ? 'লোড হচ্ছে…' : 'Loading…') : (bn ? 'Refresh' : 'Refresh')}
        </button>
      </header>

      {error && <div className="rgi-alert rgi-alert-error" role="alert">{error}</div>}
      {notice && <div className="rgi-alert rgi-alert-success" role="status">{notice}</div>}

      <div className="rgi-tabs" role="tablist" aria-label={bn ? 'Request views' : 'Request views'}>
        <button type="button" role="tab" aria-selected={tab === 'received'} className={tab === 'received' ? 'active' : ''} onClick={() => changeTab('received')}>
          {bn ? 'প্রাপ্ত আবেদন' : 'Received applications'}
          {tab === 'received' && received?.totalElements > 0 && <span>{received.totalElements}</span>}
        </button>
        <button type="button" role="tab" aria-selected={tab === 'sent'} className={tab === 'sent' ? 'active' : ''} onClick={() => changeTab('sent')}>
          {bn ? 'আমার আবেদন' : 'My applications'}
        </button>
        <button type="button" role="tab" aria-selected={tab === 'invitations'} className={tab === 'invitations' ? 'active' : ''} onClick={() => changeTab('invitations')}>
          {bn ? 'প্রাপ্ত আমন্ত্রণ' : 'Invitations to you'}
        </button>
      </div>

      {tab === 'invitations' ? <OpportunityInvitationsInbox language={language}/> : <>
      <div className="rgi-toolbar">
        <div>
          <strong>{tab === 'received' ? (bn ? 'Received applications' : 'Applications received') : (bn ? 'My applications' : 'Applications submitted')}</strong>
          <span>{data?.totalElements ?? 0} {bn ? 'টি' : 'total'}</span>
        </div>
        <label>
          <span>{bn ? 'Status' : 'Status'}</span>
          <select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }}>
            <option value="">{bn ? 'সব status' : 'All statuses'}</option>
            {APPLICATION_STATUSES.map((value) => <option key={value} value={value}>{prettyStatus(value)}</option>)}
          </select>
        </label>
      </div>

      {loading && !data ? (
        <div className="rgi-list" aria-busy="true" role="status"><div className="rgi-card rgi-skeleton"/><div className="rgi-card rgi-skeleton"/></div>
      ) : applications.length ? (
        <div className="rgi-list">
          {applications.map((application) => {
            const receivedView = tab === 'received';
            const canReview = receivedView && ['SUBMITTED', 'UNDER_REVIEW'].includes(application.status);
            const canWithdraw = !receivedView && ['SUBMITTED', 'UNDER_REVIEW'].includes(application.status);
            const busy = busyApplicationId === application.id;
            return (
              <article className="rgi-card" key={application.id}>
                <div className="rgi-card-top">
                  <div className="rgi-card-title">
                    <span className="rgi-card-kicker">{receivedView ? (bn ? 'আপনার Opportunity' : 'YOUR OPPORTUNITY') : (bn ? 'আপনার জমা দেওয়া আবেদন' : 'YOUR SUBMISSION')}</span>
                    <h2>{receivedView ? (application.applicantDisplayName || application.applicantUsername) : application.opportunityTitle}</h2>
                    <p>{receivedView ? application.opportunityTitle : application.opportunityRoleName}</p>
                  </div>
                  <StatusBadge value={application.status}/>
                </div>

                <div className="rgi-meta-grid">
                  {receivedView && <div><small>{bn ? 'Username' : 'Username'}</small><b>@{application.applicantUsername}</b></div>}
                  {receivedView && <div><small>{bn ? 'Department' : 'Department'}</small><b>{application.applicantDepartment || '—'}</b></div>}
                  {receivedView && <div><small>{bn ? 'Program' : 'Program'}</small><b>{application.applicantProgram || '—'}</b></div>}
                  <div><small>{bn ? 'Role' : 'Role'}</small><b>{application.opportunityRoleName || '—'}</b></div>
                  <div><small>{bn ? 'Submitted' : 'Submitted'}</small><b>{dateTime(application.submittedAt, language)}</b></div>
                  {application.reviewedAt && <div><small>{bn ? 'Reviewed' : 'Reviewed'}</small><b>{dateTime(application.reviewedAt, language)}</b></div>}
                </div>

                <div className="rgi-statement">
                  <small>{bn ? 'Application statement' : 'Application statement'}</small>
                  <p>{application.applicationStatement}</p>
                </div>

                {application.decisionNote && <div className="rgi-decision-note"><b>{bn ? 'Review note' : 'Review note'}</b><p>{application.decisionNote}</p></div>}

                {(canReview || application.status === 'ACCEPTED' || canWithdraw) && <div className="rgi-actions">
                  {application.status === 'ACCEPTED' && <button type="button" className="rgi-primary" disabled={busy || busyMessageApplicationId === application.id} onClick={() => openApplicationConversation(application)}>{busyMessageApplicationId === application.id ? (bn ? 'খুলছে…' : 'Opening…') : (bn ? 'বার্তা' : 'Message')}</button>}
                  {canWithdraw && <button data-ico="x" type="button" className="rgi-danger" disabled={busy} onClick={() => withdrawApplication(application)}>{busy ? (bn ? 'প্রত্যাহার হচ্ছে…' : 'Withdrawing…') : (bn ? 'আবেদন প্রত্যাহার করুন' : 'Withdraw application')}</button>}
                  {canReview && <>
                    <button type="button" disabled={busy} onClick={() => updateApplication(application, 'UNDER_REVIEW')}>{busy ? '…' : (bn ? 'Under review' : 'Mark under review')}</button>
                    <button data-ico="x" type="button" className="rgi-danger" disabled={busy} onClick={() => updateApplication(application, 'REJECTED')}>{bn ? 'Reject' : 'Reject'}</button>
                    <button data-ico="check" type="button" className="rgi-primary" disabled={busy} onClick={() => updateApplication(application, 'ACCEPTED')}>{bn ? 'Accept' : 'Accept'}</button>
                  </>}
                </div>}
              </article>
            );
          })}
        </div>
      ) : (
        <div className="rgi-empty">
          <span aria-hidden="true">⌕</span>
          <h2>{tab === 'received' ? (bn ? 'এখনো কোনো application পাননি' : 'No applications received yet') : (bn ? 'আপনি এখনো apply করেননি' : 'No applications submitted yet')}</h2>
          <p>{tab === 'received'
            ? (bn ? 'আপনার published Opportunity-তে কেউ apply করলে এখানে দেখা যাবে।' : 'When someone applies to one of your published Opportunities, it will appear here.')
            : (bn ? 'Discover opportunities থেকে উপযুক্ত research opportunity-তে apply করুন।' : 'Apply to a suitable research opportunity from Discover opportunities.')}</p>
        </div>
      )}

      <Pagination page={data?.page || 0} totalPages={data?.totalPages || 0} onChange={setPage} language={language}/>

      <aside className="rgi-phase-note">
        <b>{bn ? 'Application ও Opportunity invitation আলাদা' : 'Applications and Opportunity invitations are separate'}</b>
        <p>{bn ? 'Application হলো researcher-এর পক্ষ থেকে করা আবেদন; Opportunity invitation হলো owner-এর পাঠানো নির্দিষ্ট role-এর আমন্ত্রণ। Linked Opportunity invitation গ্রহণ করলে role-এর opening reserve হয় এবং linked Project team-এ membership তৈরি হয়। Project Workspace থেকে আলাদা Project invitation ব্যবহার করে পরবর্তীতে আরও collaborator যুক্ত করা যায়।' : 'An application is researcher-initiated; an Opportunity invitation is an owner-issued offer for a specific role. Accepting an invitation for a Project-linked Opportunity reserves the role and adds the researcher to that Project team. Use a separate Project invitation from the Workspace to recruit additional collaborators later.'}</p>
      </aside>
      </>}
    </section>
  );
}