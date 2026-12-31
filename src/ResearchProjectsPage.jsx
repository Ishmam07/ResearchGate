import React, { useCallback, useEffect, useMemo, useState } from 'react';
import Skeleton from './Skeleton.jsx';
import { researchGateApi as api } from './api.js';
import ProjectTeamPanel from './ProjectTeamPanel.jsx';
import ProjectInvitationsInbox from './ProjectInvitationsInbox.jsx';
import ProjectResponsibilitiesPanel from './ProjectResponsibilitiesPanel.jsx';
import ProjectTasksPanel from './ProjectTasksPanel.jsx';
import ProjectContributionsPanel from './ProjectContributionsPanel.jsx';
import ProjectWorkingAgreementPanel from './ProjectWorkingAgreementPanel.jsx';
import './phase8-work-items.css';
import './research-projects.css';
import './research-workspace-redesign.css';
import './ui-controls.css';

const PROJECT_STATUSES = ['DRAFT', 'ACTIVE', 'ON_HOLD', 'COMPLETED', 'CANCELLED', 'ARCHIVED'];
const PROJECT_STAGES = ['IDEA', 'PLANNING', 'LITERATURE_REVIEW', 'DATA_COLLECTION', 'EXPERIMENTATION', 'ANALYSIS', 'WRITING', 'OTHER'];
const MILESTONE_STATUSES = ['PLANNED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'];
const NEXT_STATUSES = {
  DRAFT: ['ACTIVE', 'CANCELLED'],
  ACTIVE: ['ON_HOLD', 'COMPLETED', 'CANCELLED'],
  ON_HOLD: ['ACTIVE', 'COMPLETED', 'CANCELLED'],
  COMPLETED: ['ARCHIVED'],
  CANCELLED: ['ARCHIVED'],
  ARCHIVED: [],
};
const IMMUTABLE_PROJECT_STATUSES = ['COMPLETED', 'CANCELLED', 'ARCHIVED'];

const COPY = {
  en: {
    eyebrow: 'RESEARCH WORKSPACE', title: 'My research projects', subtitle: 'Create and manage your own research projects, track their lifecycle, and keep milestones in one private workspace.',
    create: 'New project', refresh: 'Refresh', search: 'Search project title or research area…', searchButton: 'Search', allStatuses: 'All statuses', results: 'projects', clear: 'Clear filters', loading: 'Loading your projects…', retry: 'Try again',
    emptyTitle: 'Your project workspace is ready', emptyText: 'Create your first research project to define its goal, research area, timeline and milestones.', noMatch: 'No projects match these filters', noMatchText: 'Try another search term or status filter.', createFirst: 'Create your first project', noAffTitle: 'A current DIU affiliation is required', noAffText: 'Your account needs a current DIU Student or Faculty affiliation before a project can be created. An ID-card verification that is still pending does not prevent draft creation.', openProfile: 'Manage affiliation',
    status: 'Status', stage: 'Research stage', area: 'Research area', dates: 'Timeline', created: 'Created', updated: 'Last updated', version: 'Version', open: 'Open workspace', source: 'Created from opportunity', noArea: 'Research area not set', noGoal: 'No research goal has been added yet.',
    details: 'Project overview', goal: 'Research goal', affiliation: 'Owner affiliation', edit: 'Edit project', close: 'Close', recruitment: 'Recruitment', recruitmentText: 'Your Project and its recruitment roles are connected. Researchers who are accepted through an application or role invitation become Project collaborators.', findCollaborators: 'Find collaborators', postOpportunity: 'Post an opportunity', manageRecruitment: 'Manage recruitment', continueDraft: 'Continue draft', activeCampaign: 'A current recruitment campaign is linked to this Project.', noCampaign: 'No recruitment campaign has been posted for this Project yet.', recruitmentHistory: 'Campaign history', terminalRecruitment: 'Recruitment can only be started while the Project is in Draft or Active status.', projectPrivateRecruitment: 'Only the Opportunity brief is discoverable. Project details, milestones and private workspace data stay private.', lifecycle: 'Project lifecycle', milestones: 'Milestones', addMilestone: 'Add milestone', noMilestones: 'No milestones yet', noMilestonesText: 'Add a milestone to give your research work a clear next step.', milestoneTitle: 'Milestone title', description: 'Description', dueDate: 'Due date', displayOrder: 'Display order', milestoneStatus: 'Milestone status', save: 'Save changes', createProject: 'Create project', cancel: 'Cancel', saving: 'Saving…', adding: 'Adding…', projectTitle: 'Project title', projectTitleHint: 'Use 5–180 characters.', researchGoal: 'Research goal', researchArea: 'Research area', projectStage: 'Project stage', startDate: 'Target start date', endDate: 'Target end date', chooseAffiliation: 'Choose a current DIU affiliation', pendingNote: 'Pending affiliation verification is allowed for project creation. The server still validates that this is your current DIU affiliation and that its type matches your account role.', selectAffiliation: 'Select affiliation', noAffOption: 'No eligible current DIU affiliation', sourceOpportunity: 'Create from an existing Opportunity (optional)', noSourceOpportunity: 'No eligible standalone published Opportunity', sourceOpportunityHint: 'Choose one of your own published Opportunities to preserve the recruitment-first workflow. The same affiliation must be used.' ,
    transition: 'Move to', confirmTransition: 'Change this project status to', statusUpdated: 'Project status updated.', projectCreated: 'Project created successfully.', projectUpdated: 'Project updated successfully.', milestoneCreated: 'Milestone created.', milestoneUpdated: 'Milestone updated.', retryConflict: 'This project changed since you opened it. The latest version has been loaded; review it and try again.', errorTitle: 'We could not complete that request',
    planned: 'Planned', inProgress: 'In progress', completed: 'Completed', cancelled: 'Cancelled', draft: 'Draft', active: 'Active', onHold: 'On hold', archived: 'Archived', idea: 'Idea', planning: 'Planning', literatureReview: 'Literature review', dataCollection: 'Data collection', experimentation: 'Experimentation', analysis: 'Analysis', writing: 'Writing', other: 'Other', dateNotSet: 'Not set', page: 'Page', of: 'of', previous: 'Previous', next: 'Next', editMilestone: 'Edit milestone', projectActions: 'Available actions', privateNote: 'Project details and collaboration records are available only to the owner and active team members.',
  },
  bn: {
    eyebrow: 'গবেষণা কর্মক্ষেত্র', title: 'আমার গবেষণা প্রজেক্ট', subtitle: 'নিজের গবেষণা প্রজেক্ট তৈরি ও পরিচালনা করুন, lifecycle update করুন এবং milestone এক জায়গায় রাখুন।',
    create: 'নতুন প্রজেক্ট', refresh: 'রিফ্রেশ', search: 'প্রজেক্টের নাম বা গবেষণার ক্ষেত্র খুঁজুন…', searchButton: 'খুঁজুন', allStatuses: 'সব অবস্থা', results: 'টি প্রজেক্ট', clear: 'ফিল্টার মুছুন', loading: 'আপনার প্রজেক্ট লোড হচ্ছে…', retry: 'আবার চেষ্টা করুন',
    emptyTitle: 'আপনার Project Workspace প্রস্তুত', emptyText: 'প্রথম গবেষণা প্রজেক্ট তৈরি করে লক্ষ্য, গবেষণার ক্ষেত্র, সময়সীমা এবং milestone নির্ধারণ করুন।', noMatch: 'এই ফিল্টারে কোনো প্রজেক্ট পাওয়া যায়নি', noMatchText: 'অন্য keyword বা status filter ব্যবহার করুন।', createFirst: 'প্রথম প্রজেক্ট তৈরি করুন', noAffTitle: 'বর্তমান DIU affiliation প্রয়োজন', noAffText: 'প্রজেক্ট তৈরির আগে আপনার account-এ বর্তমান DIU Student অথবা Faculty affiliation থাকতে হবে। ID-card verification এখনো pending থাকলেও draft তৈরি করা যাবে।', openProfile: 'Affiliation পরিচালনা',
    status: 'অবস্থা', stage: 'গবেষণার ধাপ', area: 'গবেষণার ক্ষেত্র', dates: 'সময়সীমা', created: 'তৈরি হয়েছে', updated: 'সর্বশেষ আপডেট', version: 'ভার্সন', open: 'Workspace খুলুন', source: 'যে opportunity থেকে তৈরি', noArea: 'গবেষণার ক্ষেত্র দেওয়া হয়নি', noGoal: 'এখনো গবেষণার লক্ষ্য যোগ করা হয়নি।',
    details: 'প্রজেক্টের সারসংক্ষেপ', goal: 'গবেষণার লক্ষ্য', affiliation: 'Owner affiliation', edit: 'প্রজেক্ট সম্পাদনা', close: 'বন্ধ', recruitment: 'সহযোগী নিয়োগ', recruitmentText: 'Project এবং recruitment role একই workflow-তে যুক্ত। Application বা role invitation accepted হলে researcher আপনার Project collaborator হবে।', findCollaborators: 'সহযোগী খুঁজুন', postOpportunity: 'Opportunity পোস্ট করুন', manageRecruitment: 'Recruitment পরিচালনা', continueDraft: 'Draft চালিয়ে যান', activeCampaign: 'এই Project-এর সঙ্গে একটি চলমান recruitment campaign যুক্ত আছে।', noCampaign: 'এই Project-এর জন্য এখনো কোনো Opportunity প্রকাশ করা হয়নি।', recruitmentHistory: 'Campaign history', terminalRecruitment: 'শুধু Draft বা Active Project থেকে recruitment শুরু করা যাবে।', projectPrivateRecruitment: 'শুধু Opportunity brief আবিষ্কারযোগ্য হবে। Project details, milestone ও private workspace তথ্য private থাকবে।', lifecycle: 'Project lifecycle', milestones: 'Milestone', addMilestone: 'Milestone যোগ করুন', noMilestones: 'এখনো কোনো milestone নেই', noMilestonesText: 'গবেষণার পরবর্তী ধাপ পরিষ্কার করতে একটি milestone যোগ করুন।', milestoneTitle: 'Milestone-এর নাম', description: 'বিবরণ', dueDate: 'শেষ তারিখ', displayOrder: 'ক্রম', milestoneStatus: 'Milestone-এর অবস্থা', save: 'পরিবর্তন সংরক্ষণ', createProject: 'প্রজেক্ট তৈরি', cancel: 'বাতিল', saving: 'সংরক্ষণ হচ্ছে…', adding: 'যোগ হচ্ছে…', projectTitle: 'প্রজেক্টের নাম', projectTitleHint: '৫–১৮০ অক্ষর ব্যবহার করুন।', researchGoal: 'গবেষণার লক্ষ্য', researchArea: 'গবেষণার ক্ষেত্র', projectStage: 'গবেষণার ধাপ', startDate: 'শুরুর সম্ভাব্য তারিখ', endDate: 'শেষের সম্ভাব্য তারিখ', chooseAffiliation: 'বর্তমান DIU affiliation নির্বাচন করুন', pendingNote: 'Affiliation verification pending থাকলেও project তৈরি করা যাবে। তবে server নিশ্চিত করবে affiliation-টি আপনার বর্তমান DIU record এবং account role-এর সঙ্গে সামঞ্জস্যপূর্ণ।', selectAffiliation: 'Affiliation নির্বাচন করুন', noAffOption: 'উপযুক্ত current DIU affiliation নেই', sourceOpportunity: 'বিদ্যমান Opportunity থেকে তৈরি করুন (ঐচ্ছিক)', noSourceOpportunity: 'উপযুক্ত standalone published Opportunity নেই', sourceOpportunityHint: 'Recruitment-first workflow রাখতে নিজের প্রকাশিত Opportunity নির্বাচন করুন। একই affiliation ব্যবহার করতে হবে।',
    transition: 'পরিবর্তন করুন', confirmTransition: 'প্রজেক্টের অবস্থা পরিবর্তন করে', statusUpdated: 'প্রজেক্টের অবস্থা আপডেট হয়েছে।', projectCreated: 'প্রজেক্ট তৈরি হয়েছে।', projectUpdated: 'প্রজেক্ট আপডেট হয়েছে।', milestoneCreated: 'Milestone যোগ হয়েছে।', milestoneUpdated: 'Milestone আপডেট হয়েছে।', retryConflict: 'প্রজেক্টটি পরিবর্তিত হয়েছে। সর্বশেষ version লোড করা হয়েছে; দেখে আবার চেষ্টা করুন।', errorTitle: 'অনুরোধটি সম্পন্ন করা যায়নি',
    planned: 'পরিকল্পিত', inProgress: 'চলমান', completed: 'সম্পন্ন', cancelled: 'বাতিল', draft: 'খসড়া', active: 'চলমান', onHold: 'স্থগিত', archived: 'আর্কাইভ', idea: 'ধারণা', planning: 'পরিকল্পনা', literatureReview: 'সাহিত্য পর্যালোচনা', dataCollection: 'তথ্য সংগ্রহ', experimentation: 'পরীক্ষা-নিরীক্ষা', analysis: 'বিশ্লেষণ', writing: 'লেখালেখি', other: 'অন্যান্য', dateNotSet: 'নির্ধারিত নয়', page: 'পৃষ্ঠা', of: '/', previous: 'আগের', next: 'পরের', editMilestone: 'Milestone সম্পাদনা', projectActions: 'সম্ভাব্য কাজ', privateNote: 'Project details ও collaboration records শুধু owner এবং active team members দেখতে পারবেন।',
  },
};

