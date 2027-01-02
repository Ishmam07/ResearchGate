import LiveSearch from './LiveSearch.jsx';
import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { OpportunityCardView, buildBackendView, useOpportunityDetails, clearOpportunityDetails } from './OpportunityCards.jsx';
import './opportunity-cards.css';
import { researchGateApi as api } from './api.js';
import { OpportunityInvitationManager } from './OpportunityInvitations.jsx';
import './backend-opportunities.css';
import './ui-controls.css';

const PAGE_SIZE = 12;
const PROJECT_STAGES = ['IDEA', 'PLANNING', 'LITERATURE_REVIEW', 'DATA_COLLECTION', 'EXPERIMENTATION', 'ANALYSIS', 'WRITING', 'OTHER'];
const OPPORTUNITY_STATUSES = ['DRAFT', 'OPEN', 'PAUSED', 'FILLED', 'COMPLETED', 'CANCELLED', 'ARCHIVED'];
const APPLICATION_STATUSES = ['SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'REMOVED'];
const OWNER_TRANSITIONS = {
  DRAFT: ['CANCELLED'], OPEN: ['PAUSED', 'CANCELLED'], PAUSED: ['OPEN', 'CANCELLED'],
  FILLED: ['COMPLETED', 'ARCHIVED'], COMPLETED: ['ARCHIVED'], CANCELLED: ['ARCHIVED'], ARCHIVED: [],
};
const toInputDate = (value) => value ? String(value).slice(0, 10) : '';
const toInputDateTime = (value) => {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
  return local.toISOString().slice(0, 16);
};
const displayDate = (value, language) => {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '—' : new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', { dateStyle: 'medium' }).format(date);
};
const displayDateTime = (value, language) => {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '—' : new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', { dateStyle: 'medium', timeStyle: 'short' }).format(date);
};
const statusClass = (value) => String(value || 'unknown').toLowerCase().replaceAll('_', '-');
const friendly = (value) => String(value || '').replaceAll('_', ' ').toLowerCase().replace(/(^|\s)\S/g, (match) => match.toUpperCase());
const currentDiuAffiliations = (affiliations, roles) => (affiliations || []).filter((item) => item.current && item.institutionCode === 'DIU' && ((item.affiliationType === 'STUDENT' && roles.includes('STUDENT')) || (item.affiliationType === 'FACULTY' && roles.includes('FACULTY'))));
const verifiedAffiliations = (affiliations, roles) => currentDiuAffiliations(affiliations, roles).filter((item) => item.verificationStatus === 'VERIFIED');
const initialDraft = (affiliationId, project = null) => ({
  affiliationId: affiliationId || '',
  title: project?.title || '',
  // Private Project research goals are intentionally not copied into a
  // public recruitment brief. The owner writes an explicit public summary.
  summary: '',
  abstractText: '',
  problemStatement: '',
  researchArea: project?.researchArea || '',
  projectStage: project?.projectStage || 'IDEA',
  expectedTasks: '',
  expectedDeliverables: '',
  expectedCommitmentHoursPerWeek: '4',
  durationWeeks: '12',
  expectedStartDate: toInputDate(project?.targetStartDate),
  applicationDeadlineAt: '',
  creditExpectations: 'Contribution and authorship expectations will be agreed transparently before work begins.',
  dataAccessRestrictions: 'Do not share private or unpublished research data through this public opportunity.',
  confidentialityLevel: 'STANDARD',
  visibility: 'CAMPUS',
  roles: [{ id: null, roleName: '', description: '', responsibilities: '', openingsTotal: '1', displayOrder: 0, requirements: [] }],
});

function Status({ value }) { return <span className={`bop-status bop-status-${statusClass(value)}`}>{friendly(value)}</span>; }
function Button({ children, variant = 'secondary', small = false, ...props }) { return <button className={`bop-button bop-button-${variant}${small ? ' bop-button-small' : ''}`} {...props}>{children}</button>; }
function Field({ label, children, className = '' }) { return <label className={`bop-field ${className}`}><span>{label}</span>{children}</label>; }
function PageNotice({ children, error = false }) { return children ? <div className={error ? 'bop-error' : 'bop-notice'} role={error ? 'alert' : 'status'}>{children}</div> : null; }
function Pagination({ page, totalPages, onPage, language }) {
  if (totalPages <= 1) return null;
  const bn = language === 'bn';
  return <div className="bop-pagination"><Button data-arrow="left" small disabled={page <= 0} onClick={() => onPage(page - 1)}>{bn ? 'আগের পৃষ্ঠা' : 'Previous'}</Button><span>{bn ? `পৃষ্ঠা ${page + 1} / ${totalPages}` : `Page ${page + 1} of ${totalPages}`}</span><Button data-arrow="right" small disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>{bn ? 'পরের পৃষ্ঠা' : 'Next'}</Button></div>;
}

function OpportunityEditor({ editor, affiliations, accountRoles, language, busy, onClose, onSave, onManageInvitations }) {
  const bn = language === 'bn';
  const eligible = currentDiuAffiliations(affiliations, accountRoles);
  const project = editor.project || null;
  const sourceOpportunity = editor.opportunity || null;
  const lockedAffiliationId = project?.ownerAffiliationId || sourceOpportunity?.creatorAffiliationId || '';
  const [form, setForm] = useState(() => {
    const base = initialDraft(lockedAffiliationId || eligible[0]?.id, project);
    if (!sourceOpportunity) return base;
    return {
      ...base,
      affiliationId: sourceOpportunity.creatorAffiliationId || sourceOpportunity.affiliationId || base.affiliationId,
      title: sourceOpportunity.title || base.title,
      summary: sourceOpportunity.summary || base.summary,
      abstractText: sourceOpportunity.abstractText || '',
      problemStatement: sourceOpportunity.problemStatement || '',
      researchArea: sourceOpportunity.researchArea || base.researchArea,
      projectStage: sourceOpportunity.projectStage || base.projectStage,
      expectedTasks: sourceOpportunity.expectedTasks || '',
      expectedDeliverables: sourceOpportunity.expectedDeliverables || '',
      expectedCommitmentHoursPerWeek: sourceOpportunity.expectedCommitmentHoursPerWeek || '4',
      durationWeeks: sourceOpportunity.durationWeeks || '12',
      expectedStartDate: toInputDate(sourceOpportunity.expectedStartDate),
      applicationDeadlineAt: toInputDateTime(sourceOpportunity.applicationDeadlineAt),
      creditExpectations: sourceOpportunity.creditExpectations || '',
      dataAccessRestrictions: sourceOpportunity.dataAccessRestrictions || '',
      confidentialityLevel: sourceOpportunity.confidentialityLevel || 'STANDARD',
      visibility: sourceOpportunity.visibility || 'CAMPUS',
      roles: (Array.isArray(sourceOpportunity.roles) && sourceOpportunity.roles.length ? sourceOpportunity.roles : base.roles).map((role, index) => ({
        id: role.id || null,
        roleName: role.roleName || '',
        description: role.description || '',
        responsibilities: role.responsibilities || '',
        openingsTotal: String(role.openingsTotal || 1),
        displayOrder: role.displayOrder ?? index,
        requirements: Array.isArray(role.requirements) ? role.requirements : [],
      })),
    };
  });
  const [formError, setFormError] = useState('');
  const [formNote, setFormNote] = useState('');
  const update = (key, value) => setForm((current) => ({ ...current, [key]: value }));
  const updateRole = (index, key, value) => setForm((current) => ({
    ...current,
    roles: current.roles.map((role, roleIndex) => roleIndex === index ? { ...role, [key]: value } : role),
  }));
  const addRole = () => setForm((current) => current.roles.length >= 30 ? current : ({
    ...current,
    roles: [...current.roles, { id: null, roleName: '', description: '', responsibilities: '', openingsTotal: '1', displayOrder: current.roles.length, requirements: [] }],
  }));
  const removeRole = (index) => setForm((current) => current.roles.length <= 1 ? current : ({
    ...current, roles: current.roles.filter((_, roleIndex) => roleIndex !== index).map((role, roleIndex) => ({ ...role, displayOrder: roleIndex })),
  }));
  const verified = eligible.some((item) => item.id === form.affiliationId && item.verificationStatus === 'VERIFIED');
  const submit = async (event, publish) => {
    event.preventDefault();
    setFormError(''); setFormNote('');
    if (!form.affiliationId) { setFormError(bn ? 'একটি current DIU affiliation নির্বাচন করুন।' : 'Select a current DIU affiliation.'); return; }
    if (lockedAffiliationId && form.affiliationId !== lockedAffiliationId) { setFormError(bn ? 'Project-এর original affiliation পরিবর্তন করা যাবে না।' : 'The Project’s original affiliation cannot be changed.'); return; }
    if (publish && !verified) { setFormError(bn ? 'Opportunity publish করতে Admin-verified DIU affiliation প্রয়োজন। Draft এখনই save করতে পারবেন।' : 'An Admin-verified DIU affiliation is required to publish. You can save the draft now.'); return; }
    if (form.title.trim().length < 5 || form.title.trim().length > 180) { setFormError(bn ? 'Title ৫–১৮০ অক্ষরের হতে হবে।' : 'Title must contain 5–180 characters.'); return; }
    if (publish && form.summary.trim().length < 20) { setFormError(bn ? 'Publish করতে summary কমপক্ষে ২০ অক্ষর হতে হবে।' : 'A 20-character summary is required before publishing.'); return; }
    if (publish && form.researchArea.trim().length < 2) { setFormError(bn ? 'Publish করতে research area প্রয়োজন।' : 'A research area is required before publishing.'); return; }
    if (publish && !form.projectStage) { setFormError(bn ? 'Publish করতে project stage নির্বাচন করুন।' : 'Select a project stage before publishing.'); return; }
    if (publish && (!form.applicationDeadlineAt || new Date(form.applicationDeadlineAt).getTime() <= Date.now())) { setFormError(bn ? 'Publish করতে ভবিষ্যতের application deadline দিন।' : 'Set a future application deadline before publishing.'); return; }
    const normalizedRoles = (Array.isArray(form.roles) ? form.roles : [])
      .filter((role) => role.id || String(role.roleName || '').trim()
        || String(role.description || '').trim() || String(role.responsibilities || '').trim())
      .map((role, index) => ({
        ...role,
        roleName: String(role.roleName || '').trim(),
        description: String(role.description || '').trim(),
        responsibilities: String(role.responsibilities || '').trim(),
        openingsTotal: Number(role.openingsTotal),
        displayOrder: index,
      }));
    if (normalizedRoles.some((role) => role.roleName.length < 2 || role.roleName.length > 100)) {
      setFormError(bn ? 'প্রতিটি যোগ করা role-এর নাম ২–১০০ অক্ষরের হতে হবে।' : 'Every role you add must have a name between 2 and 100 characters.'); return;
    }
    if (publish && (!normalizedRoles.length || normalizedRoles.some((role) => role.roleName.length < 2 || role.openingsTotal < 1 || role.openingsTotal > 100 || !Number.isInteger(role.openingsTotal)))) {
      setFormError(bn ? 'প্রতিটি role-এর নাম ২–১০০ অক্ষরের এবং opening ১–১০০ হতে হবে।' : 'Every role needs a name (2–100 characters) and 1–100 whole-number openings.'); return;
    }
    if (normalizedRoles.some((role) => role.roleName.length > 100 || role.openingsTotal < 1 || role.openingsTotal > 100 || !Number.isInteger(role.openingsTotal))) {
      setFormError(bn ? 'Role-এর নাম বা openings-এর মান সঠিক নয়।' : 'One or more role names or opening counts are invalid.'); return;
    }
    if (publish && (form.visibility !== 'CAMPUS' || form.confidentialityLevel !== 'STANDARD')) { setFormError(bn ? 'এই recruitment workflow-তে public discovery-এর জন্য CAMPUS visibility এবং STANDARD confidentiality প্রয়োজন।' : 'This recruitment flow requires CAMPUS visibility and STANDARD confidentiality for public discovery.'); return; }
    const preserveRequirements = (items) => (Array.isArray(items) ? items : []).map((item, index) => ({
      requirementType: item.requirementType,
      name: item.name,
      displayOrder: item.displayOrder ?? index,
    }));
    const rolePayload = normalizedRoles.map((role, index) => ({
      id: role.id || null,
      roleName: role.roleName,
      description: role.description || null,
      responsibilities: role.responsibilities || null,
      openingsTotal: role.openingsTotal,
      displayOrder: index,
      requirements: preserveRequirements(role.requirements),
    }));

    const payload = {
      affiliationId: form.affiliationId,
      title: form.title.trim(),
      summary: form.summary.trim() || null,
      abstractText: form.abstractText.trim() || null,
      problemStatement: form.problemStatement.trim() || null,
      researchArea: form.researchArea.trim() || null,
      projectStage: form.projectStage,
      expectedTasks: form.expectedTasks.trim() || null,
      expectedDeliverables: form.expectedDeliverables.trim() || null,
      expectedCommitmentHoursPerWeek: form.expectedCommitmentHoursPerWeek ? Number(form.expectedCommitmentHoursPerWeek) : null,
      durationWeeks: form.durationWeeks ? Number(form.durationWeeks) : null,
      expectedStartDate: form.expectedStartDate || null,
      applicationDeadlineAt: form.applicationDeadlineAt ? new Date(form.applicationDeadlineAt).toISOString() : null,
      creditExpectations: form.creditExpectations.trim() || null,
      dataAccessRestrictions: form.dataAccessRestrictions.trim() || null,
      confidentialityLevel: form.confidentialityLevel,
      visibility: form.visibility,
      roles: rolePayload,
      requirements: [],
    };
    try {
      await onSave(payload, publish);
    } catch (error) {
      setFormError(error?.message || (bn ? 'Opportunity save করা যায়নি।' : 'Could not save the opportunity.'));
    }
  };
  const status = sourceOpportunity?.status || 'DRAFT';
  const canEdit = !sourceOpportunity || status === 'DRAFT';
  return <div className="bop-overlay" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !busy) onClose(); }}>
    <form className="bop-modal bop-editor" role="dialog" aria-modal="true" aria-labelledby="bop-editor-title" onSubmit={(event) => submit(event, false)}>
      <header className="bop-modal-head"><div><span className="bop-eyebrow">{bn ? 'COLLABORATION RECRUITMENT' : 'COLLABORATION RECRUITMENT'}</span><h2 id="bop-editor-title">{editor.mode === 'edit' ? (bn ? 'Opportunity draft সম্পাদনা' : 'Edit opportunity draft') : (bn ? 'Collaborator খুঁজুন' : 'Find collaborators')}</h2><p>{bn ? 'এটি public recruitment post; আপনার Project ও milestone private থাকবে।' : 'This is a public recruitment post. Your Project workspace and milestones remain private.'}</p></div><button type="button" className="bop-icon-button" onClick={onClose} disabled={busy} aria-label={bn ? 'বন্ধ' : 'Close'}>×</button></header>
      <div className="bop-modal-body">
        {project && <div className="bop-project-link"><b>{bn ? 'Linked private Project' : 'Linked private Project'}</b><span>{project.title}</span><small>{bn ? 'Project-এর private তথ্য public হবে না।' : 'Private Project content will not be published.'}</small></div>}
        {sourceOpportunity?.id && sourceOpportunity.status === 'DRAFT' && <div className="bop-private-callout"><b>{bn ? 'Draft invitation' : 'Invite before publishing'}</b><p>{bn ? 'Draft অবস্থাতেও invitee invitation Accept করতে পারবে। তখন Project শুধু preview হিসেবে দেখা যাবে; publish হলে full workspace খুলবে।' : 'Invitees can accept while the Project is still a draft. They will see a limited Project preview until the owner publishes it.'}</p><Button type="button" onClick={() => onManageInvitations?.(sourceOpportunity)}>{bn ? 'Manage invitations' : 'Manage invitations'}</Button></div>}
        {editor.mode === 'edit' && <div className="bop-inline-warning">{bn ? 'Published Opportunity edit করা যাবে না। প্রয়োজন হলে pause/cancel করুন।' : 'Published opportunities cannot be edited. Pause or cancel the campaign if needed.'}</div>}
        <div className="bop-form-grid">
          <Field label={bn ? 'Opportunity title *' : 'Opportunity title *'} className="bop-span-2"><input value={form.title} maxLength={180} minLength={5} required disabled={!canEdit || busy} onChange={(e) => update('title', e.target.value)} /></Field>
          <Field label={bn ? 'Research area (required to publish)' : 'Research area (required to publish)'}><input value={form.researchArea} maxLength={150} minLength={2} disabled={!canEdit || busy} onChange={(e) => update('researchArea', e.target.value)} /></Field>
          <Field label={bn ? 'Project stage *' : 'Project stage *'}><select value={form.projectStage} disabled={!canEdit || busy} onChange={(e) => update('projectStage', e.target.value)}>{PROJECT_STAGES.map((stage) => <option key={stage} value={stage}>{friendly(stage)}</option>)}</select></Field>
          <Field label={bn ? 'Short summary (required to publish, 20–600 characters)' : 'Short summary (required to publish, 20–600 characters)'} className="bop-span-2"><textarea rows={3} value={form.summary} maxLength={600} disabled={!canEdit || busy} onChange={(e) => update('summary', e.target.value)} /></Field>
          <Field label={bn ? 'Problem statement' : 'Problem statement'} className="bop-span-2"><textarea rows={3} value={form.problemStatement} disabled={!canEdit || busy} onChange={(e) => update('problemStatement', e.target.value)} /></Field>
          <Field label={bn ? 'Abstract / context' : 'Abstract / context'} className="bop-span-2"><textarea rows={3} value={form.abstractText} disabled={!canEdit || busy} onChange={(e) => update('abstractText', e.target.value)} /></Field>
          <Field label={bn ? 'Expected tasks' : 'Expected tasks'}><textarea rows={3} value={form.expectedTasks} disabled={!canEdit || busy} onChange={(e) => update('expectedTasks', e.target.value)} /></Field>
          <Field label={bn ? 'Expected deliverables' : 'Expected deliverables'}><textarea rows={3} value={form.expectedDeliverables} disabled={!canEdit || busy} onChange={(e) => update('expectedDeliverables', e.target.value)} /></Field>
          <Field label={bn ? 'সাপ্তাহিক commitment hours' : 'Weekly commitment (hours)'}><input type="number" min="0.5" max="168" step="0.25" value={form.expectedCommitmentHoursPerWeek} disabled={!canEdit || busy} onChange={(e) => update('expectedCommitmentHoursPerWeek', e.target.value)} /></Field>
          <Field label={bn ? 'সময়কাল (সপ্তাহ)' : 'Duration (weeks)'}><input type="number" min="1" max="520" step="1" value={form.durationWeeks} disabled={!canEdit || busy} onChange={(e) => update('durationWeeks', e.target.value)} /></Field>
          <Field label={bn ? 'Expected start date' : 'Expected start date'}><input type="date" value={form.expectedStartDate} disabled={!canEdit || busy} onChange={(e) => update('expectedStartDate', e.target.value)} /></Field>
          <Field label={bn ? 'Application deadline *' : 'Application deadline *'}><input type="datetime-local" value={form.applicationDeadlineAt} disabled={!canEdit || busy} onChange={(e) => update('applicationDeadlineAt', e.target.value)} /></Field>
          <div className="bop-span-2 bop-role-editor-list">
            <div className="bop-section-head"><h3>{bn ? 'Recruitment roles' : 'Recruitment roles'}</h3><Button type="button" small disabled={!canEdit || busy || form.roles.length >= 30} onClick={addRole}>{bn ? '+ Role যোগ করুন' : '+ Add role'}</Button></div>
            {form.roles.map((role, index) => <section className="bop-role-editor-card" key={role.id || `new-role-${index}`}>
              <div className="bop-role-editor-head"><b>{bn ? `Role ${index + 1}` : `Role ${index + 1}`}{role.id ? ' · saved' : ''}</b>{form.roles.length > 1 && <Button type="button" small disabled={!canEdit || busy} onClick={() => removeRole(index)}>{bn ? 'Remove' : 'Remove'}</Button>}</div>
              <div className="bop-form-grid">
                <Field label={bn ? 'Role name *' : 'Role name *'}><input value={role.roleName} maxLength={100} minLength={2} disabled={!canEdit || busy} onChange={(e) => updateRole(index, 'roleName', e.target.value)} placeholder="e.g. NLP Researcher" /></Field>
                <Field label={bn ? 'Open positions *' : 'Open positions *'}><input type="number" min="1" max="100" step="1" value={role.openingsTotal} disabled={!canEdit || busy} onChange={(e) => updateRole(index, 'openingsTotal', e.target.value)} /></Field>
                <Field label={bn ? 'Role description' : 'Role description'}><textarea rows={2} value={role.description} disabled={!canEdit || busy} onChange={(e) => updateRole(index, 'description', e.target.value)} /></Field>
                <Field label={bn ? 'Responsibilities' : 'Responsibilities'}><textarea rows={2} value={role.responsibilities} disabled={!canEdit || busy} onChange={(e) => updateRole(index, 'responsibilities', e.target.value)} /></Field>
              </div>
            </section>)}
            <small>{bn ? 'প্রতিটি role-এর opening আলাদা। কোনো role-এ invitation/application থাকলে সেটি মুছতে backend বাধা দিতে পারে। সর্বোচ্চ ৩০টি role।' : 'Each role has its own opening limit. The server will prevent deleting roles that already have applications or invitations. Maximum 30 roles.'}</small>
          </div>
          <Field label={bn ? 'Contribution / credit expectation' : 'Contribution & credit expectations'} className="bop-span-2"><textarea rows={2} value={form.creditExpectations} disabled={!canEdit || busy} onChange={(e) => update('creditExpectations', e.target.value)} /></Field>
          <Field label={bn ? 'Data access restrictions' : 'Data access restrictions'} className="bop-span-2"><textarea rows={2} value={form.dataAccessRestrictions} disabled={!canEdit || busy} onChange={(e) => update('dataAccessRestrictions', e.target.value)} /></Field>
          <Field label={bn ? 'Creator affiliation' : 'Creator affiliation'} className="bop-span-2"><select value={form.affiliationId} disabled={Boolean(lockedAffiliationId) || !canEdit || busy} onChange={(e) => update('affiliationId', e.target.value)}><option value="">{bn ? 'Affiliation নির্বাচন করুন' : 'Select affiliation'}</option>{eligible.map((item) => <option key={item.id} value={item.id}>{item.institutionName} · {item.affiliationType} · {item.departmentName || item.programName || 'DIU'} · {item.verificationStatus}</option>)}</select><small>{bn ? 'Draft pending affiliation দিয়ে save করা যাবে; publish-এর আগে Admin verification লাগবে।' : 'A draft can be saved with a pending affiliation; Admin verification is required before publishing.'}</small></Field>
          <Field label={bn ? 'Visibility' : 'Visibility'}><select value={form.visibility} disabled={!canEdit || busy} onChange={(e) => update('visibility', e.target.value)}><option value="CAMPUS">Campus discoverable</option><option value="PRIVATE">Private</option></select></Field>
          <Field label={bn ? 'Confidentiality' : 'Confidentiality'}><select value={form.confidentialityLevel} disabled={!canEdit || busy} onChange={(e) => update('confidentialityLevel', e.target.value)}><option value="STANDARD">Standard</option><option value="CONFIDENTIAL">Confidential</option><option value="RESTRICTED">Restricted</option></select></Field>
        </div>
        {project && <div className="bop-private-callout">{bn ? 'Title, research area, stage ও start date prefill করা হয়েছে। Private research goal, milestone, internal note বা participant data copy করা হয়নি। Publish করার আগে public summary নিজে লিখুন।' : 'The title, research area, stage and target start date are prefilled. Private research goals, milestones, internal notes and participant data are not copied. Write and review the public summary before publishing.'}</div>}
        {!eligible.length && <div className="bop-inline-warning">{bn ? 'Current eligible DIU affiliation পাওয়া যায়নি। Profile থেকে affiliation status ঠিক করুন।' : 'No current eligible DIU affiliation was found. Review your affiliation on My Research Profile.'}</div>}
        {!verified && <div className="bop-inline-warning">{bn ? 'আপনার নির্বাচিত affiliation এখনো verified নয়। Draft save করতে পারবেন, কিন্তু publish করতে পারবেন না।' : 'Your selected affiliation is not Admin-verified. You can save a draft, but publishing is blocked until verification.'}</div>}
        {formError && <div className="bop-inline-error" role="alert">{formError}</div>}
        {formNote && <div className="bop-notice">{formNote}</div>}
      </div>
      <footer className="bop-modal-actions"><Button type="button" disabled={busy} onClick={onClose}>{bn ? 'বাতিল' : 'Cancel'}</Button>{canEdit && <><Button type="submit" disabled={busy || !eligible.length}>{busy ? (bn ? 'সংরক্ষণ হচ্ছে…' : 'Saving…') : (bn ? 'Save draft' : 'Save draft')}</Button><Button type="button" variant="primary" disabled={busy || !verified || !eligible.length} onClick={(event) => submit(event, true)}>{busy ? '…' : (bn ? 'Save & publish' : 'Save & publish')}</Button></>}</footer>
    </form>
  </div>;
}

