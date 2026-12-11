# Apps Hub Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Bilingual Astro static site showcasing unlimited apps by Toufik Bendjeddah, converting organic traffic to Play Store installs.

**Architecture:** Single source of truth `src/data/apps.json`; Astro generates per-locale pages only where real localized content exists; i18n config extensible to new locales.

**Tech Stack:** Astro (latest), @astrojs/sitemap, Fontsource fonts, plain CSS. Node 24.

**Spec:** docs/superpowers/specs/2026-12-11-apps-hub-design.md

## Global Constraints
- No fabricated ratings/downloads/Play links: nullable fields hidden when absent.
- No JS-heavy frameworks; content visible without JS; CLS reserved via aspect-ratio.
- Every app page needs unique AR+EN name/tagline/description/features (anti thin-content).
- Play URL canonical pattern only: https://play.google.com/store/apps/details?id=<packageId>

## Review Focus
- App with packageId but availability=soon must show no live store button (no dead 404 conversions).
- Locale missing for an app: no generated page, no hreflang pointing to 404.
- RTL layout: logical CSS properties only (margin-inline-start etc.), no physical left/right in components.
- Duplicate AnimAi folders (anima/rafiq) collapse to one entry.
- JSON-LD offers.price present only with priceModel free/freemium; aggregateRating only when rating field non-null.

---
### Task 1: Scaffold + config + i18n + data types
**Files:** package.json, astro.config.mjs, src/i18n/config.ts, src/i18n/ui.ts, src/lib/apps.ts, .gitignore
- [ ] npm install astro @astrojs/sitemap @fontsource/cairo @fontsource/ibm-plex-sans-arabic @fontsource/archivo
- [ ] Config: site from SITE_URL env, sitemap integration, output static.
- [ ] locales=[ar(rtl,default), en(ltr)] with helper types LocaleCode, Localized<T>.

### Task 2: Data — apps.json (18 apps + Companion)
**Files:** src/data/apps.json, scripts/validate-apps.mjs
- [ ] Author entries from privacy-site harvest + companion listing; privacyUrl base https://toufikben.github.io/privacy-policies/<folder>/
- [ ] Validator: unique slug/package, required ar/en fields, package regex, category in known set, privacy folder exists in ../privacy-site when local.

### Task 3: Layout + components + styles
**Files:** src/layouts/BaseLayout.astro, src/components/{Header,Footer,AppCard,StoreButtons,JsonLd}.astro, src/styles/global.css
- [ ] SEO head: title/desc template, canonical, hreflang per existing locales, OG, JSON-LD slot, lang/dir on html.
- [ ] StoreButtons: Play URL + UTM (source=apps-hub, medium=website, campaign=slug), click pushes to dataLayer.
- [ ] CSS: dark editorial design, logical properties, focus-visible, reduced-motion, 44px targets.

### Task 4: Pages
**Files:** src/pages/index.astro (redirect /ar/), src/pages/[lang]/index.astro, src/pages/[lang]/apps/index.astro, src/pages/[lang]/apps/[slug].astro, src/pages/[lang]/categories/[cat].astro, src/pages/[lang]/about.astro, src/pages/404.astro
- [ ] Home: hero, featured, filter-by-category links (no JS filter dependency; category index pages), principles from real privacy facts, all-apps grid.
- [ ] App page: gallery slot for screenshots (empty-safe), features, privacy facts table, FAQ schema+section, related apps, store CTA.
- [ ] Category pages list real members only.

### Task 5: Verify + README + deploy docs
**Files:** scripts/check-dist.mjs, README.md
- [ ] npm run build; node scripts/check-dist.mjs (pages, JSON-LD parse, hreflang targets exist, internal links resolve).
- [ ] README AR: add app, add language, set SITE_URL, flip availability, screenshots spec, deploy (GitHub/Cloudflare Pages), Phase-2 roadmap.
- [ ] Serve dist preview, curl smoke test /, /ar/, /en/, sample app pages = 200.

### Task 6: Commit
- [ ] git add apps-hub; commit feat(apps-hub): bilingual app showcase site.
