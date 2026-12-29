import React, { useCallback, useEffect, useMemo, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import { researchGateApi as api } from './api.js';
import './opportunity-invitations.css';

const INVITATION_STATUSES = ['PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'REMOVED'];

function prettyStatus(value) {
  return String(value || 'UNKNOWN').replaceAll('_', ' ').toLowerCase()
    .replace(/(^|\s)\S/g, (match) => match.toUpperCase());
}

function dateTime(value, language) {
  if (!value) return '—';
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return '—';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    dateStyle: 'medium', timeStyle: 'short',
  }).format(parsed);
}

function InvitationStatus({ value }) {
  return <span className={`oix-status oix-status-${String(value || 'unknown').toLowerCase()}`}>{prettyStatus(value)}</span>;
}

function PageControls({ page, totalPages, onChange, language }) {
  if (totalPages <= 1) return null;
  const bn = language === 'bn';
  return <div className="oix-pagination">
    <button type="button" disabled={page <= 0} onClick={() => onChange(page - 1)}>{bn ? 'আগের পৃষ্ঠা' : 'Previous'}</button>
    <span>{bn ? `পৃষ্ঠা ${page + 1} / ${totalPages}` : `Page ${page + 1} of ${totalPages}`}</span>
    <button type="button" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>{bn ? 'পরের পৃষ্ঠা' : 'Next'}</button>
  </div>;
}

