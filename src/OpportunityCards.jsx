import React, { useEffect, useRef, useState } from 'react';

/* One opportunity card for the whole app — signed-out marketplace and signed-in live page share it.
   Colour carries meaning: publisher name (highlighted), skill/tool category, fit score, deadline urgency. */

const L = {
  en: { publishedBy: 'Published by', verified: 'Verified', skills: 'Skills & tools', roles: 'Open roles', openings: 'Openings', commitment: 'Commitment', duration: 'Duration', deadline: 'Deadline',
    fit: 'Research fit', why: 'Why this fit', save: 'Save opportunity', saved: 'Saved', closed: 'Closed', today: 'Closes today', days: (n) => `${n} day${n === 1 ? '' : 's'} left`, applicants: (n) => `${n} applicants`,
    noSkills: 'No specific tools listed', matchTip: 'Matches your profile', completeProfile: 'Add skills and interests to your profile to see your fit.', openProfile: 'Complete profile', notSpecified: 'See details',
    open: (n) => `${n} open`, hrs: (n) => `${n} hrs / week`, weeks: (n) => `${n} weeks`, derived: 'Estimated in your browser from your profile and this post. It is a guide, not a ranking.' },
  bn: { publishedBy: 'প্রকাশক', verified: 'Verified', skills: 'দক্ষতা ও টুলস', roles: 'খোলা রোল', openings: 'ওপেনিং', commitment: 'সময়', duration: 'সময়কাল', deadline: 'ডেডলাইন',
    fit: 'রিসার্চ ফিট', why: 'কেন এই ফিট', save: 'সেভ করুন', saved: 'সেভ হয়েছে', closed: 'বন্ধ', today: 'আজ শেষ', days: (n) => `${n} দিন বাকি`, applicants: (n) => `${n} জন আবেদনকারী`,
    noSkills: 'নির্দিষ্ট টুল উল্লেখ নেই', matchTip: 'আপনার প্রোফাইলের সঙ্গে মেলে', completeProfile: 'ফিট দেখতে প্রোফাইলে skills ও interests যোগ করুন।', openProfile: 'প্রোফাইল সম্পূর্ণ করুন', notSpecified: 'বিস্তারিত দেখুন',
    open: (n) => `${n} খোলা`, hrs: (n) => `${n} ঘণ্টা / সপ্তাহ`, weeks: (n) => `${n} সপ্তাহ`, derived: 'আপনার প্রোফাইল ও পোস্ট থেকে ব্রাউজারে হিসাব করা। এটি একটি নির্দেশনা, র‍্যাংকিং নয়।' },
};

/* ── colour system ─────────────────────────────────────────────────── */
export const CATS = { lang: '#7480f0', ml: '#a98af0', web: '#4ea8de', hw: '#e2a94a', data: '#35b58c', method: '#e0657b', other: '#8a93a6' };
const PUBLISHER_COLORS = ['#7480f0', '#35b58c', '#e2a94a', '#e0657b', '#4ea8de', '#a98af0'];
const hashOf = (text = '') => [...String(text)].reduce((h, c) => ((h * 31) + c.charCodeAt(0)) >>> 0, 7);
export const publisherColor = (name) => PUBLISHER_COLORS[hashOf(name) % PUBLISHER_COLORS.length];
const fitColor = (s) => (s >= 80 ? '#35b58c' : s >= 60 ? '#7480f0' : s >= 40 ? '#e2a94a' : '#8a93a6');
const initials = (name = '') => name.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]?.toUpperCase()).join('') || 'RG';

