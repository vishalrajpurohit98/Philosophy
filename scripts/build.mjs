// Makes the website from site/index.html, which stays one complete file that also works on its own.
// The fonts and the long texts become files of their own, and a service worker keeps everything on the reader's device.
//   node scripts/build.mjs [folder]    writes to dist/ unless a folder is given
import { createHash } from 'node:crypto';
import { cpSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const site = fileURLToPath(new URL('../site/', import.meta.url)), out = process.argv[2] || fileURLToPath(new URL('../dist/', import.meta.url));
rmSync(out, { recursive: true, force: true }); mkdirSync(out, { recursive: true }); cpSync(site, out, { recursive: true });
let html = readFileSync(join(site, 'index.html'), 'utf8');
const hash = x => createHash('sha256').update(x).digest('hex').slice(0, 10), files = [];
const cut = (what, find, f) => { let n = 0; html = html.replace(find, (...a) => { n++; return f(...a); }); if (!n) { console.error(`${what} not found in site/index.html`); process.exit(1); } };

cut('fonts', /font-display:block;src:url\(data:font\/woff2;base64,([^)]+)\)/g, (_, b) => {
  const data = Buffer.from(b, 'base64'), name = `font-${hash(data)}.woff2`;
  writeFileSync(join(out, name), data); files.push(name);
  return `font-display:swap;src:url(${name})`;
});
cut('long texts', /<script id="deep">([\s\S]*?)<\/script>\n?/, (_, code) => { writeFileSync(join(out, 'deep.js'), code); files.push('deep.js'); return ''; });
// The two fonts that are on every screen start to load at once.
const [title, text] = files;
cut('head', '<style>', () => `${[title, text].map(f => `<link rel="preload" href="${f}" as="font" type="font/woff2" crossorigin>`).join('')}\n<style>`);
cut('end of the page', /<\/body>|$/, m => `<script>if('serviceWorker' in navigator&&isSecureContext)addEventListener('load',()=>navigator.serviceWorker.register('sw.js').catch(()=>{}))</script>\n${m}`);
const deep = readFileSync(join(out, 'deep.js')), version = hash(html + hash(deep));
// A new version of the page always asks for the long texts that belong to it.
html = html.replace("s.src='deep.js'", `s.src='deep.js?${hash(deep)}'`); files[files.indexOf('deep.js')] = `deep.js?${hash(deep)}`;
writeFileSync(join(out, 'index.html'), html);
writeFileSync(join(out, 'sw.js'), `// Written by scripts/build.mjs. Answers from the device first, and fetches a new version in the background for the next visit.
const NAME = 'ashvattha-${version}', FILES = ${JSON.stringify(['./', ...files])};
addEventListener('install', e => e.waitUntil(caches.open(NAME).then(c => c.addAll(FILES.map(f => new Request(f, { cache: 'reload' })))).then(() => skipWaiting())));
addEventListener('activate', e => e.waitUntil(caches.keys().then(l => Promise.all(l.filter(n => n.startsWith('ashvattha-') && n !== NAME).map(n => caches.delete(n)))).then(() => clients.claim())));
addEventListener('fetch', e => {
  const u = new URL(e.request.url);
  if (e.request.method !== 'GET' || u.origin !== location.origin) return;
  const key = e.request.mode === 'navigate' ? './' : e.request;
  e.respondWith(caches.match(key).then(r => r || fetch(e.request)));
});
`);
console.log(`Website built: index.html ${(html.length / 1024).toFixed(0)} KB, deep.js ${(deep.length / 1024).toFixed(0)} KB, ${files.length - 1} fonts`);
