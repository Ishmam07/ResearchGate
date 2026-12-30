import React, { useEffect, useState } from 'react';

const KEY = 'rc-night-light';
const read = () => { try { return localStorage.getItem(KEY) === 'on'; } catch { return false; } };

/** Warm screen tint that cuts down blue light. The choice is remembered in this browser. */
export default function NightLight({ className = '', lang = 'en' }) {
  const [on, setOn] = useState(read);
  useEffect(() => {
    document.documentElement.dataset.night = on ? 'on' : 'off';
    try { localStorage.setItem(KEY, on ? 'on' : 'off'); } catch { /* storage unavailable */ }
  }, [on]);
  const label = lang === 'bn' ? (on ? 'নাইট লাইট বন্ধ করুন' : 'নাইট লাইট চালু করুন') : (on ? 'Turn night light off' : 'Turn night light on');
  return (
    <button type="button" className={`${className} rg-night-toggle`} aria-pressed={on} aria-label={label} title={label} onClick={() => setOn((value) => !value)}>
      <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M2 12s3.6-6 10-6 10 6 10 6-3.6 6-10 6S2 12 2 12z" /><circle cx="12" cy="12" r="2.8" />
      </svg>
    </button>
  );
}
