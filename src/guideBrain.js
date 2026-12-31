// Offline matcher for the Guide Bot: Banglish/Bangla synonyms + typo tolerance.
const SYN = [
  [/khuj|খুঁজ|খোঁজ|find|search|discover|teammate|collaborator|partner|supervisor|সহযোগী/, 'find discover collaborator people'],
  [/onurodh|request|invite|invitation|অনুরোধ|আমন্ত্রণ/, 'request invitation application'],
  [/sujog|opportunit|apply|abedon|সুযোগ|আবেদন|intern|thesis|fydp/, 'opportunity apply'],
  [/prokolpo|project|প্রকল্প|kaj|task|team/, 'project team task'],
  [/profile|biodata|skill|interest|প্রোফাইল|cv/, 'profile skill interest'],
  [/message|chat|sms|kotha|মেসেজ/, 'message chat'],
  [/verify|verification|id card|যাচাই|affiliation/, 'verification affiliation identity'],
  [/pass?word|setting|theme|dark|light|bhasha|language|privacy|ভাষা|গোপন/, 'settings preferences privacy theme language'],
  [/notification|নোটিফিকেশন|alert/, 'notification'],
  [/save|bookmark|সেভ/, 'saved bookmark'],
  [/feedback|rating|reputation|review/, 'feedback reputation'],
  [/match|recommend|suggest|মিল/, 'match recommendation'],
];
const words = (s) => String(s).toLowerCase().split(/[\s,.?!&/()'"-]+/).filter((w) => w.length > 2);
const near = (a, b) => {
  if (a === b) return true;
  if (a.length < 4 || Math.abs(a.length - b.length) > 1) return false;
  let i = 0; while (i < a.length && a[i] === b[i]) i++;
  return a.slice(i + 1) === b.slice(i + 1) || a.slice(i + 1) === b.slice(i) || a.slice(i) === b.slice(i + 1);
};
export function findHelp(query, items, currentPage) {
  const q = query.toLowerCase();
  if (/(this|ei|এই)\s*(page|পেজ)/.test(q)) return items.find((item) => item.page === currentPage) || null;
  const asked = [...words(q), ...SYN.filter(([re]) => re.test(q)).flatMap(([, extra]) => words(extra))];
  let best = null; let top = 1;
  for (const item of items) {
    const title = words(item.title); const keys = words(item.keywords.join(' '));
    const score = [...new Set(asked)].reduce((sum, w) => sum + (title.some((t) => near(w, t)) ? 3 : keys.some((k) => near(w, k)) ? 2 : 0), 0)
      + item.keywords.filter((k) => k.length > 2 && q.includes(k.toLowerCase())).length * 2;
    if (score > top) { best = item; top = score; }
  }
  return best;
}
