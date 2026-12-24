// Stops a deploy if a script has a syntax error, card data is incomplete, or an API key was pasted in.
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

const html = readFileSync(new URL('../site/index.html', import.meta.url), 'utf8');
const errors = [];
const scripts = [...html.matchAll(/<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/g)].map(m => m[1]);
scripts.forEach((code, i) => {
  try { new vm.Script(code); } catch (e) { errors.push(`script ${i + 1}: ${e.message}`); }
});

const data = html.split('<script id="data">')[1]?.split('</script>')[0];
if (!data) errors.push('card data is missing');
else if (!errors.length) {
  const { CARDS, STORY, PLACES, IDEAS } = vm.runInNewContext(`${data};({CARDS,STORY,PLACES,IDEAS})`);
  const ids = new Set(CARDS.map(c => c.id));
  if (ids.size !== CARDS.length) errors.push('two cards share an id');
  for (const c of CARDS) {
    for (const k of ['s', 'sy', 'w', 'ref', 'sa', 'tr', 'm', 'e', 'n', 'a']) if (!c[k]) errors.push(`${c.id}: "${k}" is empty`);
    if (!c.v?.length || !c.mo?.length) errors.push(`${c.id}: views or moods are missing`);
    if (!STORY[c.id]?.[2]) errors.push(`${c.id}: story is missing`);
  }
  PLACES.forEach((p, i) => { if (CARDS.filter(c => c.p === i).length !== 5) errors.push(`${p.n}: needs exactly 5 cards`); });
  for (const [name, [, links, cards]] of Object.entries(IDEAS)) {
    links.forEach(l => IDEAS[l] || errors.push(`${name}: unknown idea ${l}`));
    cards.forEach(c => ids.has(c) || errors.push(`${name}: unknown card ${c}`));
  }
  console.log(`${CARDS.length} cards and ${Object.keys(STORY).length} stories checked`);
}
if (/gsk_[A-Za-z0-9]{20,}|sk-or-v1-[a-f0-9]{20,}|AIza[\w-]{30,}/.test(html)) errors.push('an API key is in the file');
if (errors.length) { console.error(errors.join('\n')); process.exit(1); }
