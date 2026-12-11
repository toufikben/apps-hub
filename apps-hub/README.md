# Apps Hub — موقع تطبيقات Toufik Bendjeddah

موقع ثابت ثنائي اللغة (عربي RTL + إنجليزي) لعرض التطبيقات وتحويل الترافيك إلى Google Play.
مبني بـ Astro، كل تطبيق يُعرَّف في ملف بيانات واحد فتتولّد صفحاته تلقائياً بكل لغة له.

## تشغيل ونشر

```bash
npm install
npm run build      # يتحقق من البيانات ثم يبني dist/
npm run preview    # معاينة محلية
```

**مهم قبل النشر:** عيّن `SITE_URL` في بيئة الاستضافة إلى نطاقك الحقيقي، مثال:
`SITE_URL=https://apps.yourdomain.com` — بدونها تُبنى روابط canonical/hreflang على النطاق الافتراضي.
النشر: ارفع مجلد `dist/` لأي استضافة ثابتة (GitHub Pages / Cloudflare Pages / Netlify).

## إضافة تطبيق جديد (عدد غير محدود)

1. انسخ أي عنصر في `src/data/apps.json` وعدّله:
   - `slug` فريد، `packageId` إن وُجد (يُولّد رابط Play تلقائياً)، `category` من: `security, journal, location, ai, services, records`
   - `name/tagline/description/features` لكل لغة تريد صفحة بها (`ar`/`en`) — وصف حقيقي لكل لغة، لا ترجمة آلية فارغة.
   - `privacy`: حقائق من سياسة التطبيق (account/ads/tracking/offline/server)
   - `privacyFolder`: اسم مجلد السياسة في `../privacy-site/` (الرابط يُبنى من `toufikben.github.io/privacy-policies/`)
   - `availability`: `"live"` فقط حين التطبيق منشور فعلاً في Play (يظهر زر المتجر) — غير ذلك `"soon"`.
   - `screenshots`: مسارات تحت `public/apps/<slug>/…` (WebP، أبعاد ثابتة)، وإلا تظهر بطاقة التطبيق بلا لقطات.
   - `rating/downloads`: اتركها `null` ما لم تكن حقيقية من Play Console — لا أرقام مختلقة.
2. `npm run validate` ثم `npm run build`.

## إضافة لغة جديدة (FR/DE/ES…)

1. `src/i18n/config.ts`: أضف `{ code:'fr', dir:'ltr', label:'Français', ogLocale:'fr_FR' }`.
2. `src/i18n/ui.ts`: أضف قاموس `fr` بنفس المفاتيح.
3. `astro.config.mjs`: أضف `'fr'` إلى `i18n.locales`.
4. في `apps.json`: أضف حقول اللغة للتطبيقات التي تريد صفحة فرنسية لها فقط (`locales: ["ar","en","fr"]` + نصوصها).

## SEO/ASO — ما هو مدمج

- صفحات تطبيق لكل لغة مدعومة فعلياً + hreflang + canonical + sitemap تلقائي.
- Schema: `SoftwareApplication` + `FAQPage` (من حقائق التطبيق) + `BreadcrumbList` + `ItemList` للتصنيفات.
- زر Play برابط رسمي + UTM (`utm_source=apps-hub&utm_medium=website&utm_campaign=<slug>`) وحدث `store_click` في `dataLayer`.
- CWV: خطوط مدمجة، صفر JS ثقيل، أبعاد صور ثابتة. تحقق: `npm run check` بعد البناء.

### مرحلة 2 (محرك الترافيك — موثّق، غير مُنفّذ بعد)
- صفحات `بدائل <تطبيق منافس>` و`X مقابل Y` بجداول مقارنة حقيقية (سعر/حساب/أوفلاين/خادم) — نمط AlternativeTo (~2.1M زيارة/شهر) لكن ببيانات أصلية فقط احتراماً لسياسة Google ضد المحتوى الرقيق.
- مقالات/أدلة: "أفضل تطبيق مذكرات مشفّرة"، "بدائل Breedera" إلخ، مربوطة داخلياً بصفحات التطبيقات.
- إحصاءات حقيقية لكل تطبيق (تقييم/تنزيلات/تاريخ تحديث) من Play Console أسبوعياً إن توفّرت.

## التحقق

```bash
npm run validate   # سلامة apps.json (تكرار، باقات، مجلدات سياسات)
npm run build
npm run check      # صفحات، JSON-LD، hreflang، روابط داخلية
```
