package dz.guardian.app;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

public final class L {
    private static final Map<String, String> AR = new HashMap<>();
    private static final Map<String, String> FR = new HashMap<>();

    static {
        AR.put("nav_home", "الرئيسية");
        AR.put("nav_perms", "الصلاحيات");
        AR.put("nav_tips", "النصائح");
        AR.put("nav_settings", "الإعدادات");
        AR.put("status_title", "حالة حمايتك الآن");
        AR.put("actions_title", "التفعيل والصلاحيات");
        AR.put("scan_title", "فحص الجهاز والتوقيع");
        AR.put("audit_btn", "افحص توقيع البنكين وأخطار الجهاز");
        AR.put("learn_title", "تعلّم واحمِ نفسك");
        AR.put("tips_btn", "نصائح الحماية وطرق السرقة");
        AR.put("sub_btn", "الاشتراك والتجربة المجانية");
        AR.put("reonboard_btn", "إعادة شرح البداية");
        AR.put("sim_title", "محاكاة اختبار (للتجربة فقط)");
        AR.put("perm_title", "تفعيل الصلاحيات خطوة بخطوة");
        AR.put("perm_intro", "كل صلاحية هنا مشروحة: لماذا نحتاجها، كيف تفعّلها، وحالتها الحقيقية على جهازك الآن. لا شيء يعمل في الخفاء.");
        AR.put("why", "لماذا؟");
        AR.put("how", "كيف؟");
        AR.put("status_now", "الحالة الآن");
        AR.put("open_settings", "افتح الإعدادات");
        AR.put("request_perm", "اطلب الإذن");
        AR.put("refresh", "تحديث الفحص");
        AR.put("settings_title", "الإعدادات");
        AR.put("language_label", "لغة الواجهة");
        AR.put("senior_label", "وضع كبار السن (نص أكبر)");
        AR.put("share_title", "شارك التطبيق");
        AR.put("copy_link", "نسخ رابط التثبيت");
        AR.put("copied", "نُسخ الرابط");
        AR.put("share_link", "مشاركة الرابط");
        AR.put("privacy_btn", "سياسة الخصوصية");
        AR.put("trial_active", "التجربة المجانية: متبقٍّ %d أيام");
        AR.put("trial_expired", "انتهت التجربة المجانية — اشترك للمتابعة");
        AR.put("on", "مفعّل");
        AR.put("off", "مطفأ");
        AR.put("listed_on", "مدرجة مفعّلة في النظام");
        AR.put("listed_off", "غير مفعّلة");
        AR.put("granted", "ممنوح");
        AR.put("not_granted", "غير ممنوح");

        FR.put("nav_home", "Accueil");
        FR.put("nav_perms", "Autorisations");
        FR.put("nav_tips", "Conseils");
        FR.put("nav_settings", "Réglages");
        FR.put("status_title", "État de votre protection");
        FR.put("actions_title", "Activation et autorisations");
        FR.put("scan_title", "Analyse appareil et signatures");
        FR.put("audit_btn", "Vérifier les signatures des banques");
        FR.put("learn_title", "Apprenez et protégez-vous");
        FR.put("tips_btn", "Conseils et méthodes des voleurs");
        FR.put("sub_btn", "Abonnement et essai gratuit");
        FR.put("reonboard_btn", "Revoir la présentation");
        FR.put("sim_title", "Simulation de test (uniquement)");
        FR.put("perm_title", "Activer les autorisations pas à pas");
        FR.put("perm_intro", "Chaque autorisation est expliquée : pourquoi, comment l'activer, et son état réel sur votre appareil.");
        FR.put("why", "Pourquoi ?");
        FR.put("how", "Comment ?");
        FR.put("status_now", "État actuel");
        FR.put("open_settings", "Ouvrir les réglages");
        FR.put("request_perm", "Demander l'autorisation");
        FR.put("refresh", "Actualiser le contrôle");
        FR.put("settings_title", "Réglages");
        FR.put("language_label", "Langue de l'interface");
        FR.put("senior_label", "Mode seniors (texte plus grand)");
        FR.put("share_title", "Partager l'application");
        FR.put("copy_link", "Copier le lien d'installation");
        FR.put("copied", "Lien copié");
        FR.put("share_link", "Partager le lien");
        FR.put("privacy_btn", "Politique de confidentialité");
        FR.put("trial_active", "Essai gratuit : plus que %d jours");
        FR.put("trial_expired", "Essai gratuit terminé — abonnez-vous pour continuer");
        FR.put("on", "Activé");
        FR.put("off", "Désactivé");
        FR.put("listed_on", "Activée dans le système");
        FR.put("listed_off", "Non activée");
        FR.put("granted", "Accordée");
        FR.put("not_granted", "Non accordée");
    }

