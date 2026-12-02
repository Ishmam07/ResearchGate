import React, { useEffect, useMemo, useRef, useState } from 'react';

/* Cinematic, scroll-driven "feature orbit" for the public landing page.
   - The section is tall; the stage inside it is pinned (position: sticky).
   - Scroll progress rotates a ring of feature nodes so the active feature
     always settles at the focal point (9 o'clock) beside the copy.
   - All per-frame work (node positions, ticks, progress arc) is written
     straight to the DOM from one rAF loop, so React only re-renders when the
     active feature changes.
   - Solid colours only (project constraint: no gradient colours). */

const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
const smootherstep = t => t * t * t * (t * (t * 6 - 15) + 10);
const TICKS = 72;

function buildFeatures(lang) {
  const bn = lang === 'bn';
  const live = bn ? 'ব্যাকএন্ডে চালু' : 'LIVE WITH BACKEND';
  const proto = bn ? 'ফ্রন্টএন্ড প্রোটোটাইপ' : 'FRONTEND PROTOTYPE';
  return [
    {
      id: 'discover', icon: 'search', accent: '#37b8e8', live: true, status: live, action: 'discover',
      short: bn ? 'খুঁজুন' : 'Discover',
      title: bn ? ['শুধু নাম নয়,', 'সঠিক মানুষ খুঁজুন।'] : ['Find the right people,', 'not just names.'],
      desc: bn
        ? 'কীওয়ার্ড, গবেষণার ফোকাস ও দক্ষতা দিয়ে খুঁজুন। বিভাগ নির্বিশেষে কে সহযোগিতায় আগ্রহী—শিক্ষার্থী ও শিক্ষক—সবই দেখুন।'
        : 'Search by keyword, research focus and skill. See who is open to collaborate — students and faculty, across every department.',
      points: bn
        ? ['কীওয়ার্ড, ফোকাস ও দক্ষতা দিয়ে সার্চ', 'শিক্ষার্থী ও শিক্ষকের প্রোফাইল', 'সময়-সুযোগ শুরুতেই দৃশ্যমান']
        : ['Keyword, focus and skill search', 'Student and faculty profiles', 'Availability shown up front'],
      cta: bn ? 'কমিউনিটি দেখুন' : 'Explore the network'
    },
    {
      id: 'match', icon: 'sparkles', accent: '#9b7bff', live: false, status: proto, action: 'signup',
      short: bn ? 'ম্যাচ' : 'Match',
      title: bn ? ['কেন মিলছে,', 'স্পষ্ট দেখুন।'] : ['See exactly', 'why you match.'],
      desc: bn
        ? 'প্রতিটি সাজেশনের কারণ দেখানো হয়—বিষয়ের মিল, দক্ষতার কভারেজ ও জানানো সময়। এটি সামঞ্জস্য, কারও যোগ্যতার রায় নয়।'
        : 'Every suggestion explains itself: topic relevance, skill coverage and stated availability. Compatibility, never a verdict on ability.',
      points: bn
        ? ['বিষয়, দক্ষতা ও সময়ের সংকেত', 'ব্যাখ্যাযোগ্য—মানুষের র‍্যাংকিং নয়', 'প্রতিটি সংযোগে নিয়ন্ত্রণ আপনার হাতে']
        : ['Topic, skill and availability signals', 'Explainable, never a ranking of people', 'You stay in control of every connection'],
      cta: bn ? 'প্রোফাইল তৈরি করুন' : 'Create your profile'
    },
    {
      id: 'opportunities', icon: 'book', accent: '#f1b34e', live: false, status: proto, action: 'opportunities',
      short: bn ? 'সুযোগ' : 'Opportunities',
      title: bn ? ['ক্যাম্পাস জুড়ে', 'খোলা সুযোগ।'] : ['Open calls from', 'across the campus.'],
      desc: bn
        ? 'শিক্ষক ও শিক্ষার্থীরা তাদের প্রয়োজন পোস্ট করেন। আন্তঃবিভাগীয় প্রকল্পকে এখানে বিশেষ গুরুত্ব দেওয়া হয়।'
        : 'Faculty-led studies and student-led teams post what they need. Cross-department projects are first-class here.',
      points: bn
        ? ['শিক্ষক-নেতৃত্বাধীন ও শিক্ষার্থী-নেতৃত্বাধীন', 'আন্তঃবিভাগীয় সহযোগিতা', 'সেভ, আবেদন, ফলো-আপ']
        : ['Faculty-led and student-led', 'Cross-department by design', 'Save, apply, follow up'],
      cta: bn ? 'সুযোগ দেখুন' : 'Browse opportunities'
    },
    {
      id: 'requests', icon: 'user-plus', accent: '#eb789e', live: false, status: proto, action: 'signup',
      short: bn ? 'অনুরোধ' : 'Requests',
      title: bn ? ['প্রসঙ্গসহ', 'যোগাযোগ করুন।'] : ['Reach out', 'with context.'],
      desc: bn
        ? 'আপনি কী দিতে পারেন তা জানিয়ে সহযোগিতার অনুরোধ পাঠান। এক জায়গায় গ্রহণ, প্রত্যাখ্যান ও অবস্থা ট্র্যাক করুন।'
        : 'Send a collaboration request with a short note on what you can bring. Accept, decline and track every conversation in one place.',
      points: bn
        ? ['ব্যক্তিগত বার্তাসহ অনুরোধ', 'পেন্ডিং / গৃহীত অবস্থা স্পষ্ট', 'সংযুক্ত হলে মেসেজ']
        : ['Requests with a personal note', 'Clear pending and accepted status', 'Messages once you connect'],
      cta: bn ? 'প্রোফাইল তৈরি করুন' : 'Create your profile'
    },
    {
      id: 'workspace', icon: 'folder', accent: '#35c79a', live: false, status: proto, action: 'signup',
      short: bn ? 'প্রকল্প' : 'Projects',
      title: bn ? ['প্রশ্ন থেকে', 'প্রকল্পে।'] : ['Turn a question', 'into a project.'],
      desc: bn
        ? 'ভাগ করা মাইলস্টোন, ডেলিভারেবল ও অগ্রগতি দলকে প্রথম লিটারেচার রিভিউ থেকে চূড়ান্ত রিপোর্ট পর্যন্ত একসাথে রাখে।'
        : 'Shared milestones, deliverables and progress keep the team aligned from the first literature review to the final report.',
      points: bn
        ? ['মাইলস্টোন ও ডেলিভারেবল', 'সবার জন্য দৃশ্যমান অগ্রগতি', 'দক্ষতা অনুযায়ী ভূমিকা']
        : ['Milestones and deliverables', 'Progress visible to everyone', 'Roles that match skills'],
      cta: bn ? 'প্রোফাইল তৈরি করুন' : 'Create your profile'
    },
    {
      id: 'verify', icon: 'shield', accent: '#5b9df2', live: true, status: live, action: 'signup',
      short: bn ? 'যাচাই' : 'Verified',
      title: bn ? ['যাচাই করা যায়,', 'এমন আস্থা।'] : ['Trust you', 'can check.'],
      desc: bn
        ? 'অফিসিয়াল DIU ইমেইলে সাইন আপ করুন; এরপর অ্যাডমিন আপনার ব্যক্তিগত আইডি-কার্ডের প্রমাণ দেখে অ্যাফিলিয়েশন যাচাই করেন।'
        : 'Sign up with an official DIU email, then an admin reviews your private ID-card evidence before your affiliation is marked verified.',
      points: bn
        ? ['ইমেইল OTP দিয়ে মেইলবক্স নিশ্চিত', 'অ্যাডমিনের ব্যক্তিগত আইডি-কার্ড রিভিউ', 'প্রতিটি সিদ্ধান্তের অডিট ট্রেইল']
        : ['Email OTP confirms the mailbox', 'Private ID-card review by an admin', 'Every decision leaves an audit trail'],
      cta: bn ? 'প্রোফাইল তৈরি করুন' : 'Create your profile'
    },
    {
      id: 'portfolio', icon: 'star', accent: '#ff8a65', live: false, status: proto, action: 'signup',
      short: bn ? 'পোর্টফোলিও' : 'Portfolio',
      title: bn ? ['অবদানের', 'স্বীকৃতি।'] : ['Credit where', 'it’s earned.'],
      desc: bn
        ? 'ফিডব্যাক বাস্তব প্রকল্পে অংশগ্রহণের সঙ্গে যুক্ত, আর নিশ্চিত অবদান থেকে গড়ে ওঠে নির্ভরযোগ্য পোর্টফোলিও।'
        : 'Feedback is tied to real project participation, and confirmed contributions build a portfolio that others can trust.',
      points: bn
        ? ['সহযোগীদের কাছ থেকে প্রকৃত ফিডব্যাক', 'নিশ্চিত অবদান', 'আপনার সঙ্গে বেড়ে ওঠা পোর্টফোলিও']
        : ['Feedback from real teammates', 'Confirmed contributions', 'A portfolio that grows with you'],
      cta: bn ? 'প্রোফাইল তৈরি করুন' : 'Create your profile'
    }
  ];
}

