import React, { useEffect, useMemo, useState } from 'react';
import { researchGateApi as api } from './api.js';
import { AnimatedNumber } from './AnimatedMetric.jsx';
import './collaboration-audit.css';

const isBn = (language) => language === 'bn';
function FeatureIcon({ name = 'search', size = 16 }) {
  const shapes = {
    search: <><circle cx="10.8" cy="10.8" r="6.8"/><path d="m16 16 4 4"/></>,
    layers: <><path d="m12 3 9 5-9 5-9-5 9-5Z"/><path d="m3 12 9 5 9-5M3 16l9 5 9-5"/></>,
    target: <><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/></>,
    bookmark: <path d="M6 4.75A1.75 1.75 0 0 1 7.75 3h8.5A1.75 1.75 0 0 1 18 4.75V21l-6-3.5L6 21V4.75Z"/>,
    x: <path d="m6 6 12 12M18 6 6 18"/>,
    'chevron-down': <path d="m6 9 6 6 6-6"/>,
  };
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{shapes[name] || shapes.search}</svg>;
}
const dateTime = (value, language = 'en') => {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(language === 'bn' ? 'bn-BD' : 'en-GB', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
};
const formatBytes = (bytes) => {
  if (!Number.isFinite(Number(bytes))) return '—';
  const value = Number(bytes);
  return value < 1024 * 1024 ? `${(value / 1024).toFixed(0)} KB` : `${(value / (1024 * 1024)).toFixed(2)} MB`;
};
const statusLabel = (status, language = 'en') => {
  if (language !== 'bn') return ({ PENDING: 'Pending review', VERIFIED: 'Verified', REJECTED: 'Rejected', EXPIRED: 'Expired' })[status] || status;
  return ({ PENDING: 'যাচাই অপেক্ষমাণ', VERIFIED: 'যাচাইকৃত', REJECTED: 'প্রত্যাখ্যাত', EXPIRED: 'মেয়াদ শেষ' })[status] || status;
};

export function StudentAffiliationsPanel({ affiliations = [], loading = false, onRefresh, language = 'en' }) {
  const bn = isBn(language);
  const [drafts, setDrafts] = useState({});
  const [files, setFiles] = useState({});
  const [uploadedInView, setUploadedInView] = useState({});
  const [busyId, setBusyId] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    const next = {};
    affiliations.forEach((item) => {
      next[item.id] = {
        departmentName: item.departmentName || '',
        programName: item.programName || '',
      };
    });
    setDrafts(next);
    // A fresh Admin rejection opens the next eligible resubmission attempt.
    // Clear the local post-upload lock once the backend confirms REJECTED.
    setUploadedInView((current) => {
      const updated = { ...current };
      affiliations.forEach((item) => {
        if (item.verificationStatus === 'REJECTED' && item.canResubmitVerification) {
          updated[item.id] = false;
        }
      });
      return updated;
    });
  }, [affiliations]);

  const updateDraft = (id, field, value) => {
    setDrafts((current) => ({
      ...current,
      [id]: { ...(current[id] || {}), [field]: value },
    }));
  };

  const saveAffiliation = async (item) => {
    const draft = drafts[item.id] || {};
    const departmentName = draft.departmentName?.trim() || null;
    const programName = draft.programName?.trim() || null;
    if ((departmentName || '').length > 150 || (programName || '').length > 150) {
      setError(bn ? 'Department ও program সর্বোচ্চ ১৫০ অক্ষর হতে পারবে।' : 'Department and program names must be 150 characters or fewer.');
      return;
    }
    const changed = departmentName !== (item.departmentName || null) || programName !== (item.programName || null);
    if (!changed) {
      setSuccess(bn ? 'কোনো পরিবর্তন নেই।' : 'There are no affiliation changes to save.');
      setError('');
      return;
    }
    const warning = bn
      ? 'Department বা program পরিবর্তন করলে বর্তমান affiliation verification আবার PENDING হবে এবং নতুন ID-card submission প্রয়োজন হবে। চালিয়ে যাবেন?'
      : 'Changing department or program starts a new affiliation verification cycle. The status returns to PENDING and a new ID-card document will be required. Continue?';
    if (!window.confirm(warning)) return;

    setBusyId(item.id);
    setError('');
    setSuccess('');
    try {
      await api.updateMyAffiliation(item.id, { departmentName, programName });
      setSuccess(bn ? 'Affiliation details সংরক্ষিত হয়েছে। নতুন document জমা দিন।' : 'Affiliation details updated. Submit a new ID-card document for review.');
      setUploadedInView((current) => ({ ...current, [item.id]: false }));
      await onRefresh?.();
    } catch (requestError) {
      setError(requestError.message || 'Could not update this affiliation.');
    } finally {
      setBusyId('');
    }
  };

  const uploadDocument = async (item) => {
    const file = files[item.id];
    if (!file) {
      setError(bn ? 'প্রথমে ID-card image নির্বাচন করুন।' : 'Choose an ID-card image first.');
      return;
    }
    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      setError(bn ? 'শুধু JPEG বা PNG image গ্রহণ করা হবে।' : 'Only JPEG and PNG images are accepted.');
      return;
    }
    if (file.size <= 0 || file.size > 5 * 1024 * 1024) {
      setError(bn ? 'Image সর্বোচ্চ ৫ MB হতে পারবে।' : 'The image must be no larger than 5 MB.');
      return;
    }

    setBusyId(item.id);
    setError('');
    setSuccess('');
    try {
      const response = await api.uploadAffiliationVerificationDocument(item.id, file);
      setUploadedInView((current) => ({ ...current, [item.id]: true }));
      setFiles((current) => ({ ...current, [item.id]: null }));
      setSuccess(bn
        ? `Document জমা হয়েছে। Verification এখন ${statusLabel(response.verificationStatus, language)}।`
        : `ID-card document submitted. Verification is now ${statusLabel(response.verificationStatus, language)}.`);
      await onRefresh?.();
    } catch (requestError) {
      if (requestError?.status === 409) {
        setUploadedInView((current) => ({ ...current, [item.id]: true }));
      }
      setError(requestError?.status === 409
        ? (bn ? 'এই verification cycle-এ document আগে থেকেই জমা থাকতে পারে। নতুন submission-এর আগে Admin review-এর অপেক্ষা করুন অথবা page refresh করুন।' : 'A document may already have been submitted for this verification cycle. Refresh and await the Admin review before trying another upload.')
        : (requestError.message || 'The ID-card document could not be uploaded.'));
    } finally {
      setBusyId('');
    }
  };

  return (
    <section className="rc-feature-section rc-affiliations-section" aria-labelledby="rc-affiliations-title">
      <div className="rc-feature-heading">
        <div>
          <span className="rc-feature-eyebrow">03 / UNIVERSITY AFFILIATION</span>
          <h2 id="rc-affiliations-title">{bn ? 'বিশ্ববিদ্যালয়ের পরিচয় যাচাই' : 'University affiliation verification'}</h2>
          <p>{bn ? 'DIU email OTP শুধু mailbox ownership যাচাই করে। বর্তমান student/faculty affiliation Admin ID card পর্যালোচনা করে নিশ্চিত করেন।' : 'Email OTP proves mailbox access only. An authorized Admin reviews the university ID card to verify current DIU affiliation.'}</p>
        </div>
        <button data-ico="refresh" className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => onRefresh?.()} disabled={loading}>
          {loading ? (bn ? 'লোড হচ্ছে…' : 'Refreshing…') : (bn ? 'Refresh' : 'Refresh')}
        </button>
      </div>

      {error && <div className="rc-feature-alert rc-feature-alert-error" role="alert">{error}</div>}
      {success && <div className="rc-feature-alert rc-feature-alert-success" role="status">{success}</div>}

      {loading ? (
        <div className="rc-feature-loading"><span className="rc-feature-spinner" />{bn ? 'Affiliation তথ্য লোড হচ্ছে…' : 'Loading affiliation records…'}</div>
      ) : affiliations.length === 0 ? (
        <div className="rc-feature-empty">
          <span className="rc-feature-empty-symbol">ID</span>
          <div><b>{bn ? 'কোনো affiliation record পাওয়া যায়নি' : 'No affiliation record found'}</b><p>{bn ? 'বর্তমান backend existing affiliation update ও verification submission সমর্থন করে। Account setup-এ affiliation তৈরি না হয়ে থাকলে support/admin-এর সঙ্গে যোগাযোগ করুন।' : 'The current backend supports updating and verifying an existing affiliation. If no affiliation was created during account setup, contact the platform administrator.'}</p></div>
        </div>
      ) : (
        <div className="rc-affiliation-list">
          {affiliations.map((item) => {
            const draft = drafts[item.id] || { departmentName: item.departmentName || '', programName: item.programName || '' };
            const status = item.verificationStatus || 'PENDING';
            const uploadAllowed = item.current && ['PENDING', 'REJECTED'].includes(status) && (status !== 'REJECTED' || item.canResubmitVerification) && !uploadedInView[item.id];
            return (
              <article className="rc-affiliation-card" key={item.id}>
                <div className="rc-affiliation-card-top">
                  <div className="rc-affiliation-institution">
                    <span className="rc-affiliation-institution-mark">DIU</span>
                    <div><b>{item.institutionName || 'Daffodil International University'}</b><small>{item.institutionCode || 'DIU'} · {item.affiliationType || 'STUDENT'} {item.current ? '· Current' : '· Historical'}</small></div>
                  </div>
                  <span className={`rc-feature-status rc-status-${String(status).toLowerCase()}`}>{statusLabel(status, language)}</span>
                </div>

                <div className="rc-affiliation-fields">
                  <label><span>{bn ? 'Department' : 'Department'}</span><input maxLength={150} value={draft.departmentName || ''} onChange={(event) => updateDraft(item.id, 'departmentName', event.target.value)} placeholder="e.g. Computer Science & Engineering" disabled={!item.current || busyId === item.id} /></label>
                  <label><span>{bn ? 'Program' : 'Program'}</span><input maxLength={150} value={draft.programName || ''} onChange={(event) => updateDraft(item.id, 'programName', event.target.value)} placeholder="e.g. B.Sc. in CSE" disabled={!item.current || busyId === item.id} /></label>
                </div>
                <div className="rc-affiliation-meta">
                  <span>Submitted: {dateTime(item.submittedAt || item.createdAt, language)}</span>
                  {item.verifiedAt && <span>Verified: {dateTime(item.verifiedAt, language)}</span>}
                  {item.latestReviewedAt && <span>Last reviewed: {dateTime(item.latestReviewedAt, language)}</span>}
                </div>

                {status === 'REJECTED' && item.latestDecisionReason && (
                  <div className="rc-affiliation-rejection"><b>{bn ? 'Admin-এর কারণ' : 'Admin review reason'}</b><p>{item.latestDecisionReason}</p></div>
                )}
                {status === 'VERIFIED' && (
                  <div className="rc-affiliation-verified-note">{bn ? 'আপনার বর্তমান DIU affiliation Admin দ্বারা যাচাই করা হয়েছে।' : 'Your current DIU affiliation has been approved by an administrator.'}</div>
                )}
                {status === 'EXPIRED' && (
                  <div className="rc-affiliation-info-note">{bn ? 'এই verification request-এর মেয়াদ শেষ হয়েছে। নতুন request তৈরির জন্য support-এর সঙ্গে যোগাযোগ করুন।' : 'This verification request has expired. Contact support to arrange a new verification request.'}</div>
                )}

                {item.current && (
                  <div className="rc-affiliation-actions">
                    <button data-ico="check" className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => saveAffiliation(item)} disabled={busyId === item.id}>
                      {busyId === item.id ? (bn ? 'সংরক্ষণ হচ্ছে…' : 'Saving…') : (bn ? 'Academic details সংরক্ষণ' : 'Save academic details')}
                    </button>
                    {uploadAllowed && <div className="rc-affiliation-upload-control">
                      <label className="rc-feature-file-label">
                        <span>{files[item.id]?.name || (bn ? 'JPEG/PNG ID card নির্বাচন' : 'Choose JPEG/PNG ID card')}</span>
                        <input type="file" accept="image/jpeg,image/png" onChange={(event) => setFiles((current) => ({ ...current, [item.id]: event.target.files?.[0] || null }))} disabled={busyId === item.id} />
                      </label>
                      <button data-ico="upload" className="rc-feature-button" type="button" onClick={() => uploadDocument(item)} disabled={busyId === item.id || !files[item.id]}>
                        {busyId === item.id ? (bn ? 'আপলোড হচ্ছে…' : 'Uploading…') : (status === 'REJECTED' ? (bn ? 'আবার জমা দিন' : 'Resubmit ID card') : (bn ? 'ID card জমা দিন' : 'Submit ID card'))}
                      </button>
                    </div>}
                    {uploadedInView[item.id] && <span className="rc-affiliation-uploaded">{bn ? 'এই session-এ document জমা হয়েছে। Admin review-এর অপেক্ষা করুন।' : 'Document submitted in this session. Await the administrator review.'}</span>}
                    {status === 'REJECTED' && !item.canResubmitVerification && <span className="rc-affiliation-uploaded">{bn ? 'Resubmission limit শেষ। Support-এর সঙ্গে যোগাযোগ করুন।' : 'The resubmission limit has been reached. Contact support.'}</span>}
                  </div>
                )}
                <p className="rc-affiliation-security-note">{bn ? 'নিরাপত্তা: সর্বোচ্চ ৫ MB JPEG/PNG। Backend file signature ও image dimensions আবার validate করে এবং document private storage-এ রাখে।' : 'Security: JPEG/PNG up to 5 MB. The backend revalidates file signatures and image dimensions and keeps the document in private storage.'}</p>
              </article>
            );
          })}
        </div>
      )}
    </section>
  );
}

