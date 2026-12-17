package dz.guardian.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class TipsActivity extends Activity {
    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private TextView head(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(19 * GuardianCore.fontScale(this));
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setTextColor(Color.rgb(10, 95, 78));
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }

    private TextView body(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15 * GuardianCore.fontScale(this));
        t.setTextColor(Color.rgb(23, 32, 42));
        t.setLineSpacing(0, 1.35f);
        t.setPadding(0, dp(2), 0, dp(6));
        return t;
    }

    private LinearLayout section(LinearLayout root, String title, String text) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(16));
        g.setColor(Color.WHITE);
        c.setBackground(g);
        int p = dp(16);
        c.setPadding(p, p, p, p);
        c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        c.addView(head(title));
        // Each tip on its own separated block, one idea at a time.
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            TextView b = body(line);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.bottomMargin = dp(10);
            b.setLayoutParams(blp);
            c.addView(b);
        }
        root.addView(c);
        return c;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(L.isFr(this) ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.rgb(246, 247, 249));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        // Locale-independent page tag: both the UI dump and the CI page gate read it, so a
        // French or English device still proves the tips page rendered its real content.
        root.setContentDescription("GuardPayTips");
        int p = dp(20);
        root.setPadding(p, p, p, p);
        sv.addView(root);

        if (L.isFr(this)) {
            section(root, "Comment volent-ils votre argent ?",
                    "1) Usurpation + code OTP : un faux employé demande le code, change votre numéro enregistré et transfère vos fonds CCP. Cas algérien documenté : 740 victimes.\n\n"
                            + "2) Phishing : SMS et pages imitant l'officiel, liens comme poste-dz-secure.\n\n"
                            + "3) Faux applications : copie de BaridiMob hors Play avec une autre signature.\n\n"
                            + "4) Logiciels d'accessibilité malveillants : ils voient l'écran, enregistrent la frappe et affichent une fausse fenêtre sur la banque.\n\n"
                            + "5) Contrôle à distance : un faux « support » vous fait installer AnyDesk et voit le code arriver.\n\n"
                            + "6) SIM swap : prise de contrôle de votre numéro chez l'opérateur.\n\n"
                            + "7) SS7 et failles serveur : hors de portée de votre téléphone — corrections chez la banque et les opérateurs.\n\n"
                            + "8) Paiements trompeurs : fausses récompenses qui vous font payer.");
            section(root, "Carte de remplissage au-dessus de la banque",
                    "L'e-mail enregistré s'affiche en suggestion : quiconque voit votre écran (proche, partage d'écran, contrôle à distance) connaît votre identifiant. Le mot de passe reste masqué, mais un clavier malveillant peut enregistrer chaque frappe. La carte légitime vient du système Android et du gestionnaire Google ; une carte similaire venant d'une autre application est un danger. Le Gardien distingue la carte système légitime et ne vous alerte pas dessus seule, mais vous avertit si elle apparaît dans un contexte risqué (appel en cours ou contrôle à distance récent).");
            section(root, "Applications de streaming hors Play et fausses alertes (avertissements publiés)",
                    "Des applications de films/TV installées hors Play Store (noms signalés : Nexo TV, Drama Spool, VeloxTV, Time Movies…) peuvent cacher un contrôle à distance et voler votre BaridiMob. Règle simple : une application vidéo qui demande SMS, accessibilité, lecture des notifications ou accès au téléphone est suspecte — supprimez-la définitivement, éteignez le téléphone, retirez la SIM, et reformatez-le si nécessaire.\n\n"
                            + "Une fausse alerte imitant BaridiMob (« dépense inhabituelle… » avec un bouton « ouvrir ») est une tromperie : ne touchez jamais son bouton, fermez tout et ouvrez vous-même l'application officielle depuis le tiroir d'applications.\n\n"
                            + "Le Gardien signale ces applications dans son audit (nom connu installé hors Play, ou nom de streaming avec permissions dangereuses), les lecteurs de notifications tiers, un VPN actif à l'ouverture de la banque, et l'absence de verrouillage d'écran. Évitez aussi le Wi-Fi public pour vos opérations, activez le verrouillage d'applications si disponible, et évitez les téléphones rootés.");
            section(root, "Conseils d'or",
                    "1) Ne partagez jamais OTP, PIN ou mot de passe — jamais par téléphone.\n"
                            + "2) Installez BaridiMob/ECCP uniquement depuis Play Store.\n"
                            + "3) En cas de doute : bloquez le service au distributeur, changez le numéro lié, prévenez la police, appelez le 1530.\n"
                            + "4) Ne partagez jamais votre écran avec un « support ».\n"
                            + "5) Supprimez les services d'accessibilité et claviers inconnus.\n"
                            + "6) Masquez l'aperçu des messages sur l'écran de verrouillage.\n"
                            + "7) Mot de passe unique par banque, ne le sauvegardez pas dans le navigateur.\n"
                            + "8) Mettez à jour téléphone et applications.\n"
                            + "9) Après un changement de SIM, surveillez votre compte immédiatement.\n"
                            + "10) Vérifiez que vous payez avant tout paiement QR.\n"
                            + "11) Redémarrez votre téléphone au moins une fois par semaine (arrêt complet puis rallumage, pas juste l'écran éteint) : le redémarrage coupe les sessions de contrôle à distance et les processus malveillants qui ne vivent qu'en mémoire, et applique les mises à jour en attente. Il n'efface pas une application malveillante installée : si le Gardien signale une application suspecte, supprimez-la au lieu de compter sur le redémarrage seul.");
            sv.setAlpha(0f);
            sv.animate().alpha(1f).setDuration(300).start();
            setContentView(sv);
            return;
        }

        section(root, "كيف يسرقون أموالك؟",
                "1) الانتحال وسرقة الرمز: يتصل بك منتحل صفة موظف بريد أو درك ويطلب OTP أو PIN «لإصلاح» حسابك، ثم يغيّر رقم هاتفك المسجل ويحوّل أموال CCP. هذه هي الطريقة الأولى في الجزائر بأدلة رسمية (قضية 740 ضحية).\n\n"
                        + "2) التصيد: رسائل SMS أو صفحات فيسبوك مزيفة تشبه الرسمي تطلب بياناتك، وروابط تقليد مثل poste-dz-secure.\n\n"
                        + "3) تطبيقات مزيفة: نسخة BaridiMob من خارج Play بتوقيع مختلف.\n\n"
                        + "4) حصينات خبيثة: تطلب صلاحية Accessibility فترى الشاشة وتسجل الكتابة وتسرق الرسائل وتعرض نافذة مزيفة فوق البنك.\n\n"
                        + "5) التحكم عن بعد: «دعم» وهمي يقنعك بتثبيت AnyDesk فيرى شاشتك لحظة وصول الرمز.\n\n"
                        + "6) تبديل الشريحة SIM swap: يستولي على رقمك عند المشغل فتصله رموزك.\n\n"
                        + "7) اعتراض SS7 وثغرات الخوادم: خارج يد هاتفك وحارسك — إصلاحها عند البنك والمشغلين.\n\n"
                        + "8) خداع الدفع: عروض ومسابقات وهمية تدفعك لتحويل تأمين أو ثمن وهمي.");
        section(root, "بطاقة البريد وكلمة السر المحفوظتان فوق البنك — هل تُسرق؟",
                "نعم، قد تُستعمل ضدك بهذه الطرق:\n"
                        + "• البريد المحفوظ يظهر كنص مقترح فوق أي تطبيق — كل من يرى شاشتك (شخص بجانبك، مشاركة شاشة، RAT) يعرف اسم مستخدمك ويسهل عليه التصيد الموجه لك.\n"
                        + "• كلمة السر تظهر كنقاط عند الكتابة لكن لوحة مفاتيح خبيثة أو حصين وصول قد يلتقط كل ضغطة.\n"
                        + "• نافذة مقلدة تشبه بطاقة الملء التلقائي قد تخدعك لتدخل بياناتك فيها.\n\n"
                        + "الحماية: لا تحفظ كلمة سر البنك في المتصفح، استعمل كلمة فريدة، وفعّل بصمة التطبيق إن وفرها البنك. بطاقة الملء الشرعية تأتي من نظام Android وإدارة كلمات Google؛ أي بطاقة من تطبيق غريب فوق بنكك هي خطر. الحارس يميّز بطاقة النظام الشرعية ولا ينبّه عليها وحدها، لكنه ينبّهك إن ظهرت مع سياق خطير (مكالمة جارية أو تحكم عن بعد).");
        section(root, "تطبيقات بث جانبية وتنبيهات مزيفة (تحذير منشور 2026)",
                "تطبيقات أفلام وبث محمّلة من خارج Play بأسماء مثل Nexo TV وDrama Spool وVeloxTV وTime Movies قد تخفي تحكماً عن بُعد لسرقة أموال بريدي موب — وردت في تحذيرات منشورة واسعة الانتشار.\n\n"
                        + "القاعدة: أي تطبيق فيديو يطلب صلاحيات SMS أو إمكانية الوصول أو قراءة الإشعارات أو إذن الهاتف فهو مشبوه — احذفه نهائياً، أطفئ الهاتف وانزع الشريحة، وأعد تهيئة الهاتف إن لزم، ثم افهم كيف ثُبّت.\n\n"
                        + "تنبيه مزيف متنكّر بشكل BaridiMob («تم اكتشاف مصروف غير عادي…» وزر «يفتح»): لا تضغط أبداً، أغلق كل شيء وافتح التطبيق الرسمي بنفسك من درج التطبيقات.\n\n"
                        + "أيضاً: لا عمليات بنكية على Wi-Fi عام أو VPN غريب، فعّل قفل التطبيقات إن توفر، وتجنب الهواتف المخترقة (Root) — الحارس يفحص قفل الشاشة وقارئي الإشعارات والشبكة الحالية في صفحتَي الصحة والفحص.");
        section(root, "ماذا يفعل الحارس لكل طريقة؟",
                "• طلب رمز/PIN في رسالة: ينبّه فوراً (فحص إشعارات محلي).\n"
                        + "• رابط مقلد: ينبّه قبل النقر إن قلّد نطاقاً رسمياً أو كان مختصراً مشبوهاً.\n"
                        + "• نافذة فوق البنك: يرصدها وينسبها لصاحبها وينبّه بسببها.\n"
                        + "• تحكم عن بعد قبل البنك: تنبيه تتابع خلال 5 دقائق.\n"
                        + "• مكالمة + بنك مفتوح: تنبيه حماية (بإذن الهاتف).\n"
                        + "• لوحة مفاتيح غريبة: تنبيه عند فتح البنك بها.\n"
                        + "• تطبيق مقلد: فحص توقيع الرسمي في صفحة الفحص.\n"
                        + "• VPN أثناء فتح البنك: تنبيه حماية، والشبكة الحالية وقفل الشاشة في الصحة.\n"
                        + "• تطبيقات بث جانبية وقارئو إشعارات غرباء: سطور في صفحة الفحص.\n"
                        + "• SIM swap / SS7 / خوادم: لا يدّعي كشفها — خارج قدرة أي تطبيق مستقل، مذكورة هنا للصدق.");
        section(root, "نصائح ذهبية",
                "1) لا تشارك OTP أو PIN أو كلمة سر مع أي كان، مهما بدا رسمياً — بريد الجزائر والقضاء لا يطلبانها بالهاتف أبداً.\n"
                        + "2) حمّل BaridiMob وECCP من Play Store فقط، ولا «تحديث» عبر رابط رسالة.\n"
                        + "3) عند الشك: أوقف الخدمة مؤقتاً من الشباك الآلي، غيّر الرقم المرتبط، بلّغ الأمن، واتصل بـ1530.\n"
                        + "4) لا تشارك شاشتك أبداً مع «دعم» يطلب التحكم عن بعد.\n"
                        + "5) احذف أي خدمة وصول ولوحة مفاتيح أو تطبيق لا تعرفه — راجع فحص الحارس دورياً.\n"
                        + "6) أخفِ معاينة الرسائل على شاشة القفل من إعدادات الإشعارات.\n"
                        + "7) كلمة فريدة لكل حساب مالي، ولا تحفظ كلمة سر البنك في المتصفح.\n"
                        + "8) حدّث هاتفك وتطبيقاتك دائماً، وتجنب APK من خارج المتجر.\n"
                        + "9) عند تبديل الشريحة أو فقدان الشبكة فجأة راقب حسابك فوراً وأبلغ مشغّلك.\n"
                        + "10) تأكد أنك دافع أم قابض قبل أي دفع QR — «استلم جائزتك» أسلوب خداع معروف.\n"
                        + "11) أعد تشغيل هاتفك مرة كل أسبوع على الأقل (إطفاء وتشغيل كامل، لا إطفاء الشاشة فقط): إعادة التشغيل تقطع جلسات التحكم عن بُعد والعمليات الخبيثة التي تعيش في الذاكرة فقط وتطبّق تحديثات النظام المعلّقة. لكنها لا تمحو تطبيقاً خبيثاً مثبتاً دائماً: إن نبّهك الحارس عن تطبيق مشبوه فاحذفه ولا تعتمد على إعادة التشغيل وحدها.");

        sv.setAlpha(0f);
        sv.animate().alpha(1f).setDuration(300).start();
        setContentView(sv);
    }
}
