import { readFileSync, existsSync } from 'node:fs';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const apps = JSON.parse(readFileSync(resolve(root, 'src/data/apps.json'), 'utf8'));
const privacyRoot = resolve(root, '../privacy-site');
const errors = [];
const warnings = [];
const slugs = new Set();
const pkgs = new Set();
const pkgRe = /^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$/;
const categories = ['security', 'journal', 'location', 'ai', 'services', 'records', 'business'];

for (const a of apps) {
  const id = a.slug || '(no slug)';
  if (!a.slug || !/^[a-z0-9-]+$/.test(a.slug)) errors.push(`${id}: bad slug`);
  if (slugs.has(a.slug)) errors.push(`${id}: duplicate slug`);
  slugs.add(a.slug);
  if (a.packageId) {
    if (!pkgRe.test(a.packageId)) errors.push(`${id}: bad packageId ${a.packageId}`);
    if (pkgs.has(a.packageId)) errors.push(`${id}: duplicate packageId`);
    pkgs.add(a.packageId);
  } else if (a.availability === 'live') {
    errors.push(`${id}: availability=live but no packageId (cannot link to Play)`);
  }
  if (!categories.includes(a.category)) errors.push(`${id}: unknown category ${a.category}`);
  for (const lang of ['ar', 'en']) {
    if (!a.name?.[lang]) errors.push(`${id}: missing name.${lang}`);
    if (!a.tagline?.[lang]) errors.push(`${id}: missing tagline.${lang}`);
    if (!a.description?.[lang]?.length) errors.push(`${id}: missing description.${lang} (thin page risk)`);
    if ((a.description?.[lang]?.join(' ').length ?? 0) < 120) warnings.push(`${id}: description.${lang} short`);
    if (!a.features?.[lang]?.length) errors.push(`${id}: missing features.${lang}`);
  }
  if (!a.privacy) errors.push(`${id}: missing privacy facts`);
  if (a.privacyFolder && !/^[a-z0-9-]+$/.test(a.privacyFolder))
    errors.push(`${id}: privacyFolder "${a.privacyFolder}" bad slug format`);
  if (a.privacyFolder && existsSync(privacyRoot) && !existsSync(resolve(privacyRoot, a.privacyFolder, 'index.html')))
    errors.push(`${id}: privacyFolder "${a.privacyFolder}" not found in ../privacy-site`);
  if (a.feature && !existsSync(resolve(root, 'public', a.feature.replace(/^\//, '')))) errors.push(`${id}: feature image missing public${a.feature}`);
  for (const s of a.screenshots ?? []) {
    if (!existsSync(resolve(root, 'public', s.replace(/^\//, '')))) errors.push(`${id}: screenshot missing public${s}`);
  }
  if (a.rating !== null && (typeof a.rating !== 'number' || a.rating < 0 || a.rating > 5)) errors.push(`${id}: rating out of range`);
}

if (!existsSync(privacyRoot)) warnings.push('privacy-site/ not present (CI) — folder existence checked locally only; slug format still validated.');
console.log(`Validated ${apps.length} apps (${apps.filter(a=>a.packageId).length} with packageId).`);
for (const w of warnings) console.log('WARN', w);
if (errors.length) { console.error('ERRORS:\n' + errors.map(e => ' - ' + e).join('\n')); process.exit(1); }
console.log('apps.json OK');