/* label, category, aliases… */
const VOCAB = [
  ['Python', 'lang'], ['Java', 'lang'], ['JavaScript', 'lang', 'js'], ['TypeScript', 'lang'], ['C++', 'lang'], ['MATLAB', 'lang'], ['Kotlin', 'lang'], ['Dart', 'lang'], ['SQL', 'data'],
  ['Machine Learning', 'ml', 'ml'], ['Deep Learning', 'ml'], ['NLP', 'ml', 'natural language processing'], ['LLM', 'ml', 'large language model'], ['Computer Vision', 'ml'], ['TensorFlow', 'ml'], ['PyTorch', 'ml'],
  ['Scikit-learn', 'ml', 'sklearn'], ['Embeddings', 'ml'], ['Explainable AI', 'ml', 'xai'], ['Speech', 'ml', 'asr', 'tts'], ['Reinforcement Learning', 'ml'],
  ['React', 'web'], ['Node.js', 'web', 'nodejs'], ['Spring Boot', 'web'], ['FastAPI', 'web'], ['Django', 'web'], ['Flutter', 'web'], ['Android', 'web'], ['Docker', 'web'], ['Git', 'web'], ['REST API', 'web', 'rest api'], ['UI/UX', 'web', 'ux', 'figma'], ['Cloud', 'web', 'aws', 'azure'],
  ['IoT', 'hw'], ['Arduino', 'hw'], ['Raspberry Pi', 'hw'], ['ESP32', 'hw'], ['Sensors', 'hw', 'sensor'], ['Embedded', 'hw'], ['Robotics', 'hw', 'ros'], ['FPGA', 'hw', 'verilog'], ['Networking', 'hw', 'packet tracer'],
  ['Data Analysis', 'data', 'data analytics'], ['Statistics', 'data', 'statistical'], ['Pandas', 'data'], ['NumPy', 'data'], ['Data Visualization', 'data', 'tableau', 'power bi'], ['Excel', 'data'], ['GIS', 'data'], ['Bioinformatics', 'data', 'genomics'],
  ['Literature Review', 'method'], ['Academic Writing', 'method', 'scientific writing', 'paper writing'], ['LaTeX', 'method'], ['Survey Design', 'method', 'survey'], ['Qualitative Research', 'method', 'interview'], ['Experiment Design', 'method', 'experiment'], ['Simulation', 'method'], ['Ethics', 'method', 'irb'],
];
const esc = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const hasTerm = (text, term) => { const t = String(term || '').trim().toLowerCase(); return t.length > 1 && new RegExp(`(^|[^a-z0-9+#])${esc(t)}($|[^a-z0-9+#])`, 'i').test(text); };
export const catOf = (label) => { const l = String(label).toLowerCase(); const v = VOCAB.find(([n, , ...al]) => n.toLowerCase() === l || al.includes(l)); return v ? v[1] : 'other'; };

const toTerms = (value) => {
  const raw = Array.isArray(value) ? value : typeof value === 'string' ? value.split(/[,;\n|]/) : [];
  const out = []; const seen = new Set();
  raw.forEach((x) => { const t = (typeof x === 'string' ? x : x?.name || x?.label || x?.value || x?.title || '').trim(); if (t.length > 1 && !seen.has(t.toLowerCase())) { seen.add(t.toLowerCase()); out.push(t); } });
  return out;
};
export const profileTerms = (profile) => profile ? { skills: [...toTerms(profile.skills), ...toTerms(profile.researchTools), ...toTerms(profile.researchMethods)], interests: [...toTerms(profile.fieldsOfInterest), ...toTerms(profile.workingAreas)] } : { skills: [], interests: [] };

function detectSkills(text, profSkills) {
  const low = text.toLowerCase(); const prof = new Set(profSkills.map((s) => s.toLowerCase())); const found = []; const used = new Set();
  VOCAB.forEach(([label, cat, ...aliases]) => {
    if ([label, ...aliases].some((t) => hasTerm(low, t))) { const matched = [label, ...aliases].some((t) => prof.has(t.toLowerCase())); found.push({ label, cat, matched }); [label, ...aliases].forEach((t) => used.add(t.toLowerCase())); }
  });
  profSkills.forEach((s) => { if (!used.has(s.toLowerCase()) && hasTerm(low, s)) found.push({ label: s, cat: catOf(s), matched: true }); });
  return found.sort((a, b) => Number(b.matched) - Number(a.matched));
}

