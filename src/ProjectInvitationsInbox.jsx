import React, { useCallback, useEffect, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import { researchGateApi as api } from './api.js';
import './phase8-team.css';

function formatDate(value, language) {
  if (!value) return language === 'bn' ? 'তারিখ নেই' : 'Date unavailable';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return language === 'bn' ? 'তারিখ নেই' : 'Date unavailable';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    day: 'numeric', month: 'short', year: 'numeric',
  }).format(date);
}

export default function ProjectInvitationsInbox({ language = 'en', onMembershipChange }) {
  const bn = language === 'bn';
  const [received, setReceived] = useState([]);
  const [sent, setSent] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadInvitations = useCallback(async ({ silent = false } = {}) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const [incomingResult, sentResult] = await Promise.all([
        api.getMyProjectInvitations({ status: 'PENDING', page: 0, size: 20 }),
        api.getSentProjectInvitations({ status: 'PENDING', page: 0, size: 20 }),
      ]);
      setReceived(Array.isArray(incomingResult?.content) ? incomingResult.content : []);
      setSent(Array.isArray(sentResult?.content) ? sentResult.content : []);
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Project invitation লোড করা যায়নি।' : 'Project invitations could not be loaded.'));
    } finally {
      if (!silent) setLoading(false);
    }
  }, [bn]);

  useEffect(() => {
    let active = true;
    const run = async () => {
      setLoading(true);
      setError('');
      try {
        const [incomingResult, sentResult] = await Promise.all([
          api.getMyProjectInvitations({ status: 'PENDING', page: 0, size: 20 }),
          api.getSentProjectInvitations({ status: 'PENDING', page: 0, size: 20 }),
        ]);
        if (!active) return;
        setReceived(Array.isArray(incomingResult?.content) ? incomingResult.content : []);
        setSent(Array.isArray(sentResult?.content) ? sentResult.content : []);
      } catch (requestError) {
        if (active) setError(requestError?.message || (bn ? 'Project invitation লোড করা যায়নি।' : 'Project invitations could not be loaded.'));
      } finally {
        if (active) setLoading(false);
      }
    };
    run();
    return () => { active = false; };
  }, [bn]);

  const respond = async (invitation, status) => {
    setBusyId(invitation.id);
    setError('');
    setNotice('');
    try {
      await api.decideProjectInvitation(invitation.id, status);
      if (status === 'ACCEPTED') onMembershipChange?.();
      setNotice(status === 'ACCEPTED'
        ? (bn ? 'Invitation গ্রহণ করা হয়েছে। Project Draft থাকলে publish না হওয়া পর্যন্ত Shared with me-তে limited preview থাকবে।' : 'Invitation accepted. If the Project is still a draft, it will appear in Shared with me as a limited preview until publication.')
        : (bn ? 'Invitation প্রত্যাখ্যান করা হয়েছে।' : 'Invitation declined.'));
      await loadInvitations({ silent: true });
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Invitation update করা যায়নি।' : 'The invitation could not be updated.'));
    } finally {
      setBusyId('');
    }
  };

  const cancel = async (invitation) => {
    const confirmed = window.confirm(bn
      ? `@${invitation.inviteeUsername}-কে পাঠানো invitation বাতিল করবেন?`
      : `Cancel the invitation sent to @${invitation.inviteeUsername}?`);
    if (!confirmed) return;
    setBusyId(invitation.id);
    setError('');
    setNotice('');
    try {
      await api.cancelProjectInvitation(invitation.projectId, invitation.id);
      setNotice(bn ? 'Invitation বাতিল হয়েছে।' : 'Invitation cancelled.');
      await loadInvitations({ silent: true });
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Invitation বাতিল করা যায়নি।' : 'The invitation could not be cancelled.'));
    } finally {
      setBusyId('');
    }
  };

  if (!loading && !error && received.length === 0 && sent.length === 0 && !notice) return null;

  return (
    <section className="rgp-phase8-inbox" aria-labelledby="rgp-phase8-inbox-title">
      <div className="rgp-phase8-inbox-head">
        <div>
          <span className="rgp-eyebrow">PHASE 8 · TEAM COLLABORATION</span>
          <h2 id="rgp-phase8-inbox-title">{bn ? 'Project invitations' : 'Project invitations'}</h2>
          <p>{bn ? 'আপনাকে আমন্ত্রণ জানানো project দেখুন, অথবা আপনার পাঠানো pending invitation track করুন।' : 'Review projects you have been invited to and track invitations you have sent.'}</p>
        </div>
        <div className="rgp-phase8-inbox-counts">
          <span><b>{received.length}</b>{bn ? 'প্রাপ্ত' : 'Received'}</span>
          <span><b>{sent.length}</b>{bn ? 'পাঠানো' : 'Sent'}</span>
          <button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => loadInvitations()} disabled={loading || Boolean(busyId)}>{bn ? 'Refresh' : 'Refresh'}</button>
        </div>
      </div>

      {error && <div className="rgp-alert rgp-alert-error" role="alert">{error}<button type="button" onClick={() => loadInvitations()}>{bn ? 'আবার চেষ্টা' : 'Retry'}</button></div>}
      {notice && <p className="rgp-phase8-notice" role="status">{notice}</p>}
      {loading ? <Skeleton variant="list" rows={2} label={bn ? 'Invitation লোড হচ্ছে…' : 'Loading invitations…'}/> : (
        <div className="rgp-phase8-inbox-grid">
          <div className="rgp-phase8-inbox-column">
            <h3>{bn ? 'আপনার জন্য invitation' : 'Invitations to you'}</h3>
            {received.length ? received.map((invitation) => (
              <article className="rgp-phase8-invitation-card" key={invitation.id}>
                <div className="rgp-phase8-card-main">
                  <b>{invitation.projectTitle || (bn ? 'Untitled project' : 'Untitled project')}</b>
                  <span>{bn ? 'পাঠিয়েছেন' : 'Invited by'} · {invitation.inviterDisplayName || invitation.inviterUsername || 'Researcher'} (@{invitation.inviterUsername || 'unknown'})</span>
                  <small>{formatDate(invitation.sentAt, language)}</small>
                  {invitation.invitationMessage && <p>{invitation.invitationMessage}</p>}
                </div>
                <div className="rgp-phase8-card-actions">
                  <button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => respond(invitation, 'ACCEPTED')} disabled={Boolean(busyId)}>{busyId === invitation.id ? (bn ? 'অপেক্ষা…' : 'Working…') : (bn ? 'Accept' : 'Accept')}</button>
                  <button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => respond(invitation, 'REJECTED')} disabled={Boolean(busyId)}>{bn ? 'Decline' : 'Decline'}</button>
                </div>
              </article>
            )) : <p className="rgp-phase8-muted">{bn ? 'এখন কোনো pending invitation নেই।' : 'You have no pending project invitations.'}</p>}
          </div>
          <div className="rgp-phase8-inbox-column">
            <h3>{bn ? 'আপনার পাঠানো invitation' : 'Invitations you sent'}</h3>
            {sent.length ? sent.map((invitation) => (
              <article className="rgp-phase8-invitation-card" key={invitation.id}>
                <div className="rgp-phase8-card-main">
                  <b>{invitation.projectTitle || (bn ? 'Untitled project' : 'Untitled project')}</b>
                  <span>{bn ? 'প্রাপক' : 'To'} · {invitation.inviteeDisplayName || invitation.inviteeUsername || 'Researcher'} (@{invitation.inviteeUsername || 'unknown'})</span>
                  <small>{formatDate(invitation.sentAt, language)} · <strong>PENDING</strong></small>
                </div>
                <div className="rgp-phase8-card-actions">
                  <button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => cancel(invitation)} disabled={Boolean(busyId)}>{busyId === invitation.id ? (bn ? 'অপেক্ষা…' : 'Working…') : (bn ? 'Cancel invite' : 'Cancel invite')}</button>
                </div>
              </article>
            )) : <p className="rgp-phase8-muted">{bn ? 'আপনার পাঠানো pending invitation নেই।' : 'You have no pending invitations sent.'}</p>}
          </div>
        </div>
      )}
    </section>
  );
}
