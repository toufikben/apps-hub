# 65 — الرفض الرابع (1.12.15) والسبب الجذري المكتشف: فصل إفصاح Accessibility عن قارئ الإشعارات — الإصدار 1.12.17

**التاريخ:** 16 ديسمبر 2026
**الحالة:** تعديل جذري مطبَّق في 1.12.17 (versionCode 43) — بانتظار بناء CI، ثم إعادة تسجيل الفيديو، ثم إرسال واحد فقط.

---

## 1) ما حدث قبل هذا الملف

- 1.12.15 (versionCode 41) رُفض في 16 ديسمبر 2026 للمرة الرابعة، بنفس ثلاث ملاحظات Accessibility:
  1. Prominent disclosure — Non compliant design
  2. Insufficient data use declaration in the prominent disclosure (Other actions)
  3. Missing description in Play Listing
- أُنجز 1.12.16 (versionCode 42): شاشة إفصاح كاملة مستقلة، لغة الجهاز بما فيها الإنجليزية، أسماء أنواع البيانات حرفياً، إصلاح a11y_desc، فقرة إنجليزية أولاً في وصف المتجر، فيديو مبدئي.
- **لكن 1.12.16 كان ما يزال يجمع خدمة Accessibility وقارئ الإشعارات في شاشة إفصاح واحدة.**

## 2) السبب الجذري المؤكد (دليل رسمي)

استُخدم نموذج الدعم في Play Console (`create-support-ticket?form=27`) للتطبيق GuardPay DZ، وأعاد المحرك توصية صريحة:

> "The prominent disclosure for the AccessibilityService API **cannot be included with other disclosures** pertaining to personal or sensitive data collection. It must be a separate, dedicated disclosure...
> In your current implementation and screenshot, your disclosure **bundles the Accessibility service together with the notification listener**... Combining multiple sensitive permissions or access mechanisms into a single consent screen violates the requirement... You need to decouple them into distinct disclosure and consent steps."

ونص سياسة Google الرسمية (Use of the AccessibilityService API) يؤكد حرفياً:

> "**Cannot be included with other disclosures** pertaining to personal or sensitive data collection. This should be a separate disclosure indicating why the app requires the AccessibilityService API and any potential use cases."

**الخلاصة:** كل الرفضات السابقة («Non compliant design») سببها الجمع بين الإفصاحين، وليس تصميم الشاشة نفسه. 1.12.16 كان سيُرفض للمرة الخامسة لنفس السبب.

كما لاحظ المحرك أن زر الموافقة في لقطة الشاشة كان محجوباً بـ toast الحافظة («GuardPay DZ pasted from your clipboard») — لذا يجب ألا تظهر أي لقطة/فيديو بهذا الـ toast.

## 3) ما تغيّر في 1.12.17 (versionCode 43)

### فصل الإفصاحين (التغيير الجوهري)
- **إفصاح Accessibility مستقل تماماً**: لا يذكر قارئ الإشعارات ولا نصوص الإشعارات مطلقاً. يعرض فقط:
  - لماذا نحتاج AccessibilityService
  - التطبيقات المثبتة (Installed apps)
  - إجراءات أخرى (Other actions)
  - أحداث النوافذ
  - كيف تُستخدم البيانات (على الجهاز فقط، في الذاكرة)
- **إفصاح ثانٍ منفصل تماماً لقارئ الإشعارات**: يظهر فقط عند طلب تفعيل قارئ الإشعارات، ويذكر نصوص الإشعارات فقط، ولا يذكر خدمة Accessibility أو أنواع بياناتها.
- **موافقتان منفصلتان**: مفتاح تخزين مستقل لكل شاشة (`a11y_disclosure_ok` و`notif_disclosure_ok`)، والرفض/الرجوع لا يُحتسب موافقة في أي منهما.
- نقاط طلب قارئ الإشعارات الثلاثة كلها تستخدم الإفصاح المنفصل: صفحة الصلاحيات، معالج كبار السن، وأي مدخل آخر.

### الملفات المعدّلة
- `GuardianCore.java`: نصوص الإفصاح المنفصلة (عربي/فرنسي/إنجليزي)، `disclosureTexts` نقية قابلة لاختبار JVM، `showNotifDisclosure`، مفاتيح موافقة منفصلة. **حُذف** بند «نصوص الإشعارات» وكل ذكر لقارئ الإشعارات من نص Accessibility.
- `DisclosureActivity.java`: تستقبل نوع الإفصاح (`accessibility` أو `notifications`)، تعرض النص المناسب، تحفظ مفتاح الموافقة الصحيح، تتجاوز البنود الفارغة. **حُذفت** مصفوفات النصوص القديمة المدمجة من داخل النشاط (انتقلت إلى النواة).
- `MainActivity.java`: بطاقة قارئ الإشعارات تعرض إفصاح الإشعارات المستقل بدل إفصاح Accessibility.
- `SeniorWizardActivity.java`: خطوة فحص الروابط والإشعارات تعرض إفصاح الإشعارات المستقل.
- `FeaturesActivity.java`: صف الميزة أصبح «إفصاحان بارزان منفصلان: خدمة الوصول والإشعارات» ويشرح الفصل.
- `LogicTest.java`: +12 فحصاً تمنع مستقبلاً إعادة الدمج (Accessibility لا يذكر الإشعارات، والإشعارات لا تذكر Accessibility، والمفاتيح مختلفة).
- `build.gradle.kts`: versionCode 43 / versionName 1.12.17.

