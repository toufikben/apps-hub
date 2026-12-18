package dz.guardian.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

// Complete inventory of what GuardPay DZ does, grouped by theme (AR/FR). This page is the
// single in-app reference for every detection/check the app performs; keep it in sync with
// GuardianCore when a new detection ships.
public class FeaturesActivity extends Activity {

    // {groupAr, groupFr} and rows {titleAr, titleFr, descAr, descFr} flattened with markers:
    // a row whose desc is empty is a group header.
    private static final String[][] FEATURES = {
            {"الحماية حول تطبيق البنك", "Protection autour de l'application bancaire", "", ""},
            {"فتح البنك في سياق خطر",
                    "Ouverture de la banque en contexte risqué",
                    "عند فتح بريدي موب أو ECCP يفحص الحارس ما حولك الآن: مكالمة جارية، تطبيق تحكم عن بعد قريب، VoIP حديث، VPN أو بروكسي — وينبّهك قبل أن تُكمل أي تحويلة تحت الضغط.",
                    "À l'ouverture de BaridiMob ou ECCP, le Gardien vérifie votre contexte immédiat : appel en cours, contrôle à distance récent, VoIP, VPN ou proxy — et vous alerte avant tout virement sous pression."},
            {"توقيع البنك الرسمي",
                    "Signature officielle de la banque",
                    "يتحقق من توقيع تطبيق البنك المثبت على جهازك (SHA-256). أي نسخة موقعة بمفتاح آخر هي مزيفة حتماً مهما كان اسمها أو أيقونتها.",
                    "Vérifie la signature (SHA-256) de l'application bancaire installée. Toute copie signée avec une autre clé est forcément fausse, quels que soient son nom et son icône."},
            {"كشف مقلد البنك بالاسم والأيقونة",
                    "Détection des imitations par nom et icône",
                    "تشابه تحريري في الاسم (بما فيه الحروف المتشابهة مثل Baridim0b) وبصمة بصرية لأيقونة البنك الرسمي — يلتقط المقلد حتى لو غيّر اسمه ونسخ الأيقونة.",
                    "Similarité de nom (lettres confuses comprises, ex. Baridim0b) et empreinte visuelle de l'icône officielle — détecte l'imitation même renommée avec l'icône copiée."},
            {"التطبيقات المثبتة حديثاً حول البنك",
                    "Applications récemment installées",
                    "تطبيق مثبت قبل فتح البنك بدقائق (خاصة بصلاحيات شاشة أو وصول) يُوسم كسياق خطر — أسلوب التثبيت-ثم-الاتصال الشائع في الاحتيال.",
                    "Une application installée quelques minutes avant l'ouverture de la banque (surtout avec accès écran) est marquée à risque — le schéma classique installer-puis-appeler."},
            {"الروابط والرسائل والإشعارات", "Liens, messages et notifications", "", ""},
            {"روابط مزيفة بنقاط خطورة تكيفية",
                    "Liens factices à score adaptatif",
                    "الشرط أولاً: أن يشبه الرابط البنك (اسم بنكي: poste/baridi/eccp أو تقليد قريب بحرف واحد) — ثم تُجمع إشارات الخطر: امتداد رخيص، مسار دخول، واصلات وأرقام. الروابط العامة (Google، يوتيوب، واتساب…) والمواقع الرسمية poste.dz تُسجّل صفراً دائماً ولا تُنبّه مهما احتوت كلمات بنكية في البحث.",
                    "Condition première : le lien doit ressembler à la banque (mot bancaire : poste/baridi/eccp, ou quasi-homographe à une lettre) — ensuite les signaux s'additionnent : extension bon marché, chemin login, tirets et chiffres. Les sites généraux (Google, YouTube, WhatsApp…) et les officiels poste.dz valent toujours zéro, même avec des mots bancaires dans une recherche."},
            {"رابط مشبوه ظاهر على الشاشة",
                    "Lien suspect visible à l'écran",
                    "يمسح نص الشاشة وينبّه فقط عند ظهور رابط يشبه البنك (اسم بنكي أو تقليد قريب) — لا ينبّه على روابط Google أو أي موقع عام، ولا على النطاقات الرسمية. النص المكتوب أو الملصوق في الخانات يُفحص أيضاً لحظة كتابته.",
                    "Analyse le texte de l'écran et n'alerte que sur un lien ressemblant à la banque (mot bancaire ou quasi-homographe) — jamais sur Google ou un site général, ni sur les domaines officiels. Le texte tapé ou collé est vérifié instantanément."},
            {"طلبات السر بالجوار",
                    "Demandes de secret par proximité",
                    "اسم سرّ (PIN، OTP، كلمة سر، رقم البطاقة) قرب فعل مشاركة (أرسل، شارك، أعطني...) في الرسائل والإشعارات والشاشة — أيّاً كانت الصياغة الجديدة، لا عبارات محفوظة فقط.",
                    "Un nom de secret (PIN, OTP, mot de passe, numéro de carte) proche d'un verbe de partage (envoie, partage, donne...) dans les SMS, notifications et l'écran — quelle que soit la formulation, pas que des phrases figées."},
            {"إشعار مزيف ينتحل البنك",
                    "Fausse notification imitant la banque",
                    "إشعار خارج البنك الرسمي يحمل اسم البنك في العنوان وعبارة إلحاح قوية (تم إيقاف حسابك...) — مع استثناء إشعارات المحادثات كي لا تنبّه على كلام الناس عن البنك.",
                    "Notification hors banque officielle portant le nom de la banque dans le titre et une urgence forte (compte suspendu...) — avec exemption des messages de discussion pour ne pas alerter sur les conversations mentionnant la banque."},
            {"فحص الحافظة",
                    "Vérification du presse-papiers",
                    "فحص تلقائي كلما عاد الحارس للمقدمة، وبلاطة لوحة سريعة بنقرة من أي شاشة، وزر فحص يدوي، ومستمع خلفي حيث يسمح النظام. (أندرويد يمنع القراءة في الخلفية — لهذا الفحص عند التركيز هو الأبكر المسموح.)",
                    "Contrôle automatique à chaque retour du Gardien au premier plan, tuile d'accès rapide en un toucher depuis tout écran, bouton manuel et écoute en arrière-plan quand le système le permet. (Android bloque la lecture en arrière-plan — le contrôle à la prise de focus est donc le plus précoce autorisé.)"},
            {"التطبيقات والصلاحيات", "Applications et autorisations", "", ""},
            {"تنبيه لحظة التثبيت",
                    "Alerte à l'instant de l'installation",
                    "بمجرد تثبيت أي تطبيق جديد يفحص الحارس الحزمة فوراً (دون انتظار الفحص الدوري): توقيع بنك مختلف، حزمة تحكم عن بُعد، قدرة رؤية الشاشة، اسم بنك مقلد، أيقونة مطابقة للبنك، صلاحيات خطرة مجتمعة (SMS + ظهور فوق التطبيقات)، أو تطبيق بث جانبي — وتنبّه باسم التطبيق الحقيقي وحزمته.",
                    "Dès qu'une application est installée, le Gardien analyse immédiatement le paquet (sans attendre l'audit périodique) : signature bancaire différente, paquet de contrôle à distance, capacité de voir l'écran, nom de banque imité, icône identique à la banque, permissions dangereuses combinées (SMS + superposition) ou application de streaming latérale — avec le vrai nom et le paquet."},
            {"فحص دوري شامل للجهاز",
                    "Audit périodique complet de l'appareil",
                    "فحص مجدول: تطبيقات خطرة جديدة (تحكم عن بعد، بث شاشة، قراءة رسائل، تصوير خفي)، وتركيبة صلاحيات خطرة (رسائل SMS + ظهور فوق التطبيقات)، وفروق لقطات القدرات.",
                    "Contrôle planifié : nouvelles applications dangereuses (contrôle à distance, partage d'écran, lecture SMS, enregistrement caché), combo dangereux (SMS + superposition), et écarts de snapshots de capacités."},
            {"فروق لقطات القدرات الخطرة",
                    "Écarts de snapshots de capacités",
                    "يقارن دورياً: خدمات الوصول المفعلة، قارئو الإشعارات، مسؤول الجهاز، لوحة المفاتيح الافتراضية، تطبيق الرسائل الافتراضي، خدمة الملء التلقائي — أي جديد غريب ينبّه فوراً.",
                    "Compare périodiquement : services d'accessibilité, lecteurs de notifications, admin d'appareil, clavier par défaut, app SMS par défaut, service de remplissage auto — toute nouveauté inconnue alerte immédiatement."},
            {"خطف روابط البنك الرسمية",
                    "Détournement des liens bancaires",
                    "تطبيقات تدّعي فتح روابط poste.dz الرسمية (Intent) بدل البنك أو المتصفح — تُكشف بمقارنتها بمعالج عام عشوائي، وتظهر في الفحص وتنبّه عند ظهورها.",
                    "Applications prétendant ouvrir les liens officiels poste.dz (Intent) au lieu de la banque ou du navigateur — détectées par comparaison avec un hôte canari générique, signalées dans l'audit et alertées dès leur apparition."},
            {"التحكم عن بعد والشبكة", "Contrôle à distance et réseau", "", ""},
            {"مكالمات الإنترنت أثناء البنك",
                    "Appels internet pendant la banque",
                    "مكالمة واتساب/تليغرام/فايبر جارية أو حديثة، أو صوت مكالمة إنترنت نشط، مع فتح التطبيق المالي — السياق الكلاسيكي لضغط «الدعم» المزيف لسرقة OTP.",
                    "Appel WhatsApp/Telegram/Viber en cours ou récent, ou audio VoIP actif, pendant que la banque est ouverte — le contexte classique de pression du faux support pour voler l'OTP."},
            {"طلب مشاركة أو بث الشاشة",
                    "Demande de partage/partage d'écran système",
                    "حوار نظام لبدء بث الشاشة (MediaProjection) — أثناء فتح البنك أو قرب فتحه — يُنبّه كتجريبي: مشاركة الشاشة تعني رؤية أرقامك ورموزك.",
                    "Boîte système de diffusion d'écran (MediaProjection) — pendant ou juste avant l'ouverture de la banque — signalée à titre expérimental : partager l'écran expose vos codes."},
            {"نوافذ فوق البنك والملء التلقائي",
                    "Fenêtres sur la banque et remplissage auto",
                    "أي نافذة متراكبة فوق التطبيق المالي تُنسب لتطبيقها الحقيقي باسمها وأيقونتها وتوقيعها. وخدمة ملء تلقائي غريبة أثناء البنك تنبّه — خاصة في سياق مكالمة أو تحكم عن بعد.",
                    "Toute fenêtre superposée à la banque est attribuée à sa vraie application (nom, icône, signature). Un service de remplissage auto inconnu pendant la banque alerte — surtout en contexte d'appel ou de contrôle à distance."},
            {"VPN وبروكسي أثناء البنك",
                    "VPN et proxy pendant la banque",
                    "شبكة VPN مفعلة أو بروكسي نظام عام أثناء فتح التطبيق المالي — عملياتك قد تمر عبر خادم غريب.",
                    "VPN actif ou proxy système global pendant l'ouverture de la banque — vos opérations peuvent transiter par un serveur tiers."},
            {"كشف تفعيل ADB ووضع المطور والمنافذ المفتوحة",
                    "Détection ADB, options développeur et ports ouverts",
                    "أحصنة طروادة حديثة (RatHat/TZRat) تفعّل خيارات المطور والتصحيح (لاسلكي أو USB) بصمت عبر صلاحية الوصول وتقترن بهاتفك بصلاحية shell — بأي منفذ كان. الحارس يرصد تغيّر كل مفتاح (لقطات)، ويمسح المنافذ المستمعة فعلياً على الجهاز بلا رقم ثابت، ويفحص منفذ 5555 المعروف أيضاً.",
                    "Des chevaux de Troie récents (RatHat/TZRat) activent en silence les options développeur et le débogage (Wi-Fi ou USB) via l'accessibilité et s'appairent avec shell — sur n'importe quel port. Le Gardien surveille chaque bascule (snapshots), scanne les ports réellement en écoute sans numéro fixe, et teste aussi le port 5555 connu."},
            {"الجهاز والبطاقة", "Appareil et carte", "", ""},
            {"تعليمات تمرير البطاقة قرب الهاتف (NFC)",
                    "Consignes de carte près du téléphone (NFC)",
                    "نصوص تطلب تقريب بطاقتك من الهاتف (ترحيل NFC): الخبيث يلتقط نقرة البطاقة ويرحّلها لطرفية المجرم. تُكشف على الشاشة بالعربية والفرنسية والإنجليزية، وتطبيق البنك الرسمي مستثنى.",
                    "Textes demandant d'approcher votre carte du téléphone (relais NFC) : le malware capte le tap et le relaie vers le terminal du criminel. Détecté à l'écran en arabe, français et anglais ; l'app bancaire officielle est exclue."},
            {"تبديل الشريحة أثناء فتح البنك",
                    "Changement de carte SIM pendant la banque",
                    "تغيّر حالة شريحة الهاتف (إخراج أو تبديل) بينما التطبيق المالي مفتوح أو كان مفتوحاً قبل دقائق — أسلوب «تبديل الشريحة» الشائع لاختطاف رسائل التحقق. الحارس ينبّه لحظة حدوثه ويطلب التحقق من المشغّل فوراً.",
                    "Un changement d'état de la carte SIM (retrait ou échange) pendant que l'application bancaire est ouverte, ou l'était quelques minutes avant — l'attaque « SIM swap » qui détourne les SMS de vérification. Le Gardien alerte à l'instant et vous invite à vérifier auprès de l'opérateur."},
            {"مؤشرات سلامة الجهاز",
                    "Indicateurs de santé de l'appareil",
                    "Root محتمل، تصحيح USB مفعّل، تصحيح لاسلكي، منفذ 5555، وتاريخ تصحيحات أندرويد — تظهر في بطاقة الفحص كتنبيهات هادئة للمراجعة.",
                    "Root possible, débogage USB actif, débogage sans fil, port 5555 et ancienneté des correctifs Android — affichés dans la carte d'audit comme alertes calmes à vérifier."},
            {"لوحة مفاتيح ورسائل ومسؤول غريب",
                    "Clavier, SMS et admin inconnus",
                    "أثناء فتح البنك: لوحة مفاتيح افتراضية غير معروفة، تبدّل تطبيق الرسائل الافتراضي، أو مسؤول جهاز غريب — كلها تنبيهات فورية لأنها قنوات سرقة رموز كلاسيكية.",
                    "Pendant la banque : clavier par défaut inconnu, changement d'app SMS par défaut, ou admin d'appareil inconnu — alertes immédiates, canaux classiques de vol de codes."},
            {"بطاقة فحص الجهاز الكاملة",
                    "Carte d'audit complète de l'appareil",
                    "من الرئيسية: فحص عند الطلب لكل التطبيقات وتوقيعات البنك وقدراتها (وصول، تراكب، بدء تلقائي، إشعارات...) مقسمة لقسم «تحتاج انتباهك» محدد بالأسماء الحقيقية.",
                    "Depuis l'accueil : audit à la demande de toutes les applications, signatures bancaires et capacités (accessibilité, superposition, démarrage auto, notifications...), séparé en section « à vérifier » avec les vrais noms."},
            {"أدوات مساعدة", "Outils d'aide", "", ""},
            {"نصائح الحماية وطريقة السرقة",
                    "Conseils de protection et modes d'attaque",
                    "صفحة نصائح بأسلوب الاحتيال الحقيقي في الجزائر (مكالمة المصلحة التقنية، صفحات مزيفة، بث خبيث...) وخطوات حماية عملية، مع تنبيه إعادة تشغيل الهاتف أسبوعياً.",
                    "Page de conseils sur les vraies escroqueries en Algérie (appel du faux service technique, fausses pages, diffusion malveillante...) et gestes concrets, avec rappel de redémarrage hebdomadaire."},
            {"راحة الاستعمال",
                    "Confort d'utilisation",
                    "عربي/فرنسي، وضع كبار السن بنص أكبر، واجهة صفحات واضحة (رئيسية، صلاحيات مع حالة كل إذن وسبب الحاجة إليه، نصائح، إعدادات)، وبلاطة فحص حافظة في اللوحة السريعة.",
                    "Arabe/français, mode seniors en gros texte, interface à pages claire (accueil, autorisations avec statut et raison de chacune, conseils, réglages) et tuile presse-papiers dans l'accès rapide."},
            {"واجهة لا تتجمد أثناء الفحص",
                    "Interface sans gel pendant l'audit",
                    "الفحص الثقيل يعمل في خيط خلفي، ورسم نتائجه يُبث على دفعات بين الإطارات (Choreographer) بدل دفعة واحدة تجمّد الواجهة — التمرير يبقى سلساً حتى على الأجهزة الممتلئة بالتطبيقات.",
                    "L'audit lourd tourne sur un fil d'arrière-plan, et l'affichage des résultats est diffusé par lots entre les images (Choreographer) au lieu d'un bloc unique qui figeait l'interface — le défilement reste fluide même sur les appareils pleins d'applications."},
            {"إفصاحان بارزان منفصلان: خدمة الوصول والإشعارات",
                    "Deux consentements distincts : accessibilité et notifications",
                    "يظهر إفصاح خدمة الوصول عند كل تشغيل حتى توافق، وقبل طلب الوصول: لماذا نحتاجها وما نقرأه بالضبط (التطبيقات المثبتة، إجراءات أخرى على الشاشة، أحداث النوافذ). وإفصاح ثانٍ منفصل تماماً لقارئ الإشعارات قبل تفعيله (نصوص الإشعارات فقط). زران صريحان في كل شاشة: «أوافق وأكمل» و«لا أوافق» — وزر الرجوع رفض وليس موافقة أبداً. بلغتك أنت، والإنجليزية لأي لغة جهاز غير مدعومة.",
                    "L'écran d'accessibilité s'affiche à chaque lancement tant que vous n'avez pas consenti, et avant la demande d'accès : pourquoi elle est nécessaire et ce qui est lu (applications installées, autres actions à l'écran, événements de fenêtres). Une information totalement séparée couvre le lecteur de notifications avant son activation (textes des notifications uniquement). Deux choix explicites : \u00AB J'accepte et je continue \u00BB / \u00AB Je refuse \u00BB — Retour vaut refus, jamais un accord. Dans votre langue, avec l'anglais par défaut si votre langue n'est pas prise en charge."},
    };

