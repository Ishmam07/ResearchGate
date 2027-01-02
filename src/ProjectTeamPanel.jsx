import React, { useCallback, useEffect, useMemo, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import { researchGateApi as api } from './api.js';
import ProjectAvatar from './ProjectAvatar.jsx';
import './phase8-team.css';

function initials(value) {
  return String(value || 'R').trim().split(/\s+/).slice(0, 2).map((part) => part[0]?.toUpperCase() || '').join('') || 'R';
}

function affiliationLabel(person) {
  return [person.affiliationType, person.departmentName, person.programName].filter(Boolean).join(' · ');
}

export default function ProjectTeamPanel({ projectId, currentUsername, currentUserId = '', projectStatus, onOpenMessage, language = 'en' }) {
  const bn = language === 'bn';
  const [team, setTeam] = useState(null);
  const [invitations, setInvitations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');
  const [notice, setNotice] = useState('');
  const [busyId, setBusyId] = useState('');
  const [keyword, setKeyword] = useState('');
  const [inviteMessage, setInviteMessage] = useState('');
  const [searchResults, setSearchResults] = useState([]);
  const [searching, setSearching] = useState(false);
  const [searched, setSearched] = useState(false);

  const members = Array.isArray(team?.members) ? team.members : [];
  const isOwner = Boolean((team?.ownerUserId && currentUserId && team.ownerUserId === currentUserId)
    || (team?.ownerUsername && currentUsername && team.ownerUsername.toLowerCase() === currentUsername.toLowerCase()));
  const isCurrentMember = Boolean(currentUserId && members.some((member) => member.userId === currentUserId && member.status === 'ACTIVE'));
  const canInvite = isOwner && ['DRAFT', 'ACTIVE'].includes(projectStatus);
  const activeMemberIds = useMemo(() => new Set(members.filter((member) => member.status === 'ACTIVE').map((member) => member.userId)), [members]);
  const pendingInviteeIds = useMemo(() => new Set(invitations.filter((item) => item.status === 'PENDING').map((item) => item.inviteeUserId)), [invitations]);

  const loadTeam = useCallback(async ({ silent = false } = {}) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const teamResult = await api.getProjectTeam(projectId);
      setTeam(teamResult);
      const owner = Boolean(teamResult?.ownerUsername && currentUsername
        && teamResult.ownerUsername.toLowerCase() === currentUsername.toLowerCase());
      if (owner) {
        const invitationResult = await api.getProjectInvitations(projectId, { status: 'PENDING', page: 0, size: 30 });
        setInvitations(Array.isArray(invitationResult?.content) ? invitationResult.content : []);
      } else {
        setInvitations([]);
      }
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Team information লোড করা যায়নি।' : 'Project team could not be loaded.'));
    } finally {
      if (!silent) setLoading(false);
    }
  }, [projectId, currentUsername, bn]);

  useEffect(() => {
    let active = true;
    const run = async () => {
      setLoading(true);
      setError('');
      try {
        const teamResult = await api.getProjectTeam(projectId);
        if (!active) return;
        setTeam(teamResult);
        const owner = Boolean(teamResult?.ownerUsername && currentUsername
          && teamResult.ownerUsername.toLowerCase() === currentUsername.toLowerCase());
        if (owner) {
          const invitationResult = await api.getProjectInvitations(projectId, { status: 'PENDING', page: 0, size: 30 });
          if (!active) return;
          setInvitations(Array.isArray(invitationResult?.content) ? invitationResult.content : []);
        } else {
          setInvitations([]);
        }
      } catch (requestError) {
        if (active) setError(requestError?.message || (bn ? 'Team information লোড করা যায়নি।' : 'Project team could not be loaded.'));
      } finally {
        if (active) setLoading(false);
      }
    };
    run();
    return () => { active = false; };
  }, [projectId, currentUsername, bn]);

  const searchResearchers = async (event) => {
    event.preventDefault();
    const query = keyword.trim();
    if (query.length < 2) {
      setActionError(bn ? 'কমপক্ষে ২টি অক্ষর লিখুন।' : 'Enter at least 2 characters to search.');
      return;
    }
    setSearching(true);
    setActionError('');
    setSearched(true);
    try {
      const result = await api.searchResearchers({ keyword: query, page: 0, size: 8 });
      setSearchResults(Array.isArray(result?.content) ? result.content : []);
    } catch (requestError) {
      setSearchResults([]);
      setActionError(requestError?.message || (bn ? 'Researcher search ব্যর্থ হয়েছে।' : 'Researcher search failed.'));
    } finally {
      setSearching(false);
    }
  };

  const inviteResearcher = async (person) => {
    setBusyId(person.userId);
    setActionError('');
    setNotice('');
    try {
      await api.createProjectInvitation(projectId, {
        inviteeUserId: person.userId,
        invitationMessage: inviteMessage.trim() || null,
      });
      setNotice(bn ? `@${person.username}-কে invitation পাঠানো হয়েছে।` : `Invitation sent to @${person.username}.`);
      setSearchResults((current) => current.filter((candidate) => candidate.userId !== person.userId));
      await loadTeam({ silent: true });
    } catch (requestError) {
      setActionError(requestError?.message || (bn ? 'Invitation পাঠানো যায়নি।' : 'The invitation could not be sent.'));
    } finally {
      setBusyId('');
    }
  };

  const cancelInvitation = async (invitation) => {
    const confirmed = window.confirm(bn
      ? `@${invitation.inviteeUsername}-কে পাঠানো invitation বাতিল করবেন?`
      : `Cancel the pending invitation to @${invitation.inviteeUsername}?`);
    if (!confirmed) return;
    setBusyId(invitation.id);
    setActionError('');
    setNotice('');
    try {
      await api.cancelProjectInvitation(projectId, invitation.id);
      setNotice(bn ? 'Pending invitation বাতিল হয়েছে।' : 'Pending invitation cancelled.');
      await loadTeam({ silent: true });
    } catch (requestError) {
      setActionError(requestError?.message || (bn ? 'Invitation বাতিল করা যায়নি।' : 'The invitation could not be cancelled.'));
    } finally {
      setBusyId('');
    }
  };

  const openMessageConversation = async (memberUserId = null) => {
    const actionId = memberUserId || 'owner';
    setBusyId(`message:${actionId}`);
    setActionError('');
    setNotice('');
    try {
      const conversation = await api.startMessageConversation({
        projectId,
        ...(memberUserId ? { memberUserId } : {}),
      });
      onOpenMessage?.(conversation);
    } catch (requestError) {
      setActionError(requestError?.message || (bn ? 'বার্তা খোলা যায়নি।' : 'Could not open this conversation.'));
    } finally {
      setBusyId('');
    }
  };

  const removeMember = async (member) => {
    const confirmed = window.confirm(bn
      ? `@${member.username}-কে project থেকে সরাবেন? তাঁর open responsibility/task owner-এর কাছে reassign হবে।`
      : `Remove @${member.username} from this project? Their open responsibilities and tasks will be reassigned to the project owner.`);
    if (!confirmed) return;
    setBusyId(member.id);
    setActionError('');
    setNotice('');
    try {
      await api.removeProjectMember(projectId, member.id);
      setNotice(bn ? `@${member.username}-কে team থেকে সরানো হয়েছে।` : `@${member.username} was removed from the team.`);
      await loadTeam({ silent: true });
    } catch (requestError) {
      setActionError(requestError?.message || (bn ? 'Team member সরানো যায়নি।' : 'The team member could not be removed.'));
    } finally {
      setBusyId('');
    }
  };

  return (
    <section className="rgp-detail-section rgp-phase8-team" aria-labelledby="rgp-phase8-team-title">
      <div className="rgp-section-title rgp-phase8-section-title">
        <div><h3 id="rgp-phase8-team-title">{bn ? 'Project team' : 'Project team'}</h3><small>{bn ? 'Recruitment application, role invitation অথবা direct invitation accept করলে সদস্য যুক্ত হয়।' : 'Members join through an accepted recruitment application, role invitation, or direct Project invitation.'}</small></div>
        {team && <span className="rgp-recruitment-count">{members.length + 1}</span>}
      </div>
      {error && <div className="rgp-alert rgp-alert-error" role="alert">{error}<button type="button" onClick={() => loadTeam()}>{bn ? 'Retry' : 'Retry'}</button></div>}
      {loading ? <Skeleton variant="list" rows={2} label={bn ? 'Team লোড হচ্ছে…' : 'Loading project team…'}/> : team && (
        <>
          <div className="rgp-phase8-team-list">
            <article className="rgp-phase8-member-card rgp-phase8-owner-card">
              <ProjectAvatar className="rgp-phase8-avatar-photo" src={team.ownerAvatarUrl} name={team.ownerDisplayName} username={team.ownerUsername} size="md"/>
              <div className="rgp-phase8-member-copy"><b>{team.ownerDisplayName || team.ownerUsername}</b><small>@{team.ownerUsername}</small></div>
              <span className="rgp-phase8-role-pill">{bn ? 'Project owner' : 'Project owner'}</span>
              {!isOwner && isCurrentMember && <button type="button" className="rgp-button rgp-button-secondary rgp-button-small" onClick={() => openMessageConversation()} disabled={Boolean(busyId)}>{busyId === 'message:owner' ? (bn ? 'খুলছে…' : 'Opening…') : (bn ? 'বার্তা' : 'Message')}</button>}
            </article>
            {members.map((member) => (
              <article className="rgp-phase8-member-card" key={member.id}>
                <ProjectAvatar className="rgp-phase8-avatar-photo" src={member.avatarUrl} name={member.displayName} username={member.username} size="md"/>
                <div className="rgp-phase8-member-copy"><b>{member.displayName || member.username}</b><small>@{member.username}{affiliationLabel(member) ? ` · ${affiliationLabel(member)}` : ''}</small></div>
                <span className="rgp-phase8-role-pill">{member.recruitmentRoleName || (bn ? 'Member' : 'Member')}</span>
                {member.status === 'WAITING_FOR_PUBLISH' && <span className="rgp-phase8-role-pill rgp-phase8-waiting-pill">{bn ? 'Publish অপেক্ষায়' : 'Waiting for publish'}</span>}
                {isOwner && member.status === 'ACTIVE' && <button type="button" className="rgp-button rgp-button-secondary rgp-button-small" onClick={() => openMessageConversation(member.userId)} disabled={Boolean(busyId)}>{busyId === `message:${member.userId}` ? (bn ? 'খুলছে…' : 'Opening…') : (bn ? 'বার্তা' : 'Message')}</button>}
                {isOwner && ['ACTIVE', 'WAITING_FOR_PUBLISH'].includes(member.status) && <button type="button" className="rgp-button rgp-button-quiet rgp-button-small rgp-phase8-danger-button" onClick={() => removeMember(member)} disabled={Boolean(busyId)}>{busyId === member.id ? (bn ? 'অপেক্ষা…' : 'Working…') : (bn ? 'Remove' : 'Remove')}</button>}
              </article>
            ))}
          </div>
          {!members.length && <p className="rgp-phase8-muted">{bn ? 'এখনো কোনো additional team member নেই।' : 'No additional team members yet.'}</p>}

          {isOwner && (
            <div className="rgp-phase8-invite-area">
              <div className="rgp-phase8-subhead"><div><b>{bn ? 'Invite a researcher' : 'Invite a researcher'}</b><small>{bn ? 'শুধু discoverable profile এবং current verified DIU affiliation-সহ researcher invitation গ্রহণ করতে পারবেন।' : 'The backend requires a discoverable profile and a current, verified DIU affiliation for invitees.'}</small></div></div>
              {!canInvite && <p className="rgp-phase8-muted">{bn ? 'শুধু DRAFT অথবা ACTIVE project-এ invitation পাঠানো যায়।' : 'Invitations can only be sent while the project is DRAFT or ACTIVE.'}</p>}
              <form className="rgp-phase8-search-form" onSubmit={searchResearchers}>
                <label className="rgp-phase8-search-field"><span>{bn ? 'নাম বা username' : 'Name or username'}</span><input value={keyword} onChange={(event) => setKeyword(event.target.value)} minLength={2} maxLength={100} placeholder={bn ? 'Researcher খুঁজুন…' : 'Search the researcher directory…'} disabled={!canInvite || searching}/></label>
                <button type="submit" className="rgp-button rgp-button-secondary" disabled={!canInvite || searching}>{searching ? (bn ? 'খুঁজছে…' : 'Searching…') : (bn ? 'Search' : 'Search')}</button>
              </form>
              <label className="rgp-phase8-message-field"><span>{bn ? 'Invitation message (optional)' : 'Invitation message (optional)'}</span><textarea value={inviteMessage} onChange={(event) => setInviteMessage(event.target.value)} maxLength={1500} rows={2} disabled={!canInvite}/></label>
              {searched && !searching && searchResults.length === 0 && !actionError && <p className="rgp-phase8-muted">{bn ? 'কোনো researcher পাওয়া যায়নি।' : 'No researchers found for this search.'}</p>}
              {searchResults.length > 0 && <div className="rgp-phase8-search-results">
                {searchResults.map((person) => {
                  const alreadyMember = activeMemberIds.has(person.userId);
                  const alreadyInvited = pendingInviteeIds.has(person.userId);
                  const isSelf = Boolean(currentUsername && person.username?.toLowerCase() === currentUsername.toLowerCase());
                  const disabled = !canInvite || alreadyMember || alreadyInvited || isSelf || Boolean(busyId);
                  return <article className="rgp-phase8-researcher-result" key={person.userId}>
                    <ProjectAvatar className="rgp-phase8-avatar-photo" src={person.avatarUrl} name={person.displayName} username={person.username} size="md"/>
                    <div className="rgp-phase8-member-copy"><b>{person.displayName || person.username}</b><small>@{person.username}</small>{person.biography && <p>{person.biography}</p>}</div>
                    {isSelf ? <span className="rgp-phase8-state-label">{bn ? 'You' : 'You'}</span> : alreadyMember ? <span className="rgp-phase8-state-label">{bn ? 'Already member' : 'Already a member'}</span> : alreadyInvited ? <span className="rgp-phase8-state-label">{bn ? 'Invited' : 'Invited'}</span> : <button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => inviteResearcher(person)} disabled={disabled}>{busyId === person.userId ? (bn ? 'পাঠাচ্ছে…' : 'Sending…') : (bn ? 'Invite' : 'Invite')}</button>}
                  </article>;
                })}
              </div>}
              {actionError && <div className="rgp-alert rgp-alert-error rgp-phase8-action-alert" role="alert">{actionError}</div>}
              {notice && <p className="rgp-phase8-notice" role="status">{notice}</p>}
            </div>
          )}

          {isOwner && invitations.length > 0 && (
            <div className="rgp-phase8-pending-list">
              <div className="rgp-phase8-subhead"><b>{bn ? 'Pending invitations' : 'Pending invitations'}</b><span>{invitations.length}</span></div>
              {invitations.map((invitation) => <article className="rgp-phase8-pending-row" key={invitation.id}>
                <div><b>{invitation.inviteeDisplayName || invitation.inviteeUsername}</b><small>@{invitation.inviteeUsername} · {invitation.status}</small></div>
                <button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => cancelInvitation(invitation)} disabled={Boolean(busyId)}>{busyId === invitation.id ? (bn ? 'অপেক্ষা…' : 'Working…') : (bn ? 'Cancel' : 'Cancel')}</button>
              </article>)}
            </div>
          )}

          {actionError && !isOwner && <div className="rgp-alert rgp-alert-error rgp-phase8-action-alert" role="alert">{actionError}</div>}
          {notice && !isOwner && <p className="rgp-phase8-notice" role="status">{notice}</p>}
        </>
      )}
      <p className="rgp-phase8-privacy-note">{bn ? 'Team roster এবং membership backend authorization দ্বারা নিয়ন্ত্রিত। Invitation accept না করা পর্যন্ত invitee member হয় না।' : 'Team visibility and membership changes are enforced by the backend. An invitee does not become a member until the invitation is accepted.'}</p>
    </section>
  );
}