const textFor = (key, language) => (COPY[language === 'bn' ? 'bn' : 'en'][key] || COPY.en[key] || key);
const stageText = (value, language) => {
  const map = { IDEA: 'idea', PLANNING: 'planning', LITERATURE_REVIEW: 'literatureReview', DATA_COLLECTION: 'dataCollection', EXPERIMENTATION: 'experimentation', ANALYSIS: 'analysis', WRITING: 'writing', OTHER: 'other' };
  return textFor(map[value] || value, language);
};
const statusText = (value, language) => {
  const map = { DRAFT: 'draft', ACTIVE: 'active', ON_HOLD: 'onHold', COMPLETED: 'completed', CANCELLED: 'cancelled', ARCHIVED: 'archived', PLANNED: 'planned', IN_PROGRESS: 'inProgress' };
  return textFor(map[value] || value, language);
};
const formatDate = (value, language) => {
  if (!value) return textFor('dateNotSet', language);
  const date = new Date(`${value}T12:00:00Z`);
  if (Number.isNaN(date.getTime())) return textFor('dateNotSet', language);
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', { dateStyle: 'medium', timeZone: 'Asia/Dhaka' }).format(date);
};
const formatDateTime = (value, language) => {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Dhaka' }).format(date);
};
const projectIsLocked = (status) => IMMUTABLE_PROJECT_STATUSES.includes(status);

function ProjectGlyph({ name = 'folder', size = 18 }) {
  const shapes = {
    folder: <><path d="M3 7.5A1.5 1.5 0 0 1 4.5 6H10l2 2h7.5A1.5 1.5 0 0 1 21 9.5v8a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 17.5z"/><path d="M3.5 9h17"/></>,
    megaphone: <><path d="m3 11 18-5v12L3 13z"/><path d="M11 15.2 13 21h-4l-2-7"/><path d="M21 9a3 3 0 0 1 0 6"/></>,
    users: <><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75"/></>,
    plus: <><path d="M12 5v14M5 12h14"/></>,
    search: <><circle cx="10.8" cy="10.8" r="6.8"/><path d="m16 16 4 4"/></>,
    calendar: <><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 10h18"/></>,
    clock: <><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></>,
    check: <path d="m5 12 4 4L19 6"/>,
    arrow: <><path d="M5 12h14M13 6l6 6-6 6"/></>,
    lock: <><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/></>,
    refresh: <><path d="M20 7v5h-5M4 17v-5h5"/><path d="M5.6 9A7 7 0 0 1 18 6l2 6M4 12l2 6a7 7 0 0 0 12.4-3"/></>,
    edit: <><path d="m4 16-.8 4.8L8 20l11-11-4-4z"/><path d="m13.5 6.5 4 4"/></>,
    layers: <><path d="m12 3 9 5-9 5-9-5z"/><path d="m3 12 9 5 9-5M3 16l9 5 9-5"/></>,
    spark: <><path d="m12 3 1.7 5.3L19 10l-5.3 1.7L12 17l-1.7-5.3L5 10l5.3-1.7z"/><path d="m19 14 .9 2.1L22 17l-2.1.9L19 20l-.9-2.1L16 17l2.1-.9z"/></>,
    list: <><path d="M9 6h11M9 12h11M9 18h11"/><path d="M4 6h.01M4 12h.01M4 18h.01"/></>,
    shield: <><path d="M12 3 20 6v5c0 5-3.4 8.2-8 10-4.6-1.8-8-5-8-10V6z"/><path d="m9 12 2 2 4-4"/></>,
    link: <><path d="M10 13a5 5 0 0 0 7.1 0l2-2A5 5 0 0 0 12 3.9l-1.1 1.1"/><path d="M14 11a5 5 0 0 0-7.1 0l-2 2A5 5 0 0 0 12 20.1l1.1-1.1"/></>,
  };
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{shapes[name] || shapes.folder}</svg>;
}

function StatusPill({ value, language }) {
  return <span className={`rgp-status rgp-status-${String(value || 'unknown').toLowerCase().replaceAll('_', '-')}`}>{statusText(value, language)}</span>;
}