    private String pick(String ar, String fr) {
        return L.isFr(this) ? fr : ar;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean senior = false;
        try { senior = GuardianCore.isSenior(this); } catch (Exception ignored) { }
        int titleSize = senior ? 19 : 16;
        int descSize = senior ? 17 : 14;
        int groupSize = senior ? 20 : 17;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(24));
        root.setBackgroundColor(Color.rgb(242, 247, 244));

        TextView header = new TextView(this);
        header.setText(pick("كل ما يفعله GuardPay DZ", "Tout ce que fait GuardPay DZ"));
        header.setTextSize(senior ? 24 : 21);
        // Locale-independent page marker for the CI gate. It must sit on a leaf that is
        // actually rendered inside the ScrollView: a description set on the ScrollView
        // itself never appears in a uiautomator dump, so the gate would always fail.
        header.setContentDescription("GuardPayFeatures");
        header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        header.setTextColor(Color.WHITE);
        header.setGravity(Gravity.CENTER);
        header.setPadding(dp(16), dp(16), dp(16), dp(16));
        header.setBackground(rounded(Color.rgb(11, 107, 79), 14));
        root.addView(header);

        TextView intro = new TextView(this);
        intro.setText(pick("هذه قائمة كاملة بما يكشفه الحارس آلياً وينبّهك عنه، مرتبة بالموضوعات. أما شرح أساليب اللصوص وكيف تحمي نفسك ففي صفحة «النصائح» — هنا الجرد التقني فقط، وهناك الشرح العملي.",
                "Voici la liste complète de ce que le Gardien détecte automatiquement et vous signale, classée par thèmes. L'explication des méthodes des voleurs et de vos gestes de protection est dans la page « Conseils » — ici l'inventaire technique seulement, là-bas le guide pratique."));
        intro.setTextSize(descSize);
        intro.setTextColor(Color.rgb(68, 85, 78));
        intro.setPadding(dp(4), dp(12), dp(4), dp(4));
        root.addView(intro);

