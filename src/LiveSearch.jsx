import React, { useEffect, useRef, useState } from 'react';
import { isIndexed, suggest } from './liveSearch.js';
import './live-search.css';

let seed = null;
export const openSearch = (kind, value) => { seed = { kind, value }; window.dispatchEvent(new Event('rg-search')); };
const NAMES = { projects: 'Projects', opportunities: 'Opportunities' };

const Mark = ({ value, query }) => {
  const i = value.toLowerCase().indexOf(query.trim().toLowerCase());
  const n = query.trim().length;
  return i < 0 ? value : <>{value.slice(0, i)}<mark>{value.slice(i, i + n)}</mark>{value.slice(i + n)}</>;
};

export default function LiveSearch({ kinds, value, onChange, onPick, seedKind, quiet, className, children, ...input }) {
  const [open, setOpen] = useState(false);
  const [rows, setRows] = useState([]);
  const [active, setActive] = useState(-1);
  const [state, setState] = useState('idle');
  const ref = useRef(null);
  const key = kinds.join();

  useEffect(() => {
    const q = value.trim();
    if (quiet || !open || q.length < 2) { setRows([]); setState('idle'); return undefined; }
    let live = true, timer;
    setState('loading');
    (async () => {
      // Indexed data filters instantly; server search waits for a typing pause.
      const indexed = await Promise.all(kinds.map(isIndexed)).catch(() => []);
      timer = setTimeout(async () => {
        const done = await Promise.allSettled(kinds.map((k) => suggest(k, q)));
        if (!live) return;
        setRows(done.flatMap((d) => d.value || []));
        setActive(-1);
        setState(done.every((d) => d.status === 'rejected') ? 'error' : 'ready');
      }, indexed.length && indexed.every(Boolean) ? 0 : 300);
    })();
    return () => { live = false; clearTimeout(timer); };
  }, [value, open, key]);

  // A suggestion chosen in the top bar fills and submits this page's search.
  useEffect(() => {
    if (!seedKind) return undefined;
    const take = () => {
      if (seed?.kind !== seedKind) return;
      const next = seed.value; seed = null;
      onChange(next);
      setTimeout(() => ref.current?.form?.requestSubmit(), 60);
    };
    take();
    window.addEventListener('rg-search', take);
    return () => window.removeEventListener('rg-search', take);
  }, [seedKind]);

  const pick = (row) => {
    setOpen(false);
    if (onPick) onPick(row);
    else { onChange(row.title); setTimeout(() => ref.current?.form?.requestSubmit(), 0); }
  };
  const keys = (e) => {
    if (e.nativeEvent.isComposing) return;
    if (e.key === 'Escape') setOpen(false);
    else if (rows.length && (e.key === 'ArrowDown' || e.key === 'ArrowUp')) { e.preventDefault(); setOpen(true); setActive((a) => (a + (e.key === 'ArrowDown' ? 1 : a < 0 ? 0 : -1) + rows.length) % rows.length); }
    else if (e.key === 'Enter') { if (open && rows[active]) { e.preventDefault(); pick(rows[active]); } else setOpen(false); }
  };
  const show = !quiet && open && value.trim().length >= 2;

  return (
    <div className="ls" onBlur={(e) => { if (!e.currentTarget.contains(e.relatedTarget)) setOpen(false); }}>
      <label className={className}>
        {children?.[0]}
        <input {...input} ref={ref} value={value} autoComplete="off" role="combobox" aria-expanded={show} onFocus={() => setOpen(true)} onKeyDown={keys} onChange={(e) => { setOpen(true); onChange(e.target.value); }} />
        {children?.[1]}
      </label>
      <div className={show ? 'ls-pop on' : 'ls-pop'} role="listbox">
        <i className={state === 'loading' ? 'ls-bar on' : 'ls-bar'} />
        {rows.map((row, i) => <button type="button" role="option" aria-selected={i === active} key={row.kind + row.id} onMouseEnter={() => setActive(i)} onClick={() => pick(row)}>
          <span><Mark value={row.title} query={value} /></span><small>{kinds.length > 1 ? `${NAMES[row.kind]} · ` : ''}{row.meta}</small>
        </button>)}
        {!rows.length && <p>{state === 'error' ? 'Suggestions unavailable. Press Enter to search.' : state === 'ready' ? 'No matches. Press Enter for full search.' : 'Searching…'}</p>}
      </div>
    </div>
  );
}