function ProjectEditorModal({ mode, project, affiliations, accountRoles = [], affiliationsLoading, sourceOpportunities = [], onClose, onSubmit, submitting, language, nested = false }) {
  const bn = language === 'bn';
  const eligibleAffiliations = useMemo(() => affiliations.filter((item) => {
    const type = String(item.affiliationType || '').toUpperCase();
    const roleEligible = !accountRoles.length || accountRoles.includes(type);
    return item.current && String(item.institutionCode || '').toUpperCase() === 'DIU' && roleEligible;
  }), [affiliations, accountRoles]);
  const [form, setForm] = useState(() => ({
    affiliationId: eligibleAffiliations[0]?.id || '',
    sourceOpportunityId: '',
    title: project?.title || '',
    researchGoal: project?.researchGoal || '',
    researchArea: project?.researchArea || '',
    projectStage: project?.projectStage || 'IDEA',
    targetStartDate: project?.targetStartDate || '',
    targetEndDate: project?.targetEndDate || '',
  }));
  const [formError, setFormError] = useState('');
  useEffect(() => {
    if (!form.affiliationId && eligibleAffiliations[0]?.id) setForm((current) => ({ ...current, affiliationId: eligibleAffiliations[0].id }));
  }, [eligibleAffiliations, form.affiliationId]);
  useEffect(() => {
    if (mode !== 'create' || !form.sourceOpportunityId) return;
    const stillEligible = sourceOpportunities.some((item) =>
      item.id === form.sourceOpportunityId
      && !item.researchProjectId
      && item.creatorAffiliationId === form.affiliationId
      && ['OPEN', 'FILLED'].includes(item.status)
    );
    if (!stillEligible) setForm((current) => ({ ...current, sourceOpportunityId: '' }));
  }, [mode, form.affiliationId, form.sourceOpportunityId, sourceOpportunities]);
  const update = (key, value) => setForm((current) => ({ ...current, [key]: value }));
  const submit = async (event) => {
    event.preventDefault();
    const title = form.title.trim();
    if (title.length < 5 || title.length > 180) {
      setFormError(bn ? 'প্রজেক্টের নাম ৫–১৮০ অক্ষরের হতে হবে।' : 'Project title must contain between 5 and 180 characters.');
      return;
    }
    if (form.researchGoal.trim().length > 5000 || (form.researchArea.trim() && (form.researchArea.trim().length < 2 || form.researchArea.trim().length > 150))) {
      setFormError(bn ? 'গবেষণার লক্ষ্য বা ক্ষেত্রের দৈর্ঘ্য যাচাই করুন।' : 'Check the research goal and research area lengths.');
      return;
    }
    if (form.targetStartDate && form.targetEndDate && form.targetEndDate < form.targetStartDate) {
      setFormError(bn ? 'শেষের তারিখ শুরুর তারিখের আগে হতে পারবে না।' : 'The target end date cannot be earlier than the start date.');
      return;
    }
    if (mode === 'create' && !eligibleAffiliations.some((item) => item.id === form.affiliationId)) {
      setFormError(bn ? 'একটি current DIU affiliation নির্বাচন করুন।' : 'Select one of your current DIU affiliations.');
      return;
    }
    setFormError('');
    await onSubmit({
      ...(mode === 'create' ? { affiliationId: form.affiliationId, sourceOpportunityId: form.sourceOpportunityId || null } : {}),
      title,
      researchGoal: form.researchGoal.trim() || null,
      researchArea: form.researchArea.trim() || null,
      projectStage: form.projectStage,
      targetStartDate: form.targetStartDate || null,
      targetEndDate: form.targetEndDate || null,
      ...(mode === 'edit' ? { expectedVersion: project.version } : {}),
    });
  };
  return (
    <div className={`rgp-overlay${nested ? ' rgp-overlay-nested' : ''}`} role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !submitting) onClose(); }}>
      <section className="rgp-dialog" role="dialog" aria-modal="true" aria-labelledby="rgp-project-editor-title">
        <header className="rgp-dialog-head"><div><span className="rgp-eyebrow">{bn ? 'PROJECT WORKSPACE' : 'PROJECT WORKSPACE'}</span><h2 id="rgp-project-editor-title">{mode === 'create' ? textFor('createProject', language) : textFor('edit', language)}</h2><p>{bn ? 'প্রজেক্টের পরিচিতি ও গবেষণার লক্ষ্য নির্ধারণ করুন।' : 'Define the project identity, research goal and timeline.'}</p></div><button type="button" className="rgp-icon-button" onClick={onClose} disabled={submitting} aria-label={textFor('close', language)}>×</button></header>
        <form className="rgp-form" onSubmit={submit}>
          {mode === 'create' && <>
            <label className="rgp-field"><span>{textFor('affiliation', language)} *</span><select value={form.affiliationId} onChange={(event) => update('affiliationId', event.target.value)} disabled={affiliationsLoading || submitting} required><option value="">{textFor('selectAffiliation', language)}</option>{eligibleAffiliations.map((item) => <option value={item.id} key={item.id}>{item.institutionName || 'Daffodil International University'} · {item.affiliationType} · {item.departmentName || item.programName || 'Department not set'} · {item.verificationStatus}</option>)}</select>{!eligibleAffiliations.length && !affiliationsLoading && <small>{textFor('noAffOption', language)}</small>}</label>
            <div className="rgp-guidance"><ProjectGlyph name="lock" size={16}/><span>{textFor('pendingNote', language)}</span></div>
            <label className="rgp-field"><span>{textFor('sourceOpportunity', language)}</span><select value={form.sourceOpportunityId} onChange={(event) => {
              const selectedId = event.target.value;
              const selectedOpportunity = sourceOpportunities.find((item) => item.id === selectedId);
              setForm((current) => ({
                ...current,
                sourceOpportunityId: selectedId,
                ...(selectedOpportunity ? {
                  title: selectedOpportunity.title || current.title,
                  researchGoal: selectedOpportunity.summary || current.researchGoal,
                  researchArea: selectedOpportunity.researchArea || current.researchArea,
                  projectStage: selectedOpportunity.projectStage || current.projectStage,
                } : {}),
              }));
            }} disabled={submitting}><option value="">{textFor('noSourceOpportunity', language)}</option>{sourceOpportunities.filter((item) => !item.researchProjectId && item.creatorAffiliationId === form.affiliationId && ['OPEN', 'FILLED'].includes(item.status)).map((item) => <option value={item.id} key={item.id}>{item.title} · {item.status}</option>)}</select><small>{textFor('sourceOpportunityHint', language)}</small></label>
          </>}
          <label className="rgp-field"><span>{textFor('projectTitle', language)} *</span><input value={form.title} onChange={(event) => update('title', event.target.value)} minLength={5} maxLength={180} required placeholder={bn ? 'যেমন: বাংলা গবেষণাপত্র অনুসন্ধান' : 'e.g. Bangla research paper discovery'} autoFocus/><small>{textFor('projectTitleHint', language)}</small></label>
          <label className="rgp-field"><span>{textFor('researchGoal', language)}</span><textarea value={form.researchGoal} onChange={(event) => update('researchGoal', event.target.value)} maxLength={5000} rows={4} placeholder={bn ? 'কোন গবেষণা প্রশ্নের উত্তর খুঁজবেন?' : 'What research question will this project explore?'}/><small>{form.researchGoal.length}/5000</small></label>
          <div className="rgp-two-col">
            <label className="rgp-field"><span>{textFor('researchArea', language)}</span><input value={form.researchArea} onChange={(event) => update('researchArea', event.target.value)} minLength={form.researchArea ? 2 : undefined} maxLength={150} placeholder={bn ? 'যেমন: NLP, Computer Vision' : 'e.g. NLP, Computer Vision'}/></label>
            <label className="rgp-field"><span>{textFor('projectStage', language)} *</span><select value={form.projectStage} onChange={(event) => update('projectStage', event.target.value)} required>{PROJECT_STAGES.map((stage) => <option key={stage} value={stage}>{stageText(stage, language)}</option>)}</select></label>
          </div>
          <div className="rgp-two-col">
            <label className="rgp-field"><span>{textFor('startDate', language)}</span><input type="date" value={form.targetStartDate} onChange={(event) => update('targetStartDate', event.target.value)}/></label>
            <label className="rgp-field"><span>{textFor('endDate', language)}</span><input type="date" value={form.targetEndDate} min={form.targetStartDate || undefined} onChange={(event) => update('targetEndDate', event.target.value)}/></label>
          </div>
          {formError && <div className="rgp-alert rgp-alert-error" role="alert">{formError}</div>}
          <div className="rgp-dialog-actions"><button type="button" className="rgp-button rgp-button-quiet" onClick={onClose} disabled={submitting}>{textFor('cancel', language)}</button><button data-ico="check" type="submit" className="rgp-button rgp-button-primary" disabled={submitting || (mode === 'create' && (affiliationsLoading || !eligibleAffiliations.length))}>{submitting ? textFor('saving', language) : mode === 'create' ? textFor('createProject', language) : textFor('save', language)}</button></div>
        </form>
      </section>
    </div>
  );
}