/* ── view-model builders ───────────────────────────────────────────── */
const day = 86400000;
export function fromMockOpportunity(item, match, lang = 'en') {
  const bn = lang === 'bn'; const factorName = { topic: bn ? 'বিষয়' : 'Topic', skills: L[lang]?.skills || 'Skills & tools', availability: bn ? 'সময়' : 'Availability', goal: bn ? 'লক্ষ্য' : 'Goal alignment' };
  return {
    id: item.id, title: item.title, summary: item.description, area: item.topic, stage: item.stage, status: item.status || 'Open',
    publisher: { name: item.creator || 'Research Gate', tag: item.role, verified: Boolean(item.verified), org: item.department },
    skills: (item.skills || []).map((label) => ({ label, cat: catOf(label), matched: false })), roles: null,
    openings: Number(item.openings) || 0, commitment: item.commitment, duration: item.duration, deadline: item.deadline, deadlineMs: Date.parse(item.deadline), applicants: item.applicants,
    fit: match ? { score: match.score, summary: match.summary?.[lang] || match.summary?.en, factors: (match.factors || []).map((f) => ({ label: factorName[f.key] || f.key, score: f.score, detail: f.detail?.[lang] || f.detail?.en })), note: match.caveat?.[lang] || match.caveat?.en } : null,
  };
}

export function buildBackendView(item, details, profile, lang = 'en') {
  const d = { ...item, ...(details || {}) }; const t = L[lang] || L.en;
  const roles = (d.roles || []).map((r) => ({ name: r.roleName, open: Math.max(0, (r.openingsTotal || 0) - (r.filledOpenings || 0)), total: r.openingsTotal || 0 }));
  const openings = roles.reduce((s, r) => s + r.open, 0);
  const text = [d.title, d.summary, d.researchArea, d.expectedTasks, d.expectedDeliverables, d.problemStatement, ...(d.roles || []).flatMap((r) => [r.roleName, r.roleDescription, r.responsibilities])].filter(Boolean).join(' \n ').replace(/_/g, ' ');
  const prof = profileTerms(profile);
  const skills = detectSkills(text, prof.skills);
  const area = String(d.researchArea || '').replace(/_/g, ' ');
  const hasProfile = prof.skills.length + prof.interests.length > 0;
  let fit = null;
  if (hasProfile) {
    const low = `${text} ${area}`.toLowerCase();
    const matchedSkills = skills.filter((s) => s.matched).map((s) => s.label);
    const matchedInterests = prof.interests.filter((i) => hasTerm(low, i) || i.toLowerCase().split(/\s+/).some((w) => w.length >= 5 && low.includes(w)));
    const sPart = Math.min(1, matchedSkills.length / 3), iPart = Math.min(1, matchedInterests.length / 2), oPart = openings > 0 ? 1 : 0;
    fit = {
      score: Math.round(100 * (0.5 * sPart + 0.35 * iPart + 0.15 * oPart)),
      factors: [
        { label: t.skills, score: Math.round(sPart * 100), detail: matchedSkills.length ? matchedSkills.join(', ') : (lang === 'bn' ? 'আপনার তালিকার সঙ্গে মিল পাওয়া যায়নি' : 'No overlap with the skills on your profile') },
        { label: lang === 'bn' ? 'আগ্রহ ও কাজের ক্ষেত্র' : 'Interests & working areas', score: Math.round(iPart * 100), detail: matchedInterests.length ? matchedInterests.join(', ') : (lang === 'bn' ? 'মিল পাওয়া যায়নি' : 'No overlap with your listed interests') },
        { label: t.roles, score: oPart * 100, detail: openings > 0 ? t.open(openings) : t.closed },
      ],
      note: t.derived,
    };
  }
  return {
    id: d.id, title: d.title, summary: d.summary, area, stage: String(d.projectStage || '').replace(/_/g, ' ').toLowerCase(), status: 'Open',
    publisher: { name: d.creator?.displayName || d.creator?.username || 'Researcher', tag: d.creator?.role || '', verified: true, org: d.creator?.departmentName || d.creator?.department || '' },
    skills, roles, openings,
    commitment: d.expectedCommitmentHoursPerWeek ? t.hrs(d.expectedCommitmentHoursPerWeek) : '', duration: d.durationWeeks ? t.weeks(d.durationWeeks) : '',
    deadline: d.applicationDeadlineAt, deadlineMs: d.applicationDeadlineAt ? Date.parse(d.applicationDeadlineAt) : NaN, applicants: d.applicantCount ?? d.applicationCount,
    fit, needsProfile: !hasProfile, detailsReady: Boolean(details),
  };
}