function OpportunityDetails({ opportunity, affiliations, accountRoles, language, onClose, onApply, busy }) {
  const bn = language === 'bn';
  const [roleId, setRoleId] = useState(opportunity.roles?.find((role) => role.filledOpenings < role.openingsTotal)?.id || '');
  const [statement, setStatement] = useState('');
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);
  const eligible = verifiedAffiliations(affiliations, accountRoles);
  const [affiliationId, setAffiliationId] = useState(eligible[0]?.id || '');
  const availableRoles = (opportunity.roles || []).filter((role) => role.filledOpenings < role.openingsTotal);
  const submit = async (event) => {
    event.preventDefault(); setError('');
    if (!eligible.length || !affiliationId) { setError(bn ? 'Apply করতে current verified DIU affiliation প্রয়োজন।' : 'A current verified DIU affiliation is required to apply.'); return; }
    if (!roleId || !availableRoles.some((role) => role.id === roleId)) { setError(bn ? 'একটি available role নির্বাচন করুন।' : 'Select an available role.'); return; }
    if (statement.trim().length < 30 || statement.trim().length > 3000) { setError(bn ? 'Application statement ৩০–৩০০০ অক্ষর হতে হবে।' : 'Application statement must contain 30–3,000 characters.'); return; }
    try { await onApply({ affiliationId, opportunityRoleId: roleId, applicationStatement: statement.trim() }); setDone(true); }
    catch (requestError) { setError(requestError?.message || 'Could not submit application.'); }
  };
  const expired = !opportunity.applicationDeadlineAt || new Date(opportunity.applicationDeadlineAt).getTime() <= Date.now();
  return <div className="bop-overlay" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !busy) onClose(); }}><section className="bop-modal bop-detail-modal" role="dialog" aria-modal="true" aria-labelledby="bop-detail-title"><header className="bop-modal-head"><div><span className="bop-eyebrow">CAMPUS RESEARCH OPPORTUNITY</span><h2 id="bop-detail-title">{opportunity.title}</h2><p>{opportunity.creator?.displayName || opportunity.creator?.username || (bn ? 'গবেষক' : 'Researcher')}</p></div><button type="button" className="bop-icon-button" onClick={onClose} aria-label="Close">×</button></header><div className="bop-modal-body"><div className="bop-detail-meta"><span>{friendly(opportunity.researchArea)}</span><span>{friendly(opportunity.projectStage)}</span><span>{bn ? 'Deadline' : 'Deadline'}: {displayDateTime(opportunity.applicationDeadlineAt, language)}</span></div><div className="bop-detail-copy"><h3>{bn ? 'সংক্ষিপ্ত বিবরণ' : 'Summary'}</h3><p>{opportunity.summary || '—'}</p>{opportunity.problemStatement && <><h3>{bn ? 'গবেষণা সমস্যা' : 'Problem statement'}</h3><p>{opportunity.problemStatement}</p></>}{opportunity.expectedTasks && <><h3>{bn ? 'প্রত্যাশিত কাজ' : 'Expected tasks'}</h3><p>{opportunity.expectedTasks}</p></>}{opportunity.expectedDeliverables && <><h3>{bn ? 'Deliverables' : 'Expected deliverables'}</h3><p>{opportunity.expectedDeliverables}</p></>}{opportunity.creditExpectations && <><h3>{bn ? 'Contribution & credit' : 'Contribution & credit'}</h3><p>{opportunity.creditExpectations}</p></>}</div><div className="bop-section-head"><h3>{bn ? 'Open roles' : 'Open roles'}</h3></div><div className="bop-detail-roles">{(opportunity.roles || []).map((role) => <article className="bop-role-card" key={role.id}><div className="bop-role-top"><b>{role.roleName}</b><Status value={role.filledOpenings >= role.openingsTotal ? 'FILLED' : 'OPEN'}/></div>{role.description && <p>{role.description}</p>}{role.responsibilities && <p>{role.responsibilities}</p>}<small>{Math.max(0, role.openingsTotal - role.filledOpenings)} / {role.openingsTotal} {bn ? 'টি position available' : 'positions available'}</small></article>)}</div>
      {done ? <div className="bop-notice">{bn ? 'Application জমা হয়েছে। এটি এখন My applications-এ দেখা যাবে।' : 'Application submitted. You can track it under My applications.'}</div> : <form className="bop-apply-form" onSubmit={submit}><div className="bop-section-head"><h3>{bn ? 'Apply to this opportunity' : 'Apply to this opportunity'}</h3></div>{!eligible.length && <div className="bop-inline-warning">{bn ? 'Apply করতে Admin-verified current DIU affiliation প্রয়োজন।' : 'A current Admin-verified DIU affiliation is required to apply.'}</div>}<Field label={bn ? 'Role নির্বাচন' : 'Select role'}><select value={roleId} onChange={(e) => setRoleId(e.target.value)} disabled={busy || !availableRoles.length}><option value="">{bn ? 'Role নির্বাচন করুন' : 'Choose a role'}</option>{availableRoles.map((role) => <option key={role.id} value={role.id}>{role.roleName} · {role.openingsTotal - role.filledOpenings} open</option>)}</select></Field><Field label={bn ? 'Affiliation' : 'Verified DIU affiliation'}><select value={affiliationId} onChange={(e) => setAffiliationId(e.target.value)} disabled={busy || !eligible.length}>{eligible.map((item) => <option key={item.id} value={item.id}>{item.departmentName || item.programName || item.institutionName} · {item.affiliationType}</option>)}</select></Field><Field label={bn ? 'Application statement (৩০–৩০০০ অক্ষর)' : 'Application statement (30–3,000 characters)'}><textarea rows={5} value={statement} maxLength={3000} onChange={(e) => setStatement(e.target.value)} placeholder={bn ? 'আপনি কেন এই গবেষণায় অবদান রাখতে চান এবং কী দক্ষতা আনতে পারবেন তা লিখুন…' : 'Explain your interest, relevant skills and how you could contribute…'} /></Field><small>{statement.trim().length}/3000</small>{error && <div className="bop-inline-error" role="alert">{error}</div>}<div className="bop-application-actions"><Button type="submit" variant="primary" disabled={busy || expired || !availableRoles.length || !eligible.length}>{expired ? (bn ? 'Deadline শেষ' : 'Deadline passed') : (bn ? 'Application জমা দিন' : 'Submit application')}</Button></div></form>}
    </div></section></div>;
}