function MilestoneEditorModal({ milestone, nextOrder, onClose, onSubmit, submitting, language }) {
  const bn = language === 'bn';
  const [form, setForm] = useState(() => ({
    title: milestone?.title || '', description: milestone?.description || '', dueDate: milestone?.dueDate || '',
    status: milestone?.status || 'PLANNED', displayOrder: milestone?.displayOrder ?? nextOrder,
  }));
  const [formError, setFormError] = useState('');
  const update = (key, value) => setForm((current) => ({ ...current, [key]: value }));
  const submit = async (event) => {
    event.preventDefault();
    const title = form.title.trim();
    if (title.length < 3 || title.length > 180) {
      setFormError(bn ? 'Milestone-এর নাম ৩–১৮০ অক্ষরের হতে হবে।' : 'Milestone title must contain between 3 and 180 characters.');
      return;
    }
    if (form.description.trim().length > 2000 || !Number.isInteger(Number(form.displayOrder)) || Number(form.displayOrder) < 0) {
      setFormError(bn ? 'বিবরণ অথবা display order যাচাই করুন।' : 'Check the description and display order.');
      return;
    }
    await onSubmit({
      title, description: form.description.trim() || null, dueDate: form.dueDate || null,
      ...(milestone ? { status: form.status, expectedVersion: milestone.version } : {}),
      displayOrder: Number(form.displayOrder),
    });
  };
  return (
    <div className="rgp-overlay rgp-overlay-nested" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !submitting) onClose(); }}>
      <section className="rgp-dialog rgp-dialog-compact" role="dialog" aria-modal="true" aria-labelledby="rgp-milestone-editor-title">
        <header className="rgp-dialog-head"><div><span className="rgp-eyebrow">{bn ? 'PROJECT MILESTONE' : 'PROJECT MILESTONE'}</span><h2 id="rgp-milestone-editor-title">{milestone ? textFor('editMilestone', language) : textFor('addMilestone', language)}</h2></div><button type="button" className="rgp-icon-button" onClick={onClose} disabled={submitting} aria-label={textFor('close', language)}>×</button></header>
        <form className="rgp-form" onSubmit={submit}>
          <label className="rgp-field"><span>{textFor('milestoneTitle', language)} *</span><input value={form.title} onChange={(event) => update('title', event.target.value)} minLength={3} maxLength={180} required autoFocus/></label>
          <label className="rgp-field"><span>{textFor('description', language)}</span><textarea value={form.description} onChange={(event) => update('description', event.target.value)} maxLength={2000} rows={3}/></label>
          <div className="rgp-two-col">
            <label className="rgp-field"><span>{textFor('dueDate', language)}</span><input type="date" value={form.dueDate} onChange={(event) => update('dueDate', event.target.value)}/></label>
            <label className="rgp-field"><span>{textFor('displayOrder', language)}</span><input type="number" min="0" step="1" value={form.displayOrder} onChange={(event) => update('displayOrder', event.target.value)}/></label>
          </div>
          {milestone && <label className="rgp-field"><span>{textFor('milestoneStatus', language)}</span><select value={form.status} onChange={(event) => update('status', event.target.value)}>{MILESTONE_STATUSES.map((status) => <option value={status} key={status}>{statusText(status, language)}</option>)}</select></label>}
          {formError && <div className="rgp-alert rgp-alert-error" role="alert">{formError}</div>}
          <div className="rgp-dialog-actions"><button type="button" className="rgp-button rgp-button-quiet" onClick={onClose} disabled={submitting}>{textFor('cancel', language)}</button><button data-ico="check" type="submit" className="rgp-button rgp-button-primary" disabled={submitting}>{submitting ? textFor('saving', language) : textFor('save', language)}</button></div>
        </form>
      </section>
    </div>
  );
}