### ما لم يُحذف
- لا حذف لأي ملف، ولا صلاحية، ولا ميزة، ولا بيانات مستخدم.
- لا تغيير في سياسة الخصوصية ولا في إعلان Accessibility (نفس أنواع البيانات: Installed apps + Other actions).
- لم يُرسل أي شيء إلى Google بعد هذا التعديل.

## 4) الفيديو (يُعاد تسجيله بعد البناء)

الفيديو القديم `disclosure_video_owner_review.mp4` أصبح **غير صالح** لأنه يعرض الشاشة المدمجة القديمة (وبها toast الحافظة). يجب:
1. تثبيت 1.12.17 على الهاتف (تحديث فوق 1.12.16 أو تثبيت نظيف).
2. مسح بيانات التطبيق إن لزم لإظهار إفصاح البداية الباردة.
3. تسجيل: فتح التطبيق ← الإفصاح الكامل مع تمرير بطيء ← رفض ← إعادة الفتح من صفحة الصلاحيات ← موافقة ← منح Accessibility من إعدادات النظام ← ميزة أساسية (رابط بنكي مزيف يظهر على الشاشة فينبّه الحارس).
4. بدون toast الحافظة، وبدون أي ذكر للإشعارات داخل مقطع Accessibility.
5. عرض الفيديو على المالك للموافقة قبل أي رفع.
6. رفع إلى YouTube غير مدرج ثم تحديث رابط الفيديو في إعلان Accessibility.

## 5) خطوات الإرسال (بعد الموافقة فقط)

1. بناء CI أخضر + التحقق من AAB: versionCode 43 / versionName 1.12.17.
2. نشر 1.12.17 إلى المسار الداخلي والتحقق من الشاشات.
3. تحديث رابط الفيديو في إعلان Accessibility وحفظه.
4. التحقق من وصف المتجر: فقرة إنجليزية أولاً تذكر AccessibilityService بوضوح ولا تجمع الإفصاحين.
5. ترقية 1.12.17 إلى الإنتاج (100%، الجزائر) وإرسال للمراجعة مرة واحدة فقط.
6. توثيق رقم الإرسال والنتيجة.

## 5.1) نتيجة التنفيذ (17 ديسمبر 2026)

- بناء CI أخضر على API 34 و35 (run 49847016371) والاختبارات **153/153**.
- AAB موقّع: versionCode 43 / versionName 1.12.17 (تم التحقق بـ aapt2).
- ثُبّت على هاتف المالك Realme RMX3910 نظيفاً، وكل الدفق تحقّق بصرياً (لقطات في `vidrec`).
- **الفيديو النهائي**: `C:\Users\Administrator\Desktop\GuardPay-DZ-disclosure-video.mp4` (118 ثانية، 720×1600، H.264، تعليقات إنجليزية). يحتوي: فتح التطبيق، الإفصاح كاملاً بتمرير بطيء، الرفض، بطاقة الإشعارات، إفصاح الإشعارات المنفصل، إعادة فتح إفصاح الوصول والموافقة، منح خدمتي الوصول من إعدادات أندرويد، كتابة رابط بنكي مزيف، وظهور تنبيه الحارس على الرابط نفسه.
- رُفع إلى رابط الإعلان: `https://toufikben.github.io/guardianpay-privacy/disclosure.mp4` (14,024,200 بايت، HTTP 200).
- حُذف الفيديو القديم `disclosure_video_owner_review.mp4` (كان يعرض الشاشة المدمجة غير المطابقة).

## 5.2) الإرسال (17 ديسمبر 2026)

- رُفعت حزمة 1.12.17 (43) إلى مسار الإنتاج في Play Console (تجاوزت مرحلة التحقق، ظهرت في جدول الحزم).
- كُتبت ملاحظات الإصدار بالعربية، ونسبة الطرح 100%.
- ضُغط «Submit 11 changes for review»، وبدأت فحوصات Play السريعة ثم نُفّذ الإرسال بعد تأكيد الحوار.
- **الحالة النهائية: Changes in review** — إصدار الإنتاج **1.12.17 (43)** داخل قائمة المراجعة (المدة المعتادة حتى 7 أيام).

## 5.3) حالة الجهاز بعد التسجيل

- خدمتا Accessibility مفعّلتان، وقارئ الإشعارات أُعيد تفعيله، وإذن الإشعارات ممنوح.
- بيانات التطبيق صُفّرت بإعادة التثبيت النظيف (تبدأ فترة التجربة من جديد) — لا تأثير على الحماية أو الوظائف.

## 6) المخاطر المتبقية

- إن ظهر رفض خامس، سيكون سبباً جديداً وليس التصميم؛ عندها يُستخدم نموذج الاعتراض/التذكرة البشرية مع نص الدعم أعلاه كدليل.
- الجهاز (Realme) قد يفصل ADB؛ يجب إعادة توصيله قبل التسجيل.
- يجب عدم إرفاق لقطة فيها toast الحافظة أو أي حوار نظام يحجب الأزرار.