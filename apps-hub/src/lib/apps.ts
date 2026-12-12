import appsData from '../data/apps.json';
import { categories, type Category, type LocaleCode } from '../i18n/config';

export type PrivacyCode = 'none' | 'required' | 'optional' | 'yes' | 'no' | 'full' | 'partial' | 'ours' | 'third-party';
export interface PrivacyFacts {
  account: PrivacyCode;
  ads: PrivacyCode;
  tracking: PrivacyCode;
  offline: PrivacyCode;
  server: PrivacyCode;
}

export interface AppEntry {
  slug: string;
  packageId: string | null;
  category: Category;
  availability: 'live' | 'soon';
  featured: boolean;
  priceModel: 'free' | 'freemium' | 'paid';
  accent: string;
  initials: string;
  privacyFolder: string;
  privacy: PrivacyFacts;
  name: Record<string, string>;
  tagline: Record<string, string>;
  description: Record<string, string[]>;
  features: Record<string, string[]>;
  screenshots: string[];
  feature?: string | null;
  rating: number | null;
  downloads: string | null;
  locales: string[];
}

export const apps = appsData as unknown as AppEntry[];
export const PRIVACY_BASE = 'https://toufikben.github.io/privacy-policies';

export function privacyUrl(app: AppEntry): string | null {
  return app.privacyFolder ? `${PRIVACY_BASE}/${app.privacyFolder}/` : null;
}

/** Canonical Google Play URL pattern — only when a package id is known. */
export function playUrl(app: AppEntry, lang: LocaleCode): string | null {
  if (!app.packageId) return null;
  const u = new URL('https://play.google.com/store/apps/details');
  u.searchParams.set('id', app.packageId);
  u.searchParams.set('hl', lang === 'ar' ? 'ar' : 'en');
  u.searchParams.set('utm_source', 'apps-hub');
  u.searchParams.set('utm_medium', 'website');
  u.searchParams.set('utm_campaign', app.slug);
  return u.toString();
}

export function appSupportsLocale(app: AppEntry, lang: LocaleCode): boolean {
  return app.locales.includes(lang) && Boolean(app.name[lang]) && Boolean(app.description[lang]?.length);
}

export function appsForLocale(lang: LocaleCode): AppEntry[] {
  return apps.filter((a) => appSupportsLocale(a, lang));
}

export function appsInCategory(cat: Category, lang: LocaleCode): AppEntry[] {
  return appsForLocale(lang).filter((a) => a.category === cat);
}

export function categoryCounts(lang: LocaleCode): { cat: Category; count: number }[] {
  return categories.map((cat) => ({ cat, count: appsInCategory(cat, lang).length }));
}

export function relatedApps(app: AppEntry, lang: LocaleCode, n = 3): AppEntry[] {
  const same = appsForLocale(lang).filter((a) => a.slug !== app.slug && a.category === app.category);
  const rest = appsForLocale(lang).filter((a) => a.slug !== app.slug && a.category !== app.category);
  return [...same, ...rest].slice(0, n);
}

export function getFaqs(app: AppEntry, lang: LocaleCode, tr: any): { q: string; a: string }[] {
  const isAr = lang === 'ar';
  const priceLabel = app.priceModel === 'free' ? tr.priceFree : app.priceModel === 'freemium' ? tr.priceFreemium : tr.pricePaid;
  const faqs: { q: string; a: string }[] = [
    {
      q: isAr ? `هل ${app.name[lang]} مجاني؟` : `Is ${app.name[lang]} free?`,
      a: isAr ? `${priceLabel}. راجع صفحة التطبيق على Google Play للتفاصيل الحالية.` : `${priceLabel}. See the Google Play listing for current details.`,
    },
    {
      q: isAr ? 'هل أحتاج حساباً لاستخدام التطبيق؟' : 'Do I need an account to use the app?',
      a: isAr
        ? app.privacy.account === 'none'
          ? 'لا. التطبيق بلا حساب مستخدمين، وبياناتك لا تُرفع إلى خادم للمطوّر.'
          : app.privacy.account === 'required'
            ? 'نعم، هذا التطبيق يحتاج حساباً لأنه خدمة متصلة بخادم. راجع سياسة الخصوصية لمعرفة ما يُحفظ وكيفية حذفه.'
            : 'الحساب اختياري. راجع جدول حقائق الخصوصية وسياسة التطبيق للتفاصيل.'
        : app.privacy.account === 'none'
          ? 'No. The app has no user accounts, and your data is not uploaded to a developer server.'
          : app.privacy.account === 'required'
            ? 'Yes, this app needs an account because it is a server-connected service. See its privacy policy for what is stored and how to delete it.'
            : 'An account is optional. See the privacy facts table and the app policy for details.',
    },
    {
      q: isAr ? 'هل يعمل التطبيق دون اتصال بالإنترنت؟' : 'Does the app work offline?',
      a: isAr
        ? app.privacy.offline === 'full'
          ? 'نعم، يعمل كاملاً على جهازك دون اتصال.'
          : app.privacy.offline === 'partial'
            ? 'جزئياً: الوظائف الأساسية محلية على الجهاز، وبعض الوظائف الاختيارية تحتاج اتصالاً. راجع الوصف أعلاه.'
            : 'لا، هذا التطبيق خدمة متصلة بالإنترنت. راجع سياسة الخصوصية لمعرفة البيانات المعالجة.'
        : app.privacy.offline === 'full'
          ? 'Yes, it works fully on your device offline.'
          : app.privacy.offline === 'partial'
            ? 'Partially: core features are local on-device; some optional features need a connection. See the description above.'
            : 'No, this app is an internet-connected service. See its privacy policy for processed data.',
    },
    {
      q: isAr ? 'أين أقرأ سياسة الخصوصية الكاملة؟' : 'Where can I read the full privacy policy?',
      a: isAr
        ? 'كل تطبيق له سياسة خصوصية منشورة كاملة تربطها هذه الصفحة، وتشرح ما يُجمع وأين يُحفظ وكيفية حذفه.'
        : 'Every app has a full published privacy policy linked from this page, explaining what is collected, where it is stored, and how to delete it.',
    },
  ];
  return faqs;
}