function PublishedRoleManager({ opportunity, language = 'en', onUpdated }) {
  const bn = language === 'bn';
  const roles = Array.isArray(opportunity?.roles) ? opportunity.roles : [];
  const [openingValues, setOpeningValues] = useState(() => Object.fromEntries(
    roles.map((role) => [role.id, String(role.openingsTotal)])
  ));
  const [newRole, setNewRole] = useState({ roleName: '', openingsTotal: '1', description: '', responsibilities: '' });
  const [savingId, setSavingId] = useState('');
  const [savingNew, setSavingNew] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    setOpeningValues(Object.fromEntries(roles.map((role) => [role.id, String(role.openingsTotal)])));
  }, [opportunity?.id, opportunity?.version]);

  const saveOpenings = async (role) => {
    const openingsTotal = Number(openingValues[role.id]);
    if (!Number.isInteger(openingsTotal) || openingsTotal < 1 || openingsTotal > 100) {
      setError(bn ? 'Opening ১–১০০ পূর্ণসংখ্যা হতে হবে।' : 'Openings must be a whole number between 1 and 100.');
      return;
    }
    if (openingsTotal < role.filledOpenings) {
      setError(bn ? `ইতোমধ্যে ${role.filledOpenings}টি opening filled; এর কম করা যাবে না।` : `${role.filledOpenings} openings are already filled; the total cannot be lower.`);
      return;
    }
    setSavingId(role.id); setError(''); setNotice('');
    try {
      const updated = await api.updatePublishedOpportunityRoleOpenings(opportunity.id, role.id, openingsTotal);
      await onUpdated?.(updated);
      setNotice(bn ? `${role.roleName}-এর opening update হয়েছে।` : `${role.roleName} openings updated.`);
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Opening update করা যায়নি।' : 'Could not update openings.'));
    } finally { setSavingId(''); }
  };

  const addRole = async (event) => {
    event.preventDefault();
    const roleName = newRole.roleName.trim();
    const openingsTotal = Number(newRole.openingsTotal);
    if (roleName.length < 2 || roleName.length > 100 || !Number.isInteger(openingsTotal) || openingsTotal < 1 || openingsTotal > 100) {
      setError(bn ? 'Role-এর নাম ২–১০০ অক্ষর এবং opening ১–১০০ হতে হবে।' : 'Enter a role name (2–100 characters) and 1–100 whole-number openings.');
      return;
    }
    setSavingNew(true); setError(''); setNotice('');
    try {
      const updated = await api.addPublishedOpportunityRole(opportunity.id, {
        id: null,
        roleName,
        description: newRole.description.trim() || null,
        responsibilities: newRole.responsibilities.trim() || null,
        openingsTotal,
        displayOrder: roles.length,
        requirements: [],
      });
      await onUpdated?.(updated);
      setNewRole({ roleName: '', openingsTotal: '1', description: '', responsibilities: '' });
      setNotice(bn ? 'নতুন recruitment role যোগ হয়েছে।' : 'New recruitment role added.');
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'নতুন role যোগ করা যায়নি।' : 'Could not add the role.'));
    } finally { setSavingNew(false); }
  };

  return <section className="bop-published-role-manager">
    <div className="bop-section-head"><div><h3>{bn ? 'Recruitment roles & openings' : 'Recruitment roles & openings'}</h3><p>{bn ? 'Publish-এর পরেও নতুন role যোগ এবং opening বাড়ানো যাবে। Filled opening-এর নিচে total কমানো যাবে না।' : 'You can add roles and increase openings after publication. Totals cannot be reduced below filled positions.'}</p></div></div>
    <div className="bop-published-role-list">{roles.map((role) => <article className="bop-published-role-card" key={role.id}>
      <div><b>{role.roleName}</b><small>{role.filledOpenings} / {role.openingsTotal} {bn ? 'filled' : 'filled'}</small></div>
      <label><span>{bn ? 'মোট opening' : 'Total openings'}</span><input type="number" min={Math.max(1, role.filledOpenings)} max="100" step="1" value={openingValues[role.id] ?? String(role.openingsTotal)} onChange={(event) => setOpeningValues((current) => ({ ...current, [role.id]: event.target.value }))}/></label>
      <Button small onClick={() => saveOpenings(role)} disabled={Boolean(savingId) || Number(openingValues[role.id]) === role.openingsTotal}>{savingId === role.id ? (bn ? 'সংরক্ষণ…' : 'Saving…') : (bn ? 'Save openings' : 'Save openings')}</Button>
    </article>)}</div>
    <form className="bop-published-add-role" onSubmit={addRole}>
      <b>{bn ? '+ নতুন role যোগ করুন' : '+ Add a recruitment role'}</b>
      <div className="bop-published-add-grid">
        <Field label={bn ? 'Role name *' : 'Role name *'}><input value={newRole.roleName} minLength={2} maxLength={100} onChange={(event) => setNewRole((current) => ({ ...current, roleName: event.target.value }))} placeholder="e.g. Data Analyst" /></Field>
        <Field label={bn ? 'Openings *' : 'Openings *'}><input type="number" min="1" max="100" step="1" value={newRole.openingsTotal} onChange={(event) => setNewRole((current) => ({ ...current, openingsTotal: event.target.value }))}/></Field>
        <Field label={bn ? 'Role description' : 'Role description'}><textarea rows={2} value={newRole.description} onChange={(event) => setNewRole((current) => ({ ...current, description: event.target.value }))}/></Field>
        <Field label={bn ? 'Responsibilities' : 'Responsibilities'}><textarea rows={2} value={newRole.responsibilities} onChange={(event) => setNewRole((current) => ({ ...current, responsibilities: event.target.value }))}/></Field>
      </div>
      <Button type="submit" variant="primary" disabled={savingNew}>{savingNew ? (bn ? 'যোগ হচ্ছে…' : 'Adding…') : (bn ? 'Add role' : 'Add role')}</Button>
    </form>
    {error && <div className="bop-inline-error" role="alert">{error}</div>}
    {notice && <div className="bop-notice" role="status">{notice}</div>}
  </section>;
}

