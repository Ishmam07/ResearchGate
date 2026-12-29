import React, { useCallback, useEffect, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import { researchGateApi as api } from './api.js';

export default function ProjectWorkingAgreementPanel({ projectId, currentUserId, language = 'en' }) {
  const bn = language === 'bn';
  const [team, setTeam] = useState(null);
  const [agreement, setAgreement] = useState(null);
  const [versions, setVersions] = useState([]);
  const [acknowledgements, setAcknowledgements] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);
  const [formOpen, setFormOpen] = useState(false);
  const [form, setForm] = useState({ title: '', content: '' });
  const [comment, setComment] = useState('');
  const [myAcknowledgement, setMyAcknowledgement] = useState(null);
  const owner = Boolean(team?.ownerUserId && currentUserId && team.ownerUserId === currentUserId);

  const load = useCallback(async () => {
    setLoading(true); setError('');
    try {
      const [teamResult, currentResult, versionsResult] = await Promise.all([
        api.getProjectTeam(projectId),
        api.getProjectWorkingAgreement(projectId).catch((requestError) => requestError?.status === 404 ? null : Promise.reject(requestError)),
        api.getProjectWorkingAgreementVersions(projectId),
      ]);
      const allVersions = versionsResult || [];
      const draftResult = allVersions.find((item) => item.status === 'DRAFT') || null;
      const ownerView = Boolean(teamResult?.ownerUserId && teamResult.ownerUserId === currentUserId);
      const visibleAgreement = ownerView && draftResult ? draftResult : currentResult;
      setTeam(teamResult); setAgreement(visibleAgreement); setVersions(allVersions);
      if (currentResult?.status === 'PUBLISHED' && ownerView) {
        setAcknowledgements(await api.getProjectWorkingAgreementAcknowledgements(projectId, currentResult.id));
        setMyAcknowledgement(null);
      } else if (currentResult?.status === 'PUBLISHED' && currentUserId) {
        setAcknowledgements(null);
        const events = await api.getProjectWorkingAgreementAcknowledgementHistory(projectId, currentResult.id);
        const ownEvent = (events || []).find((event) => event.actorUserId === currentUserId);
        setMyAcknowledgement(ownEvent || null);
      } else { setAcknowledgements(null); setMyAcknowledgement(null); }
      if (visibleAgreement?.status === 'DRAFT') setForm({ title: visibleAgreement.title || '', content: visibleAgreement.content || '' });
    } catch (requestError) { setError(requestError?.message || 'Working agreement could not be loaded.'); }
    finally { setLoading(false); }
  }, [projectId, currentUserId]);
  useEffect(() => { load(); }, [load]);

  const saveDraft = async (event) => {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      const saved = agreement?.status === 'DRAFT'
        ? await api.updateProjectWorkingAgreement(projectId, agreement.id, { ...form, expectedVersion: agreement.version })
        : await api.createProjectWorkingAgreement(projectId, form);
      setAgreement(saved); setNotice(bn ? 'Working agreement draft সংরক্ষিত হয়েছে।' : 'Working agreement draft saved.'); setFormOpen(false); await load();
    } catch (requestError) { setError(requestError?.message || 'Could not save the agreement.'); }
    finally { setBusy(false); }
  };

  const publish = async () => {
    if (!agreement?.id || !window.confirm(bn ? 'Agreement publish করবেন?' : 'Publish this working agreement?')) return;
    setBusy(true); setError('');
    try { await api.publishProjectWorkingAgreement(projectId, agreement.id); setNotice('Working agreement published.'); await load(); }
    catch (requestError) { setError(requestError?.message || 'Could not publish agreement.'); }
    finally { setBusy(false); }
  };

  const acknowledge = async (status) => {
    if (!agreement?.id) return;
    if (status === 'CHANGES_REQUESTED' && comment.trim().length < 10) { setError(bn ? 'কমপক্ষে ১০ অক্ষরের comment লিখুন।' : 'Please provide at least 10 characters explaining the requested changes.'); return; }
    setBusy(true); setError(''); setNotice('');
    try {
      await api.acknowledgeProjectWorkingAgreement(projectId, agreement.id, { status, comment: comment.trim() || null });
      setMyAcknowledgement({ eventType: status, actorUserId: currentUserId });
      setNotice(status === 'ACKNOWLEDGED' ? 'Agreement acknowledged.' : 'Changes requested.'); setComment(''); await load();
    } catch (requestError) { setError(requestError?.message || 'Could not record acknowledgement.'); }
    finally { setBusy(false); }
  };

  return <section className="rgp-detail-section phase8-module" aria-labelledby={`agreement-${projectId}`}>
    <div className="rgp-section-title"><div><h3 id={`agreement-${projectId}`}>{bn ? 'Working Agreement' : 'Working agreement'}</h3><small>{bn ? 'Team rules, expectations ও member acknowledgement' : 'Team rules, expectations and member acknowledgement'}</small></div>{owner && <button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={() => setFormOpen((value) => !value)}>{formOpen ? 'Close' : agreement?.status === 'DRAFT' ? 'Edit draft' : 'New agreement'}</button>}</div>
    {error && <div className="rgp-alert rgp-alert-error" role="alert">{error}</div>}{notice && <div className="rgp-alert rgp-alert-success" role="status">{notice}</div>}
    {formOpen && owner && <form className="phase8-form" onSubmit={saveDraft}><label>Agreement title<input required minLength={3} maxLength={180} value={form.title} onChange={(event) => setForm({ ...form, title: event.target.value })}/></label><label>Agreement content<textarea required minLength={20} maxLength={20000} rows={8} value={form.content} onChange={(event) => setForm({ ...form, content: event.target.value })}/></label><div className="phase8-actions"><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setFormOpen(false)}>Cancel</button><button type="submit" className="rgp-button rgp-button-primary" disabled={busy}>{busy ? 'Saving…' : 'Save draft'}</button></div></form>}
    {loading ? <Skeleton variant="list" rows={2} label="Loading working agreement…"/> : agreement ? <article className="phase8-card"><div className="phase8-card-head"><div><b>{agreement.title}</b><small>Version {agreement.versionNumber} · {agreement.status} · {agreement.createdByUsername ? `@${agreement.createdByUsername}` : ''}</small></div><span className={`phase8-pill phase8-${String(agreement.status).toLowerCase()}`}>{agreement.status}</span></div><div className="phase8-agreement-content">{agreement.content}</div>{owner && agreement.status === 'DRAFT' && <div className="phase8-actions"><button type="button" disabled={busy} onClick={publish}>Publish agreement</button></div>}
      {!owner && agreement.status === 'PUBLISHED' && (myAcknowledgement ? <p className="phase8-muted">{myAcknowledgement.eventType === 'ACKNOWLEDGED' ? 'You acknowledged this agreement.' : 'You requested changes to this agreement.'} A new published version will allow another acknowledgement.</p> : <div className="phase8-form"><label>Comment (required for change requests)<textarea maxLength={1500} rows={2} value={comment} onChange={(event) => setComment(event.target.value)}/></label><div className="phase8-actions"><button type="button" disabled={busy} onClick={() => acknowledge('CHANGES_REQUESTED')}>Request changes</button><button type="button" className="rgp-button rgp-button-primary" disabled={busy} onClick={() => acknowledge('ACKNOWLEDGED')}>Acknowledge</button></div></div>)}
    </article> : <div className="rgp-inline-empty"><b>No working agreement yet</b><p>The project owner can draft and publish the team's working agreement.</p></div>}
    {owner && acknowledgements && <div className="phase8-list"><h4>Member acknowledgements</h4><div className="phase8-summary-grid"><article><strong>{acknowledgements.acknowledged}</strong><small>Acknowledged</small></article><article><strong>{acknowledgements.changesRequested}</strong><small>Changes requested</small></article><article><strong>{acknowledgements.pending}</strong><small>Pending</small></article></div>{(acknowledgements.content || []).map((member) => <div className="phase8-member-row" key={member.memberUserId}><b>@{member.memberUsername}</b><span>{member.status || 'PENDING'}</span>{member.comment && <small>{member.comment}</small>}</div>)}</div>}
    {versions.length > 0 && <details className="phase8-versions"><summary>Agreement versions ({versions.length})</summary>{versions.map((item) => <p key={item.id}>v{item.versionNumber} · {item.title} · {item.status}</p>)}</details>}
  </section>;
}