function Preview({ id, lang, Icon }) {
  const bn = lang === 'bn';
  const L = (en, b) => (bn ? b : en);

  if (id === 'discover') {
    const rows = [
      ['NR', 'Nadia Rahman', L('Faculty · CSE', 'শিক্ষক · CSE'), 'Medical AI'],
      ['SK', 'Samia Karim', L('Student · Pharmacy', 'শিক্ষার্থী · ফার্মেসি'), 'Bioinformatics'],
      ['TJ', 'Tasmia Jahan', L('Student · SWE', 'শিক্ষার্থী · SWE'), 'HCI']
    ];
    return <div className="fo-card">
      <div className="fo-search"><Icon name="search" size={14}/><span className="fo-type"><b>explainable AI</b></span><i className="fo-caret"/></div>
      <div className="fo-filters"><span className="on">{L('All', 'সব')}</span><span>{L('Faculty', 'শিক্ষক')}</span><span>{L('Student', 'শিক্ষার্থী')}</span></div>
      {rows.map(([ini, name, sub, tag], i) => <div className="fo-row" key={name} style={{ '--d': `${0.95 + i * 0.2}s` }}>
        <span className="fo-av">{ini}</span><div><b>{name}</b><small>{sub}</small></div><span className="fo-tag">{tag}</span>
      </div>)}
    </div>;
  }

  if (id === 'match') {
    const bars = [[L('Research topics', 'গবেষণার বিষয়'), 78], [L('Skill alignment', 'দক্ষতার মিল'), 68], [L('Availability', 'সময়-সুযোগ'), 58]];
    return <div className="fo-card">
      <div className="fo-match-top">
        <svg viewBox="0 0 80 80" className="fo-gauge" aria-hidden="true">
          <circle className="bg" cx="40" cy="40" r="32"/>
          <circle className="fg" cx="40" cy="40" r="32" pathLength="100" transform="rotate(-90 40 40)"/>
        </svg>
        <span className="fo-gauge-icon"><Icon name="sparkles" size={20}/></span>
        <div><b>{L('Compatibility, not reputation', 'সামঞ্জস্য, খ্যাতি নয়')}</b><small>{L('Illustrative fit', 'উদাহরণমূলক মিল')}</small></div>
      </div>
      {bars.map(([label, w], i) => <div className="fo-bar-row" key={label}>
        <span>{label}</span><i><em style={{ '--w': `${w}%`, '--d': `${0.5 + i * 0.18}s` }}/></i>
      </div>)}
    </div>;
  }

  if (id === 'opportunities') {
    const items = [
      [L('Explainable AI for Kidney Risk', 'কিডনি ঝুঁকিতে ব্যাখ্যাযোগ্য AI'), L('Faculty-led', 'শিক্ষক-নেতৃত্বাধীন'), 'CSE × Public Health', ['Python', 'XAI']],
      [L('Bangla Paper Search Assistant', 'বাংলা পেপার সার্চ সহকারী'), L('Student-led', 'শিক্ষার্থী-নেতৃত্বাধীন'), 'CSE', ['NLP', 'FastAPI']],
      [L('Urban Air Quality Sensor Network', 'শহুরে বায়ুমান সেন্সর নেটওয়ার্ক'), L('Faculty-led', 'শিক্ষক-নেতৃত্বাধীন'), 'EEE × CSE', ['IoT', 'SQL']]
    ];
    return <div className="fo-card fo-stack">
      {items.map(([title, kind, dept, skills], i) => <div className="fo-opp" key={title} style={{ '--d': `${0.15 + i * 0.22}s`, '--s': i % 2 ? 1 : -1 }}>
        <b>{title}</b>
        <div className="fo-opp-meta"><span className="fo-tag">{kind}</span><small>{dept}</small></div>
        <div className="fo-opp-skills">{skills.map(s => <span key={s}>{s}</span>)}</div>
      </div>)}
    </div>;
  }

  if (id === 'requests') {
    return <div className="fo-card">
      <div className="fo-req-head"><span className="fo-av">SK</span><div><b>Samia Karim</b><small>{L('Pharmacy · Medical data', 'ফার্মেসি · মেডিকেল ডেটা')}</small></div>
        <span className="fo-status"><span className="a">{L('Pending', 'পেন্ডিং')}</span><span className="b"><Icon name="check" size={11}/> {L('Accepted', 'গৃহীত')}</span></span>
      </div>
      <div className="fo-bubble">{L('I can help with clinical context and literature review.', 'আমি ক্লিনিকাল প্রসঙ্গ ও লিটারেচার রিভিউতে সাহায্য করতে পারি।')}</div>
      <div className="fo-req-actions"><span className="ghost">{L('Decline', 'প্রত্যাখ্যান')}</span><span className="solid">{L('Accept', 'গ্রহণ')}</span></div>
      <div className="fo-bubble fo-bubble-reply">{L('Welcome aboard — see you at the kickoff.', 'স্বাগতম—কিকঅফে দেখা হবে।')}</div>
    </div>;
  }

  if (id === 'workspace') {
    const steps = [L('Literature mapping', 'লিটারেচার ম্যাপিং'), L('Dataset review', 'ডেটাসেট রিভিউ'), L('Baseline models', 'বেসলাইন মডেল'), L('Model comparison review', 'মডেল তুলনা রিভিউ')];
    return <div className="fo-card">
      <div className="fo-ws-head"><div><b>{L('Kidney Risk Prediction', 'কিডনি ঝুঁকি পূর্বাভাস')}</b><small>{L('4 members · In progress', '৪ জন সদস্য · চলমান')}</small></div>
        <div className="fo-avs"><span>NR</span><span>SK</span><span>AH</span><span>TJ</span></div></div>
      <div className="fo-progress"><i><em/></i><b>68%</b></div>
      {steps.map((s, i) => <div className={`fo-step ${i === 3 ? 'now' : ''}`} key={s} style={{ '--d': `${0.5 + i * 0.28}s` }}>
        <span className="fo-check">{i < 3 ? <Icon name="check" size={11}/> : null}</span><span>{s}</span>
      </div>)}
    </div>;
  }

  if (id === 'verify') {
    const steps = [L('Email OTP confirmed', 'ইমেইল OTP নিশ্চিত'), L('ID card reviewed', 'আইডি কার্ড রিভিউ'), L('Admin approved', 'অ্যাডমিন অনুমোদিত')];
    return <div className="fo-card">
      <div className="fo-verify">
        <div className="fo-id"><span className="fo-id-photo"/><span className="fo-id-line"/><span className="fo-id-line s"/><span className="fo-id-line s"/><i className="fo-scan"/></div>
        <div className="fo-vsteps">{steps.map((s, i) => <div key={s} style={{ '--d': `${0.7 + i * 0.5}s` }}><span className="fo-check"><Icon name="check" size={11}/></span>{s}</div>)}</div>
      </div>
      <div className="fo-badge"><Icon name="shield" size={16}/> {L('Verified affiliation', 'যাচাইকৃত অ্যাফিলিয়েশন')}</div>
    </div>;
  }

  /* portfolio */
  const items = [
    [L('Contribution confirmed', 'অবদান নিশ্চিত'), L('Dataset review · 2 collaborators', 'ডেটাসেট রিভিউ · ২ সহযোগী')],
    [L('Milestone marked complete', 'মাইলস্টোন সম্পন্ন'), L('Literature mapping', 'লিটারেচার ম্যাপিং')],
    [L('Feedback window opened', 'ফিডব্যাক উইন্ডো খোলা'), L('Accessible Research Tools', 'অ্যাক্সেসিবল রিসার্চ টুলস')]
  ];
  return <div className="fo-card">
    <div className="fo-tl">{items.map(([t, s], i) => <div className="fo-tl-item" key={t} style={{ '--d': `${0.25 + i * 0.3}s` }}><i/><div><b>{t}</b><small>{s}</small></div></div>)}</div>
    <div className="fo-stars" aria-hidden="true">{[0, 1, 2, 3, 4].map(i => <span key={i} style={{ '--d': `${1.3 + i * 0.12}s` }}><Icon name="star" size={16}/></span>)}<small>{L('From teammates', 'সহযোগীদের থেকে')}</small></div>
  </div>;
}