/* details cache: search results are summaries, so fetch each brief once (4 at a time) for richer cards */
const cache = new Map();
export const clearOpportunityDetails = () => cache.clear();
export function useOpportunityDetails(items, fetcher) {
  const [, tick] = useState(0);
  useEffect(() => {
    let alive = true; const todo = items.filter((i) => i && !cache.has(i.id)); let idx = 0;
    const worker = async () => { while (idx < todo.length) { const it = todo[idx++]; try { cache.set(it.id, await fetcher(it.id)); } catch { cache.set(it.id, null); } if (alive) tick((n) => n + 1); } };
    Promise.all([worker(), worker(), worker(), worker()]);
    return () => { alive = false; };
  }, [items, fetcher]);
  return { get: (id) => cache.get(id) || null, loading: (id) => !cache.has(id), pending: items.some((i) => !cache.has(i.id)) };
}

/* ── small pieces ──────────────────────────────────────────────────── */
function useInView(threshold = 0.2) {
  const ref = useRef(null); const [seen, setSeen] = useState(false);
  useEffect(() => { const el = ref.current; if (!el || seen) return undefined; if (typeof IntersectionObserver === 'undefined') { setSeen(true); return undefined; }
    const io = new IntersectionObserver(([e]) => { if (e.isIntersecting) { setSeen(true); io.disconnect(); } }, { threshold }); io.observe(el); return () => io.disconnect(); }, [seen, threshold]);
  return [ref, seen];
}
function useCount(target, run, duration = 1300) {
  const [v, setV] = useState(0);
  useEffect(() => { if (!run || !Number.isFinite(target)) return undefined;
    if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) { setV(target); return undefined; }
    const t0 = performance.now(); let f = 0; const tick = (n) => { const p = Math.min(1, (n - t0) / duration); setV(target * (p >= 1 ? 1 : 1 - Math.pow(2, -10 * p))); if (p < 1) f = requestAnimationFrame(tick); }; f = requestAnimationFrame(tick); return () => cancelAnimationFrame(f); }, [target, run, duration]);
  return Math.round(v);
}
const IC = { bookmark: 'M7 4h10a1 1 0 0 1 1 1v15l-6-3.6L6 20V5a1 1 0 0 1 1-1Z', check: 'M5 12.5l4.2 4.2L19 7', clock: 'M12 7v5l3 2m6-2a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z', users: 'M16 19v-1.5a3.5 3.5 0 0 0-3.5-3.5h-5A3.5 3.5 0 0 0 4 17.5V19M10 11a3.2 3.2 0 1 0 0-6.4A3.2 3.2 0 0 0 10 11Z', cal: 'M7 3v3m10-3v3M4 9h16M5 5h14a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1Z', hourglass: 'M7 3h10M7 21h10M8 3c0 5 8 5 8 9s-8 4-8 9m8-18c0 5-8 5-8 9s8 4 8 9', chev: 'M6 9l6 6 6-6', arrow: 'M7 17L17 7M9 7h8v8', spark: 'M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8L12 3Z', shield: 'M12 3l7 2.8v5.4c0 4.2-2.7 7.5-7 9.3-4.3-1.8-7-5.1-7-9.3V5.8L12 3Zm-3 8.5l2.2 2.2L15.5 9.5' };
const I = ({ n, s = 15 }) => <svg viewBox="0 0 24 24" width={s} height={s} fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={IC[n]} /></svg>;