export function BackendResearcherDashboard({ profile, affiliations = [], availability, onNavigate, language = 'en' }) {
  const bn = isBn(language);
  const currentAffiliation = affiliations.find((item) => item.current) || null;
  const verified = currentAffiliation?.verificationStatus === 'VERIFIED';
  const focusCount = [
    ...(profile?.fieldsOfInterest || []),
    ...(profile?.workingAreas || []),
    ...(profile?.skills || []),
    ...(profile?.researchGoals || []),
    ...(profile?.researchMethods || []),
    ...(profile?.researchTools || []),
  ].length;
  const slots = availability?.slots || [];
  const visibilityLabel = ({ PRIVATE: 'Private', CAMPUS: 'Campus', PUBLIC: 'Public' })[profile?.profileVisibility] || 'Private';

  return (
    <div className="rc-backend-researcher-dashboard">
      <div className="rc-feature-page-heading">
        <div>
          <span className="rc-feature-eyebrow">YOUR RESEARCHCONNECT WORKSPACE</span>
          <h1>{bn ? `স্বাগতম, ${profile?.displayName || 'গবেষক'}` : `Welcome, ${profile?.displayName || 'researcher'}`}</h1>
          <p>{bn ? 'আপনার profile, weekly availability এবং university affiliation-এর বর্তমান backend তথ্য এখানে দেখানো হচ্ছে।' : 'A live summary of your researcher profile, weekly availability and university affiliation from the backend.'}</p>
        </div>
        <span className="rc-feature-live-indicator"><i />{bn ? 'Backend connected' : 'Backend connected'}</span>
      </div>

      <div className="rc-backend-dashboard-summary">
        <article><span>{bn ? 'Research focus item' : 'Research focus items'}</span><b><AnimatedNumber value={focusCount}/></b><small>{bn ? 'Profile API থেকে' : 'From your saved profile'}</small></article>
        <article><span>{bn ? 'Weekly time slot' : 'Weekly availability slots'}</span><b><AnimatedNumber value={slots.length}/></b><small>{availability?.availabilityTimezone || 'Asia/Dhaka'}</small></article>
        <article><span>{bn ? 'Profile visibility' : 'Profile visibility'}</span><b>{visibilityLabel}</b><small>{bn ? 'Server-side privacy control' : 'Saved on the backend'}</small></article>
      </div>

      <section className="rc-backend-dashboard-affiliation">
        <div className="rc-backend-dashboard-affiliation-copy">
          <span className="rc-feature-eyebrow">UNIVERSITY AFFILIATION</span>
          <h2>{currentAffiliation?.institutionName || (bn ? 'DIU affiliation' : 'DIU affiliation')}</h2>
          <p>{currentAffiliation ? [currentAffiliation.departmentName, currentAffiliation.programName].filter(Boolean).join(' · ') || (bn ? 'Academic details যোগ করুন' : 'Add your academic details') : (bn ? 'কোনো current affiliation record পাওয়া যায়নি।' : 'No current affiliation record was returned by the backend.')}</p>
          <span className={`rc-feature-status ${verified ? 'rc-status-verified' : `rc-status-${String(currentAffiliation?.verificationStatus || 'PENDING').toLowerCase()}`}`}>{currentAffiliation ? statusLabel(currentAffiliation.verificationStatus, language) : (bn ? 'রেকর্ড নেই' : 'No record')}</span>
        </div>
        <div className="rc-backend-dashboard-affiliation-action">
          <p>{verified ? (bn ? 'আপনার current DIU affiliation Admin দ্বারা যাচাই করা হয়েছে।' : 'Your current DIU affiliation has been reviewed and verified by an administrator.') : (bn ? 'Email OTP mailbox access যাচাই করে; current affiliation নিশ্চিত করতে ID-card review প্রয়োজন।' : 'Email OTP proves mailbox access. Current university affiliation is verified separately through the ID-card review workflow.')}</p>
          <button data-arrow="right" className="rc-feature-button" type="button" onClick={() => onNavigate('profile')}>{bn ? 'Profile ও affiliation পরিচালনা' : 'Manage profile & affiliation'} <span>→</span></button>
        </div>
      </section>

      <div className="rc-backend-dashboard-actions">
        <button type="button" onClick={() => onNavigate('profile')}><span>01</span><b>{bn ? 'Researcher profile' : 'Researcher profile'}</b><small>{bn ? 'Profile ও availability update করুন' : 'Edit profile and weekly availability'}</small><i>→</i></button>
        <button type="button" onClick={() => onNavigate('discover')}><span>02</span><b>{bn ? 'গবেষক খুঁজুন' : 'Discover researchers'}</b><small>{bn ? 'Authenticated researcher directory search' : 'Search the authenticated researcher directory'}</small><i>→</i></button>
        <button type="button" onClick={() => onNavigate('settings')}><span>03</span><b>{bn ? 'Privacy settings' : 'Privacy settings'}</b><small>{bn ? 'Backend profile visibility নিয়ন্ত্রণ করুন' : 'Manage server-side profile visibility'}</small><i>→</i></button>
      </div>
      <div className="rc-feature-security-banner"><span>◆</span><div><b>{bn ? 'Verified identity-এর অর্থ' : 'What verification means'}</b><p>{bn ? 'Email OTP শুধু mailbox ownership যাচাই করে। Profile-এ VERIFIED affiliation badge দেখানো হয় কেবল Admin-এর ID-card approval-এর পরে।' : 'Email OTP verifies mailbox ownership only. The platform treats the affiliation as verified only after an administrator approves the submitted ID-card evidence.'}</p></div></div>
    </div>
  );
}