        boolean fr = L.isFr(this);
        for (String[] row : FEATURES) {
            if (row[2].isEmpty()) {
                TextView g = new TextView(this);
                g.setText(fr ? row[1] : row[0]);
                g.setTextSize(groupSize);
                g.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                g.setTextColor(Color.rgb(11, 92, 67));
                g.setPadding(dp(4), dp(20), dp(4), dp(8));
                root.addView(g);
            } else {
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(14), dp(12), dp(14), dp(12));
                card.setBackground(rounded(Color.WHITE, 12));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = dp(10);
                card.setLayoutParams(lp);

                TextView t = new TextView(this);
                t.setText(fr ? row[1] : row[0]);
                t.setTextSize(titleSize);
                t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                t.setTextColor(Color.rgb(11, 92, 67));
                card.addView(t);

                TextView d = new TextView(this);
                d.setText(fr ? row[3] : row[2]);
                d.setTextSize(descSize);
                d.setTextColor(Color.rgb(52, 68, 61));
                d.setPadding(0, dp(4), 0, 0);
                card.addView(d);
                root.addView(card);
            }
        }

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        // No content description on the ScrollView itself: a description on a container
        // replaces its children for TalkBack, so the whole feature list read as a single
        // label. The CI marker lives on the header TextView instead.
        setContentView(sv);
    }
}