function FitRing({ score, seen }) {
  const r = 24, c = 2 * Math.PI * r; const n = useCount(score, seen); const col = fitColor(score);
  return (
    <div className="oc-ring" style={{ '--fc': col }} aria-label={`${score}%`}>
      <svg viewBox="0 0 60 60" aria-hidden="true"><circle className="oc-ring-track" cx="30" cy="30" r={r} /><circle className="oc-ring-val" cx="30" cy="30" r={r} strokeDasharray={c} strokeDashoffset={seen ? c * (1 - score / 100) : c} /></svg>
      <b>{n}<i>%</i></b>
    </div>
  );
}

function deadlineInfo(ms, raw, lang) {
  const t = L[lang] || L.en;
  if (!Number.isFinite(ms)) return { text: raw ? String(raw) : t.notSpecified, tone: '' };
  const diff = Math.ceil((ms - Date.now()) / day);
  const date = new Date(ms).toLocaleDateString(lang === 'bn' ? 'bn-BD' : 'en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
  if (diff < 0) return { text: t.closed, sub: date, tone: 'closed' };
  if (diff === 0) return { text: t.today, sub: date, tone: 'urgent' };
  if (diff <= 3) return { text: t.days(diff), sub: date, tone: 'urgent' };
  if (diff <= 10) return { text: t.days(diff), sub: date, tone: 'soon' };
  return { text: date, sub: t.days(diff), tone: '' };
}

/* ── the card ──────────────────────────────────────────────────────── */
export function OpportunityCardView({ view, lang = 'en', index = 0, saved = false, onSave, saveBusy = false, onOpen, onCta, ctaLabel, applied = false, busy = false, compact = false, detailsLoading = false, onCompleteProfile }) {
  const t = L[lang] || L.en; const [ref, seen] = useInView(0.15); const [open, setOpen] = useState(false);
  const pub = view.publisher || {}; const pc = publisherColor(pub.name); const dl = deadlineInfo(view.deadlineMs, view.deadline, lang);
  const spot = (e) => { const b = e.currentTarget.getBoundingClientRect(); e.currentTarget.style.setProperty('--sx', `${e.clientX - b.left}px`); e.currentTarget.style.setProperty('--sy', `${e.clientY - b.top}px`); };
  const shown = view.skills.slice(0, compact ? 3 : 5); const extra = view.skills.length - shown.length;
  const facts = [
    ['users', t.openings, view.openings ? String(view.openings) : t.closed, view.roles ? '' : ''],
    ['clock', t.commitment, view.commitment || t.notSpecified],
    ['hourglass', t.duration, view.duration || t.notSpecified],
    ['cal', t.deadline, dl.text, dl.sub, dl.tone],
  ];
  return (
    <article ref={ref} className={`oc-card ${seen ? 'is-in' : ''} ${compact ? 'is-compact' : ''}`} style={{ '--pub': pc, '--i': index % 6 }} onPointerMove={spot}>
      <header className="oc-top">
        <span className="oc-chip oc-chip-status"><i />{view.status}</span>
        {view.area && <span className="oc-chip">{view.area}</span>}
        {view.stage && <span className="oc-chip oc-chip-ghost">{view.stage}</span>}
        <button type="button" className={`oc-save ${saved ? 'is-saved' : ''}`} onClick={onSave} disabled={saveBusy} aria-busy={saveBusy} aria-pressed={saved} aria-label={saved ? t.saved : t.save} title={saved ? t.saved : t.save}><I n="bookmark" s={17} /></button>
      </header>

      <div className="oc-publisher">
        <span className="oc-avatar" aria-hidden="true">{initials(pub.name)}</span>
        <div>
          <small>{t.publishedBy}</small>
          <b className="oc-pub-name">{pub.name}{pub.verified && <em title={t.verified}><I n="check" s={11} /></em>}</b>
          {(pub.tag || pub.org) && <span className="oc-pub-meta">{[pub.tag, pub.org].filter(Boolean).join(' · ')}</span>}
        </div>
      </div>

      <button type="button" className="oc-title" onClick={onOpen} disabled={busy}>{view.title}</button>
      <p className="oc-summary">{view.summary}</p>

      <section className="oc-block" aria-label={t.skills}>
        <span className="oc-label">{t.skills}</span>
        <div className="oc-chips">
          {detailsLoading && !shown.length ? [58, 82, 66].map((w) => <i className="oc-skel" key={w} style={{ width: w }} />)
            : shown.length ? <>
              {shown.map((s) => <span key={s.label} className={`oc-skill ${s.matched ? 'is-match' : ''}`} style={{ '--sc': CATS[s.cat] || CATS.other }} title={s.matched ? t.matchTip : undefined}>{s.matched && <I n="check" s={11} />}{s.label}</span>)}
              {extra > 0 && <span className="oc-skill oc-more">+{extra}</span>}
            </> : <span className="oc-none">{t.noSkills}</span>}
        </div>
      </section>

      {view.roles?.length > 0 && !compact && (
        <section className="oc-block" aria-label={t.roles}>
          <span className="oc-label">{t.roles}</span>
          <ul className="oc-roles">{view.roles.slice(0, 3).map((r) => (
            <li key={r.name}><span>{r.name}</span><span className="oc-dots" aria-hidden="true">{Array.from({ length: Math.min(r.total, 6) }, (_, k) => <i key={k} className={k < r.total - r.open ? 'is-filled' : ''} />)}</span><b>{t.open(r.open)}</b></li>
          ))}</ul>
        </section>
      )}

      <dl className="oc-facts">
        {facts.map(([ic, label, value, sub, tone]) => (
          <div key={label} className={tone ? `is-${tone}` : ''}><dt><I n={ic} s={13} />{label}</dt><dd>{value}{sub && <small>{sub}</small>}</dd></div>
        ))}
      </dl>

      <footer className="oc-foot">
        {view.fit ? (
          <button type="button" className={`oc-fit ${open ? 'is-open' : ''}`} onClick={() => setOpen((v) => !v)} aria-expanded={open}>
            <FitRing score={view.fit.score} seen={seen} />
            <span><b>{t.fit}</b><em>{t.why}<I n="chev" s={13} /></em></span>
          </button>
        ) : view.needsProfile ? (
          <button type="button" className="oc-fit oc-fit-empty" onClick={onCompleteProfile || undefined} disabled={!onCompleteProfile}>
            <span className="oc-ring oc-ring-empty"><I n="spark" s={20} /></span><span><b>{t.fit}</b><em>{t.openProfile}</em></span>
          </button>
        ) : <span />}
        <button type="button" className={`oc-cta ${applied ? 'is-applied' : ''}`} onClick={onCta || onOpen} disabled={busy}>{ctaLabel}{applied ? <I n="check" s={15} /> : <I n="arrow" s={15} />}</button>
      </footer>

      {(view.fit || view.needsProfile) && (
        <div className={`oc-why ${open ? 'is-open' : ''}`}><div>
          {view.fit ? <>
            {view.fit.summary && <p>{view.fit.summary}</p>}
            <ul>{view.fit.factors.map((f) => <li key={f.label}><span>{f.label}<b>{f.score}%</b></span><i><u style={{ width: open ? `${f.score}%` : 0, background: fitColor(f.score) }} /></i><small>{f.detail}</small></li>)}</ul>
            {view.fit.note && <p className="oc-note">{view.fit.note}</p>}
          </> : <p>{t.completeProfile}</p>}
        </div></div>
      )}
      {view.applicants != null && !compact && <div className="oc-applicants"><I n="users" s={13} />{t.applicants(view.applicants)}</div>}
    </article>
  );
}