export function BackendDiscoveryPage({ language = 'en', savedResearcherIds = new Set(), savingItemKeys = new Set(), onToggleSavedItem }) {
  const bn = isBn(language);
  const [keyword, setKeyword] = useState('');
  const [focusName, setFocusName] = useState('');
  const [category, setCategory] = useState('');
  const [submitted, setSubmitted] = useState({ keyword: '', focusName: '', category: '' });
  const [page, setPage] = useState(0);
  const [result, setResult] = useState({ content: [], totalElements: 0, totalPages: 0, size: 12, page: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selected, setSelected] = useState(null);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    api.searchResearchers({
      keyword: submitted.keyword,
      focusName: submitted.focusName,
      category: submitted.category,
      page,
      size: 12,
    }).then((response) => {
      if (active) setResult(response || { content: [], totalElements: 0, totalPages: 0, size: 12, page: 0 });
    }).catch((requestError) => {
      if (active) setError(requestError.message || 'Researcher discovery could not be loaded.');
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [submitted, page]);

  const search = (event) => {
    event.preventDefault();
    setPage(0);
    setSubmitted({ keyword: keyword.trim(), focusName: focusName.trim(), category });
  };
  const results = result?.content || [];
  const categoryNames = {
    INTEREST: bn ? 'গবেষণার আগ্রহ' : 'Research interest',
    WORK: bn ? 'কাজের ক্ষেত্র' : 'Working area',
    SKILL: bn ? 'দক্ষতা' : 'Skill',
    GOAL: bn ? 'গবেষণার লক্ষ্য' : 'Research goal',
    METHOD: bn ? 'পদ্ধতি' : 'Method',
    TOOL: bn ? 'টুল' : 'Tool',
  };

  return (
    <div className="rc-backend-discovery">
      <div className="rc-feature-page-heading">
        <div><span className="rc-feature-eyebrow">LIVE BACKEND DIRECTORY</span><h1>{bn ? 'গবেষক খুঁজুন' : 'Discover researchers'}</h1><p>{bn ? 'এখানে authenticated researcher directory API থেকে real profile result দেখানো হচ্ছে।' : 'Search real researcher profiles returned by the authenticated ResearchConnect discovery API.'}</p></div>
        <span className="rc-feature-live-indicator"><i />{bn ? 'Backend connected' : 'Backend connected'}</span>
      </div>

      <form className="rc-discovery-filter" onSubmit={search}>
        <label className="rc-discovery-field">
          <span>{bn ? 'নাম, username বা keyword' : 'Search by name or keyword'}</span>
          <div className="rc-discovery-input-shell"><FeatureIcon name="search" size={16}/><input aria-label={bn ? 'নাম, username বা keyword' : 'Search by name or keyword'} value={keyword} onChange={(event) => setKeyword(event.target.value)} placeholder={bn ? 'যেমন: machine learning' : 'Name, topic, skill or username'} />{keyword&&<button type="button" onClick={()=>setKeyword('')} aria-label={bn?'Keyword মুছুন':'Clear keyword'}><FeatureIcon name="x" size={14}/></button>}</div>
        </label>
        <label className="rc-discovery-field">
          <span>{bn ? 'Focus category' : 'Research focus category'}</span>
          <div className="rc-discovery-input-shell"><FeatureIcon name="layers" size={15}/><select aria-label={bn ? 'Focus category' : 'Research focus category'} value={category} onChange={(event) => setCategory(event.target.value)}><option value="">{bn ? 'সব category' : 'All categories'}</option><option value="INTEREST">INTEREST</option><option value="WORK">WORK</option><option value="SKILL">SKILL</option><option value="GOAL">GOAL</option><option value="METHOD">METHOD</option><option value="TOOL">TOOL</option></select><FeatureIcon name="chevron-down" size={13}/></div>
        </label>
        <label className="rc-discovery-field">
          <span>{bn ? 'নির্দিষ্ট research focus' : 'Specific research focus'}</span>
          <div className="rc-discovery-input-shell"><FeatureIcon name="target" size={15}/><input aria-label={bn ? 'নির্দিষ্ট research focus' : 'Specific research focus'} value={focusName} onChange={(event) => setFocusName(event.target.value)} placeholder={bn ? 'যেমন: NLP' : 'e.g. NLP'} />{focusName&&<button type="button" onClick={()=>setFocusName('')} aria-label={bn?'Focus মুছুন':'Clear focus'}><FeatureIcon name="x" size={14}/></button>}</div>
        </label>
        <button className="rc-feature-button" type="submit" disabled={loading}><FeatureIcon name="search" size={15}/>{bn ? 'খুঁজুন' : 'Search researchers'}</button>
      </form>

      <div className="rc-discovery-results-heading"><div><b>{Number(result?.totalElements || 0).toLocaleString(language === 'bn' ? 'bn-BD' : 'en-US')} {bn ? 'টি profile' : 'researcher profiles'}</b><span>{bn ? 'Backend search results' : 'Backend search results'}</span></div><span>{bn ? `Page ${page + 1} / ${Math.max(1, result?.totalPages || 1)}` : `Page ${page + 1} of ${Math.max(1, result?.totalPages || 1)}`}</span></div>

      {error && <div className="rc-feature-alert rc-feature-alert-error" role="alert"><span>{error}</span><button data-ico="refresh" type="button" onClick={() => setSubmitted((current) => ({ ...current }))}>{bn ? 'আবার চেষ্টা' : 'Retry'}</button></div>}
      {loading ? <div className="rc-discovery-skeletons">{Array.from({ length: 6 }, (_, index) => <div className="rc-discovery-skeleton" key={index}><i /><span /><span /><span /></div>)}</div> : results.length ? (
        <div className="rc-backend-researcher-grid">
          {results.map((person) => (
            <article className="rc-backend-researcher-card" key={person.userId}>
              <div className="rc-backend-researcher-card-head"><span className="rc-backend-avatar">{(person.displayName || person.username || 'R').split(/\s+/).slice(0, 2).map((part) => part[0]?.toUpperCase()).join('')}</span><span className="rc-backend-profile-tag">DIU researcher</span><button type="button" className={`rc-backend-save-button ${savedResearcherIds.has(person.userId) ? 'is-saved' : ''}`} disabled={savingItemKeys.has(`RESEARCHER:${person.userId}`)} aria-busy={savingItemKeys.has(`RESEARCHER:${person.userId}`)} aria-pressed={savedResearcherIds.has(person.userId)} aria-label={savedResearcherIds.has(person.userId) ? (bn ? 'সংরক্ষিত' : 'Saved researcher') : (bn ? 'গবেষক সংরক্ষণ করুন' : 'Save researcher')} onClick={() => onToggleSavedItem?.('RESEARCHER', person.userId)}><FeatureIcon name="bookmark" size={16}/></button></div>
              <h2>{person.displayName || person.username}</h2>
              <p className="rc-backend-username">@{person.username}</p>
              <p className="rc-backend-bio">{person.biography || (bn ? 'এই গবেষক এখনো profile biography যোগ করেননি।' : 'This researcher has not added a profile biography yet.')}</p>
              <div className="rc-backend-focus-list">{(person.focusAreas || []).slice(0, 6).map((focus, index) => <span key={`${focus.category}-${focus.name}-${index}`}><small>{categoryNames[focus.category] || focus.category}</small>{focus.name}</span>)}</div>
              <div className="rc-backend-card-footer"><small>{bn ? 'Updated' : 'Updated'} · {dateTime(person.updatedAt, language)}</small><button data-arrow="up-right" type="button" onClick={() => setSelected(person)}>{bn ? 'Profile details' : 'View details'}</button></div>
            </article>
          ))}
        </div>
      ) : !error ? (
        <div className="rc-feature-empty"><span className="rc-feature-empty-symbol">⌕</span><div><b>{bn ? 'কোনো researcher পাওয়া যায়নি' : 'No researchers found'}</b><p>{bn ? 'Keyword বা focus filter পরিবর্তন করে আবার চেষ্টা করুন।' : 'Try a broader keyword or remove one of the focus filters.'}</p></div></div>
      ) : null}

      <div className="rc-discovery-pagination"><button data-arrow="left" type="button" className="rc-feature-button rc-feature-button-quiet" disabled={loading || page <= 0} onClick={() => setPage((current) => Math.max(0, current - 1))}>{bn ? 'আগের পৃষ্ঠা' : 'Previous'}</button><span>{bn ? `পৃষ্ঠা ${page + 1}` : `Page ${page + 1}`}</span><button data-arrow="right" type="button" className="rc-feature-button rc-feature-button-quiet" disabled={loading || Boolean(result?.last) || page + 1 >= (result?.totalPages || 0)} onClick={() => setPage((current) => current + 1)}>{bn ? 'পরের পৃষ্ঠা' : 'Next'}</button></div>

      {selected && <div className="rc-feature-modal-backdrop" role="presentation" onClick={() => setSelected(null)}><section className="rc-feature-modal" role="dialog" aria-modal="true" aria-labelledby="rc-researcher-dialog-title" onClick={(event) => event.stopPropagation()}><button type="button" className="rc-feature-modal-close" onClick={() => setSelected(null)} aria-label="Close">×</button><span className="rc-feature-eyebrow">RESEARCHER PROFILE</span><h2 id="rc-researcher-dialog-title">{selected.displayName || selected.username}</h2><p className="rc-backend-username">@{selected.username}</p><p>{selected.biography || (bn ? 'Biography দেওয়া হয়নি।' : 'No biography provided.')}</p><h3>{bn ? 'Research focus' : 'Research focus'}</h3><div className="rc-backend-focus-list">{(selected.focusAreas || []).map((focus, index) => <span key={`${focus.category}-${focus.name}-${index}`}><small>{categoryNames[focus.category] || focus.category}</small>{focus.name}</span>)}</div><small>{bn ? 'Updated' : 'Updated'} · {dateTime(selected.updatedAt, language)}</small></section></div>}
    </div>
  );
}

export function AdminOverviewBackend({ queue, loading, error, onNavigate, adminUsername, language = 'en', children }) {
  const bn = isBn(language);
  const count = Number(queue?.totalElements || 0);
  const pageItems = queue?.items || [];
  return (
    <div className="rc-admin-backend-page">
      <div className="rc-feature-page-heading">
        <div><span className="rc-feature-eyebrow">INSTITUTIONAL OPERATIONS / DIU</span><h1>{bn ? 'অ্যাডমিন কনসোল' : 'Administration overview'}</h1><p>{bn ? 'আপনি backend-এর ADMIN role দিয়ে sign in করেছেন। এই workspace-এর তথ্য live API থেকে আসে।' : 'You are signed in with a backend-issued ADMIN role. This workspace uses live affiliation-verification APIs.'}</p></div>
        <span className="rc-feature-live-indicator"><i />{bn ? 'Real backend session' : 'Real backend session'}</span>
      </div>
      <div className="rc-admin-identity"><span className="rc-admin-identity-avatar">{(adminUsername || 'AD').slice(0, 2).toUpperCase()}</span><div><b>{adminUsername || 'Administrator'}</b><small>{bn ? 'Authenticated administrator' : 'Authenticated administrator'}</small></div><span className="rc-feature-status rc-status-verified">ADMIN</span></div>
      {error && <div className="rc-feature-alert rc-feature-alert-error" role="alert">{error}</div>}
      <div className="rc-admin-metric-grid" aria-busy={loading || undefined}><article><span>{bn ? 'Review অপেক্ষমাণ' : 'Awaiting review'}</span><b>{loading ? <i className="rc-admin-skeleton-shape rc-admin-summary-skeleton-value" aria-hidden="true" /> : <AnimatedNumber value={count}/>}</b><small>{bn ? 'বর্তমান pending verification queue' : 'Pending ID-card submissions'}</small></article><article><span>{bn ? 'Queue page size' : 'Loaded page size'}</span><b>{loading ? <i className="rc-admin-skeleton-shape rc-admin-summary-skeleton-value rc-admin-summary-skeleton-short" aria-hidden="true" /> : <AnimatedNumber value={pageItems.length}/>}</b><small>{bn ? 'বর্তমান পৃষ্ঠার record' : 'Records in the loaded page'}</small></article><article><span>{bn ? 'Admin permission' : 'Admin permission'}</span><b>ACTIVE</b><small>{bn ? 'Server-side role & authorization' : 'Enforced by backend authorization'}</small></article></div>
      {children}
      <section className="rc-admin-action-panel"><div><span className="rc-feature-eyebrow">PRIORITY WORKFLOW</span><h2>{bn ? 'Affiliation review' : 'Affiliation verification queue'}</h2><p>{bn ? 'প্রতিটি document private endpoint দিয়ে দেখুন। তারপর reason-সহ approve বা reject করুন।' : 'Open each private ID-card document through the protected endpoint, then record an approval or rejection with a reason.'}</p></div><button data-arrow="right" className="rc-feature-button" type="button" onClick={() => onNavigate('admin-verification')}>{bn ? 'Queue খুলুন' : 'Open review queue'}</button></section>
      <section className="rc-admin-recent-panel"><div><h2>{bn ? 'সাম্প্রতিক pending submission' : 'Recent pending submissions'}</h2><button data-arrow="right" type="button" onClick={() => onNavigate('admin-verification')}>{bn ? 'সব দেখুন' : 'View queue'}</button></div>
        {loading ? <div className="rc-admin-recent-skeleton" aria-busy="true" role="status" aria-label={bn ? 'Pending submission লোড হচ্ছে' : 'Loading pending submissions'}>{Array.from({ length: 3 }, (_, index) => <div className="rc-admin-recent-skeleton-row" key={index}><i className="rc-admin-skeleton-shape rc-admin-recent-skeleton-avatar"/><span><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-medium"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-wide"/></span><i className="rc-admin-skeleton-shape rc-admin-recent-skeleton-date"/><i className="rc-admin-skeleton-shape rc-admin-recent-skeleton-status"/></div>)}</div> : pageItems.length ? pageItems.slice(0, 4).map((item) => <div className="rc-admin-recent-row" key={item.verificationRecordId}><span className="rc-admin-recent-avatar">{(item.username || 'U').slice(0, 1).toUpperCase()}</span><span><b>{item.username}</b><small>{item.institutionName} · {item.departmentName || item.programName || item.affiliationType}</small></span><time>{dateTime(item.submittedAt, language)}</time><span className="rc-feature-status rc-status-pending">PENDING</span></div>) : !error ? <p className="rc-feature-empty-inline">{bn ? 'বর্তমানে কোনো pending submission নেই।' : 'There are no pending ID-card submissions.'}</p> : null}
      </section>
      <div className="rc-admin-scope-note"><b>{bn ? 'Backend coverage note' : 'Backend coverage'}</b><p>{bn ? 'এই backend-এর Admin API বর্তমানে affiliation verification queue, private document view, decision এবং per-record audit history দেয়। User blocking, reports/appeals, opportunity moderation ও taxonomy-এর API এখনো নেই—তাই এগুলো mock action হিসেবে দেখানো হচ্ছে না।' : 'The available Admin APIs cover affiliation verification, private document viewing, decisions and per-record audit history. User blocking, reports/appeals, opportunity moderation and taxonomy management do not have backend endpoints yet, so this UI does not present mock administrative actions.'}</p></div>
    </div>
  );
}

export function AdminVerificationBackend({ queue, loading, error, page, onPage, onRefresh, onDecision, onKnownCase, language = 'en' }) {
  const bn = isBn(language);
  const items = queue?.items || [];
  const [preview, setPreview] = useState(null);
  const [previewLoading, setPreviewLoading] = useState('');
  const [decisionTarget, setDecisionTarget] = useState(null);
  const [decision, setDecision] = useState('APPROVE');
  const [reason, setReason] = useState('');
  const [decisionError, setDecisionError] = useState('');
  const [decisionBusy, setDecisionBusy] = useState(false);
  const [auditTarget, setAuditTarget] = useState(null);
  const [audit, setAudit] = useState(null);
  const [auditLoading, setAuditLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState('');

  useEffect(() => {
    items.forEach((item) => onKnownCase?.(item));
  }, [queue]);
  useEffect(() => () => { if (preview?.url) URL.revokeObjectURL(preview.url); }, [preview?.url]);

  const openDocument = async (item) => {
    setPreviewLoading(item.verificationRecordId);
    setActionMessage('');
    try {
      const blob = await api.getAdminVerificationDocument(item.verificationRecordId);
      const url = URL.createObjectURL(blob);
      onKnownCase?.(item);
      setPreview({ url, item, type: blob.type });
    } catch (requestError) {
      setActionMessage(requestError.message || 'The private document could not be opened.');
    } finally {
      setPreviewLoading('');
    }
  };

  const openAudit = async (item) => {
    const requestStartedAt = performance.now();
    const minSkeletonVisibleMs = 320;
    setAuditTarget(item);
    setAudit(null);
    setAuditLoading(true);
    onKnownCase?.(item);
    try {
      const response = await api.getAdminVerificationAudit(item.verificationRecordId, { page: 0, size: 20 });
      setAudit(response);
    } catch (requestError) {
      setActionMessage(requestError.message || 'Audit history could not be loaded.');
    } finally {
      const remaining = Math.max(0, minSkeletonVisibleMs - (performance.now() - requestStartedAt));
      if (remaining > 0) await new Promise((resolve) => window.setTimeout(resolve, remaining));
      setAuditLoading(false);
    }
  };

  const submitDecision = async (event) => {
    event.preventDefault();
    const normalizedReason = reason.trim();
    if (normalizedReason.length < 10 || normalizedReason.length > 1000) {
      setDecisionError(bn ? 'Reason অবশ্যই ১০–১০০০ অক্ষরের হতে হবে।' : 'The decision reason must contain 10 to 1,000 characters.');
      return;
    }
    setDecisionBusy(true);
    setDecisionError('');
    try {
      const response = await onDecision(decisionTarget, decision, normalizedReason);
      onKnownCase?.({ ...decisionTarget, clientDecision: response?.decision || decision, clientReviewedAt: response?.reviewedAt || new Date().toISOString() });
      setDecisionTarget(null);
      setReason('');
      setActionMessage(bn ? 'Decision সংরক্ষিত হয়েছে এবং notification email queue করা হয়েছে।' : 'Decision recorded. The backend has queued the affiliation status notification.');
    } catch (requestError) {
      setDecisionError(requestError.message || 'The decision could not be saved.');
    } finally {
      setDecisionBusy(false);
    }
  };

  const toneForEvent = (eventType) => eventType === 'DECISION_APPROVED' ? 'verified' : eventType === 'DECISION_REJECTED' ? 'rejected' : 'pending';

  return (
    <div className="rc-admin-backend-page">
      <div className="rc-feature-page-heading"><div><span className="rc-feature-eyebrow">ADMIN / TRUST & SAFETY</span><h1>{bn ? 'Affiliation verification queue' : 'Affiliation verification queue'}</h1><p>{bn ? 'শুধু backend-এ pending ID-card submissions দেখানো হচ্ছে। প্রতিটি action server-side role check এবং audit logging-এর মধ্য দিয়ে যায়।' : 'Live pending ID-card submissions from the backend. Each protected action is authorized and audited on the server.'}</p></div><button data-ico="refresh" className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => onRefresh?.()} disabled={loading}>{bn ? 'Refresh queue' : 'Refresh queue'}</button></div>
      <div className="rc-feature-security-banner"><span>◆</span><div><b>{bn ? 'Private document handling' : 'Private document handling'}</b><p>{bn ? 'ID card browser-এর public path-এ থাকে না। কেবল authenticated Admin এই no-store endpoint দিয়ে দেখতে পারেন।' : 'ID cards are not served from public paths. Only an authenticated Admin can view them through the private no-store document endpoint.'}</p></div></div>
      {error && <div className="rc-feature-alert rc-feature-alert-error" role="alert">{error}</div>}
      {actionMessage && <div className="rc-feature-alert rc-feature-alert-success" role="status">{actionMessage}<button type="button" onClick={() => setActionMessage('')}>×</button></div>}
      <div className="rc-admin-queue-summary" aria-busy={loading || undefined}><div><span>{bn ? 'মোট pending submission' : 'Pending submissions'}</span><b>{loading ? <i className="rc-admin-skeleton-shape rc-admin-summary-skeleton-value" aria-hidden="true" /> : Number(queue?.totalElements || 0)}</b></div><div><span>{bn ? 'বর্তমান পৃষ্ঠা' : 'Current page'}</span><b>{loading ? <i className="rc-admin-skeleton-shape rc-admin-summary-skeleton-value rc-admin-summary-skeleton-short" aria-hidden="true" /> : items.length}</b></div><div><span>{bn ? 'পৃষ্ঠা' : 'Page'}</span><b>{loading ? <i className="rc-admin-skeleton-shape rc-admin-summary-skeleton-value rc-admin-summary-skeleton-page" aria-hidden="true" /> : `${page + 1} / ${Math.max(1, queue?.totalPages || 1)}`}</b></div></div>
      {loading ? <div className="rc-admin-skeleton-list" aria-busy="true" role="status" aria-label={bn ? 'Verification queue লোড হচ্ছে' : 'Loading verification queue'}>
        {Array.from({ length: 3 }, (_, index) => <article className="rc-admin-skeleton-card" key={index}>
          <div className="rc-admin-skeleton-card-top"><div className="rc-admin-skeleton-person"><i className="rc-admin-skeleton-shape rc-admin-skeleton-avatar"/><span><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-wide"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-medium"/></span></div><i className="rc-admin-skeleton-shape rc-admin-skeleton-pill"/></div>
          <div className="rc-admin-skeleton-fields">{Array.from({ length: 6 }, (_, field) => <span key={field}><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-short"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-medium"/></span>)}</div>
          <div className="rc-admin-skeleton-actions"><i className="rc-admin-skeleton-shape rc-admin-skeleton-button"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-button"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-button"/></div>
        </article>)}
        <span className="rc-admin-sr-only">{bn ? 'নিরাপদ backend থেকে review records আনা হচ্ছে।' : 'Pending review records are being fetched from the protected backend.'}</span>
      </div> : items.length ? (
        <div className="rc-admin-verification-list">
          {items.map((item) => (
            <article className="rc-admin-verification-card" key={item.verificationRecordId}>
              <div className="rc-admin-verification-top"><div className="rc-admin-person"><span className="rc-admin-recent-avatar">{(item.username || 'U').slice(0, 1).toUpperCase()}</span><div><h2>{item.username}</h2><p>{item.email}</p></div></div><span className="rc-feature-status rc-status-pending">PENDING</span></div>
              <div className="rc-admin-verification-details"><div><small>Institution</small><b>{item.institutionName} ({item.institutionCode})</b></div><div><small>Claim</small><b>{item.claimType?.replaceAll('_', ' ') || item.affiliationType}</b></div><div><small>Department / Program</small><b>{[item.departmentName, item.programName].filter(Boolean).join(' · ') || 'Not provided'}</b></div><div><small>Submitted</small><b>{dateTime(item.submittedAt, language)}</b></div><div><small>Document</small><b>{item.documentContentType || 'Image'} · {formatBytes(item.documentFileSizeBytes)}</b></div><div><small>Record ID</small><b className="rc-admin-record-id">{item.verificationRecordId}</b></div></div>
              <div className="rc-admin-verification-actions"><button data-ico="eye" className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => openDocument(item)} disabled={previewLoading === item.verificationRecordId}>{previewLoading === item.verificationRecordId ? (bn ? 'খোলা হচ্ছে…' : 'Opening…') : (bn ? 'Private ID card দেখুন' : 'View private ID card')}</button><button className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => openAudit(item)}>{bn ? 'Audit history' : 'Audit history'}</button><button data-arrow="right" className="rc-feature-button" type="button" onClick={() => { setDecisionTarget(item); setDecision('APPROVE'); setReason(''); setDecisionError(''); }}>{bn ? 'Decision দিন' : 'Review & decide'}</button></div>
            </article>
          ))}
        </div>
      ) : !error ? <div className="rc-feature-empty"><span className="rc-feature-empty-symbol">✓</span><div><b>{bn ? 'কোনো pending submission নেই' : 'The review queue is clear'}</b><p>{bn ? 'বর্তমানে কোনো ID-card verification Admin review-এর জন্য অপেক্ষা করছে না।' : 'There are currently no ID-card submissions awaiting administrator review.'}</p></div></div> : null}
      <div className="rc-discovery-pagination"><button data-arrow="left" className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => onPage(page - 1)} disabled={loading || page <= 0}>{bn ? 'আগের পৃষ্ঠা' : 'Previous page'}</button><span>{bn ? `Page ${page + 1} / ${Math.max(1, queue?.totalPages || 1)}` : `Page ${page + 1} of ${Math.max(1, queue?.totalPages || 1)}`}</span><button data-arrow="right" className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => onPage(page + 1)} disabled={loading || !queue?.hasNext}>{bn ? 'পরের পৃষ্ঠা' : 'Next page'}</button></div>

      {auditTarget && <div className="rc-feature-inline-audit"><div className="rc-feature-inline-audit-heading"><div><span className="rc-feature-eyebrow">CASE AUDIT</span><h2>{auditTarget.username} · {auditTarget.institutionName}</h2></div><button type="button" className="rc-feature-button rc-feature-button-quiet" onClick={() => { setAuditTarget(null); setAudit(null); }}>Close</button></div>{auditLoading ? <div className="rc-admin-audit-skeleton" aria-busy="true" role="status" aria-label={bn ? 'Audit history লোড হচ্ছে' : 'Loading audit history'}>{Array.from({ length: 3 }, (_, index) => <div className="rc-admin-audit-skeleton-row" key={index}><i className="rc-admin-skeleton-shape rc-admin-skeleton-pill"/><div><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-medium"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-wide"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-short"/></div></div>)}</div> : audit?.items?.length ? audit.items.map((event) => <div className="rc-admin-audit-row" key={event.auditEventId}><span className={`rc-feature-status rc-status-${toneForEvent(event.eventType)}`}>{event.eventType?.replaceAll('_', ' ')}</span><div><b>{event.actorUsername}</b><p>{event.reason || 'No decision reason recorded.'}</p><small>{dateTime(event.occurredAt, language)}</small></div></div>) : <p className="rc-feature-empty-inline">{bn ? 'এই record-এর জন্য audit event নেই।' : 'No audit events have been recorded for this verification record yet.'}</p>}</div>}

      {decisionTarget && <div className="rc-feature-modal-backdrop" role="presentation" onClick={() => !decisionBusy && setDecisionTarget(null)}><form className="rc-feature-modal rc-decision-modal" role="dialog" aria-modal="true" aria-labelledby="rc-decision-title" onSubmit={submitDecision} onClick={(event) => event.stopPropagation()}><button type="button" className="rc-feature-modal-close" onClick={() => setDecisionTarget(null)} disabled={decisionBusy} aria-label="Close">×</button><span className="rc-feature-eyebrow">ADMIN REVIEW DECISION</span><h2 id="rc-decision-title">{bn ? 'Affiliation review decision' : 'Affiliation review decision'}</h2><p>{decisionTarget.username} · {decisionTarget.institutionName}</p><label className="rc-feature-modal-field"><span>{bn ? 'Decision' : 'Decision'}</span><select value={decision} onChange={(event) => setDecision(event.target.value)}><option value="APPROVE">Approve</option><option value="REJECT">Reject</option></select></label><label className="rc-feature-modal-field"><span>{bn ? 'Review reason (১০–১০০০ অক্ষর)' : 'Decision reason (10–1,000 characters)'}</span><textarea value={reason} onChange={(event) => setReason(event.target.value)} rows={5} minLength={10} maxLength={1000} required placeholder={bn ? 'আপনার সিদ্ধান্তের যথাযথ কারণ লিখুন…' : 'Explain the decision clearly and objectively…'} /></label><small>{reason.trim().length}/1000</small>{decisionError && <div className="rc-feature-alert rc-feature-alert-error" role="alert">{decisionError}</div>}<div className="rc-feature-modal-actions"><button type="button" className="rc-feature-button rc-feature-button-quiet" onClick={() => setDecisionTarget(null)} disabled={decisionBusy}>{bn ? 'বাতিল' : 'Cancel'}</button><button data-ico="check" type="submit" className="rc-feature-button" disabled={decisionBusy || reason.trim().length < 10}>{decisionBusy ? (bn ? 'সংরক্ষণ হচ্ছে…' : 'Saving…') : (bn ? 'সিদ্ধান্ত সংরক্ষণ' : 'Save decision')}</button></div></form></div>}

      {preview && <div className="rc-feature-modal-backdrop" role="presentation" onClick={() => setPreview(null)}><section className="rc-feature-modal rc-document-modal" role="dialog" aria-modal="true" aria-labelledby="rc-document-title" onClick={(event) => event.stopPropagation()}><button type="button" className="rc-feature-modal-close" onClick={() => setPreview(null)} aria-label="Close">×</button><span className="rc-feature-eyebrow">PRIVATE DOCUMENT / NO-STORE</span><h2 id="rc-document-title">{preview.item.username} · {preview.item.institutionName}</h2><p>{bn ? 'এই preview শুধু বর্তমান authenticated Admin session-এ দেখানো হচ্ছে।' : 'This preview is available only inside the current authenticated Admin session.'}</p><img src={preview.url} alt="Privately retrieved university verification document" /> <small>{preview.type} · {formatBytes(preview.item.documentFileSizeBytes)}</small></section></div>}
    </div>
  );
}

export function AdminAuditBackend({ cases = [], language = 'en', onNavigate }) {
  const bn = isBn(language);
  const [selectedId, setSelectedId] = useState('');
  const [result, setResult] = useState(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const selectedCase = useMemo(() => cases.find((item) => item.verificationRecordId === selectedId) || null, [cases, selectedId]);

  useEffect(() => {
    if (!selectedId && cases.length) setSelectedId(cases[0].verificationRecordId);
  }, [cases, selectedId]);
  useEffect(() => {
    if (!selectedId) { setResult(null); setLoading(false); setError(''); return undefined; }
    let active = true;
    let loadingTimer = null;
    const requestStartedAt = performance.now();
    const minSkeletonVisibleMs = 360;
    setLoading(true);
    setError('');
    api.getAdminVerificationAudit(selectedId, { page, size: 20 }).then((response) => {
      if (active) setResult(response);
    }).catch((requestError) => {
      if (active) setError(requestError.message || 'Audit history could not be loaded.');
    }).finally(() => {
      if (!active) return;
      const remaining = Math.max(0, minSkeletonVisibleMs - (performance.now() - requestStartedAt));
      loadingTimer = window.setTimeout(() => { if (active) setLoading(false); }, remaining);
    });
    return () => { active = false; if (loadingTimer !== null) window.clearTimeout(loadingTimer); };
  }, [selectedId, page]);

  return (
    <div className="rc-admin-backend-page">
      <div className="rc-feature-page-heading"><div><span className="rc-feature-eyebrow">ADMIN / ACCOUNTABILITY</span><h1>{bn ? 'Affiliation audit history' : 'Affiliation audit history'}</h1><p>{bn ? 'প্রতিটি verification record-এর privileged document view এবং review decision event এখানে দেখা যায়।' : 'Inspect privileged document-view and review-decision events recorded for an individual affiliation verification case.'}</p></div><span className="rc-feature-status rc-status-verified">READ ONLY</span></div>
      <div className="rc-feature-security-banner"><span>◆</span><div><b>{bn ? 'Audit endpoint scope' : 'Audit endpoint scope'}</b><p>{bn ? 'Backend API per verificationRecordId-ভিত্তিক history দেয়; global audit feed বা সব past record-এর search endpoint এখনো নেই। এই session-এ queue থেকে পাওয়া case বেছে নিন।' : 'The current backend exposes audit history by verificationRecordId, not a global audit feed or all-record search. Select a case loaded from the queue during this session.'}</p></div></div>
      {cases.length ? <label className="rc-audit-case-select"><span>{bn ? 'Verification case' : 'Verification case'}</span><select value={selectedId} onChange={(event) => { setSelectedId(event.target.value); setPage(0); }}><option value="">{bn ? 'Case নির্বাচন করুন' : 'Select a case'}</option>{cases.map((item) => <option key={item.verificationRecordId} value={item.verificationRecordId}>{item.username} · {item.institutionName} · {item.verificationRecordId.slice(0, 8)}</option>)}</select></label> : <div className="rc-feature-empty"><span className="rc-feature-empty-symbol">⌕</span><div><b>{bn ? 'এখনো কোনো review case এই session-এ load হয়নি' : 'No review case loaded in this session'}</b><p>{bn ? 'প্রথমে Verification Queue খুলুন। Queue-তে থাকা records থেকে audit history দেখা যাবে।' : 'Open the Verification Queue first. Audit history can then be opened for the verification records returned by the backend.'}</p><button data-arrow="right" className="rc-feature-button" type="button" onClick={() => onNavigate('admin-verification')}>{bn ? 'Verification queue খুলুন' : 'Open verification queue'}</button></div></div>}
      {selectedCase && <section className="rc-admin-audit-case"><div className="rc-admin-audit-case-heading"><div><b>{selectedCase.username}</b><small>{selectedCase.institutionName} · {selectedCase.verificationRecordId}</small></div><span className="rc-feature-status rc-status-pending">{selectedCase.clientDecision || selectedCase.verificationStatus || 'CASE'}</span></div>
        {error && <div className="rc-feature-alert rc-feature-alert-error" role="alert">{error}</div>}
        {loading ? <div className="rc-admin-audit-skeleton" aria-busy="true" role="status" aria-label={bn ? 'Audit event লোড হচ্ছে' : 'Loading audit events'}>{Array.from({ length: 4 }, (_, index) => <article className="rc-admin-audit-skeleton-row" key={index}><i className="rc-admin-skeleton-shape rc-admin-audit-skeleton-badge"/><div><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-medium"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-wide"/><i className="rc-admin-skeleton-shape rc-admin-skeleton-line rc-admin-skeleton-line-short"/></div></article>)}<span className="rc-admin-sr-only">{bn ? 'নিরাপদ backend থেকে audit event আনা হচ্ছে।' : 'Audit events are being fetched from the protected backend.'}</span></div> : result?.items?.length ? <div className="rc-admin-audit-list">{result.items.map((event) => <article className="rc-admin-audit-row" key={event.auditEventId}><span className={`rc-feature-status rc-status-${event.eventType === 'DECISION_APPROVED' ? 'verified' : event.eventType === 'DECISION_REJECTED' ? 'rejected' : 'pending'}`}>{event.eventType?.replaceAll('_', ' ')}</span><div><b>{event.actorUsername}</b><p>{event.reason || (bn ? 'কোনো কারণ সংরক্ষিত নেই।' : 'No reason attached to this event.')}</p><small>{dateTime(event.occurredAt, language)} · Event ID {event.auditEventId}</small></div></article>)}</div> : !error ? <div className="rc-feature-empty-inline">{bn ? 'এই verification record-এর জন্য audit event নেই।' : 'No audit events have been recorded for this verification record yet.'}</div> : null}
        <div className="rc-discovery-pagination"><button data-arrow="left" className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={loading || page <= 0}>{bn ? 'আগের' : 'Previous'}</button><span>{bn ? `Page ${page + 1} / ${Math.max(1, result?.totalPages || 1)}` : `Page ${page + 1} of ${Math.max(1, result?.totalPages || 1)}`}</span><button data-arrow="right" className="rc-feature-button rc-feature-button-quiet" type="button" onClick={() => setPage((current) => current + 1)} disabled={loading || !result?.hasNext}>{bn ? 'পরের' : 'Next'}</button></div>
      </section>}
    </div>
  );
}


export function AdminCollaborationRequestAuditPage({ language = 'en' }) {
  const bn = isBn(language);
  const emptyFilters = { requestType: '', requestId: '', actorUserId: '', actorUsername: '', occurredFrom: '', occurredTo: '' };
  const [draftFilters, setDraftFilters] = useState(emptyFilters);
  const [filters, setFilters] = useState(emptyFilters);
  const [page, setPage] = useState(0);
  const [refreshToken, setRefreshToken] = useState(0);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    const toIso = (value) => value ? new Date(value).toISOString() : undefined;
    api.getAdminCollaborationRequestAuditHistory({
      ...filters,
      requestType: filters.requestType || undefined,
      requestId: filters.requestId.trim() || undefined,
      actorUserId: filters.actorUserId.trim() || undefined,
      actorUsername: filters.actorUsername.trim() || undefined,
      occurredFrom: toIso(filters.occurredFrom),
      occurredTo: toIso(filters.occurredTo),
      page,
      size: 20,
    }).then((data) => {
      if (active) setResult(data);
    }).catch((requestError) => {
      if (active) {
        setResult(null);
        setError(requestError?.message || (bn ? 'Audit history load করা যায়নি।' : 'Could not load collaboration audit history.'));
      }
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [filters, page, bn, refreshToken]);

  const updateFilter = (field, value) => setDraftFilters((current) => ({ ...current, [field]: value }));
  const applyFilters = () => {
    if (draftFilters.occurredFrom && draftFilters.occurredTo && new Date(draftFilters.occurredFrom) > new Date(draftFilters.occurredTo)) return;
    setPage(0);
    setFilters({ ...draftFilters });
    setRefreshToken((current) => current + 1);
  };
  const resetFilters = () => { setDraftFilters(emptyFilters); setFilters(emptyFilters); setPage(0); setRefreshToken((current) => current + 1); };
  const requestLabel = (type) => ({
    OPPORTUNITY_APPLICATION: bn ? 'Opportunity application' : 'Opportunity application',
    OPPORTUNITY_INVITATION: bn ? 'Opportunity invitation' : 'Opportunity invitation',
    RESEARCH_PROJECT_INVITATION: bn ? 'Project invitation' : 'Project invitation',
  })[type] || type;
  const statusLabel = (value) => value || (bn ? 'শুরু' : 'Initial event');

  return (
    <div className="rc-admin-collaboration-audit">
      <header className="rc-feature-page-heading">
        <div>
          <span className="rc-feature-eyebrow">ADMIN · IMMUTABLE WORKFLOW HISTORY</span>
          <h1>{bn ? 'Collaboration Request Audit History' : 'Collaboration Request Audit History'}</h1>
          <p>{bn ? 'Application ও invitation-এর status পরিবর্তনের read-only ইতিহাস।' : 'Read-only history of Opportunity Application and invitation state transitions.'}</p>
        </div>
        <span className="rc-feature-live-indicator"><i />{bn ? 'Protected Admin API' : 'Protected Admin API'}</span>
      </header>

      <section className="rc-collab-audit-security" role="note">
        <span aria-hidden="true">◆</span>
        <div><b>{bn ? 'Append-only audit records' : 'Append-only audit records'}</b><p>{bn ? 'এখানে কোনো audit event edit বা delete করা যায় না। প্রতিটি record request-এর actor, status transition, timestamp ও optional note snapshot দেখায়।' : 'Audit events cannot be edited or deleted here. Each record shows the actor, status transition, timestamp and optional note snapshot.'}</p></div>
      </section>

      <section className="rc-collab-audit-filters" aria-label={bn ? 'Audit filters' : 'Audit filters'}>
        <div className="rc-collab-audit-section-heading"><div><span className="rc-feature-eyebrow">SEARCH & FILTER</span><h2>{bn ? 'Audit records filter করুন' : 'Filter audit records'}</h2></div><button type="button" className="rc-feature-button rc-feature-button-quiet" onClick={resetFilters}>{bn ? 'সব filter মুছুন' : 'Clear filters'}</button></div>
        <div className="rc-collab-audit-filter-grid">
          <label><span>{bn ? 'Request type' : 'Request type'}</span><select value={draftFilters.requestType} onChange={(event) => updateFilter('requestType', event.target.value)}><option value="">{bn ? 'সব ধরনের request' : 'All request types'}</option><option value="OPPORTUNITY_APPLICATION">Opportunity application</option><option value="OPPORTUNITY_INVITATION">Opportunity invitation</option><option value="RESEARCH_PROJECT_INVITATION">Project invitation</option></select></label>
          <label><span>{bn ? 'Request ID' : 'Request ID'}</span><input value={draftFilters.requestId} onChange={(event) => updateFilter('requestId', event.target.value)} placeholder="UUID" /></label>
          <label><span>{bn ? 'Actor username' : 'Actor username'}</span><input value={draftFilters.actorUsername} onChange={(event) => updateFilter('actorUsername', event.target.value)} maxLength={32} placeholder={bn ? 'Username দিয়ে খুঁজুন' : 'Search by username'} /></label>
          <label><span>{bn ? 'Actor user ID' : 'Actor user ID'}</span><input value={draftFilters.actorUserId} onChange={(event) => updateFilter('actorUserId', event.target.value)} placeholder="UUID" /></label>
          <label><span>{bn ? 'From' : 'From'}</span><input type="datetime-local" value={draftFilters.occurredFrom} onChange={(event) => updateFilter('occurredFrom', event.target.value)} /></label>
          <label><span>{bn ? 'To' : 'To'}</span><input type="datetime-local" value={draftFilters.occurredTo} onChange={(event) => updateFilter('occurredTo', event.target.value)} /></label>
        </div>
        {draftFilters.occurredFrom && draftFilters.occurredTo && new Date(draftFilters.occurredFrom) > new Date(draftFilters.occurredTo) && <p className="rc-collab-audit-inline-error" role="alert">{bn ? 'From সময় To সময়ের পরে হতে পারবে না।' : 'The start time cannot be later than the end time.'}</p>}
        <div className="rc-collab-audit-filter-actions"><button type="button" className="rc-feature-button" onClick={applyFilters} disabled={!!(draftFilters.occurredFrom && draftFilters.occurredTo && new Date(draftFilters.occurredFrom) > new Date(draftFilters.occurredTo))}>{bn ? 'Filter apply করুন' : 'Apply filters'}</button></div>
      </section>

      <section className="rc-collab-audit-results">
        <div className="rc-collab-audit-section-heading"><div><span className="rc-feature-eyebrow">AUDIT HISTORY</span><h2>{bn ? 'সংরক্ষিত event' : 'Recorded events'}</h2></div><span className="rc-collab-audit-total">{result?.totalElements ?? '—'} {bn ? 'টি event' : 'events'}</span></div>
        {error && <div className="rc-feature-alert rc-feature-alert-error" role="alert">{error}<button type="button" onClick={() => setRefreshToken((current) => current + 1)}> {bn ? 'আবার চেষ্টা' : 'Retry'}</button></div>}
        {loading ? <div className="rc-collab-audit-loading" role="status">{bn ? 'Audit history load হচ্ছে…' : 'Loading audit history…'}</div> : result?.items?.length ? <div className="rc-collab-audit-list">{result.items.map((event) => <article className="rc-collab-audit-card" key={event.auditEventId}>
          <div className="rc-collab-audit-card-top"><span className="rc-feature-status rc-status-pending">{requestLabel(event.requestType)}</span><time>{dateTime(event.occurredAt, language)}</time></div>
          <div className="rc-collab-audit-transition"><span>{statusLabel(event.fromStatus)}</span><b aria-hidden="true">→</b><strong>{event.toStatus}</strong></div>
          <div className="rc-collab-audit-meta"><span><small>{bn ? 'Actor username snapshot' : 'Actor username snapshot'}</small><b>{event.actorUsername}</b><code>{event.actorUserId}</code></span><span><small>{bn ? 'Request ID' : 'Request ID'}</small><code>{event.requestId}</code></span></div>
          {event.note && <div className="rc-collab-audit-note"><small>{bn ? 'সংরক্ষিত note' : 'Recorded note'}</small><p>{event.note}</p></div>}
          <small className="rc-collab-audit-event-id">Event ID · {event.auditEventId}</small>
        </article>)}</div> : !error ? <div className="rc-feature-empty-inline">{bn ? 'এই filter অনুযায়ী কোনো audit event পাওয়া যায়নি।' : 'No audit events match these filters.'}</div> : null}
        <div className="rc-collab-audit-pagination"><button type="button" className="rc-feature-button rc-feature-button-quiet" onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={loading || page <= 0}>{bn ? 'আগের' : 'Previous'}</button><span>{bn ? `Page ${page + 1} / ${Math.max(1, result?.totalPages || 1)}` : `Page ${page + 1} of ${Math.max(1, result?.totalPages || 1)}`}</span><button type="button" className="rc-feature-button rc-feature-button-quiet" onClick={() => setPage((current) => current + 1)} disabled={loading || !result || result.last}>{bn ? 'পরের' : 'Next'}</button></div>
      </section>
    </div>
  );
}


export function BackendNotificationsNotice({ language = 'en', isAdmin = false }) {
  const bn = isBn(language);
  return (
    <div className="rc-backend-notifications">
      <div className="rc-feature-page-heading">
        <div><span className="rc-feature-eyebrow">ACCOUNT NOTIFICATIONS</span><h1>{bn ? 'নোটিফিকেশন' : 'Notifications'}</h1><p>{bn ? 'Backend-এ থাকা notification behavior ও বর্তমান সীমাবদ্ধতা এখানে দেখানো হচ্ছে।' : 'A transparent view of the notification behavior currently provided by the backend.'}</p></div>
        <span className="rc-feature-live-indicator"><i />{bn ? 'Backend status' : 'Backend status'}</span>
      </div>
      <section className="rc-notification-status-card">
        <span className="rc-notification-status-icon">✉</span>
        <div><span className="rc-feature-eyebrow">AFFILIATION VERIFICATION</span><h2>{bn ? 'Email decision notifications' : 'Affiliation decision emails'}</h2><p>{isAdmin
          ? (bn ? 'আপনি কোনো affiliation approve বা reject করলে backend affected student/faculty account-এর registered email-এ status notification queue করে।' : 'When you approve or reject an affiliation, the backend queues a status email to the affected student or faculty member.')
          : (bn ? 'Admin আপনার affiliation approve বা reject করলে backend আপনার registered account email-এ decision notification queue করে।' : 'When an Admin approves or rejects your affiliation, the backend queues a decision notification to your registered account email.')}</p><span className="rc-feature-status rc-status-verified">{bn ? 'Server managed' : 'Server managed'}</span></div>
      </section>
      <div className="rc-feature-security-banner"><span>◆</span><div><b>{bn ? 'Privacy ও delivery' : 'Privacy and delivery'}</b><p>{bn ? 'Email-এ verification status এবং rejection হলে review reason থাকতে পারে। ID-card image বা card number email-এ পাঠানো হয় না। Delivery backend outbox ও SMTP configuration-এর ওপর নির্ভর করে।' : 'The email may include the verification status and, for a rejection, the review reason. ID-card images and card numbers are not included. Delivery depends on the backend outbox worker and SMTP configuration.'}</p></div></div>
      <div className="rc-feature-empty"><span className="rc-feature-empty-symbol">i</span><div><b>{bn ? 'In-app inbox এখনো backend-এ নেই' : 'In-app notification inbox is not implemented yet'}</b><p>{bn ? 'বর্তমান backend-এ notification list/read/unread বা notification preference endpoint নেই। তাই এই page কোনো sample/fake notification দেখায় না।' : 'The current backend does not expose notification list, read/unread or notification-preference endpoints. This page therefore does not display sample or fabricated notifications.'}</p></div></div>
    </div>
  );
}


export function PrototypePageNotice({ page, language = 'en' }) {
  const bn = isBn(language);
  const labels = {
    opportunities: bn ? 'Research opportunities' : 'Research opportunities',
    matches: bn ? 'Smart matches' : 'Smart matches',
    projects: bn ? 'Projects & teams' : 'Projects & teams',
    requests: bn ? 'Collaboration requests' : 'Collaboration requests',
    messages: bn ? 'Messages' : 'Messages',
    feedback: bn ? 'Reputation & feedback' : 'Reputation & feedback',
    portfolio: bn ? 'Research portfolio' : 'Research portfolio',
    saved: bn ? 'Saved items' : 'Saved items',
  };
  return (
    <div className="rc-prototype-page-notice" role="note">
      <span>PROTOTYPE</span>
      <div><b>{labels[page] || 'Collaboration workspace'} · {bn ? 'এখনো backend-connected নয়' : 'not connected to the backend yet'}</b><p>{bn ? 'এই page-এর sample data ও actions শুধু frontend preview-তে থাকে; account বা database-এ সংরক্ষিত হয় না। Backend API তৈরি হলে এখানে real data integration করা হবে।' : 'The sample data and actions on this page are local frontend preview only; they are not saved to your account or database. This page will be connected when its backend APIs are implemented.'}</p></div>
    </div>
  );
}
