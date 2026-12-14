// @ts-check
import { defineConfig } from 'astro/config';
import sitemap from '@astrojs/sitemap';

export default defineConfig({
  // Set SITE_URL in your host env (e.g. https://apps.yourdomain.com) for correct canonical/hreflang/sitemap absolute URLs.
  site: process.env.SITE_URL || 'https://toufikbendjeddah.dev',
  // GitHub Pages project site is served under /<repo>/ — build with BASE_PATH=/apps-hub there.
  base: process.env.BASE_PATH || '/',
  output: 'static',
  integrations: [sitemap()],
  i18n: {
    defaultLocale: 'ar',
    locales: ['ar', 'en'],
    routing: { prefixDefaultLocale: true, redirectToDefaultLocale: false },
  },
});
