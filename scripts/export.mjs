// Writes the content of site/index.html and content/ as JSON for the Android app, so that both show the same words and pictures.
// It also puts the longer texts from content/ into site/index.html.
//   node scripts/export.mjs            writes android/app/src/main/assets/content.json
//   node scripts/export.mjs --check    fails if that file is out of date
//   node scripts/export.mjs --scenes   prints the story pictures as SVG, for scripts/scenes.py
import { readFileSync, writeFileSync } from 'node:fs';
import vm from 'node:vm';
import * as hi from '../content/hinglish.mjs';
import deep from '../content/deep.mjs';
import deepHi from '../content/deep-hinglish.mjs';
import { topics, facts } from '../content/facts.mjs';

const site = new URL('../site/index.html', import.meta.url);
const html = readFileSync(site, 'utf8');
const out = new URL('../android/app/src/main/assets/content.json', import.meta.url);
const cut = (a, b) => { const i = html.indexOf(a), j = html.indexOf(b, i); if (i < 0 || j < 0) throw Error(`Not found: ${a}`); return html.slice(i, j); };

const code = cut('<script id="data">', '</script>').replace('<script id="data">', '')
  + 'const by=id=>CARDS.find(c=>c.id===id);'
  + cut('const S={', 'const sym=')
  + cut('const bg=(a,b', 'const pic=').replace(/const still=.*\n?/, '')
  + cut("const P1='#ffcdb8'", '/* saving:')
  + ';({CARDS,PLACES,MOODS,SAGES,ASK,IDEAS,STORY,TALES,S,SC,artOf})';
const d = vm.runInNewContext(code);

if (process.argv.includes('--scenes')) {
  const pics = {};
  for (const c of d.CARDS) pics['s_' + c.id] = d.SC[c.id]();
  d.TALES.forEach((t, i) => t.sc.forEach((s, j) => { pics[`t_${i}_${j}`] = s[0]; }));
  writeFileSync(1, JSON.stringify(pics)); // console.log can lose the end of a long line when the script exits
  process.exit();
}

// Circles and ellipses become arcs, so that each symbol is one path.
const num = (s, k) => +(s.match(new RegExp(`\\b${k}="([^"]+)"`))?.[1] ?? 0);
const path = svg => [...svg.matchAll(/<(path|circle|ellipse)\b([^>]*)>/g)].map(([, tag, a]) => {
  if (tag === 'path') return a.match(/ d="([^"]+)"/)[1];
  const rx = num(a, tag === 'circle' ? 'r' : 'rx'), ry = num(a, tag === 'circle' ? 'r' : 'ry');
  return `M${num(a, 'cx') - rx} ${num(a, 'cy')}a${rx} ${ry} 0 1 0 ${2 * rx} 0a${rx} ${ry} 0 1 0 ${-2 * rx} 0Z`;
}).join('');

// The Hinglish text must cover everything that the English text covers.
const gaps = [];
for (const c of d.CARDS) {
  const x = hi.cards[c.id];
  if (!x || ['m', 'e', 'n', 'a'].some(k => !x[k]) || x.s?.length !== 2 || x.v?.length !== c.v.length) gaps.push(c.id);
}
d.TALES.forEach((t, i) => { if (hi.tales[i]?.[1].length !== t.sc.length) gaps.push(t.t); });
d.ASK.forEach((q, i) => { if (hi.questions[i]?.[1].length !== q.a.length || !hi.questions[i][2]) gaps.push(q.q); });
Object.keys(d.IDEAS).forEach(k => { if (!hi.ideas[k]) gaps.push(k); });
if (hi.places.length !== d.PLACES.length) gaps.push('places');
for (const c of d.CARDS) {
  const x = deep[c.id], y = deepHi[c.id];
  if (!x || !y || ['s', 'd', 'x', 'w', 'l'].some(k => !x[k] || !y[k]) || !x.k?.length || y.k?.length !== x.k.length) gaps.push(`${c.id} (long text)`);
}
for (const f of facts) if (!topics[f.t] || !d.S[f.y] || (f.r && !d.CARDS.some(c => c.id === f.r)) || !f.s !== !f.e[2] || [f.e, f.h].some(x => x?.length !== 4 || !x[0] || !x[1])) gaps.push(f.id);
if (new Set(facts.map(f => f.id)).size !== facts.length) gaps.push('two facts with one number');
const odd = JSON.stringify([deepHi, facts.map(f => f.h), topics.map(t => t[1]), hi.cards, hi.places, hi.tales, hi.questions, hi.ideas]).match(/[^\x20-\x7e“”‘’]/g);
if (odd) gaps.push('letters outside the Latin alphabet: ' + [...new Set(odd)].join(' '));
if (gaps.length) { console.error('Hinglish text is incomplete: ' + gaps.join(', ')); process.exit(1); }