function ProjectDetailsDialog({ project, loading, error, onClose, onRefresh, onEdit, onTransition, onAddMilestone, onEditMilestone, onPostOpportunity, onManageOpportunity, onOpenMessage, currentUsername, currentUserId, busy, language }) {
  const bn = language === 'bn';
  const locked = projectIsLocked(project?.status);
  const isOwner = Boolean(project?.ownerUserId && currentUserId && project.ownerUserId === currentUserId);
  const canRecruit = isOwner && (project?.status === 'DRAFT' || project?.status === 'ACTIVE');
  const recruitmentOpportunities = project?.recruitmentOpportunities || [];
  const activeRecruitment = recruitmentOpportunities.filter((item) => ['OPEN', 'PAUSED'].includes(item.status));
  const draftRecruitment = recruitmentOpportunities.filter((item) => item.status === 'DRAFT');
  const milestones = [...(project?.milestones || [])].sort((a, b) => a.displayOrder - b.displayOrder || String(a.createdAt).localeCompare(String(b.createdAt)));
  const completedMilestones = milestones.filter((milestone) => milestone.status === 'COMPLETED').length;
  const milestoneProgress = milestones.length ? Math.round((completedMilestones / milestones.length) * 100) : 0;
  const currentAffiliation = project ? [project.ownerAffiliationType, project.departmentName, project.programName, project.institutionName].filter(Boolean).join(' · ') : '';

  const jumpToWorkspaceSection = (key) => {
    const scroller = document.querySelector('.rgp-workspace-scroll');
    const target = document.getElementById(`rgp-workspace-${key}`);
    if (!scroller || !target) return;
    const top = target.getBoundingClientRect().top - scroller.getBoundingClientRect().top + scroller.scrollTop - 14;
    scroller.scrollTo({ top: Math.max(0, top), behavior: 'smooth' });
  };

  const workspaceSections = [
    { key: 'overview', en: 'Overview', bn: 'সারসংক্ষেপ', icon: 'folder' },
    { key: 'recruitment', en: 'Recruitment', bn: 'নিয়োগ', icon: 'megaphone' },
    { key: 'team', en: 'Team', bn: 'টিম', icon: 'users' },
    { key: 'responsibilities', en: 'Responsibilities', bn: 'দায়িত্ব', icon: 'list' },
    { key: 'tasks', en: 'Tasks', bn: 'টাস্ক', icon: 'check' },
    { key: 'contributions', en: 'Contributions', bn: 'অবদান', icon: 'spark' },
    { key: 'agreement', en: 'Agreement', bn: 'চুক্তি', icon: 'shield' },
    { key: 'milestones', en: 'Milestones', bn: 'মাইলস্টোন', icon: 'calendar' },
    { key: 'lifecycle', en: 'Lifecycle', bn: 'লাইফসাইকেল', icon: 'refresh' },
  ];

  return (
    <div className="rgp-overlay rgp-workspace-overlay" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !busy) onClose(); }}>
      <section className="rgp-details-dialog rgp-workspace-dialog" role="dialog" aria-modal="true" aria-labelledby="rgp-project-details-title">
        <header className="rgp-details-head rgp-workspace-topbar">
          <div className="rgp-workspace-brand">
            <div className="rgp-details-mark"><ProjectGlyph name="folder" size={22}/></div>
            <div className="rgp-workspace-brand-copy">
              <div className="rgp-workspace-breadcrumb"><span>{bn ? 'গবেষণা প্রজেক্ট' : 'Research projects'}</span><ProjectGlyph name="arrow" size={12}/><span>{bn ? 'ওয়ার্কস্পেস' : 'Workspace'}</span></div>
              <h1 id="rgp-project-details-title">{project?.title || (bn ? 'প্রজেক্ট লোড হচ্ছে' : 'Loading project')}</h1>
              {project && <div className="rgp-card-pills"><StatusPill value={project.status} language={language}/><span className="rgp-stage-pill">{stageText(project.projectStage, language)}</span>{project.sourceOpportunityTitle && <span className="rgp-workspace-origin"><ProjectGlyph name="link" size={12}/>{bn ? 'Opportunity-সংযুক্ত' : 'Opportunity-linked'}</span>}</div>}
            </div>
          </div>
          <div className="rgp-workspace-top-actions">
            <button type="button" className="rgp-button rgp-button-quiet" onClick={onRefresh} disabled={busy}><ProjectGlyph name="refresh" size={15}/>{textFor('refresh', language)}</button>
            <button type="button" className="rgp-button rgp-button-primary" onClick={onEdit} disabled={!isOwner || locked || busy} title={!isOwner ? (bn ? 'শুধু Project owner edit করতে পারবেন।' : 'Only the project owner can edit project details.') : undefined}><ProjectGlyph name="edit" size={15}/>{textFor('edit', language)}</button>
            <button type="button" className="rgp-icon-button rgp-workspace-close" onClick={onClose} disabled={busy} aria-label={textFor('close', language)}>×</button>
          </div>
        </header>

        {loading && <div className="rgp-detail-loading rgp-workspace-loading"><span className="rgp-spinner"/>{textFor('loading', language)}</div>}
        {error && <div className="rgp-alert rgp-alert-error rgp-detail-error rgp-workspace-error">{error}<button data-ico="refresh" type="button" onClick={onRefresh}>{textFor('retry', language)}</button></div>}

        {!loading && project && <div className="rgp-details-body rgp-workspace-scroll">
          <section className="rgp-workspace-welcome">
            <div className="rgp-workspace-welcome-copy">
              <span className="rgp-eyebrow">{bn ? 'RESEARCH WORKSPACE' : 'RESEARCH WORKSPACE'}</span>
              <h2>{bn ? 'গবেষণা এগিয়ে নেওয়ার জায়গা' : 'Your research, in motion.'}</h2>
              <p>{project.researchGoal || textFor('noGoal', language)}</p>
            </div>
            <div className="rgp-workspace-welcome-side">
              <span className="rgp-workspace-avatar"><ProjectGlyph name="layers" size={20}/></span>
              <div><small>{bn ? 'প্রজেক্ট মালিকের affiliation' : 'Owner affiliation'}</small><b>{currentAffiliation || 'DIU'}</b></div>
              <div><small>{textFor('dates', language)}</small><b>{formatDate(project.targetStartDate, language)} – {formatDate(project.targetEndDate, language)}</b></div>
            </div>
          </section>

          <div className="rgp-workspace-metrics" aria-label={bn ? 'প্রজেক্টের সারসংক্ষেপ' : 'Project summary'}>
            <article className="rgp-workspace-metric rgp-metric-milestones">
              <div className="rgp-workspace-metric-head"><span className="rgp-workspace-metric-icon"><ProjectGlyph name="check" size={17}/></span><small>{textFor('milestones', language)}</small></div>
              <div className="rgp-workspace-metric-value"><strong>{completedMilestones}<span>/{milestones.length}</span></strong><em>{milestoneProgress}%</em></div>
              <div className="rgp-workspace-progress"><span style={{ width: `${milestoneProgress}%` }}/></div>
              <p>{bn ? 'মাইলস্টোন সম্পন্ন' : 'milestones completed'}</p>
            </article>
            <article className="rgp-workspace-metric rgp-metric-recruitment">
              <div className="rgp-workspace-metric-head"><span className="rgp-workspace-metric-icon"><ProjectGlyph name="users" size={17}/></span><small>{textFor('recruitment', language)}</small></div>
              <div className="rgp-workspace-metric-value"><strong>{activeRecruitment.length}<span>/{recruitmentOpportunities.length}</span></strong></div>
              <p>{bn ? 'চলমান / মোট campaign' : 'active / total campaigns'}</p>
            </article>
            <article className="rgp-workspace-metric rgp-metric-stage">
              <div className="rgp-workspace-metric-head"><span className="rgp-workspace-metric-icon"><ProjectGlyph name="spark" size={17}/></span><small>{textFor('stage', language)}</small></div>
              <div className="rgp-workspace-stage-value">{stageText(project.projectStage, language)}</div>
              <p>{bn ? 'গবেষণার বর্তমান ধাপ' : 'current research phase'}</p>
            </article>
            <article className="rgp-workspace-metric rgp-metric-version">
              <div className="rgp-workspace-metric-head"><span className="rgp-workspace-metric-icon"><ProjectGlyph name="refresh" size={17}/></span><small>{bn ? 'সর্বশেষ activity' : 'Latest activity'}</small></div>
              <div className="rgp-workspace-metric-value"><strong>v{project.version}</strong></div>
              <p>{formatDateTime(project.updatedAt, language)}</p>
            </article>
          </div>

          <nav className="rgp-workspace-nav" aria-label={bn ? 'Workspace section' : 'Workspace sections'}>
            {workspaceSections.map((section) => <button type="button" key={section.key} onClick={() => jumpToWorkspaceSection(section.key)}><ProjectGlyph name={section.icon} size={14}/><span>{bn ? section.bn : section.en}</span></button>)}
          </nav>

          <div className="rgp-workspace-grid">
            <main className="rgp-workspace-main">
              <section id="rgp-workspace-overview" className="rgp-detail-section rgp-workspace-module">
                <div className="rgp-section-title"><div><h3>{textFor('details', language)}</h3><small>{bn ? 'প্রজেক্টের পরিচিতি ও গবেষণার প্রেক্ষাপট' : 'Project identity and research context'}</small></div><span>v{project.version}</span></div>
                <div className="rgp-detail-grid"><div><small>{textFor('area', language)}</small><b>{project.researchArea || textFor('noArea', language)}</b></div><div><small>{textFor('stage', language)}</small><b>{stageText(project.projectStage, language)}</b></div><div><small>{textFor('dates', language)}</small><b>{formatDate(project.targetStartDate, language)} – {formatDate(project.targetEndDate, language)}</b></div><div><small>{textFor('affiliation', language)}</small><b>{currentAffiliation || 'DIU'}</b></div><div><small>{textFor('created', language)}</small><b>{formatDateTime(project.createdAt, language)}</b></div><div><small>{textFor('updated', language)}</small><b>{formatDateTime(project.updatedAt, language)}</b></div></div>
                {project.researchGoal ? <div className="rgp-goal-block"><small>{textFor('goal', language)}</small><p>{project.researchGoal}</p></div> : <p className="rgp-muted-line">{textFor('noGoal', language)}</p>}
                {project.sourceOpportunityTitle && <div className="rgp-source-note"><ProjectGlyph name="link" size={14}/><div><small>{textFor('source', language)}</small><b>{project.sourceOpportunityTitle}</b></div></div>}
              </section>

              <div id="rgp-workspace-responsibilities" className="rgp-workspace-module"><ProjectResponsibilitiesPanel projectId={project.id} projectStatus={project.status} currentUserId={currentUserId} language={language}/></div>
              <div id="rgp-workspace-tasks" className="rgp-workspace-module"><ProjectTasksPanel projectId={project.id} projectStatus={project.status} currentUserId={currentUserId} language={language}/></div>
              <div id="rgp-workspace-contributions" className="rgp-workspace-module"><ProjectContributionsPanel projectId={project.id} currentUserId={currentUserId} language={language}/></div>
              <div id="rgp-workspace-agreement" className="rgp-workspace-module"><ProjectWorkingAgreementPanel projectId={project.id} currentUserId={currentUserId} language={language}/></div>

              <section id="rgp-workspace-milestones" className="rgp-detail-section rgp-milestones-section rgp-workspace-module">
                <div className="rgp-section-title"><div><h3>{textFor('milestones', language)}</h3><small>{milestones.length} {bn ? 'টি milestone' : milestones.length === 1 ? 'milestone' : 'milestones'} · {completedMilestones} {bn ? 'সম্পন্ন' : 'completed'}</small></div>{isOwner && <button type="button" className="rgp-button rgp-button-primary rgp-button-small" onClick={onAddMilestone} disabled={locked || busy}><ProjectGlyph name="plus" size={14}/>{textFor('addMilestone', language)}</button>}</div>
                {milestones.length ? <div className="rgp-milestone-list">{milestones.map((milestone) => <article className="rgp-milestone-item" key={milestone.id}><div className="rgp-milestone-order">{String(milestone.displayOrder + 1).padStart(2, '0')}</div><div className="rgp-milestone-copy"><div className="rgp-milestone-title"><b>{milestone.title}</b><StatusPill value={milestone.status} language={language}/></div>{milestone.description && <p>{milestone.description}</p>}<small><ProjectGlyph name="calendar" size={13}/>{formatDate(milestone.dueDate, language)}{milestone.completedAt ? ` · ${bn ? 'সম্পন্ন' : 'Completed'} ${formatDateTime(milestone.completedAt, language)}` : ''}</small></div>{isOwner && <button type="button" className="rgp-icon-button" onClick={() => onEditMilestone(milestone)} disabled={locked || busy} aria-label={textFor('editMilestone', language)}><ProjectGlyph name="edit" size={15}/></button>}</article>)}</div> : <div className="rgp-inline-empty"><div className="rgp-empty-symbol"><ProjectGlyph name="calendar" size={21}/></div><b>{textFor('noMilestones', language)}</b><p>{textFor('noMilestonesText', language)}</p>{isOwner && !locked && <button type="button" className="rgp-text-button" onClick={onAddMilestone}>{textFor('addMilestone', language)} <ProjectGlyph name="arrow" size={14}/></button>}</div>}
              </section>
            </main>

            <aside className="rgp-workspace-rail">
              <section id="rgp-workspace-recruitment" className="rgp-detail-section rgp-workspace-module rgp-workspace-rail-card rgp-recruitment-section">
                <div className="rgp-section-title"><div><h3>{textFor('recruitment', language)}</h3><small>{textFor('recruitmentText', language)}</small></div><span className="rgp-recruitment-count">{recruitmentOpportunities.length}</span></div>
                {recruitmentOpportunities.length > 0 ? <div className="rgp-recruitment-list">{recruitmentOpportunities.map((campaign) => <article className="rgp-recruitment-item" key={campaign.id}><div className="rgp-recruitment-mark"><ProjectGlyph name="megaphone" size={17}/></div><div className="rgp-recruitment-copy"><b>{campaign.title}</b><small>{statusText(campaign.status, language)} · {campaign.publishedAt ? formatDateTime(campaign.publishedAt, language) : (bn ? 'এখনো প্রকাশ হয়নি' : 'Not published yet')}</small></div><button type="button" className="rgp-button rgp-button-quiet rgp-button-small" onClick={() => onManageOpportunity?.({ ...campaign, researchProjectId: project.id, researchProjectTitle: project.title, ownerAffiliationId: project.ownerAffiliationId })} disabled={!isOwner || busy}>{campaign.status === 'DRAFT' ? textFor('continueDraft', language) : textFor('manageRecruitment', language)} <ProjectGlyph name="arrow" size={13}/></button></article>)}</div> : <p className="rgp-muted-line">{textFor('noCampaign', language)}</p>}
                {activeRecruitment.length > 0 && <div className="rgp-recruitment-active-note"><ProjectGlyph name="users" size={15}/>{textFor('activeCampaign', language)}</div>}
                {canRecruit && activeRecruitment.length === 0 && draftRecruitment.length === 0 && <button type="button" className="rgp-recruitment-cta" onClick={() => onPostOpportunity?.(project)} disabled={busy}><span className="rgp-recruitment-cta-icon"><ProjectGlyph name="users" size={20}/></span><span><b>{textFor('findCollaborators', language)}</b><small>{textFor('postOpportunity', language)}</small></span><span className="rgp-recruitment-cta-arrow"><ProjectGlyph name="arrow" size={16}/></span></button>}
                {!canRecruit && <p className="rgp-muted-line">{textFor('terminalRecruitment', language)}</p>}
                <div className="rgp-recruitment-private-note"><ProjectGlyph name="lock" size={14}/>{textFor('projectPrivateRecruitment', language)}</div>
              </section>

              <div id="rgp-workspace-team" className="rgp-workspace-module rgp-workspace-rail-card"><ProjectTeamPanel projectId={project.id} currentUsername={currentUsername} currentUserId={currentUserId} projectStatus={project.status} onOpenMessage={onOpenMessage} language={language}/></div>

              <section id="rgp-workspace-lifecycle" className="rgp-detail-section rgp-workspace-module rgp-workspace-rail-card">
                <div className="rgp-section-title"><div><h3>{textFor('lifecycle', language)}</h3><small>{bn ? 'প্রজেক্টের বর্তমান workflow state' : 'Current workflow state'}</small></div><StatusPill value={project.status} language={language}/></div>
                {isOwner ? (NEXT_STATUSES[project.status]?.length ? <div className="rgp-transition-row">{NEXT_STATUSES[project.status].map((nextStatus) => <button type="button" key={nextStatus} className={`rgp-transition-button rgp-transition-${nextStatus.toLowerCase().replaceAll('_', '-')}`} onClick={() => onTransition(nextStatus)} disabled={busy}>{textFor('transition', language)} <b>{statusText(nextStatus, language)}</b></button>)}</div> : <p className="rgp-muted-line">{bn ? 'এই lifecycle state থেকে আর কোনো status transition নেই।' : 'This project is in a terminal lifecycle state. No further status transitions are available.'}</p>) : <p className="rgp-muted-line">{bn ? 'Project lifecycle পরিবর্তন করতে owner-এর অনুমতি প্রয়োজন।' : 'Only the project owner can change the project lifecycle.'}</p>}
                {!isOwner && <p className="rgp-phase8-readonly-note">{bn ? 'আপনি এই project-এর active team member। Project-এর মূল details ও lifecycle owner পরিচালনা করেন।' : 'You are an active team member. The project owner manages core project details and lifecycle.'}</p>}
              </section>
            </aside>
          </div>
          <div className="rgp-private-note rgp-workspace-privacy"><ProjectGlyph name="lock" size={15}/>{textFor('privateNote', language)}</div>
        </div>}
      </section>
    </div>
  );
}

