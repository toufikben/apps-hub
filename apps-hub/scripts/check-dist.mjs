import { readFileSync, existsSync, readdirSync, statSync } from 'node:fs';
import { resolve, dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const dist = resolve(root, 'dist');
const apps = JSON.parse(readFileSync(resolve(root, 'src/data/apps.json'), 'utf8'));
const errors = [];
const page = (p) => resolve(dist, p.replace(/^\//, ''), 'index.html');

function checkFile(path, label) {
  if (!existsSync(path)) { errors.push(`${label}: missing file ${path.replace(dist, 'dist')}`); return null; }
  return readFileSync(path, 'utf8');
}

// Home + apps index in both locales
for (const lang of ['ar', 'en']) {
  for (const p of [`/${lang}/`, `/${lang}/apps/`, `/${lang}/about/`]) {
    const html = checkFile(page(p), p);
    if (html && !html.includes('hreflang')) errors.push(`${p}: missing hreflang`);
  }
}
// Each app page, per supported locale
for (const app of apps) {
  for (const lang of app.locales) {
    const p = `/${lang}/apps/${app.slug}/`;
    const html = checkFile(page(p), p);
    if (!html) continue;
    const lds = [...html.matchAll(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/g)].map(m => m[1]);
    if (!lds.length) errors.push(`${p}: no JSON-LD`);
    for (const ld of lds) { try { JSON.parse(ld); } catch { errors.push(`${p}: invalid JSON-LD`); } }
    if (!html.includes('SoftwareApplication')) errors.push(`${p}: missing SoftwareApplication schema`);
    if (app.availability === 'live' && app.packageId) {
      if (!html.includes(`id=${app.packageId}`)) errors.push(`${p}: live app missing Play link`);
      if (!html.includes('utm_campaign=' + app.slug)) errors.push(`${p}: Play link missing UTM`);
      if (html.includes('utm_campaign') && !html.includes('play.google.com')) errors.push(`${p}: UTM without Play domain`);
    }
    if (html.includes('lorem') || html.includes('undefined')) errors.push(`${p}: contains placeholder/undefined`);
  }
  // Unsupported locale must NOT exist (no hreflang to 404)
  for (const lang of ['ar', 'en'].filter(l => !app.locales.includes(l))) {
    if (existsSync(page(`/${lang}/apps/${app.slug}/`))) errors.push(`/${lang}/apps/${app.slug}/: page generated for unsupported locale`);
  }
}
// Category pages exist where count>0
const cats = [...new Set(apps.map(a => a.category))];
for (const c of cats) for (const lang of ['ar', 'en'])
  checkFile(page(`/${lang}/categories/${c}/`), `/${lang}/categories/${c}/`);

// Internal links resolve (sample: all href="/..." in app pages index)
function walk(dir) {
  return readdirSync(dir).flatMap(f => { const p = join(dir, f); return statSync(p).isDirectory() ? walk(p) : [p]; });
}
let internalChecked = 0;
for (const f of walk(dist).filter(f => f.endsWith('.html'))) {
  const html = readFileSync(f, 'utf8');
  for (const m of html.matchAll(/href="(\/(?:ar|en)\/[^"#]*)"/g)) {
    const href = m[1];
    internalChecked++;
    if (!existsSync(page(href)) && !existsSync(resolve(dist, href.replace(/^\//, '')))) errors.push(`${f.replace(dist,'')}: dead internal link ${href}`);
  }
}

if (errors.length) { console.error('CHECK FAILED:\n' + errors.slice(0, 40).map(e => ' - ' + e).join('\n')); process.exit(1); }
console.log(`check-dist OK — ${apps.length} apps, ${internalChecked} internal links verified.`);