const long = x => ({ simple: x.s, deeper: x.d, example: x.x, careful: x.w, full: x.l });
const say = x => ({ q: x[0], a: x[1], why: x[2], use: x[3] });
const json = JSON.stringify({
  cards: d.CARDS.map(c => {
    const a = d.artOf(c), s = d.STORY[c.id];
    return { id: c.id, place: c.p, source: c.s, symbol: c.sy, title: c.w, ref: c.ref, original: c.sa, lang: c.l || 'sa', translit: c.tr, meaning: c.m, why: c.e, views: c.v, now: c.n, practice: c.a, moods: c.mo, ...long(deep[c.id]), words: deep[c.id].k,
      story: { title: s[0], from: s[1], text: s[2], tale: s[3] ?? -1 },
      art: { sky: a.sky, sun: a.sun, deep: a.deep, ink: a.ink, layers: a.lay } };
  }),
  places: d.PLACES.map(p => ({ name: p.n, about: p.d, symbol: p.sy })),
  moods: d.MOODS,
  sages: d.SAGES.map(s => ({ name: s[0], symbol: s[1], back: s[2], ink: s[3] })),
  questions: d.ASK.map(q => ({ q: q.q, answers: q.a, meet: q.m })),
  ideas: Object.entries(d.IDEAS).map(([name, [about, links, cards]]) => ({ name, about, links, cards })),
  tales: d.TALES.map(t => ({ title: t.t, from: t.r, card: t.id, scenes: t.sc.map(s => s[1]) })),
  hinglish: {
    cards: Object.fromEntries(d.CARDS.map(c => { const x = hi.cards[c.id]; return [c.id, { meaning: x.m, why: x.e, views: x.v, now: x.n, practice: x.a, title: x.s[0], story: x.s[1], ...long(deepHi[c.id]), words: deepHi[c.id].k }]; })),
    places: hi.places, tales: hi.tales.map(t => ({ title: t[0], scenes: t[1] })), questions: hi.questions.map(q => ({ q: q[0], answers: q[1], meet: q[2] })), ideas: hi.ideas,
    topics: topics.map(t => t[1]), facts: facts.map(f => say(f.h)),
  },
  topics: topics.map(t => ({ name: t[0], symbol: t[2] })),
  facts: facts.map(f => ({ id: f.id, topic: f.t, symbol: f.y, card: f.r, source: f.s, ...say(f.e) })),
  symbols: Object.fromEntries(Object.entries(d.S).map(([k, v]) => [k, path(v)])),
}, null, 1) + '\n';

// The website shows the long texts and the facts in English.
const block = `<script id="deep">/* written by scripts/export.mjs from content/ */const DEEP=${JSON.stringify(deep)},TOPICS=${JSON.stringify(topics.map(t => t[0]))},FACTS=${JSON.stringify(facts.map(f => ({ id: f.id, t: f.t, y: f.y, q: f.e[0], a: f.e[1], ...(f.s && { r: f.r, s: f.s, e: f.e[2], w: f.e[3] }) })))};</script>`;
const page = html.replace(/<script id="deep">[\s\S]*?<\/script>/, () => block);

if (process.argv.includes('--check')) {
  if (readFileSync(out, 'utf8') !== json || page !== html) { console.error('content.json or the website is out of date. Run: node scripts/export.mjs'); process.exit(1); }
  console.log('content.json and the website are current');
} else { writeFileSync(out, json); writeFileSync(site, page); console.log('content.json and the website written'); }