export function OpportunityInvitationsInbox({ language = 'en' }) {
  const bn = language === 'bn';
  const [status, setStatus] = useState('PENDING');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [busyId, setBusyId] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const load = useCallback(async (targetPage = page, targetStatus = status) => {
    setLoading(true);
    setError('');
    try {
      const result = await api.getMyOpportunityInvitations({
        status: targetStatus || undefined, page: targetPage, size: 12,
      });
      setData(result);
      return result;
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Opportunity invitation load করা যায়নি।' : 'Could not load Opportunity invitations.'));
      return null;
    } finally {
      setLoading(false);
    }
  }, [page, status, bn]);

  useEffect(() => { load(page, status); }, [page, status, load]);

  const respond = async (invitation, nextStatus) => {
    setBusyId(invitation.id);
    setError('');
    setNotice('');
    try {
      await api.decideOpportunityInvitation(invitation.id, nextStatus);
      await load(page, status);
      setNotice(nextStatus === 'ACCEPTED'
        ? (bn ? 'Invitation গ্রহণ করা হয়েছে; নির্দিষ্ট role-এর opening reserve হয়েছে।' : 'Invitation accepted; the selected role opening is now reserved.')
        : (bn ? 'Invitation প্রত্যাখ্যান করা হয়েছে।' : 'Invitation declined.'));
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Invitation-এর উত্তর পাঠানো যায়নি।' : 'Could not respond to this invitation.'));
    } finally {
      setBusyId('');
    }
  };

  const invitations = Array.isArray(data?.content) ? data.content : [];

  return <section className="oix-inbox" aria-label={bn ? 'Opportunity invitations' : 'Opportunity invitations'}>
    <div className="oix-toolbar">
      <div><b>{bn ? 'আপনাকে পাঠানো Opportunity invitation' : 'Opportunity invitations sent to you'}</b><span>{data?.totalElements ?? 0} {bn ? 'টি মোট' : 'total'}</span></div>
      <div className="oix-toolbar-actions">
        <label><span>{bn ? 'Status' : 'Status'}</span>
          <select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); setNotice(''); }}>
            <option value="">{bn ? 'সব status' : 'All statuses'}</option>
            {INVITATION_STATUSES.map((value) => <option key={value} value={value}>{prettyStatus(value)}</option>)}
          </select>
        </label>
        <button type="button" className="oix-secondary-button" onClick={() => load(page, status)} disabled={loading}>{loading ? (bn ? 'লোড হচ্ছে…' : 'Loading…') : (bn ? 'Refresh' : 'Refresh')}</button>
      </div>
    </div>

    {error && <div className="oix-alert oix-alert-error" role="alert">{error}</div>}
    {notice && <div className="oix-alert oix-alert-success" role="status">{notice}</div>}

    {loading && !data ? <Skeleton variant="list" rows={2} label={bn ? 'Invitation load হচ্ছে…' : 'Loading invitations…'}/> : invitations.length ? <div className="oix-list">
      {invitations.map((invitation) => {
        const opportunity = invitation.opportunity || {};
        const pending = invitation.status === 'PENDING';
        const draftProjectInvite = opportunity.status === 'DRAFT' && Boolean(opportunity.linkedToProject);
        const openCampaignInvite = opportunity.status === 'OPEN' && Boolean(opportunity.applicationDeadlineAt) && new Date(opportunity.applicationDeadlineAt).getTime() > Date.now();
        const canAccept = draftProjectInvite || openCampaignInvite;
        const busy = busyId === invitation.id;
        return <article className="oix-card" key={invitation.id}>
          <div className="oix-card-head">
            <div><span className="oix-eyebrow">{bn ? 'ROLE-SPECIFIC INVITATION' : 'ROLE-SPECIFIC INVITATION'}</span>
              <h3>{opportunity.title || (bn ? 'Opportunity' : 'Opportunity')}</h3>
              <p>{bn ? 'পাঠিয়েছেন' : 'Invited by'} <b>{invitation.inviterDisplayName || invitation.inviterUsername || 'Researcher'}</b>{invitation.inviterUsername ? ` · @${invitation.inviterUsername}` : ''}</p>
            </div>
            <InvitationStatus value={invitation.status}/>
          </div>
          <div className="oix-meta-grid">
            <div><small>{bn ? 'আমন্ত্রিত role' : 'Invited role'}</small><b>{invitation.invitedRoleName || '—'}</b></div>
            <div><small>{bn ? 'গবেষণার ক্ষেত্র' : 'Research area'}</small><b>{opportunity.researchArea || '—'}</b></div>
            <div><small>{bn ? 'Project stage' : 'Project stage'}</small><b>{prettyStatus(opportunity.projectStage) || '—'}</b></div>
            <div><small>{bn ? 'পাঠানো হয়েছে' : 'Sent'}</small><b>{dateTime(invitation.sentAt, language)}</b></div>
            {invitation.respondedAt && <div><small>{bn ? 'উত্তর দিয়েছেন' : 'Responded'}</small><b>{dateTime(invitation.respondedAt, language)}</b></div>}
          </div>
          {opportunity.summary && <div className="oix-copy"><small>{bn ? 'সংক্ষিপ্ত বিবরণ' : 'Summary'}</small><p>{opportunity.summary}</p></div>}
          {invitation.invitationMessage && <div className="oix-message"><small>{bn ? 'ব্যক্তিগত আমন্ত্রণ বার্তা' : 'Invitation message'}</small><p>{invitation.invitationMessage}</p></div>}
          <details className="oix-brief-details">
            <summary>{bn ? 'সম্পূর্ণ Opportunity brief দেখুন' : 'Review the full Opportunity brief'}</summary>
            {opportunity.problemStatement && <div><b>{bn ? 'Research problem' : 'Research problem'}</b><p>{opportunity.problemStatement}</p></div>}
            {opportunity.expectedTasks && <div><b>{bn ? 'প্রত্যাশিত কাজ' : 'Expected tasks'}</b><p>{opportunity.expectedTasks}</p></div>}
            {opportunity.expectedDeliverables && <div><b>{bn ? 'Deliverables' : 'Deliverables'}</b><p>{opportunity.expectedDeliverables}</p></div>}
            {opportunity.creditExpectations && <div><b>{bn ? 'Contribution & credit' : 'Contribution & credit'}</b><p>{opportunity.creditExpectations}</p></div>}
            {opportunity.dataAccessRestrictions && <div><b>{bn ? 'Data access restrictions' : 'Data access restrictions'}</b><p>{opportunity.dataAccessRestrictions}</p></div>}
            {Array.isArray(opportunity.roles) && opportunity.roles.length > 0 && <div><b>{bn ? 'Roles' : 'Roles'}</b><ul>{opportunity.roles.map((role) => <li key={role.id}>{role.roleName} · {Math.max(0, (role.openingsTotal || 0) - (role.filledOpenings || 0))} {bn ? 'টি খালি' : 'open'}</li>)}</ul></div>}
          </details>
          {pending ? <>
            <div className="oix-actions">
              <button type="button" className="oix-danger-button" onClick={() => respond(invitation, 'REJECTED')} disabled={busy}>{busy ? (bn ? 'অপেক্ষা করুন…' : 'Working…') : (bn ? 'প্রত্যাখ্যান' : 'Decline')}</button>
              <button type="button" className="oix-primary-button" onClick={() => respond(invitation, 'ACCEPTED')} disabled={busy || !canAccept}>{busy ? (bn ? 'অপেক্ষা করুন…' : 'Working…') : (bn ? 'আমন্ত্রণ গ্রহণ' : 'Accept invitation')}</button>
            </div>
            {draftProjectInvite && <p className="oix-outcome-note">{bn ? 'এখনই invitation গ্রহণ করতে পারবেন। Project publish না হওয়া পর্যন্ত শুধু limited preview থাকবে; publish হলে full workspace খুলবে।' : 'You can accept now. You will see a limited Project preview until the owner publishes it; the full workspace opens after publication.'}</p>}
            {!canAccept && <p className="oix-outcome-note">{opportunity.status === 'DRAFT'
              ? (bn ? 'এটি কোনো Draft Project-এর সঙ্গে linked নয়। Owner publish করলে invitation গ্রহণ করতে পারবেন।' : 'This draft is not linked to a Project. You can accept after the owner publishes it.')
              : (bn ? 'Opportunity এখন invitation গ্রহণ করছে না। Owner-এর সঙ্গে যোগাযোগ করুন।' : 'This Opportunity is not currently accepting invitations. Contact its owner.')}</p>}
          </> : invitation.status === 'ACCEPTED' ? <p className="oix-outcome-note">{invitation.opportunity?.linkedToProject
            ? (invitation.opportunity?.status === 'DRAFT'
              ? (bn ? 'আপনি Project-এর Shared with me অংশে limited preview পাবেন। Owner publish করলে full workspace খুলবে।' : 'You can see a limited Project preview in Shared with me. The full workspace opens when the owner publishes it.')
              : (bn ? 'Role-এর opening reserve হয়েছে এবং আপনি linked Research Project-এর team member হয়েছেন।' : 'The role opening is reserved and you have joined the linked Research Project team.'))
            : (bn ? 'এই role-এর opening reserve হয়েছে। এই Opportunity-এর সঙ্গে কোনো Research Project linked নেই।' : 'The role opening is reserved. This Opportunity is not linked to a Research Project.')}</p> : null}
        </article>;
      })}
    </div> : <div className="oix-empty"><b>{status ? (bn ? 'এই status-এ কোনো invitation নেই' : `No ${prettyStatus(status).toLowerCase()} invitations`) : (bn ? 'এখনো কোনো Opportunity invitation পাননি' : 'No Opportunity invitations yet')}</b><p>{bn ? 'কোনো Opportunity owner আপনাকে নির্দিষ্ট role-এর জন্য আমন্ত্রণ জানালে এখানে দেখা যাবে।' : 'When an Opportunity owner invites you to a specific role, the invitation and full brief will appear here.'}</p></div>}

    <PageControls page={data?.page || 0} totalPages={data?.totalPages || 0} onChange={setPage} language={language}/>
  </section>;
}

