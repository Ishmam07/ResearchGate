import React, { useCallback, useEffect, useMemo, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import ProjectAvatar from './ProjectAvatar.jsx';
import { researchGateApi as api } from './api.js';
import './project-task-details.css';

const label = (value) => String(value || '—').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
const terminal = (status) => ['COMPLETED', 'CANCELLED'].includes(status);
const externalUrl = (value) => {
  try { const u = new URL(value); return ['http:', 'https:'].includes(u.protocol) ? u.href : null; }
  catch { return null; }
};
const timeLabel = (value, language) => {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Dhaka',
  }).format(date);
};

export default function ProjectTaskDetailsPage({ projectId, project, taskId, currentUserId, language = 'en', onBack, onTaskChanged }) {
  const bn = language === 'bn';
  const t = (en, bangla) => (bn ? bangla : en);
  const [task, setTask] = useState(null);
  const [team, setTeam] = useState(null);
  const [history, setHistory] = useState([]);
  const [submissions, setSubmissions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [progressPercentage, setProgressPercentage] = useState('0');
  const [updateSummary, setUpdateSummary] = useState('');
  const [evidenceReference, setEvidenceReference] = useState('');
  const [reviewComment, setReviewComment] = useState('');

  const load = useCallback(async (quiet = false) => {
    if (!quiet) setLoading(true);
    setError('');
    try {
      const [taskResult, teamResult, historyResult, submissionResult] = await Promise.all([
        api.getProjectTask(projectId, taskId),
        api.getProjectTeam(projectId),
        api.getProjectTaskHistory(projectId, taskId),
        api.getProjectTaskSubmissions(projectId, taskId),
      ]);
      setTask(taskResult);
      setTeam(teamResult);
      setHistory(Array.isArray(historyResult) ? historyResult : []);
      setSubmissions(Array.isArray(submissionResult) ? submissionResult : []);
      setProgressPercentage(String(taskResult?.progressPercentage ?? 0));
    } catch (e) {
      setError(e?.message || t('Could not load this task.', 'টাস্কটি লোড করা যায়নি।'));
    } finally { if (!quiet) setLoading(false); }
  }, [projectId, taskId]);

  useEffect(() => { load(); }, [load]);

  const writableProject = ['DRAFT', 'ACTIVE'].includes(project?.status);
  const owner = Boolean(team?.ownerUserId && currentUserId && String(team.ownerUserId) === String(currentUserId));
  const activeMembers = useMemo(() => (team?.members || []).filter((member) => member.status === 'ACTIVE'), [team]);
  const reviewerMember = activeMembers.find((member) => String(member.userId) === String(currentUserId));
  const assignee = Boolean(task?.assigneeUserId && currentUserId && String(task.assigneeUserId) === String(currentUserId));
  const reviewer = writableProject && !assignee && (owner || ['MENTOR', 'SUPERVISOR'].includes(reviewerMember?.taskReviewRole));
  const pendingSubmission = submissions.find((item) => item.reviewStatus === 'PENDING');
  const canSubmit = assignee && task && !['IN_REVIEW', 'COMPLETED', 'CANCELLED'].includes(task.status) && writableProject;
  const milestone = (project?.milestones || []).find((item) => String(item.id) === String(task?.milestoneId));
  const ownerName = team?.ownerDisplayName || team?.ownerUsername || 'Project owner';

  const submitProgress = async (event) => {
    event.preventDefault();
    const progress = Number(progressPercentage);
    if (!Number.isInteger(progress) || progress < 0 || progress > 100) {
      setError(t('Progress must be a whole number from 0 to 100.', 'অগ্রগতি ০ থেকে ১০০-এর পূর্ণসংখ্যা হতে হবে।'));
      return;
    }
    setBusy('submit'); setError(''); setNotice('');
    try {
      await api.submitProjectTaskProgress(projectId, taskId, {
        progressPercentage: progress,
        updateSummary: updateSummary.trim(),
        evidenceReference: evidenceReference.trim() || null,
      });
      setUpdateSummary(''); setEvidenceReference('');
      setNotice(t('Progress submitted for review.', 'অগ্রগতি পর্যালোচনার জন্য জমা হয়েছে।'));
      await load(true); onTaskChanged?.();
    } catch (e) { setError(e?.message || t('Could not submit progress.', 'অগ্রগতি জমা দেওয়া যায়নি।')); }
    finally { setBusy(''); }
  };

  const reviewSubmission = async (decision) => {
    if (!pendingSubmission) return;
    if (decision === 'REQUEST_CHANGES' && reviewComment.trim().length < 3) {
      setError(t('Add a short review comment before requesting changes.', 'পরিবর্তন চাইলে review comment লিখুন।'));
      return;
    }
    setBusy(decision); setError(''); setNotice('');
    try {
      await api.reviewProjectTaskSubmission(projectId, taskId, pendingSubmission.id, {
        decision, comment: reviewComment.trim() || null,
      });
      setReviewComment('');
      setNotice(decision === 'APPROVE'
        ? t('Task approved and completed.', 'টাস্ক অনুমোদিত ও সম্পন্ন হয়েছে।')
        : decision === 'ACKNOWLEDGE_PROGRESS'
          ? t('Progress acknowledged. The assignee can continue work and submit another update.', 'অগ্রগতি গ্রহণ করা হয়েছে। Assignee কাজ চালিয়ে নতুন update জমা দিতে পারবেন।')
          : t('Changes requested. The assignee can revise and resubmit.', 'পরিবর্তন চাওয়া হয়েছে; assignee আবার জমা দিতে পারবেন।'));
      await load(true); onTaskChanged?.();
    } catch (e) { setError(e?.message || t('Could not review this submission.', 'সাবমিশন review করা যায়নি।')); }
    finally { setBusy(''); }
  };

  const setMemberRole = async (member, role) => {
    setBusy(`role-${member.id}`); setError(''); setNotice('');
    try {
      await api.updateProjectMemberTaskReviewRole(projectId, member.id, role);
      setTeam((current) => current ? ({ ...current, members: current.members.map((item) => item.id === member.id ? { ...item, taskReviewRole: role } : item) }) : current);
      setNotice(t('Reviewer role updated.', 'Reviewer role আপডেট হয়েছে।'));
    } catch (e) { setError(e?.message || t('Could not update reviewer role.', 'Reviewer role আপডেট করা যায়নি।')); }
    finally { setBusy(''); }
  };

  if (loading) return <section className="ptd"><button type="button" className="ptd-back" onClick={onBack}>← {t('Back to workspace', 'Workspace-এ ফিরুন')}</button><Skeleton variant="list" rows={5} label={t('Loading task details…', 'Task details লোড হচ্ছে…')} /></section>;

  return (
    <section className="ptd" aria-labelledby="ptd-title">
      <div className="ptd-toolbar">
        <button type="button" className="ptd-back" onClick={onBack}>← {t('Back to workspace', 'Workspace-এ ফিরুন')}</button>
        <span>{t('TASK DETAIL', 'টাস্কের বিস্তারিত')}</span>
        <button type="button" className="ptd-quiet" disabled={busy !== ''} onClick={() => load()}>{t('Refresh', 'রিফ্রেশ')}</button>
      </div>
      {error && <div className="ptd-alert ptd-alert-error" role="alert">{error}</div>}
      {notice && <div className="ptd-alert ptd-alert-success" role="status">{notice}</div>}
      {!task ? <p className="ptd-empty">{t('Task was not found or is no longer available.', 'টাস্কটি পাওয়া যায়নি বা আর ব্যবহার করা যাচ্ছে না।')}</p> : <>
        <header className="ptd-hero">
          <div className="ptd-hero-copy">
            <p className="ptd-eyebrow">{project?.title || team?.projectTitle || t('Research project', 'গবেষণা প্রজেক্ট')}</p>
            <h2 id="ptd-title">{task.title}</h2>
            {task.description && <p className="ptd-description">{task.description}</p>}
            <div className="ptd-tags"><span data-status={task.status}>{label(task.status)}</span><span data-priority={task.priority}>{label(task.priority)} priority</span>{task.overdue && !terminal(task.status) && <span className="ptd-overdue">{t('Overdue', 'সময় পেরিয়েছে')}</span>}</div>
          </div>
          <div className="ptd-progress-card"><div className="ptd-progress-ring" style={{ '--progress': task.progressPercentage || 0 }}><span>{task.progressPercentage || 0}%</span></div><small>{t('Submitted progress', 'জমা দেওয়া অগ্রগতি')}</small></div>
        </header>
        <div className="ptd-facts">
          <div><small>{t('Start date', 'শুরুর তারিখ')}</small><b>{task.startDate || '—'}</b></div>
          <div><small>{t('Due date', 'শেষ তারিখ')}</small><b>{task.dueDate || '—'}</b></div>
          <div><small>{t('Milestone', 'মাইলস্টোন')}</small><b>{milestone?.title || t('Not linked', 'যুক্ত নয়')}</b></div>
          <div><small>{t('Created by', 'তৈরি করেছেন')}</small><b>@{task.createdByUsername || team?.ownerUsername || '—'}</b></div>
        </div>
        <div className="ptd-grid">
          <main className="ptd-main">
            <section className="ptd-panel"><h3>{t('Requirements', 'প্রয়োজনীয়তা')}</h3><p className={task.requirements ? '' : 'ptd-muted'}>{task.requirements || t('No specific requirements were added. Check the task description or ask the project owner.', 'নির্দিষ্ট requirement যোগ করা হয়নি। Description দেখুন অথবা project owner-কে জিজ্ঞেস করুন।')}</p></section>
            <section className="ptd-panel"><h3>{t('Expected deliverables', 'প্রত্যাশিত deliverables')}</h3><p className={task.deliverables ? '' : 'ptd-muted'}>{task.deliverables || t('No deliverables have been specified yet.', 'এখনো deliverables নির্ধারণ করা হয়নি।')}</p></section>
            {task.blockedReason && <section className="ptd-panel ptd-blocked"><h3>{t('Blocked reason', 'আটকে থাকার কারণ')}</h3><p>{task.blockedReason}</p></section>}
            {canSubmit && <section className="ptd-panel" id="ptd-submit"><h3>{t('Submit progress', 'অগ্রগতি জমা দিন')}</h3><p className="ptd-muted">{t('Describe what you completed and attach an optional evidence link. A submission goes to the project owner or an assigned mentor/supervisor for review.', 'কী কাজ করেছেন তা লিখুন এবং প্রয়োজন হলে evidence link দিন। জমা দিলে owner বা মনোনীত mentor/supervisor review করবেন।')}</p><form className="ptd-form" onSubmit={submitProgress}>
              <label><span>{t('Progress', 'অগ্রগতি')} (%)</span><input type="number" min={task.progressPercentage || 0} max="100" step="1" required value={progressPercentage} onChange={(event) => setProgressPercentage(event.target.value)} /></label>
              <label className="ptd-span"><span>{t('Work update', 'কাজের আপডেট')}</span><textarea minLength="10" maxLength="5000" rows="4" required value={updateSummary} onChange={(event) => setUpdateSummary(event.target.value)} placeholder={t('Summarize work completed, findings, and what remains.', 'সম্পন্ন কাজ, ফলাফল ও বাকি কাজের সারাংশ লিখুন।')} /></label>
              <label className="ptd-span"><span>{t('Evidence link (optional)', 'Evidence link (ঐচ্ছিক)')}</span><input type="url" maxLength="1000" value={evidenceReference} onChange={(event) => setEvidenceReference(event.target.value)} placeholder="https://…" /></label>
              <div className="ptd-form-actions ptd-span"><button className="ptd-primary" type="submit" disabled={busy === 'submit' || updateSummary.trim().length < 10}>{busy === 'submit' ? t('Submitting…', 'জমা হচ্ছে…') : t('Submit for review', 'Review-এর জন্য জমা দিন')}</button></div>
            </form></section>}
            {assignee && task.status === 'IN_REVIEW' && <section className="ptd-panel"><h3>{t('Awaiting review', 'Review-এর অপেক্ষায়')}</h3><p>{t('Your latest submission is waiting for a project reviewer. You can continue after changes are requested.', 'সর্বশেষ submission reviewer-এর অপেক্ষায় আছে। Changes requested হলে আবার কাজ করতে পারবেন।')}</p></section>}
            {assignee && ['COMPLETED', 'CANCELLED'].includes(task.status) && <section className="ptd-panel"><h3>{label(task.status)}</h3><p>{t('This task is no longer accepting progress submissions.', 'এই task-এ আর progress submission নেওয়া হচ্ছে না।')}</p></section>}
            {reviewer && pendingSubmission && task.status === 'IN_REVIEW' && <section className="ptd-panel ptd-review-card"><div className="ptd-section-head"><h3>{t('Review pending submission', 'Pending submission review')}</h3><span>{pendingSubmission.progressPercentage}%</span></div><div className="ptd-person-line"><ProjectAvatar src={pendingSubmission.submittedByAvatarUrl} name={pendingSubmission.submittedByDisplayName} username={pendingSubmission.submittedByUsername} size="md" /><div><b>{pendingSubmission.submittedByDisplayName || pendingSubmission.submittedByUsername}</b><small>@{pendingSubmission.submittedByUsername} · {timeLabel(pendingSubmission.submittedAt, language)}</small></div></div><p>{pendingSubmission.updateSummary}</p>{pendingSubmission.evidenceReference && (externalUrl(pendingSubmission.evidenceReference) ? <a href={externalUrl(pendingSubmission.evidenceReference)} target="_blank" rel="noreferrer">{t('Open evidence', 'Evidence খুলুন')} ↗</a> : <code>{pendingSubmission.evidenceReference}</code>)}<label className="ptd-comment"><span>{t('Review comment', 'Review মন্তব্য')}</span><textarea rows="3" maxLength="3000" value={reviewComment} onChange={(event) => setReviewComment(event.target.value)} placeholder={t('Required when requesting changes.', 'Changes request করলে আবশ্যক।')} /></label><div className="ptd-form-actions">{pendingSubmission.progressPercentage < 100 && <button type="button" className="ptd-secondary" disabled={busy !== ''} onClick={() => reviewSubmission('ACKNOWLEDGE_PROGRESS')}>{busy === 'ACKNOWLEDGE_PROGRESS' ? t('Acknowledging…', 'নিশ্চিত হচ্ছে…') : t('Acknowledge progress', 'অগ্রগতি গ্রহণ')}</button>}<button type="button" className="ptd-secondary" disabled={busy !== ''} onClick={() => reviewSubmission('REQUEST_CHANGES')}>{busy === 'REQUEST_CHANGES' ? t('Saving feedback…', 'মন্তব্য সংরক্ষণ হচ্ছে…') : t('Request changes', 'পরিবর্তন চান')}</button><button type="button" className="ptd-primary" disabled={busy !== '' || pendingSubmission.progressPercentage < 100} title={pendingSubmission.progressPercentage < 100 ? t('Progress must be 100% before approval.', 'Approve করতে progress ১০০% হতে হবে।') : undefined} onClick={() => reviewSubmission('APPROVE')}>{busy === 'APPROVE' ? t('Approving…', 'অনুমোদন হচ্ছে…') : t('Approve task', 'Task অনুমোদন')}</button></div></section>}
            <section className="ptd-panel"><div className="ptd-section-head"><h3>{t('Submission history', 'Submission history')}</h3><span>{submissions.length}</span></div>{!submissions.length ? <p className="ptd-muted">{t('No progress submissions yet.', 'এখনো কোনো progress submission নেই।')}</p> : <ol className="ptd-submissions">{submissions.map((submission) => <li key={submission.id}><div className="ptd-person-line"><ProjectAvatar src={submission.submittedByAvatarUrl} name={submission.submittedByDisplayName} username={submission.submittedByUsername} size="sm"/><div><b>{submission.submittedByDisplayName || submission.submittedByUsername}</b><small>{timeLabel(submission.submittedAt, language)}</small></div><span className={`ptd-review-status ptd-review-${String(submission.reviewStatus).toLowerCase()}`}>{label(submission.reviewStatus)}</span></div><div className="ptd-submission-body"><b>{submission.progressPercentage}% {t('progress', 'অগ্রগতি')}</b><p>{submission.updateSummary}</p>{submission.evidenceReference && <div>{externalUrl(submission.evidenceReference) ? <a href={externalUrl(submission.evidenceReference)} target="_blank" rel="noreferrer">{submission.evidenceReference} ↗</a> : <code>{submission.evidenceReference}</code>}</div>}{submission.reviewComment && <blockquote><b>{t('Reviewer feedback', 'Reviewer feedback')}</b><p>{submission.reviewComment}</p>{submission.reviewedByUsername && <small>@{submission.reviewedByUsername} · {timeLabel(submission.reviewedAt, language)}</small>}</blockquote>}</div></li>)}</ol>}</section>
            <section className="ptd-panel"><div className="ptd-section-head"><h3>{t('Activity history', 'Activity history')}</h3><span>{history.length}</span></div>{!history.length ? <p className="ptd-muted">{t('No activity recorded yet.', 'এখনো কোনো activity নেই।')}</p> : <ol className="ptd-activity">{history.map((event) => <li key={event.id}><i /><div><b>{label(event.eventType)}</b><p>{event.detail || `${label(event.fromStatus)} → ${label(event.toStatus)}`}</p><small>@{event.actorUsername || 'user'} · {timeLabel(event.createdAt, language)}</small></div></li>)}</ol>}</section>
          </main>
          <aside className="ptd-rail">
            <section className="ptd-panel"><h3>{t('Assigned researcher', 'দায়িত্বপ্রাপ্ত গবেষক')}</h3><div className="ptd-person-line ptd-assignee"><ProjectAvatar src={task.assigneeAvatarUrl} name={task.assigneeDisplayName} username={task.assigneeUsername} size="lg"/><div><b>{task.assigneeDisplayName || task.assigneeUsername || 'Unassigned'}</b><small>@{task.assigneeUsername || 'unknown'}</small><small>{assignee ? t('You are assigned to this task', 'এই task আপনার দায়িত্বে') : t('Task assignee', 'দায়িত্বপ্রাপ্ত সদস্য')}</small></div></div></section>
            <section className="ptd-panel"><h3>{t('Review responsibility', 'Review-এর দায়িত্ব')}</h3><div className="ptd-person-line"><ProjectAvatar src={team?.ownerAvatarUrl} name={ownerName} username={team?.ownerUsername} size="sm"/><div><b>{ownerName}</b><small>@{team?.ownerUsername || 'owner'} · {t('Owner reviewer', 'Owner reviewer')}</small></div></div>{activeMembers.filter((member) => ['MENTOR', 'SUPERVISOR'].includes(member.taskReviewRole)).map((member) => <div className="ptd-person-line" key={member.id}><ProjectAvatar src={member.avatarUrl} name={member.displayName} username={member.username} size="sm"/><div><b>{member.displayName || member.username}</b><small>@{member.username} · {label(member.taskReviewRole)}</small></div></div>)}{!activeMembers.some((member) => ['MENTOR', 'SUPERVISOR'].includes(member.taskReviewRole)) && <p className="ptd-muted">{t('The owner is the current reviewer. The owner can designate active team members as mentors or supervisors.', 'বর্তমানে owner reviewer। Owner active team member-কে mentor বা supervisor করতে পারবেন।')}</p>}{owner && writableProject && <details className="ptd-role-manager"><summary>{t('Manage reviewer roles', 'Reviewer role পরিচালনা')}</summary>{activeMembers.length ? activeMembers.map((member) => <label key={member.id}><span>{member.displayName || member.username}</span><select value={member.taskReviewRole || 'MEMBER'} disabled={busy === `role-${member.id}`} onChange={(event) => setMemberRole(member, event.target.value)}><option value="MEMBER">{t('Member', 'Member')}</option><option value="MENTOR">Mentor</option><option value="SUPERVISOR">Supervisor</option></select></label>) : <p className="ptd-muted">{t('No active team members.', 'কোনো active team member নেই।')}</p>}</details>}</section>
          </aside>
        </div>
      </>}
    </section>
  );
}