export default function ResearchProjectsPage({ affiliations = [], accountRoles = [], currentUsername = '', currentUserId = '', affiliationsLoading = false, onRefreshAffiliations, onNavigate, onPostOpportunity, onManageOpportunity, onOpenMessage, language = 'en' }) {
  const bn = language === 'bn';
  const [projects, setProjects] = useState([]);
  const [sharedProjects, setSharedProjects] = useState([]);
  const [sharedPage, setSharedPage] = useState(0);
  const [sharedTotalPages, setSharedTotalPages] = useState(0);
  const [sharedTotalElements, setSharedTotalElements] = useState(0);
  const [sharedLoading, setSharedLoading] = useState(true);
  const [sharedError, setSharedError] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [searchDraft, setSearchDraft] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refreshKey, setRefreshKey] = useState(0);
  const [editor, setEditor] = useState(null);
  const [milestoneEditor, setMilestoneEditor] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [notice, setNotice] = useState('');
  const [sourceOpportunities, setSourceOpportunities] = useState([]);
  const [sourceOpportunitiesLoading, setSourceOpportunitiesLoading] = useState(false);
  const [detailId, setDetailId] = useState('');
  const [detail, setDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');
  const [busyAction, setBusyAction] = useState(false);
  const eligibleAffiliations = useMemo(() => affiliations.filter((item) => {
    const type = String(item.affiliationType || '').toUpperCase();
    const roleEligible = !accountRoles.length || accountRoles.includes(type);
    return item.current && String(item.institutionCode || '').toUpperCase() === 'DIU' && roleEligible;
  }), [affiliations, accountRoles]);

  const loadProjects = useCallback(async (targetPage = 0, silent = false) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const result = await api.getMyResearchProjects({ status: statusFilter || undefined, query: searchQuery || undefined, page: targetPage, size: 12 });
      setProjects(Array.isArray(result?.content) ? result.content : []);
      setPage(Number.isInteger(result?.page) ? result.page : targetPage);
      setTotalPages(Number(result?.totalPages || 0));
      setTotalElements(Number(result?.totalElements || 0));
    } catch (requestError) {
      setError(requestError?.message || (bn ? 'প্রজেক্ট লোড করা যায়নি।' : 'Could not load your projects.'));
    } finally {
      if (!silent) setLoading(false);
    }
  }, [statusFilter, searchQuery, bn]);

  const loadSharedProjects = useCallback(async (targetPage = 0, silent = false) => {
    if (!silent) setSharedLoading(true);
    setSharedError('');
    try {
      const result = await api.getSharedResearchProjects({ status: statusFilter || undefined, query: searchQuery || undefined, page: targetPage, size: 12 });
      setSharedProjects(Array.isArray(result?.content) ? result.content : []);
      setSharedPage(Number.isInteger(result?.page) ? result.page : targetPage);
      setSharedTotalPages(Number(result?.totalPages || 0));
      setSharedTotalElements(Number(result?.totalElements || 0));
    } catch (requestError) {
      setSharedError(requestError?.message || (bn ? 'আপনার সঙ্গে share করা project লোড করা যায়নি।' : 'Shared projects could not be loaded.'));
      setSharedProjects([]);
      setSharedTotalElements(0);
      setSharedTotalPages(0);
    } finally {
      if (!silent) setSharedLoading(false);
    }
  }, [statusFilter, searchQuery, bn]);

  useEffect(() => {
    let active = true;
    const run = async () => {
      setLoading(true);
      setError('');
      try {
        const result = await api.getMyResearchProjects({ status: statusFilter || undefined, query: searchQuery || undefined, page, size: 12 });
        if (!active) return;
        setProjects(Array.isArray(result?.content) ? result.content : []);
        setPage(Number.isInteger(result?.page) ? result.page : page);
        setTotalPages(Number(result?.totalPages || 0));
        setTotalElements(Number(result?.totalElements || 0));
      } catch (requestError) {
        if (active) setError(requestError?.message || (bn ? 'প্রজেক্ট লোড করা যায়নি।' : 'Could not load your projects.'));
      } finally {
        if (active) setLoading(false);
      }
    };
    run();
    return () => { active = false; };
  }, [statusFilter, searchQuery, page, refreshKey, bn]);

  useEffect(() => {
    let active = true;
    setSharedLoading(true);
    setSharedError('');
    api.getSharedResearchProjects({ status: statusFilter || undefined, query: searchQuery || undefined, page: sharedPage, size: 12 })
      .then((result) => {
        if (!active) return;
        setSharedProjects(Array.isArray(result?.content) ? result.content : []);
        setSharedPage(Number.isInteger(result?.page) ? result.page : sharedPage);
        setSharedTotalPages(Number(result?.totalPages || 0));
        setSharedTotalElements(Number(result?.totalElements || 0));
      })
      .catch((requestError) => {
        if (!active) return;
        setSharedError(requestError?.message || (bn ? 'আপনার সঙ্গে share করা project লোড করা যায়নি।' : 'Shared projects could not be loaded.'));
        setSharedProjects([]);
        setSharedTotalElements(0);
        setSharedTotalPages(0);
      })
      .finally(() => { if (active) setSharedLoading(false); });
    return () => { active = false; };
  }, [statusFilter, searchQuery, sharedPage, refreshKey, bn]);

  useEffect(() => {
    let active = true;
    setSourceOpportunitiesLoading(true);
    api.getMyOpportunities({ page: 0, size: 100 })
      .then((result) => {
        if (active) setSourceOpportunities(Array.isArray(result?.content) ? result.content : []);
      })
      .catch(() => {
        if (active) setSourceOpportunities([]);
      })
      .finally(() => {
        if (active) setSourceOpportunitiesLoading(false);
      });
    return () => { active = false; };
  }, [refreshKey]);

  useEffect(() => {
    if (!notice) return undefined;
    const timer = window.setTimeout(() => setNotice(''), 3600);
    return () => window.clearTimeout(timer);
  }, [notice]);

  useEffect(() => {
    const hasOverlay = Boolean(editor || milestoneEditor || detailId);
    if (!hasOverlay) return undefined;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const handleKeyDown = (event) => {
      if (event.key !== 'Escape' || submitting || busyAction) return;
      if (milestoneEditor) setMilestoneEditor(null);
      else if (editor) setEditor(null);
      else if (detailId) { setDetailId(''); setDetail(null); }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.body.style.overflow = previousOverflow;
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [editor, milestoneEditor, detailId, submitting, busyAction]);

  const loadDetails = useCallback(async (projectId, showSpinner = true) => {
    if (showSpinner) setDetailLoading(true);
    setDetailError('');
    try {
      const result = await api.getMyResearchProject(projectId);
      setDetail(result);
      return result;
    } catch (requestError) {
      setDetailError(requestError?.message || (bn ? 'প্রজেক্টের বিস্তারিত লোড করা যায়নি।' : 'Could not load project details.'));
      return null;
    } finally {
      if (showSpinner) setDetailLoading(false);
    }
  }, [bn]);

  const openDetails = async (project) => {
    setDetailId(project.id);
    setDetail(null);
    setDetailError('');
    await loadDetails(project.id);
  };
  const closeDetails = () => { if (!busyAction) { setDetailId(''); setDetail(null); setMilestoneEditor(null); } };
  const refreshList = () => setRefreshKey((value) => value + 1);

  const submitProject = async (values) => {
    setSubmitting(true);
    try {
      const result = editor?.mode === 'edit'
        ? await api.updateResearchProject(editor.project.id, values)
        : await api.createResearchProject(values);
      setEditor(null);
      if (editor?.mode === 'create') {
        setStatusFilter('');
        setSearchDraft('');
        setSearchQuery('');
        setPage(0);
        setSharedPage(0);
      }
      setNotice(textFor(editor?.mode === 'edit' ? 'projectUpdated' : 'projectCreated', language));
      refreshList();
      if (editor?.mode === 'create' && result?.id) {
        setDetailId(result.id);
        setDetail(result);
      } else if (editor?.mode === 'edit' && result) {
        setDetail(result);
      }
    } catch (requestError) {
      if (requestError?.status === 409 && editor?.mode === 'edit') {
        await loadDetails(editor.project.id);
        setEditor(null);
        setNotice(textFor('retryConflict', language));
      } else {
        setNotice(requestError?.message || textFor('errorTitle', language));
      }
    } finally {
      setSubmitting(false);
    }
  };

  const submitMilestone = async (values) => {
    if (!detail?.id || !milestoneEditor) return;
    setSubmitting(true);
    try {
      if (milestoneEditor.mode === 'edit') {
        await api.updateResearchProjectMilestone(detail.id, milestoneEditor.milestone.id, values);
        setNotice(textFor('milestoneUpdated', language));
      } else {
        await api.createResearchProjectMilestone(detail.id, values);
        setNotice(textFor('milestoneCreated', language));
      }
      setMilestoneEditor(null);
      await loadDetails(detail.id, false);
      refreshList();
    } catch (requestError) {
      if (requestError?.status === 409) {
        await loadDetails(detail.id, false);
        setMilestoneEditor(null);
        setNotice(textFor('retryConflict', language));
      } else setNotice(requestError?.message || textFor('errorTitle', language));
    } finally {
      setSubmitting(false);
    }
  };

  const changeStatus = async (nextStatus) => {
    if (!detail || busyAction) return;
    const accepted = window.confirm(`${textFor('confirmTransition', language)} ${statusText(nextStatus, language)}?`);
    if (!accepted) return;
    setBusyAction(true);
    try {
      const updated = await api.updateResearchProjectStatus(detail.id, { status: nextStatus, expectedVersion: detail.version });
      setDetail(updated);
      setNotice(textFor('statusUpdated', language));
      refreshList();
    } catch (requestError) {
      if (requestError?.status === 409) {
        await loadDetails(detail.id, false);
        setMilestoneEditor(null);
        setNotice(textFor('retryConflict', language));
      } else setNotice(requestError?.message || textFor('errorTitle', language));
    } finally {
      setBusyAction(false);
    }
  };

  const applySearch = (event) => { event.preventDefault(); setPage(0); setSharedPage(0); setSearchQuery(searchDraft.trim()); };
  const clearFilters = () => { setSearchDraft(''); setSearchQuery(''); setStatusFilter(''); setPage(0); setSharedPage(0); };
  const pageCount = Math.max(totalPages, 1);

  return (
    <div className="rgp-page">
      <header className="rgp-page-header"><div><span className="rgp-eyebrow">{textFor('eyebrow', language)}</span><h1>{textFor('title', language)}</h1><p>{textFor('subtitle', language)}</p></div><div className="rgp-header-actions"><button type="button" className="rgp-button rgp-button-quiet" onClick={() => { setRefreshKey((value) => value + 1); onRefreshAffiliations?.(); }} disabled={loading}><ProjectGlyph name="refresh" size={15}/>{textFor('refresh', language)}</button><button type="button" className="rgp-button rgp-button-primary" onClick={() => setEditor({ mode: 'create' })} disabled={affiliationsLoading || !eligibleAffiliations.length}><ProjectGlyph name="plus" size={16}/>{textFor('create', language)}</button></div></header>
      <section className="rgp-workspace-banner"><div className="rgp-banner-icon"><ProjectGlyph name="folder" size={21}/></div><div><b>{bn ? 'Your research workspace' : 'Your research workspace'}</b><p>{bn ? 'আপনার নিজের project এবং team membership-এর মাধ্যমে আপনার সঙ্গে share করা project এখানে থাকবে।' : 'Access projects you own and projects shared with you through active team membership.'}</p></div><span className="rgp-banner-count">{totalElements + sharedTotalElements}</span></section>
      <ProjectInvitationsInbox language={language} onMembershipChange={refreshList}/>
      {notice && <div className="rgp-toast" role="status">{notice}</div>}
      <form className="rgp-toolbar" onSubmit={applySearch}>
        <label className="rgp-search"><ProjectGlyph name="search" size={17}/><input value={searchDraft} onChange={(event) => setSearchDraft(event.target.value)} maxLength={180} placeholder={textFor('search', language)} aria-label={textFor('search', language)}/></label>
        <select className="rgp-status-filter" value={statusFilter} onChange={(event) => { setStatusFilter(event.target.value); setPage(0); setSharedPage(0); }} aria-label={textFor('status', language)}><option value="">{textFor('allStatuses', language)}</option>{PROJECT_STATUSES.map((status) => <option value={status} key={status}>{statusText(status, language)}</option>)}</select>
        <button data-ico="search" type="submit" className="rgp-button rgp-button-secondary">{textFor('searchButton', language)}</button>
        {(searchDraft || searchQuery || statusFilter) && <button data-ico="x" type="button" className="rgp-clear-button" onClick={clearFilters}>{textFor('clear', language)}</button>}
      </form>
      <div className="rgp-results-line"><b>{totalElements} {textFor('results', language)}</b><span>{loading ? textFor('loading', language) : `${textFor('page', language)} ${page + 1} ${textFor('of', language)} ${pageCount}`}</span></div>
      {error && <div className="rgp-alert rgp-alert-error" role="alert"><span>{error}</span><button data-ico="refresh" type="button" onClick={() => loadProjects(page)}>{textFor('retry', language)}</button></div>}
      {!loading && !error && !eligibleAffiliations.length && projects.length > 0 && <section className="rgp-affiliation-callout"><div className="rgp-empty-symbol"><ProjectGlyph name="lock" size={22}/></div><div><h3>{textFor('noAffTitle', language)}</h3><p>{textFor('noAffText', language)}</p><button type="button" className="rgp-text-button" onClick={() => onNavigate?.('profile')}>{textFor('openProfile', language)} <ProjectGlyph name="arrow" size={14}/></button></div></section>}
      {loading ? <div className="rgp-project-grid" aria-busy="true" aria-label={textFor('loading', language)}>{Array.from({ length: 6 }, (_, index) => <div className="rgp-project-skeleton" key={index}><i/><i/><i/><i/></div>)}</div> : !error && projects.length > 0 ? <div className="rgp-project-grid">{projects.map((project) => <article className="rgp-project-card" key={project.id}>
        <div className="rgp-project-card-top"><div className="rgp-project-icon"><ProjectGlyph name="folder" size={20}/></div><StatusPill value={project.status} language={language}/></div>
        <div className="rgp-project-meta"><span>{stageText(project.projectStage, language)}</span>{project.researchArea && <><i/> <span>{project.researchArea}</span></>}</div>
        <h2>{project.title}</h2>
        <p className="rgp-project-goal">{project.researchArea || textFor('noArea', language)}</p>
        <div className="rgp-project-card-dates"><span><ProjectGlyph name="calendar" size={14}/>{formatDate(project.targetStartDate, language)}</span><span>→</span><span>{formatDate(project.targetEndDate, language)}</span></div>
        <div className="rgp-project-card-foot"><span>v{project.version} · {formatDateTime(project.updatedAt, language)}</span><button type="button" onClick={() => openDetails(project)}>{textFor('open', language)} <ProjectGlyph name="arrow" size={14}/></button></div>
      </article>)}</div> : !error && <div className="rgp-empty-state"><div className="rgp-empty-symbol"><ProjectGlyph name={searchQuery || statusFilter ? 'search' : 'folder'} size={24}/></div><h2>{searchQuery || statusFilter ? textFor('noMatch', language) : textFor('emptyTitle', language)}</h2><p>{searchQuery || statusFilter ? textFor('noMatchText', language) : textFor('emptyText', language)}</p>{eligibleAffiliations.length ? <button type="button" className="rgp-button rgp-button-primary" onClick={() => searchQuery || statusFilter ? clearFilters() : setEditor({ mode: 'create' })}>{searchQuery || statusFilter ? textFor('clear', language) : textFor('createFirst', language)}</button> : <button type="button" className="rgp-button rgp-button-secondary" onClick={() => onNavigate?.('profile')}>{textFor('openProfile', language)}</button>}</div>}
      {totalPages > 1 && <nav className="rgp-pagination" aria-label="Owned project pages"><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setPage((current) => Math.max(0, current - 1))} data-arrow="left" disabled={page <= 0 || loading}>{textFor('previous', language)}</button><span>{textFor('page', language)} <b>{page + 1}</b> {textFor('of', language)} <b>{totalPages}</b></span><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setPage((current) => Math.min(totalPages - 1, current + 1))} data-arrow="right" disabled={page + 1 >= totalPages || loading}>{textFor('next', language)}</button></nav>}

      <section className="rgp-shared-projects">
        <div className="rgp-shared-projects-head"><div><span className="rgp-eyebrow">TEAM MEMBERSHIP</span><h2>{bn ? 'আপনার সঙ্গে share করা project' : 'Shared with you'}</h2><p>{bn ? 'Accepted collaborator হলে project এখানে দেখা যাবে। Owner publish না করা পর্যন্ত limited preview থাকবে।' : 'Accepted collaborators appear here. Projects waiting for owner publication show a limited preview until the workspace opens.'}</p></div><span className="rgp-recruitment-count">{sharedTotalElements}</span></div>
        {sharedError && <div className="rgp-alert rgp-alert-error" role="alert">{sharedError}<button type="button" onClick={() => loadSharedProjects(sharedPage)}>{bn ? 'আবার চেষ্টা' : 'Retry'}</button></div>}
        {sharedLoading ? <Skeleton variant="list" rows={2} label={bn ? 'Shared project লোড হচ্ছে…' : 'Loading shared projects…'}/> : sharedProjects.length ? <div className="rgp-project-grid">{sharedProjects.map((project) => {
          const waitingForPublish = project.membershipStatus === 'WAITING_FOR_PUBLISH';
          return <article className={`rgp-project-card rgp-shared-project-card${waitingForPublish ? ' rgp-project-awaiting-publish' : ''}`} key={project.id}>
          <div className="rgp-project-card-top"><div className="rgp-project-icon"><ProjectGlyph name="users" size={20}/></div><StatusPill value={project.status} language={language}/></div>
          <div className="rgp-project-meta"><span>{bn ? 'Shared team project' : 'Shared team project'}</span>{waitingForPublish && <span className="rgp-preview-tag">{bn ? 'PUBLISH অপেক্ষায়' : 'WAITING FOR PUBLISH'}</span>}{project.researchArea && <><i/> <span>{project.researchArea}</span></>}</div>
          <h2>{project.title}</h2>
          <p className="rgp-project-goal">{waitingForPublish ? (bn ? 'আপনার যোগদানের অনুরোধ গ্রহণ করা হয়েছে। Owner Project publish করলে full workspace খুলবে।' : 'Your acceptance is recorded. The full workspace will open when the owner publishes the Project.') : (project.researchArea || textFor('noArea', language))}</p>
          <div className="rgp-project-card-dates"><span><ProjectGlyph name="calendar" size={14}/>{formatDate(project.targetStartDate, language)}</span><span>→</span><span>{formatDate(project.targetEndDate, language)}</span></div>
          <div className="rgp-project-card-foot"><span>v{project.version} · {formatDateTime(project.updatedAt, language)}</span><button type="button" disabled={waitingForPublish} onClick={() => openDetails(project)}>{waitingForPublish ? (bn ? 'Publish হলে খুলবে' : 'Opens after publish') : textFor('open', language)} {!waitingForPublish && <ProjectGlyph name="arrow" size={14}/>}</button></div>
        </article>;
        })}</div> : <p className="rgp-phase8-muted rgp-shared-empty">{bn ? 'Invitation বা recruitment acceptance-এর পর accepted project এখানে দেখা যাবে।' : 'Accepted project invitations and recruitment decisions will appear here.'}</p>}
        {sharedTotalPages > 1 && <nav className="rgp-pagination" aria-label="Shared project pages"><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setSharedPage((current) => Math.max(0, current - 1))} data-arrow="left" disabled={sharedPage <= 0 || sharedLoading}>{textFor('previous', language)}</button><span>{textFor('page', language)} <b>{sharedPage + 1}</b> {textFor('of', language)} <b>{sharedTotalPages}</b></span><button type="button" className="rgp-button rgp-button-quiet" onClick={() => setSharedPage((current) => Math.min(sharedTotalPages - 1, current + 1))} data-arrow="right" disabled={sharedPage + 1 >= sharedTotalPages || sharedLoading}>{textFor('next', language)}</button></nav>}
      </section>
      <div className="rgp-roadmap-note"><ProjectGlyph name="lock" size={15}/>{textFor('privateNote', language)}</div>

      {editor && <ProjectEditorModal mode={editor.mode} project={editor.project} affiliations={affiliations} accountRoles={accountRoles} affiliationsLoading={affiliationsLoading || sourceOpportunitiesLoading} sourceOpportunities={sourceOpportunities} onClose={() => !submitting && setEditor(null)} onSubmit={submitProject} submitting={submitting} language={language} nested={Boolean(detailId)}/>}
      {detailId && <ProjectDetailsDialog project={detail} loading={detailLoading} error={detailError} onClose={closeDetails} onRefresh={() => loadDetails(detailId)} onEdit={() => { if (detail && detail.ownerUserId === currentUserId && !projectIsLocked(detail.status)) setEditor({ mode: 'edit', project: detail }); }} onTransition={changeStatus} onAddMilestone={() => { if (detail?.ownerUserId === currentUserId) setMilestoneEditor({ mode: 'create' }); }} onEditMilestone={(milestone) => { if (detail?.ownerUserId === currentUserId) setMilestoneEditor({ mode: 'edit', milestone }); }} onPostOpportunity={onPostOpportunity} onManageOpportunity={onManageOpportunity} onOpenMessage={onOpenMessage} currentUsername={currentUsername} currentUserId={currentUserId} busy={busyAction || submitting} language={language}/>}
      {milestoneEditor && <MilestoneEditorModal milestone={milestoneEditor.milestone} nextOrder={(detail?.milestones || []).reduce((max, item) => Math.max(max, item.displayOrder), -1) + 1} onClose={() => !submitting && setMilestoneEditor(null)} onSubmit={submitMilestone} submitting={submitting} language={language}/>}
    </div>
  );
}
