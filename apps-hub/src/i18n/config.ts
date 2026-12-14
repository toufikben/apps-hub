export interface LocaleDef {
  code: string;
  dir: 'rtl' | 'ltr';
  label: string;
  /** BCP-47 tag for <html lang> and hreflang */
  ogLocale: string;
}

/**
 * To add a language (e.g. French):
 * 1) Add an entry here.
 * 2) Add its dictionary in ui.ts.
 * 3) Add astro i18n locale in astro.config.mjs.
 * 4) Optionally add ar-like localized fields in apps.json entries.
 */
export const locales: LocaleDef[] = [
  { code: 'ar', dir: 'rtl', label: 'العربية', ogLocale: 'ar_DZ' },
  { code: 'en', dir: 'ltr', label: 'English', ogLocale: 'en_US' },
];

export const defaultLocale = 'ar';
export type LocaleCode = string;

export function getLocale(code: string | undefined): LocaleDef {
  return locales.find((l) => l.code === code) ?? locales.find((l) => l.code === defaultLocale)!;
}

export const categories = [
  'security',
  'journal',
  'location',
  'ai',
  'services',
  'records',
  'business',
] as const;
export type Category = (typeof categories)[number];