export function OpportunityInvitationManager({ opportunity, language = 'en' }) {
  const bn = language === 'bn';
  const opportunityId = opportunity?.id;
  const roles = useMemo(() => Array.isArray(opportunity?.roles) ? opportunity.roles : [], [opportunity?.roles]);
  const availableRoles = useMemo(() => roles.filter((role) => (role.openingsTotal ?? 0) > (role.filledOpenings ?? 0)), [roles]);
  const canInvite = ['DRAFT', 'OPEN'].includes(opportunity?.status) && availableRoles.length > 0
    && (opportunity?.status === 'DRAFT' || (Boolean(opportunity?.applicationDeadlineAt) && new Date(opportunity.applicationDeadlineAt).getTime() > Date.now()));
  const [roleId, setRoleId] = useState('');
  const [keyword, setKeyword] = useState('');
  const [inviteMessage, setInviteMessage] = useState('');
  const [searchResults, setSearchResults] = useState([]);
  const [searched, setSearched] = useState(false);
  const [searching, setSearching] = useState(false);
  const [invitations, setInvitations] = useState([]);
  const [loadingInvitations, setLoadingInvitations] = useState(false);
  const [busyId, setBusyId] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    if (!availableRoles.some((role) => role.id === roleId)) setRoleId(availableRoles[0]?.id || '');
  }, [availableRoles, roleId]);

  const loadInvitations = useCallback(async () => {
    if (!opportunityId) return;
    setLoadingInvitations(true);
    setError('');
    try {
      const result = await api.getOpportunityInvitations(opportunityId, { page: 0, size: 50 });
      setInvitations(Array.isArray(result?.content) ? result.content : []);
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'পাঠানো invitation load করা যায়নি।' : 'Could not load invitations for this Opportunity.'));
    } finally {
      setLoadingInvitations(false);
    }
  }, [opportunityId, bn]);

  useEffect(() => { loadInvitations(); }, [loadInvitations]);

  const searchResearchers = async (event) => {
    event.preventDefault();
    if (!canInvite) return;
    const query = keyword.trim();
    if (query.length < 2) {
      setError(bn ? 'কমপক্ষে ২টি অক্ষর লিখুন।' : 'Enter at least 2 characters to search.');
      return;
    }
    setSearching(true);
    setSearched(true);
    setError('');
    setNotice('');
    try {
      const result = await api.searchResearchers({ keyword: query, page: 0, size: 8 });
      setSearchResults(Array.isArray(result?.content) ? result.content : []);
    } catch (requestError) {
      setSearchResults([]);
      setError(requestError?.message || (bn ? 'Researcher search ব্যর্থ হয়েছে।' : 'Researcher search failed.'));
    } finally {
      setSearching(false);
    }
  };

  const sendInvitation = async (person) => {
    if (!canInvite || !roleId || !person?.userId) return;
    setBusyId(person.userId);
    setError('');
    setNotice('');
    try {
      await api.createOpportunityInvitation(opportunityId, {
        inviteeUserId: person.userId,
        opportunityRoleId: roleId,
        invitationMessage: inviteMessage.trim() || null,
      });
      setNotice(bn ? `@${person.username}-কে ${availableRoles.find((role) => role.id === roleId)?.roleName || 'role'}-এর invitation পাঠানো হয়েছে।` : `Invitation sent to @${person.username} for ${availableRoles.find((role) => role.id === roleId)?.roleName || 'the selected role'}.`);
      setSearchResults((current) => current.filter((candidate) => candidate.userId !== person.userId));
      await loadInvitations();
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Opportunity invitation পাঠানো যায়নি।' : 'The Opportunity invitation could not be sent.'));
    } finally {
      setBusyId('');
    }
  };

  const cancelInvitation = async (invitation) => {
    const username = invitation.inviteeUsername || 'this researcher';
    if (!window.confirm(bn ? `@${username}-কে পাঠানো pending invitation বাতিল করবেন?` : `Cancel the pending invitation to @${username}?`)) return;
    setBusyId(invitation.id);
    setError('');
    setNotice('');
    try {
      await api.cancelOpportunityInvitation(opportunityId, invitation.id);
      setNotice(bn ? 'Pending invitation বাতিল হয়েছে।' : 'Pending invitation cancelled.');
      await loadInvitations();
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Invitation বাতিল করা যায়নি।' : 'The invitation could not be cancelled.'));
    } finally {
      setBusyId('');
    }
  };

  const activeInviteeIds = useMemo(() => new Set(
    invitations.filter((item) => ['PENDING', 'ACCEPTED'].includes(item.status)).map((item) => item.inviteeUserId),
  ), [invitations]);

  if (!opportunityId) return null;

  return <section className="oix-manager" aria-labelledby="oix-manager-title">
    <div className="oix-section-heading"><div><h3 id="oix-manager-title">{bn ? 'Researcher-কে সরাসরি আমন্ত্রণ' : 'Invite a researcher directly'}</h3><p>{bn ? 'একটি নির্দিষ্ট Opportunity role-এর জন্য discoverable researcher-কে invitation পাঠান।' : 'Invite a discoverable researcher to a specific role in this Opportunity.'}</p></div><span className="oix-count">{invitations.length}</span></div>
    {!canInvite && <p className="oix-helper-note">{!['DRAFT', 'OPEN'].includes(opportunity.status) ? (bn ? 'শুধু DRAFT অথবা OPEN Opportunity-তে invitation পাঠানো যায়।' : 'Invitations can only be sent while this Opportunity is a draft or open.') : (bn ? 'সব role-এর opening পূর্ণ; নতুন invitation পাঠানো যাবে না।' : 'All role openings are filled; no new invitations can be sent.')}</p>}
    {opportunity.status === 'DRAFT' && <p className="oix-helper-note">{bn ? 'Draft থেকেই invitation পাঠানো ও গ্রহণ করা যাবে। Project publish না হওয়া পর্যন্ত accepted collaborator শুধু limited preview দেখবে।' : 'Invitations can be sent and accepted while the Project is a draft. Accepted collaborators see a limited preview until publication.'}</p>}
    {canInvite && <>
      <label className="oix-field"><span>{bn ? 'কোন role-এর জন্য আমন্ত্রণ?' : 'Which role are you inviting for?'}</span>
        <select value={roleId} onChange={(event) => setRoleId(event.target.value)} disabled={searching || Boolean(busyId)}>
          {availableRoles.map((role) => <option key={role.id} value={role.id}>{role.roleName} · {Math.max(0, role.openingsTotal - role.filledOpenings)} {bn ? 'টি খালি' : 'open'}</option>)}
        </select>
      </label>
      <form className="oix-search-form" onSubmit={searchResearchers}>
        <label className="oix-field"><span>{bn ? 'নাম বা username' : 'Researcher name or username'}</span><input value={keyword} onChange={(event) => setKeyword(event.target.value)} minLength={2} maxLength={100} placeholder={bn ? 'Researcher খুঁজুন…' : 'Search the researcher directory…'} disabled={searching || Boolean(busyId)}/></label>
        <button type="submit" className="oix-secondary-button" disabled={searching || Boolean(busyId)}>{searching ? (bn ? 'খুঁজছে…' : 'Searching…') : (bn ? 'খুঁজুন' : 'Search')}</button>
      </form>
      <label className="oix-field"><span>{bn ? 'Invitation message (ঐচ্ছিক)' : 'Invitation message (optional)'}</span><textarea value={inviteMessage} onChange={(event) => setInviteMessage(event.target.value)} maxLength={1500} rows={2} disabled={Boolean(busyId)} placeholder={bn ? 'কেন এই researcher-কে invite করছেন তা লিখুন…' : 'Explain why you are inviting this researcher…'}/></label>
      {searched && !searching && searchResults.length === 0 && !error && <p className="oix-helper-note">{bn ? 'কোনো researcher পাওয়া যায়নি।' : 'No researchers found for this search.'}</p>}
      {searchResults.length > 0 && <div className="oix-search-results">{searchResults.map((person) => {
        const alreadyInvited = activeInviteeIds.has(person.userId);
        const isSelf = Boolean(opportunity.creatorUsername && person.username?.toLowerCase() === opportunity.creatorUsername.toLowerCase());
        return <article className="oix-researcher-result" key={person.userId}>
          <div><b>{person.displayName || person.username}</b><small>@{person.username}{person.departmentName ? ` · ${person.departmentName}` : ''}</small>{person.biography && <p>{person.biography}</p>}</div>
          {isSelf ? <span className="oix-result-state">{bn ? 'আপনি' : 'You'}</span> : alreadyInvited ? <span className="oix-result-state">{bn ? 'ইতোমধ্যে আমন্ত্রিত' : 'Already invited'}</span> : <button type="button" className="oix-primary-button" onClick={() => sendInvitation(person)} disabled={Boolean(busyId) || !roleId}>{busyId === person.userId ? (bn ? 'পাঠাচ্ছে…' : 'Sending…') : (bn ? 'Invite' : 'Invite')}</button>}
        </article>;
      })}</div>}
    </>}

    {error && <div className="oix-alert oix-alert-error" role="alert">{error}</div>}
    {notice && <div className="oix-alert oix-alert-success" role="status">{notice}</div>}

    <div className="oix-sent-heading"><b>{bn ? 'এই Opportunity থেকে পাঠানো invitation' : 'Invitations sent for this Opportunity'}</b><button type="button" className="oix-text-button" onClick={loadInvitations} disabled={loadingInvitations}>{loadingInvitations ? (bn ? 'লোড হচ্ছে…' : 'Loading…') : (bn ? 'Refresh' : 'Refresh')}</button></div>
    {loadingInvitations && !invitations.length ? <Skeleton variant="list" rows={2} label={bn ? 'Invitation load হচ্ছে…' : 'Loading invitations…'}/> : invitations.length ? <div className="oix-sent-list">
      {invitations.map((invitation) => <article className="oix-sent-row" key={invitation.id}>
        <div><b>{invitation.inviteeDisplayName || invitation.inviteeUsername}</b><small>@{invitation.inviteeUsername} · {invitation.invitedRoleName || '—'} · {dateTime(invitation.sentAt, language)}</small></div>
        <InvitationStatus value={invitation.status}/>
        {invitation.status === 'PENDING' && <button type="button" className="oix-text-danger" onClick={() => cancelInvitation(invitation)} disabled={Boolean(busyId)}>{busyId === invitation.id ? (bn ? 'অপেক্ষা করুন…' : 'Working…') : (bn ? 'বাতিল' : 'Cancel')}</button>}
      </article>)}
    </div> : <p className="oix-helper-note">{bn ? 'এই Opportunity থেকে এখনো invitation পাঠানো হয়নি।' : 'No invitations have been sent for this Opportunity yet.'}</p>}
  </section>;
}
