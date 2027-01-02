import { researchGateApi as api } from './api.js';

// Small index per kind: if everything fits in one request, typing never hits the DB again.
const TTL = 60000, LIMIT = 50;
const cache = new Map();
export const clearSearchCache = () => cache.clear();

const cached = (key, load) => {
  const hit = cache.get(key);
  if (hit && Date.now() - hit.at < TTL) return hit.value;
  const value = load().catch((error) => { cache.delete(key); throw error; });
  cache.set(key, { at: Date.now(), value });
  if (cache.size > 60) cache.delete(cache.keys().next().value);
  return value;
};

const sources = {
  projects: async (query) => {
    const both = await Promise.all([api.getMyResearchProjects, api.getSharedResearchProjects].map((get) => get({ query, size: LIMIT })));
    return { items: both.flatMap((r) => r?.content || r?.items || []), complete: both.every((r) => (r?.totalElements || 0) <= LIMIT) };
  },
  opportunities: async (query) => {
    const r = await api.searchOpportunities({ keyword: query, size: LIMIT });
    const items = r?.content || r?.items || [];
    return { items, complete: (r?.totalElements || 0) <= items.length };
  },
};
const text = (x) => JSON.stringify([x.title, x.projectTitle, x.researchArea, x.researchGoal, x.summary, x.description, x.requiredSkills, x.skills, x.roles]).toLowerCase();

export const isIndexed = async (kind) => (await cached(`${kind}:`, () => sources[kind](''))).complete;

export const wordMatch = (query, item) => {
  const split = (value) => String(value || '').toLowerCase().split(/[^\p{L}\p{M}\p{N}]+/u).filter(Boolean);
  const words = split(`${item.title} ${item.researchArea || ''}`);
  return split(query).every((typed) => words.some((word) => word.startsWith(typed)));
};

export async function suggest(kind, query) {
  const q = query.trim().toLowerCase();
  const all = await cached(`${kind}:`, () => sources[kind](''));
  const pool = all.complete ? all.items : (await cached(`${kind}:${q}`, () => sources[kind](q))).items;
  const title = (x) => String(x.title || '').toLowerCase();
  return pool
    .filter((x) => !all.complete || wordMatch(q, x))
    .sort((a, b) => Number(title(b).includes(q)) - Number(title(a).includes(q)))
    .slice(0, 5)
    .map((x) => ({ kind, id: x.id, title: x.title || '', meta: x.researchArea || '' }));
}
