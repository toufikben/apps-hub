package dz.guardian.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

// Prominent disclosure screen (Play User Data policy): a dedicated, app-styled,
// scrollable screen shown BEFORE any accessibility/notification permission request
// (cold start on fresh installs, and re-gated at every permission request point).
// Two explicit choices; Back = refusal and never counts as consent (the persisted
// consent flag stays unset). Language: the in-app choice (ar/fr) when set, otherwise
// the device language with English support — so a reviewer on an English device
// reads the disclosure in English without changing app settings.
public class DisclosureActivity extends Activity {
    private static final int BG = Color.rgb(246, 247, 249);
    private static final int CARD = Color.WHITE;
    private static final int TEXT = Color.rgb(23, 32, 42);
    private static final int ACCENT = Color.rgb(14, 124, 102);
    private static final int ACCENT_DARK = Color.rgb(10, 95, 78);

    private boolean handled = false;

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) g.setStroke(dp(1.5f), strokeColor);
        return g;
    }

    private String lang() {
        String pref = getSharedPreferences("guardian", MODE_PRIVATE).getString("lang", null);
        return GuardianCore.disclosureLang(pref, Locale.getDefault().getLanguage());
    }

    private static String[] texts(String lang) {
        // {title, subtitle, whyH, whyB, whatH, b1, b2, b3, b4, howH, howB, accept, decline, toast}
        if ("en".equals(lang)) {
            return new String[]{
                    "Your consent is required before activation",
                    "GuardPay DZ — protection against banking fraud",
                    "Why GuardPay needs this",
                    "GuardPay DZ is an independent guardian that protects BaridiMob and ECCP users from fraud. To warn you in time, it needs the Android Accessibility service and, if you enable it, the notification listener. We ask for your consent here first, before anything is turned on.",
                    "What GuardPay reads — on this device only",
                    "1. Installed apps: the list of apps installed on your device, and when a banking app is opened — to spot fake banking apps and risky surrounding context.",
                    "2. Other actions: the text visible on your screen while you type or paste in other apps — for example links, requests for codes, or instructions that look like a scam — so it can warn you before you act.",
                    "3. Window events: which window is in front (for example a banking app), so alerts are attributed to the right app.",
                    "4. Notification texts: the text of notifications arriving on your device, to catch fake bank messages.",
                    "How your data is used",
                    "Everything is checked only on your device, in memory. Texts are never stored, never sent to a server, never sold and never shared. You can turn these services off at any time in Android Settings. Tap \u201CI agree and continue\u201D to consent. Tap \u201CI do not agree\u201D or press Back to refuse — refusal is never treated as consent, and you can agree later from the Permissions page.",
                    "I agree and continue",
                    "I do not agree",
                    "Without your consent, these protections stay off."
            };
        }
        if ("fr".equals(lang)) {
            return new String[]{
                    "Votre accord est requis avant l'activation",
                    "GuardPay DZ — protection contre la fraude bancaire",
                    "Pourquoi le Gardien en a besoin",
                    "GuardPay DZ est un gardien indépendant qui protège les utilisateurs de BaridiMob et ECCP contre la fraude. Pour vous alerter à temps, il a besoin du service d'accessibilité Android et, si vous l'activez, du lecteur de notifications. Nous demandons d'abord votre accord, ici, avant toute activation.",
                    "Ce que le Gardien lit — sur cet appareil uniquement",
                    "1. Applications installées (Installed apps) : la liste des applications installées sur votre appareil et les ouvertures des applications bancaires — pour repérer les fausses applis bancaires et les contextes à risque.",
                    "2. Autres actions (Other actions) : le texte visible à l'écran pendant que vous tapez ou collez dans d'autres applications — liens, demandes de codes, instructions ressemblant à une arnaque — pour vous alerter avant d'agir.",
                    "3. Événements de fenêtres : la fenêtre au premier plan (par exemple l'application bancaire), pour attribuer correctement les alertes.",
                    "4. Textes des notifications : le texte des notifications reçues, pour détecter les faux messages bancaires.",
                    "Comment vos données sont utilisées",
                    "Tout est vérifié uniquement sur votre appareil, en mémoire. Les textes ne sont jamais stockés, envoyés à un serveur, vendus ni partagés. Vous pouvez désactiver ces services à tout moment dans les réglages Android. Touchez \u00AB J'accepte et je continue \u00BB pour accepter ; \u00AB Je refuse \u00BB ou Retour vaut refus — jamais un accord — et vous pourrez accepter plus tard depuis la page Autorisations.",
                    "J'accepte et je continue",
                    "Je refuse",
                    "Sans votre accord, ces protections restent désactivées."
            };
        }
        return new String[]{
                "موافقتك مطلوبة قبل التفعيل",
                "GuardPay DZ — حماية من الاحتيال البنكي",
                "لماذا يحتاج الحارس إلى هذا؟",
                "الحارس تطبيق مستقل يحمي مستخدمي بريدي موب وECCP من الاحتيال. لينبّهك في الوقت المناسب يحتاج إلى خدمة وصول أندرويد (Accessibility) وإلى قارئ الإشعارات عند تفعيله. نطلب موافقتك هنا أولاً، قبل تشغيل أي شيء.",
                "ماذا يقرأ الحارس؟ على هذا الجهاز فقط",
                "1. التطبيقات المثبتة (Installed apps): قائمة التطبيقات المثبتة على جهازك، وأوقات فتح التطبيقات البنكية — لكشف تطبيقات البنك المزيفة والسياق الخطر حولها.",
                "2. إجراءات أخرى (Other actions): النص الظاهر على الشاشة أثناء كتابتك أو لصقك في تطبيقات أخرى — مثل روابط أو طلبات رموز أو تعليمات تبدو كاحتيال — لينبّهك قبل أن تتصرف.",
                "3. أحداث النوافذ: النافذة الظاهرة في المقدمة (مثل تطبيق البنك) لنسب التنبيهات إلى أصحابها الحقيقيين.",
                "4. نصوص الإشعارات: نص الإشعارات الواصلة إلى جهازك لكشف رسائل البنك المزيفة.",
                "كيف تُستعمل بياناتك؟",
                "كل هذا يُفحص على جهازك فقط وفي الذاكرة. النصوص لا تُحفظ أبداً ولا تُرسل إلى خادم ولا تُباع ولا تُشارك. يمكنك إيقاف هذه الخدمات في أي وقت من إعدادات أندرويد. اضغط «أوافق وأكمل» للموافقة، واضغط «لا أوافق» أو زر الرجوع للرفض — الرفض ليس موافقة أبداً، ويمكنك الموافقة لاحقاً من صفحة الصلاحيات.",
                "أوافق وأكمل",
                "لا أوافق",
                "بدون موافقتك، تبقى هذه الحمايات معطّلة."
        };
    }

    private TextView sectionTitle(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT_DARK);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(16), 0, dp(6));
        t.setLayoutParams(lp);
        return t;
    }

    private TextView body(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(TEXT);
        t.setLineSpacing(dp(2), 1.12f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(2), 0, dp(2));
        t.setLayoutParams(lp);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean senior = false;
        try { senior = GuardianCore.isSenior(this); } catch (Exception ignored) { }
        int base = senior ? 18 : 15;
        String[] tx = texts(lang());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(16), dp(16), dp(12));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int b = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
            int t = insets.getInsets(WindowInsets.Type.systemBars()).top;
            v.setPadding(dp(16), dp(16) + t, dp(16), dp(12) + b);
            return WindowInsets.CONSUMED;
        });

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackground(rounded(ACCENT, 16, 0));
        header.setPadding(dp(18), dp(16), dp(18), dp(16));
        TextView appName = new TextView(this);
        appName.setText("GuardPay DZ");
        appName.setTextSize(senior ? 23 : 20);
        appName.setTypeface(Typeface.DEFAULT_BOLD);
        appName.setTextColor(Color.WHITE);
        header.addView(appName);
        TextView subtitle = new TextView(this);
        subtitle.setText(tx[1]);
        subtitle.setTextSize(base - 1);
        subtitle.setTextColor(Color.WHITE);
        header.addView(subtitle);
        root.addView(header);

        TextView title = new TextView(this);
        title.setText(tx[0]);
        title.setTextSize(senior ? 25 : 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.setMargins(0, dp(18), 0, dp(4));
        title.setLayoutParams(titleLp);
        root.addView(title);

        ScrollView scroll = new ScrollView(this);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scroll.setLayoutParams(scrollLp);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackground(rounded(CARD, 16, 0));
        content.setPadding(dp(18), dp(6), dp(18), dp(18));
        content.addView(sectionTitle(tx[2], base + 1));
        content.addView(body(tx[3], base));
        content.addView(sectionTitle(tx[4], base + 1));
        for (int i = 5; i <= 8; i++) content.addView(body(tx[i], base));
        content.addView(sectionTitle(tx[9], base + 1));
        content.addView(body(tx[10], base));
        scroll.addView(content);
        root.addView(scroll);

        Button acceptBtn = new Button(this);
        acceptBtn.setText(tx[11]);
        acceptBtn.setAllCaps(false);
        acceptBtn.setTextSize(base + 1);
        acceptBtn.setTypeface(Typeface.DEFAULT_BOLD);
        acceptBtn.setTextColor(Color.WHITE);
        acceptBtn.setBackground(rounded(ACCENT, 14, 0));
        acceptBtn.setMinHeight(dp(56));
        LinearLayout.LayoutParams acceptLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        acceptLp.setMargins(0, dp(12), 0, dp(8));
        acceptBtn.setLayoutParams(acceptLp);
        acceptBtn.setOnClickListener(v -> acceptFlow());
        root.addView(acceptBtn);

        Button declineBtn = new Button(this);
        declineBtn.setText(tx[12]);
        declineBtn.setAllCaps(false);
        declineBtn.setTextSize(base + 1);
        declineBtn.setTextColor(TEXT);
        declineBtn.setBackground(rounded(CARD, 14, ACCENT));
        declineBtn.setMinHeight(dp(56));
        declineBtn.setOnClickListener(v -> declineFlow());
        root.addView(declineBtn);

        setContentView(root);
    }

    private void acceptFlow() {
        synchronized (this) {
            if (handled) return;
            handled = true;
        }
        getSharedPreferences("guardian", MODE_PRIVATE).edit().putBoolean("a11y_disclosure_ok", true).apply();
        Runnable cb = GuardianCore.pendingDisclosureAccept;
        GuardianCore.pendingDisclosureAccept = null;
        GuardianCore.pendingDisclosureDecline = null;
        try { if (cb != null) cb.run(); } catch (Exception ignored) { }
        finish();
    }

    private void declineFlow() {
        synchronized (this) {
            if (handled) return;
            handled = true;
        }
        try {
            Toast.makeText(this, texts(lang())[13], Toast.LENGTH_LONG).show();
        } catch (Exception ignored) { }
        Runnable cb = GuardianCore.pendingDisclosureDecline;
        GuardianCore.pendingDisclosureAccept = null;
        GuardianCore.pendingDisclosureDecline = null;
        try { if (cb != null) cb.run(); } catch (Exception ignored) { }
        finish();
    }

    @Override
    public void onBackPressed() {
        // Navigation away is refusal, never consent (Play User Data policy).
        declineFlow();
    }
}