export default function FeatureOrbit({ lang = 'en', Icon, onNavigate, onSignUp }) {
  const L = (en, bn) => (lang === 'bn' ? bn : en);
  const features = useMemo(() => buildFeatures(lang), [lang]);
  const N = features.length;
  const secRef = useRef(null);
  const ringRef = useRef(null);
  const nodeRefs = useRef([]);
  const ticksRef = useRef(null);
  const arcRef = useRef(null);
  const railRefs = useRef([]);
  const activeRef = useRef(0);
  const liveRef = useRef(false);
  const motion = useRef({ target: 0, current: 0, p: 0, R: 0, raf: 0, reduce: false });
  const [active, setActive] = useState(0);
  const [live, setLive] = useState(false);

  useEffect(() => {
    const sec = secRef.current;
    const ring = ringRef.current;
    if (!sec || !ring) return undefined;
    const m = motion.current;
    const mq = window.matchMedia('(prefers-reduced-motion: reduce)');
    m.reduce = mq.matches;
    const step = 360 / N;

    const measure = () => { m.R = ring.offsetWidth / 2; };

    const readTarget = () => {
      const rect = sec.getBoundingClientRect();
      const span = Math.max(1, sec.offsetHeight - window.innerHeight);
      const p = clamp(-rect.top / span);
      const raw = p * (N - 1);
      const i = Math.min(N - 1, Math.floor(raw));
      /* smootherstep gives each feature a "dwell" plateau, then a cinematic glide to the next */
      m.target = i < N - 1 ? i + smootherstep(raw - i) : N - 1;
      m.p = p;
      const inView = rect.top < window.innerHeight * 0.4 && rect.bottom > window.innerHeight * 0.6;
      if (inView !== liveRef.current) { liveRef.current = inView; setLive(inView); }
    };

    const paint = () => {
      const f = m.current;
      const R = m.R;
      nodeRefs.current.forEach((el, i) => {
        if (!el) return;
        const d = i - f;
        const theta = ((180 - d * step) * Math.PI) / 180;
        const x = R * Math.cos(theta);
        const y = R * Math.sin(theta);
        const ad = Math.min(Math.abs(d), N - Math.abs(d));
        const near = clamp(1 - ad / 2.6);
        const scale = 0.58 + 0.56 * near;
        el.style.transform = `translate3d(${x.toFixed(2)}px, ${y.toFixed(2)}px, 0) translate(-50%, -50%) scale(${scale.toFixed(3)})`;
        el.style.opacity = (0.3 + 0.7 * near).toFixed(3);
        el.style.zIndex = String(Math.round(near * 10));
      });
      if (ticksRef.current) ticksRef.current.setAttribute('transform', `rotate(${(f * step).toFixed(3)} 50 50)`);
      if (arcRef.current) arcRef.current.style.strokeDashoffset = String(100 - m.p * 100);
      railRefs.current.forEach((el, i) => { if (el) el.style.transform = `scaleX(${clamp(f - i + 1).toFixed(3)})`; });
      const a = Math.round(f);
      if (a !== activeRef.current) { activeRef.current = a; setActive(a); }
    };

    const tick = now => {
      const dt = Math.min(64, Math.max(1, now - (m.last || now - 16)));
      m.last = now;
      const diff = m.target - m.current;
      if (m.reduce || Math.abs(diff) < 0.0008) { m.current = m.target; paint(); m.raf = 0; m.last = 0; return; }
      /* time-based inertia: the ring glides the same on slow and fast devices, never snaps */
      m.current += diff * (1 - Math.exp(-dt / 120));
      paint();
      m.raf = requestAnimationFrame(tick);
    };

    const onScroll = () => { readTarget(); if (!m.raf) { m.last = 0; m.raf = requestAnimationFrame(tick); } };
    const onMotionPref = e => { m.reduce = e.matches; };

    measure(); readTarget(); m.current = m.target; paint();
    window.addEventListener('scroll', onScroll, { passive: true });
    window.addEventListener('resize', onScroll);
    mq.addEventListener?.('change', onMotionPref);
    const ro = typeof ResizeObserver !== 'undefined' ? new ResizeObserver(() => { measure(); paint(); }) : null;
    ro?.observe(ring);
    return () => {
      window.removeEventListener('scroll', onScroll);
      window.removeEventListener('resize', onScroll);
      mq.removeEventListener?.('change', onMotionPref);
      ro?.disconnect();
      if (m.raf) cancelAnimationFrame(m.raf);
      m.raf = 0;
    };
  }, [N]);

  const goTo = i => {
    const sec = secRef.current;
    if (!sec) return;
    const span = Math.max(1, sec.offsetHeight - window.innerHeight);
    const top = sec.getBoundingClientRect().top + window.scrollY;
    window.scrollTo({ top: top + (i / (N - 1)) * span, behavior: motion.current.reduce ? 'auto' : 'smooth' });
  };

  const runCta = feature => {
    if (feature.action === 'signup') onSignUp?.();
    else onNavigate?.(feature.action);
  };

  const current = features[active];
  const ticks = Array.from({ length: TICKS }, (_, i) => {
    const a = (i / TICKS) * Math.PI * 2;
    const long = i % 6 === 0;
    const r1 = 47.2; const r2 = long ? 45.2 : 46.1;
    return <line key={i} x1={50 + r1 * Math.cos(a)} y1={50 + r1 * Math.sin(a)} x2={50 + r2 * Math.cos(a)} y2={50 + r2 * Math.sin(a)} className={long ? 'long' : ''}/>;
  });

  return <section ref={secRef} className={`fo ${live ? 'is-live' : ''}`} id="feature-orbit" style={{ '--fo-n': N }} aria-label={L('Research Gate features, explored one by one', 'Research Gate-এর ফিচার, এক এক করে')}>
    <div className="fo-stage" style={{ '--accent': current.accent }}>
      <i className="fo-bar fo-bar-top" aria-hidden="true"/>
      <i className="fo-bar fo-bar-bot" aria-hidden="true"/>
      <div className="fo-glow" aria-hidden="true"/>
      <div className="fo-ghost" aria-hidden="true"><span key={active}>{String(active + 1).padStart(2, '0')}</span></div>

      <div className="fo-head"><i/> {L('EVERYTHING IN ONE ORBIT', 'সবকিছু এক কক্ষপথে')}</div>

      <div className="fo-copy">
        <div className="fo-counter" aria-hidden="true">
          <span className="fo-odo"><span style={{ transform: `translateY(${-active * (100 / N)}%)` }}>{features.map((f, i) => <b key={f.id}>{String(i + 1).padStart(2, '0')}</b>)}</span></span>
          <span className="fo-of">/ {String(N).padStart(2, '0')}</span>
        </div>
        <div className="fo-slides">
          {features.map((f, i) => {
            const state = i === active ? 'is-active' : i < active ? 'is-before' : 'is-after';
            return <article className={`fo-slide ${state}`} key={f.id} aria-hidden={i !== active}>
              <div className="fo-meta"><span className="fo-icon"><Icon name={f.icon} size={16}/></span><span className={`fo-chip ${f.live ? 'live' : ''}`}><i/>{f.status}</span></div>
              <h3 className="fo-title">{f.title.map((line, k) => <span className="fo-line" key={k}><span style={{ '--k': k }}>{line}</span></span>)}</h3>
              <p className="fo-desc">{f.desc}</p>
              <ul className="fo-points">{f.points.map((pt, k) => <li key={k} style={{ '--k': k }}><Icon name="check" size={13}/>{pt}</li>)}</ul>
              <button className="fo-cta" tabIndex={i === active ? 0 : -1} onClick={() => runCta(f)}>{f.cta} <Icon name="arrow-up-right" size={15}/></button>
            </article>;
          })}
        </div>
      </div>

      <div className="fo-ring" ref={ringRef}>
        <span className="fo-connector" aria-hidden="true"><i/></span>
        <div className="fo-ring-inner">
          <svg className="fo-svg" viewBox="0 0 100 100" aria-hidden="true">
            <circle className="r0" cx="50" cy="50" r="49.6"/>
            <circle className="r1" cx="50" cy="50" r="41"/>
            <circle className="r2" cx="50" cy="50" r="34.5"/>
            <g ref={ticksRef} className="ticks">{ticks}</g>
            <circle ref={arcRef} className="arc" cx="50" cy="50" r="49.6" pathLength="100" strokeDasharray="100" strokeDashoffset="100" transform="rotate(180 50 50)"/>
          </svg>
          <span className="fo-sat fo-sat-1"><i/></span>
          <span className="fo-sat fo-sat-2"><i/></span>
          <span className="fo-sat fo-sat-3"><i/></span>
          <div className="fo-core">
            {features.map((f, i) => <div className={`fo-pv ${i === active ? 'is-active' : ''}`} key={f.id} aria-hidden="true"><Preview id={f.id} lang={lang} Icon={Icon}/></div>)}
            <span className="fo-core-label">{L('ILLUSTRATIVE PREVIEW', 'উদাহরণমূলক প্রিভিউ')}</span>
          </div>
          {features.map((f, i) => <button
            key={f.id}
            ref={el => { nodeRefs.current[i] = el; }}
            className={`fo-node ${i === active ? 'is-active' : ''}`}
            style={{ '--nc': f.accent }}
            onClick={() => goTo(i)}
            aria-label={f.short}
            aria-current={i === active ? 'true' : undefined}
          ><Icon name={f.icon} size={20}/><span className="fo-node-tip">{f.short}</span></button>)}
        </div>
      </div>

      <nav className="fo-rail" aria-label={L('Feature progress', 'ফিচার অগ্রগতি')}>
        {features.map((f, i) => <button key={f.id} className={i === active ? 'on' : ''} onClick={() => goTo(i)} aria-label={f.short}>
          <span className="fo-rail-track"><span className="fo-rail-fill" ref={el => { railRefs.current[i] = el; }}/></span><em>{f.short}</em>
        </button>)}
      </nav>
      <div className={`fo-hint ${active === 0 ? 'show' : ''}`} aria-hidden="true"><span>{L('SCROLL TO ORBIT', 'স্ক্রল করুন')}</span><i/></div>
    </div>
  </section>;
}