    public static boolean isFr(Context c) {
        return "fr".equals(c.getSharedPreferences("guardian", Context.MODE_PRIVATE).getString("lang", "ar"));
    }

    public static void setLang(Context c, String lang) {
        c.getSharedPreferences("guardian", Context.MODE_PRIVATE).edit().putString("lang", lang).apply();
    }

    public static String t(Context c, String key) {
        Map<String, String> m = isFr(c) ? FR : AR;
        String v = m.get(key);
        if (v == null) v = AR.get(key);
        return v == null ? key : v;
    }

    public static String[] onboardingPages(Context c) {
        if (isFr(c)) {
            return new String[]{
                    "Que fait le Gardien ?\n\nIl surveille l'ouverture de BaridiMob et ECCP et vous alerte sur les indices de fraude :\n• Fenêtre étrangère au-dessus de la banque (Accessibility)\n• Application de contrôle à distance avant la banque\n• Message demandant un code ou un PIN\n• Lien imitant les domaines officiels poste.dz",
                    "Ce qu'il ne fait pas — honnêtement\n\nIl n'empêche aucune transaction, ne lit ni mot de passe ni PIN ni OTP, et n'envoie aucune donnée hors de votre téléphone. Il brise le moment de tromperie par une alerte motivée ; la dernière action est toujours la vôtre : raccrochez, ne partagez aucun code, bloquez le service au distributeur et appelez le 1530 en cas de doute.",
                    "Autorisations et pourquoi\n\n• Accessibility : savoir quand la banque s'ouvre et repérer les fenêtres au-dessus (événements seulement au mode de base).\n• Notifications : examen local et transitoire des liens et motifs de fraude, sans stockage.\n• Téléphone (optionnel) : lier l'appel en cours à l'ouverture de la banque.\nVous pouvez désactiver chaque autorisation à tout moment ; le Gardien affichera son état honnêtement."
            };
        }
        return new String[]{
                "ماذا يفعل الحارس؟\n\nيراقب فتح BaridiMob وECCP وينبّهك عند مؤشرات الاحتيال:\n• نافذة غريبة فوق البنك (Accessibility)\n• تطبيق تحكم عن بعد قبل فتح البنك\n• رسالة تطلب رمز تحقق أو رقماً سرياً\n• رابط يقلّد نطاقات poste.dz الرسمية",
                "ما لا يفعله — بصراحة\n\nالحارس لا يمنع أي تحويلة، ولا يقرأ كلمة سرك أو PIN أو OTP، ولا يرسل أي بيانات خارج هاتفك. دوره كسر لحظة الخداع بتنبيه مسبَّب في الثانية المناسبة، والإجراء الصحيح الأخير بيدك دائماً: أغلق المكالمة، لا تشارك أي رمز، أوقف الخدمة من الشباك الآلي واتصل بـ1530 عند الشك.",
                "الصلاحيات ولماذا\n\n• Accessibility: معرفة متى يُفتح البنك ورصد النوافذ فوقه (أحداث فقط في الوضع الأساسي).\n• الإشعارات: فحص عابر في الذاكرة لروابط وأنماط الاحتيال، بلا تخزين.\n• الهاتف (اختياري): ربط المكالمة الجارية بفتح البنك.\nيمكنك إيقاف أي صلاحية في أي وقت، وسيعرض الحارس حالته بصدق دون ادعاء حماية كاذبة."
        };
    }
}