export default function BackendOpportunitiesPage({ affiliations = [], accountRoles = [], profile = null, initialProject = null, onConsumeInitialProject, initialOpportunity = null, onConsumeInitialOpportunity, onNavigate, savedOpportunityIds = new Set(), savingItemKeys = new Set(), onToggleSavedItem, language = 'en' }) {
  const bn = language === 'bn';
  const [tab, setTab] = useState(initialProject || initialOpportunity ? 'mine' : 'discover');
  const [discoverKeyword, setDiscoverKeyword] = useState('');
  const [discoverArea, setDiscoverArea] = useState('');
  const [discoverStage, setDiscoverStage] = useState('');
  const [discoverPage, setDiscoverPage] = useState(0);
  const [discoverData, setDiscoverData] = useState(null);
  const [ownerStatus, setOwnerStatus] = useState('');
  const [ownerPage, setOwnerPage] = useState(0);
  const [ownerData, setOwnerData] = useState(null);
  const [myApplications, setMyApplications] = useState(null);
  const [myApplicationPage, setMyApplicationPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [editor, setEditor] = useState(null);
  const [selected, setSelected] = useState(null);
  const [manageTarget, setManageTarget] = useState(null);
  const [draftInvitationTarget, setDraftInvitationTarget] = useState(null);
  const [ownerApplications, setOwnerApplications] = useState(null);
  const [applicationPage, setApplicationPage] = useState(0);
  const activeAffiliations = useMemo(() => currentDiuAffiliations(affiliations, accountRoles), [affiliations, accountRoles]);
  const verified = useMemo(() => verifiedAffiliations(affiliations, accountRoles), [affiliations, accountRoles]);

  const loadDiscover = useCallback(async (page = discoverPage) => {
    setLoading(true); setError('');
    try { setDiscoverData(await api.searchOpportunities({ keyword: discoverKeyword.trim(), researchArea: discoverArea.trim(), projectStage: discoverStage || undefined, page, size: PAGE_SIZE })); }
    catch (requestError) { setError(requestError?.message || (bn ? 'Opportunity load করা যায়নি।' : 'Could not load campus opportunities.')); }
    finally { setLoading(false); }
  }, [discoverKeyword, discoverArea, discoverStage, discoverPage, bn]);
  const loadOwner = useCallback(async (page = ownerPage) => {
    setLoading(true); setError('');
    try { const result = await api.getMyOpportunities({ status: ownerStatus || undefined, page, size: PAGE_SIZE }); setOwnerData(result); return result; }
    catch (requestError) { setError(requestError?.message || (bn ? 'আপনার postings load করা যায়নি।' : 'Could not load your postings.')); }
    finally { setLoading(false); }
  }, [ownerStatus, ownerPage, bn]);
  const loadMyApplications = useCallback(async (page = myApplicationPage) => {
    setLoading(true); setError('');
    try { setMyApplications(await api.getMyApplications({ status: statusFilter || undefined, page, size: PAGE_SIZE })); }
    catch (requestError) { setError(requestError?.message || (bn ? 'Applications load করা যায়নি।' : 'Could not load your applications.')); }
    finally { setLoading(false); }
  }, [statusFilter, myApplicationPage, bn]);
  const reloadOwnerApplications = useCallback(async (opportunityId, page = applicationPage) => {
    setLoading(true); setError('');
    try { setOwnerApplications(await api.getMyOpportunityApplications(opportunityId, { page, size: 20 })); }
    catch (requestError) { setError(requestError?.message || (bn ? 'Applicant list load করা যায়নি।' : 'Could not load applicants.')); }
    finally { setLoading(false); }
  }, [applicationPage, bn]);

  useEffect(() => { if (tab === 'discover') loadDiscover(discoverPage); }, [tab, discoverPage, loadDiscover]);
  useEffect(() => { if (tab === 'mine') loadOwner(ownerPage); }, [tab, ownerPage, loadOwner]);
  useEffect(() => { if (tab === 'applications') loadMyApplications(myApplicationPage); }, [tab, myApplicationPage, loadMyApplications]);

  const editDraft = useCallback(async (opportunityId, project = null) => {
    setBusy(true); setError('');
    try { const opportunity = await api.getMyOpportunityDraft(opportunityId); setEditor({ mode: 'edit', opportunity, project }); }
    catch (requestError) { setError(requestError?.message || 'Could not load the opportunity draft.'); }
    finally { setBusy(false); }
  }, []);
  const openManage = useCallback(async (opportunity) => {
    setManageTarget(opportunity);
    setOwnerApplications(null);
    setApplicationPage(0);
    if (opportunity.moderationStatus && opportunity.moderationStatus !== 'VISIBLE') {
      return;
    }
    if (opportunity.status !== 'DRAFT') {
      const detailsPromise = api.getMyOpportunity(opportunity.id)
        .then((details) => setManageTarget(details))
        .catch((requestError) => {
          setManageTarget(opportunity);
          setError(requestError?.message || (bn ? 'Opportunity details load করা যায়নি।' : 'Could not load the full Opportunity details.'));
        });
      await Promise.all([reloadOwnerApplications(opportunity.id, 0), detailsPromise]);
    } else {
      setOwnerApplications({ content: [], totalElements: 0, totalPages: 0, page: 0 });
    }
  }, [reloadOwnerApplications, bn]);

  useEffect(() => {
    if (initialProject) {
      setTab('mine'); setOwnerStatus(''); setEditor({ mode: 'create', project: initialProject, opportunity: null });
      onConsumeInitialProject?.();
    }
  }, [initialProject?.id]);
  useEffect(() => {
    if (!initialOpportunity) return;
    setTab('mine'); setOwnerStatus('');
    if (initialOpportunity.status === 'DRAFT') editDraft(initialOpportunity.id, initialOpportunity.researchProjectId ? { id: initialOpportunity.researchProjectId, title: initialOpportunity.researchProjectTitle || '', ownerAffiliationId: initialOpportunity.ownerAffiliationId || initialOpportunity.creatorAffiliationId } : null);
    else openManage(initialOpportunity);
    onConsumeInitialOpportunity?.();
  }, [initialOpportunity?.id]);

  const saveDraft = async (payload, publish) => {
    setBusy(true); setError(''); setNotice('');
    const createsProjectHere = editor.mode === 'create' && !editor.project?.id;
    let projectForOpportunity = editor.project || null;
    const returnToProjects = Boolean(editor.autoCreatedProject || createsProjectHere);

    try {
      if (createsProjectHere) {
        const durationWeeks = Number(payload.durationWeeks);
        const targetEndDate = payload.expectedStartDate
          && Number.isInteger(durationWeeks)
          && durationWeeks > 0
          ? new Date(Date.parse(`${payload.expectedStartDate}T00:00:00.000Z`) + durationWeeks * 7 * 24 * 60 * 60 * 1000).toISOString().slice(0, 10)
          : null;

        projectForOpportunity = await api.createResearchProject({
          affiliationId: payload.affiliationId,
          sourceOpportunityId: null,
          title: payload.title.trim(),
          researchGoal: payload.summary?.trim()
            || payload.problemStatement?.trim()
            || payload.abstractText?.trim()
            || payload.expectedTasks?.trim()
            || null,
          researchArea: payload.researchArea?.trim() || null,
          projectStage: payload.projectStage || 'IDEA',
          targetStartDate: payload.expectedStartDate || null,
          targetEndDate,
        });

        if (!projectForOpportunity?.id) {
          throw new Error('Project creation returned no project ID. Check My Projects before retrying.');
        }

        // Keep the Project ID in the editor before creating the Opportunity.
        // If the next request fails, retry will reuse this Project.
        setEditor({ ...editor, project: projectForOpportunity, autoCreatedProject: true });
      }

      let saved;
      if (editor.mode === 'edit' && editor.opportunity?.id) {
        saved = await api.updateMyOpportunityDraft(editor.opportunity.id, payload);
      } else if (projectForOpportunity?.id) {
        saved = await api.createProjectOpportunityDraft(projectForOpportunity.id, payload);
      } else {
        saved = await api.createOpportunityDraft(payload);
      }

      if (publish) {
        try {
          const published = await api.publishOpportunityDraft(saved.id);
          setNotice(bn ? 'Opportunity সফলভাবে publish হয়েছে। এটি campus discovery-তে দেখা যাবে।' : 'Opportunity published. It is now available in campus discovery.');
          setEditor(null);
          if (returnToProjects) { onNavigate?.('projects'); return published; }
          setTab('mine'); await loadOwner(0); setOwnerPage(0); return published;
        } catch (publishError) {
          // Keep the saved draft and Project link available for a safe retry.
          setEditor({ ...editor, mode: 'edit', opportunity: saved, project: projectForOpportunity, autoCreatedProject: returnToProjects });
          throw publishError;
        }
      }

      setEditor({ ...editor, mode: 'edit', opportunity: saved, project: projectForOpportunity, autoCreatedProject: returnToProjects });
      setNotice(bn ? 'Opportunity draft সংরক্ষিত হয়েছে। Review করে publish করুন।' : 'Opportunity draft saved. Review it and publish when ready.');
      if (returnToProjects) { setEditor(null); onNavigate?.('projects'); return saved; }
      setTab('mine'); await loadOwner(0); setOwnerPage(0); return saved;
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'Opportunity save করা যায়নি।' : 'Could not save the opportunity.'));
      throw requestError;
    } finally { setBusy(false); }
  };
  const createStandalone = () => setEditor({ mode: 'create', project: null, opportunity: null });
  const changeOwnerStatus = async (opportunity, status) => {
    setBusy(true); setError(''); setNotice('');
    try {
      await api.updateMyOpportunityStatus(opportunity.id, { status, expectedVersion: opportunity.version });
      setNotice(bn ? `Recruitment status ${friendly(status)} হয়েছে।` : `Recruitment status updated to ${friendly(status)}.`);
      setManageTarget(null); await loadOwner(0); setOwnerPage(0);
    } catch (requestError) { setError(requestError?.message || 'Could not update recruitment status.'); }
    finally { setBusy(false); }
  };
  const apply = async (payload) => {
    if (!selected) return;
    setBusy(true);
    try { await api.applyToOpportunity(selected.id, payload); await loadMyApplications(0); setMyApplicationPage(0); }
    finally { setBusy(false); }
  };
  const refreshManagedOpportunity = async (updated) => {
    setManageTarget(updated);
    const refreshedOwnerPage = await loadOwner(ownerPage);
    const refreshedItem = refreshedOwnerPage?.content?.find((item) => item.id === updated.id);
    if (refreshedItem && refreshedItem.status !== updated.status) {
      setManageTarget((current) => current?.id === updated.id ? { ...current, status: refreshedItem.status, version: refreshedItem.version } : current);
    }
  };

  const reviewApplication = async (application, status) => {
    if (!manageTarget) return;
    const note = window.prompt(bn ? 'সিদ্ধান্তের নোট (ঐচ্ছিক)' : 'Decision note (optional)', '') || '';
    if (note.length > 1000) { setError(bn ? 'নোট সর্বোচ্চ ১০০০ অক্ষর হতে পারবে।' : 'Decision note cannot exceed 1,000 characters.'); return; }
    setBusy(true); setError('');
    try {
      await api.updateOpportunityApplicationStatus(manageTarget.id, application.id, { status, decisionNote: note.trim() || null });
      await reloadOwnerApplications(manageTarget.id, applicationPage);
      const refreshedOwnerPage = await loadOwner(ownerPage);
      const refreshedCampaign = refreshedOwnerPage?.content?.find((item) => item.id === manageTarget.id);
      if (refreshedCampaign) setManageTarget(refreshedCampaign);
      setNotice(status === 'ACCEPTED' ? (manageTarget.researchProjectId ? (bn ? 'Applicant accepted হয়েছে এবং linked Project-এর collaborator হয়েছে। Project Draft থাকলে publish না হওয়া পর্যন্ত limited preview থাকবে।' : 'Applicant accepted and added as a collaborator to the linked Project. If the Project is still Draft, they have limited preview access until publication.') : (bn ? 'Application accepted হয়েছে। এই Opportunity-এর সঙ্গে এখনো কোনো Project linked নেই।' : 'Application accepted. This Opportunity is not linked to a Project, so no Project membership was created.')) : (bn ? 'Application review সংরক্ষিত হয়েছে।' : 'Application decision saved.'));
    } catch (requestError) { setError(requestError?.message || 'Could not review this application.'); }
    finally { setBusy(false); }
  };
  const withdraw = async (application) => {
    if (!window.confirm(bn ? 'এই application withdraw করবেন?' : 'Withdraw this application?')) return;
    setBusy(true); setError('');
    try { await api.withdrawOpportunityApplication(application.id); await loadMyApplications(myApplicationPage); setNotice(bn ? 'Application withdraw হয়েছে।' : 'Application withdrawn.'); }
    catch (requestError) { setError(requestError?.message || 'Could not withdraw application.'); }
    finally { setBusy(false); }
  };

  const discoveryItems = discoverData?.content || [];
  const fetchDetails = useCallback((id) => api.getOpportunityDetails(id), []);
  const details = useOpportunityDetails(discoveryItems, fetchDetails);
  const [sort, setSort] = useState('fit');
  const [savedOnly, setSavedOnly] = useState(false);
  const cards = discoveryItems.map((item) => ({ item, view: buildBackendView(item, details.get(item.id), profile, language) }))
    .filter(({ item }) => !savedOnly || savedOpportunityIds.has(item.id));
  if (sort === 'deadline') cards.sort((a, b) => (a.view.deadlineMs || Infinity) - (b.view.deadlineMs || Infinity));
  else if (sort === 'openings') cards.sort((a, b) => b.view.openings - a.view.openings);
  else if (sort === 'fit' && !details.pending) cards.sort((a, b) => (b.view.fit?.score ?? -1) - (a.view.fit?.score ?? -1));
  const ownerItems = ownerData?.content || [];
  const myAppItems = myApplications?.content || [];
  const applyTo = async (opportunity) => {
    setBusy(true); setError('');
    try { setSelected(await api.getOpportunityDetails(opportunity.id)); }
    catch (requestError) { setError(requestError?.message || 'Could not load opportunity details.'); }
    finally { setBusy(false); }
  };
  const openOwner = async (item) => {
    if (item.moderationStatus && item.moderationStatus !== 'VISIBLE') {
      await openManage(item);
      return;
    }
    if (item.status === 'DRAFT') { await editDraft(item.id, item.researchProjectId ? { id: item.researchProjectId, title: item.researchProjectTitle || '', ownerAffiliationId: item.creatorAffiliationId } : null); return; }
    await openManage(item);
  };
  const tabList = [
    ['discover', bn ? 'Discover opportunities' : 'Discover opportunities'],
    ['mine', bn ? 'My postings' : 'My postings'],
    ['applications', bn ? 'My applications' : 'My applications'],
  ];
  return <div className="bop-page">
    <header className="bop-page-heading"><div><span className="bop-eyebrow">RESEARCH COLLABORATION MARKETPLACE</span><h1>{bn ? 'Research opportunities' : 'Research opportunities'}</h1><p>{bn ? 'Campus-এর verified research opportunity খুঁজুন, collaborator recruit করুন এবং application পরিচালনা করুন।' : 'Discover verified campus research opportunities, recruit collaborators and manage applications.'}</p></div><Button data-ico="plus" variant="primary" onClick={createStandalone}>{bn ? 'Create opportunity' : 'Create opportunity'}</Button></header>
    <PageNotice error={Boolean(error)}>{error || notice}</PageNotice>
    <div className="bop-tabs">{tabList.map(([id, label]) => <button type="button" key={id} className={tab === id ? 'active' : ''} onClick={() => { setError(''); setNotice(''); setTab(id); }}>{label}</button>)}</div>

    {tab === 'discover' && <>
      <form className="bop-search-bar" onSubmit={(event) => { event.preventDefault(); clearOpportunityDetails(); setDiscoverPage(0); loadDiscover(0); }}><LiveSearch className="bop-search-input" kinds={['opportunities']} seedKind="opportunities" value={discoverKeyword} onChange={setDiscoverKeyword}  placeholder={bn ? 'Title, skill বা research topic দিয়ে খুঁজুন…' : 'Search title, skills or research topic…'} >{<><span className="ui-search-icon"><svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><circle cx="10.8" cy="10.8" r="6.8"/><path d="m16 16 4 4"/></svg></span></>}{<>{discoverKeyword && <button type="button" className="ui-search-clear" aria-label={bn ? 'মুছুন' : 'Clear search'} onClick={() => setDiscoverKeyword('')}><svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18"/></svg></button>}</>}</LiveSearch><input aria-label="Research area" value={discoverArea} onChange={(e) => setDiscoverArea(e.target.value)} placeholder={bn ? 'Research area' : 'Research area'} /><select aria-label="Project stage" value={discoverStage} onChange={(e) => setDiscoverStage(e.target.value)}><option value="">{bn ? 'সব stage' : 'All stages'}</option>{PROJECT_STAGES.map((stage) => <option key={stage} value={stage}>{friendly(stage)}</option>)}</select><Button data-ico="search" type="submit" variant="primary" disabled={loading}>{bn ? 'Search' : 'Search'}</Button></form>
      <div className="oc-toolbar"><div><b>{discoverData?.totalElements ?? 0} {bn ? 'টি opportunity' : 'opportunities'}</b><span>{bn ? 'Admin-verified DIU affiliation থেকে প্রকাশিত public post' : 'Public posts from Admin-verified DIU affiliations'}</span></div><div className="oc-toolbar-ctl"><button type="button" className={`oc-toggle ${savedOnly ? 'is-on' : ''}`} onClick={() => setSavedOnly((v) => !v)} aria-pressed={savedOnly}>{bn ? 'সেভ করা' : 'Saved'} · {savedOpportunityIds.size}</button><label>{bn ? 'সাজান' : 'Sort'}<select value={sort} onChange={(e) => setSort(e.target.value)}><option value="fit">{bn ? 'সেরা ফিট' : 'Best fit'}</option><option value="deadline">{bn ? 'ডেডলাইন কাছে' : 'Deadline soon'}</option><option value="openings">{bn ? 'বেশি ওপেনিং' : 'Most openings'}</option></select></label></div></div>
 {loading ? <div className="oc-grid">{Array.from({ length: 6 }, (_, index) => <div className="oc-card oc-skeleton" key={index} />)}</div> : cards.length ? <div className="oc-grid">{cards.map(({ item, view }, index) => <OpportunityCardView key={item.id} view={view} index={index} lang={language} busy={busy} saved={savedOpportunityIds.has(item.id)} saveBusy={savingItemKeys.has(`OPPORTUNITY:${item.id}`)} onSave={() => onToggleSavedItem?.('OPPORTUNITY', item.id)} onOpen={() => applyTo(item)} ctaLabel={bn ? 'View & apply' : 'View & apply'} detailsLoading={details.loading(item.id)} onCompleteProfile={() => onNavigate?.('profile')} />)}</div> : <div className="bop-empty"><b>{savedOnly ? (bn ? 'কোনো সেভ করা opportunity নেই' : 'No saved opportunities on this page') : (bn ? 'কোনো opportunity পাওয়া যায়নি' : 'No opportunities found')}</b><p>{savedOnly ? (bn ? 'Bookmark আইকনে চাপ দিয়ে সেভ করুন।' : 'Use the bookmark on a card to save it.') : (bn ? 'Search keyword বা filter পরিবর্তন করে আবার চেষ্টা করুন।' : 'Try a broader keyword or change the filters.')}</p></div>}
 <Pagination page={discoverData?.page || 0} totalPages={discoverData?.totalPages || 0} onPage={(next) => setDiscoverPage(next)} language={language}/>
    </>}

    {tab === 'mine' && <>
      {initialProject && <div className="bop-private-callout"><b>{bn ? 'Project থেকে recruitment' : 'Recruit from Project'}</b><p>{bn ? 'Project-এর title, research area, stage ও target start date prefill হবে। Private research goal বা milestone public form-এ copy হবে না।' : 'The Project title, research area, stage and target start date are prefilled. Private research goals and milestones are not copied.'}</p></div>}
      <div className="bop-filter-row"><label>{bn ? 'Status' : 'Status'} <select value={ownerStatus} onChange={(e) => { setOwnerStatus(e.target.value); setOwnerPage(0); }}><option value="">{bn ? 'সব status' : 'All statuses'}</option>{OPPORTUNITY_STATUSES.map((status) => <option key={status} value={status}>{friendly(status)}</option>)}</select></label><Button data-ico="refresh" onClick={() => loadOwner(0)} disabled={loading}>{bn ? 'Refresh' : 'Refresh'}</Button></div>
      <div className="bop-results-head"><b>{ownerData?.totalElements ?? 0} {bn ? 'টি posting' : 'postings'}</b><span>{bn ? 'শুধু আপনার তৈরি Opportunity' : 'Only opportunities you created'}</span></div>
      {loading ? <div className="bop-owner-list"><div className="bop-owner-card bop-shimmer"/><div className="bop-owner-card bop-shimmer"/></div> : ownerItems.length ? <div className="bop-owner-list">{ownerItems.map((item) => <article className="bop-owner-card" key={item.id}><div className="bop-owner-copy"><div className="bop-owner-title"><b>{item.title}</b><Status value={item.status}/>{item.moderationStatus && item.moderationStatus !== 'VISIBLE' && <span className={`bop-owner-moderation bop-owner-moderation-${item.moderationStatus.toLowerCase()}`}>{item.moderationStatus === 'HIDDEN' ? (bn ? 'Admin দ্বারা লুকানো' : 'Hidden by Admin') : (bn ? 'Admin দ্বারা remove করা' : 'Removed by Admin')}</span>}</div><p>{item.summary || item.researchArea || '—'}</p>{item.moderationStatus && item.moderationStatus !== 'VISIBLE' && <p className="bop-owner-moderation-note">{bn ? 'Administrative moderation সক্রিয় থাকায় এই Opportunity-তে edit, publish বা নতুন recruitment action সীমিত। প্রয়োজনে Admin-এর সঙ্গে যোগাযোগ করুন।' : 'Administrative moderation currently restricts editing, publishing and new recruitment actions. Contact an Administrator if you need this reviewed.'}</p>}<div className="bop-owner-meta"><span>{item.researchProjectTitle ? `Project · ${item.researchProjectTitle}` : 'Standalone opportunity'}</span><span>Updated {displayDateTime(item.updatedAt, language)}</span><span>Deadline {displayDateTime(item.applicationDeadlineAt, language)}</span></div></div><div className="bop-owner-actions"><Button small onClick={() => openOwner(item)} disabled={busy}>{item.moderationStatus && item.moderationStatus !== 'VISIBLE' ? (bn ? 'অবস্থা দেখুন' : 'View status') : item.status === 'DRAFT' ? (bn ? 'Continue draft' : 'Continue draft') : (bn ? 'Manage' : 'Manage')}</Button></div></article>)}</div> : <div className="bop-empty"><b>{bn ? 'এখনো কোনো Opportunity নেই' : 'No opportunities yet'}</b><p>{bn ? 'Project থেকে collaborator recruit করতে Project details-এ Find collaborators চাপুন, অথবা standalone Opportunity তৈরি করুন।' : 'Use Find collaborators from a Project workspace or create a standalone opportunity.'}</p><Button data-ico="plus" variant="primary" onClick={createStandalone}>{bn ? 'Create opportunity' : 'Create opportunity'}</Button></div>}
      <Pagination page={ownerData?.page || 0} totalPages={ownerData?.totalPages || 0} onPage={(next) => setOwnerPage(next)} language={language}/>
    </>}

    {tab === 'applications' && <>
      <div className="bop-filter-row"><label>{bn ? 'Application status' : 'Application status'} <select value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value); setMyApplicationPage(0); }}><option value="">{bn ? 'সব status' : 'All statuses'}</option>{APPLICATION_STATUSES.map((status) => <option key={status} value={status}>{friendly(status)}</option>)}</select></label><Button data-ico="refresh" onClick={() => loadMyApplications(0)} disabled={loading}>{bn ? 'Refresh' : 'Refresh'}</Button></div>
      <div className="bop-results-head"><b>{myApplications?.totalElements ?? 0} {bn ? 'টি application' : 'applications'}</b><span>{bn ? 'আপনার জমা দেওয়া applications' : 'Applications you submitted'}</span></div>
      {loading ? <div className="bop-owner-list"><div className="bop-owner-card bop-shimmer"/></div> : myAppItems.length ? <div className="bop-application-list">{myAppItems.map((application) => <article className="bop-application-card" key={application.id}><div className="bop-application-head"><div><b>{application.opportunityTitle}</b><small>{application.opportunityRoleName} · Submitted {displayDateTime(application.submittedAt, language)}</small></div><Status value={application.status}/></div><p>{application.applicationStatement}</p>{application.decisionNote && <div className="bop-decision-note">{application.decisionNote}</div>}{['SUBMITTED', 'UNDER_REVIEW'].includes(application.status) && <div className="bop-application-actions"><Button small onClick={() => withdraw(application)} disabled={busy}>{bn ? 'Withdraw application' : 'Withdraw application'}</Button></div>}</article>)}</div> : <div className="bop-empty"><b>{bn ? 'কোনো application নেই' : 'No applications yet'}</b><p>{bn ? 'Discover opportunities থেকে আপনার উপযুক্ত research post-এ apply করুন।' : 'Discover opportunities and apply to a research post that fits your interests.'}</p><Button data-arrow="right" onClick={() => setTab('discover')}>{bn ? 'Browse opportunities' : 'Browse opportunities'}</Button></div>}
      <Pagination page={myApplications?.page || 0} totalPages={myApplications?.totalPages || 0} onPage={(next) => setMyApplicationPage(next)} language={language}/>
    </>}

    {editor && <OpportunityEditor editor={editor} affiliations={affiliations} accountRoles={accountRoles} language={language} busy={busy} onClose={() => setEditor(null)} onSave={saveDraft} onManageInvitations={(opportunity) => setDraftInvitationTarget(opportunity)}/>}
    {selected && <OpportunityDetails opportunity={selected} affiliations={affiliations} accountRoles={accountRoles} language={language} busy={busy} onClose={() => setSelected(null)} onApply={apply}/>}
    {draftInvitationTarget && <div className="bop-overlay" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget) setDraftInvitationTarget(null); }}><section className="bop-modal bop-manage-modal" role="dialog" aria-modal="true" aria-labelledby="bop-draft-invitation-title"><header className="bop-modal-head"><div><span className="bop-eyebrow">DRAFT OPPORTUNITY</span><h2 id="bop-draft-invitation-title">{draftInvitationTarget.title}</h2><p>{bn ? 'Publish করার আগেই collaborator-কে role invitation পাঠান।' : 'Send role invitations before publishing.'}</p></div><button type="button" className="bop-icon-button" onClick={() => setDraftInvitationTarget(null)} aria-label={bn ? 'বন্ধ' : 'Close'}>×</button></header><div className="bop-modal-body"><OpportunityInvitationManager opportunity={draftInvitationTarget} language={language}/></div><footer className="bop-modal-actions"><Button onClick={() => setDraftInvitationTarget(null)}>{bn ? 'Close' : 'Close'}</Button></footer></section></div>}
    {manageTarget && <div className="bop-overlay" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !busy) setManageTarget(null); }}><section className="bop-modal bop-manage-modal" role="dialog" aria-modal="true" aria-labelledby="bop-manage-title"><header className="bop-modal-head"><div><span className="bop-eyebrow">OWNER RECRUITMENT MANAGEMENT</span><h2 id="bop-manage-title">{manageTarget.title}</h2><p>{manageTarget.researchProjectTitle ? `Linked Project · ${manageTarget.researchProjectTitle}` : 'Standalone opportunity'}</p></div><button type="button" className="bop-icon-button" onClick={() => setManageTarget(null)}>×</button></header><div className="bop-modal-body"><div className="bop-owner-title"><span>{bn ? 'Recruitment status' : 'Recruitment status'}</span><Status value={manageTarget.status}/></div>{manageTarget.moderationStatus && manageTarget.moderationStatus !== 'VISIBLE' ? <div className="bop-moderation-owner-note" role="status"><b>{manageTarget.moderationStatus === 'HIDDEN' ? (bn ? 'এই Opportunity Admin দ্বারা সাময়িকভাবে লুকানো হয়েছে।' : 'This opportunity is temporarily hidden by an Administrator.') : (bn ? 'এই Opportunity Admin দ্বারা remove করা হয়েছে।' : 'This opportunity has been removed by an Administrator.')}</b><p>{bn ? 'এ অবস্থায় edit, recruitment role, invitation, application decision বা publication পরিবর্তন করা যাবে না। বিদ্যমান application, membership ও research history সংরক্ষিত আছে। প্রয়োজন হলে Admin-এর সঙ্গে যোগাযোগ করুন।' : 'Editing, recruitment roles, invitations, application decisions and publication changes are disabled while this moderation state is active. Existing applications, memberships and research history are preserved. Contact an Administrator if you need this reviewed.'}</p><small>{bn ? 'Moderation state' : 'Moderation state'} · {manageTarget.moderationStatus}</small></div> : <>{manageTarget.status === 'DRAFT' ? <p>{bn ? 'Draft edit করার জন্য Continue draft ব্যবহার করুন।' : 'Use Continue draft to edit this opportunity.'}</p> : <><PublishedRoleManager opportunity={manageTarget} language={language} onUpdated={refreshManagedOpportunity}/><div className="bop-section-head"><h3>{bn ? 'Applications' : 'Applications'}</h3><b>{ownerApplications?.totalElements ?? 0}</b></div>{loading ? <div className="bop-shimmer"/> : ownerApplications?.content?.length ? <div className="bop-application-list">{ownerApplications.content.map((application) => <article className="bop-application-card" key={application.id}><div className="bop-application-head"><div><b>{application.applicantDisplayName || application.applicantUsername}</b><small>{application.applicantDepartment || 'DIU'} · {application.applicantProgram || ''} · {application.opportunityRoleName}</small></div><Status value={application.status}/></div><p>{application.applicationStatement}</p>{application.decisionNote && <div className="bop-decision-note">{application.decisionNote}</div>}{['SUBMITTED', 'UNDER_REVIEW'].includes(application.status) && <div className="bop-application-actions"><Button small onClick={() => reviewApplication(application, 'UNDER_REVIEW')} disabled={busy}>{bn ? 'Under review' : 'Mark under review'}</Button><Button data-ico="x" small onClick={() => reviewApplication(application, 'REJECTED')} disabled={busy}>{bn ? 'Reject' : 'Reject'}</Button><Button data-ico="check" small variant="primary" onClick={() => reviewApplication(application, 'ACCEPTED')} disabled={busy}>{bn ? 'Accept' : 'Accept'}</Button></div>}</article>)}</div> : <div className="bop-empty-small">{bn ? 'এখনো কোনো application জমা হয়নি।' : 'No applications have been submitted yet.'}</div>}<Pagination page={ownerApplications?.page || 0} totalPages={ownerApplications?.totalPages || 0} onPage={(next) => { setApplicationPage(next); reloadOwnerApplications(manageTarget.id, next); }} language={language}/></>}
      <OpportunityInvitationManager opportunity={manageTarget} language={language}/>
      <div className="bop-roadmap-note">{bn ? 'Linked Opportunity invitation গ্রহণ করলে role-এর opening reserve হয় এবং researcher Project Team-এর member হয়। Opportunity role পূরণ করছেন না—এমন non-recruitment collaborator-এর জন্যই শুধু direct Project invitation ব্যবহার করুন।' : 'Accepting an invitation for a Project-linked Opportunity reserves the role and adds the researcher to the Project Team. Use a direct Project invitation only for a non-recruitment collaborator who is not filling an Opportunity role.'}</div></>}</div><footer className="bop-modal-actions"><Button onClick={() => setManageTarget(null)}>{bn ? 'Close' : 'Close'}</Button>{(!manageTarget.moderationStatus || manageTarget.moderationStatus === 'VISIBLE') && (OWNER_TRANSITIONS[manageTarget.status] || []).map((status) => <Button key={status} variant={status === 'CANCELLED' ? 'secondary' : 'primary'} disabled={busy} onClick={() => changeOwnerStatus(manageTarget, status)}>{friendly(status)}</Button>)}</footer></section></div>}
  </div>;
}
