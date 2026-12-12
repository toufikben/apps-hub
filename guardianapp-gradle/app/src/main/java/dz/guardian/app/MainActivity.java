package dz.guardian.app;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.List;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(246, 247, 249);
    private static final int CARD = Color.WHITE;
    private static final int TEXT = Color.rgb(23, 32, 42);
    private static final int SUB = Color.rgb(91, 107, 123);
    private static final int ACCENT = Color.rgb(14, 124, 102);
    private static final int WARN = Color.rgb(183, 121, 31);
    private static final String OPTIN_URL = "https://play.google.com/apps/internaltest/4701474081259830497";
    private static final String PRIVACY_URL = "https://toufikben.github.io/apps-hub/privacy-policy/";

    private LinearLayout onboardBox;
    private LinearLayout mainBox;
    private LinearLayout pageHome;
    private LinearLayout pagePerms;
    private LinearLayout pageSettings;
    private LinearLayout statusBox;
    private LinearLayout permsBox;
    private TextView trialView;
    private TextView bodyView;
    private TextView pageText;
    private TextView pageDots;
    private Button nextBtn;
    private Button[] navBtns = new Button[4];
    private int page = 0;
    private Bitmap qrBitmap = null;

    private String pick(String ar, String fr) {
        return L.isFr(this) ? fr : ar;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radiusDp));
        g.setColor(color);
        return g;
    }

    private TextView txt(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp * GuardianCore.fontScale(this));
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setLineSpacing(0, 1.25f);
        return t;
    }

    private Button bigBtn(String s, boolean accent, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(16 * GuardianCore.fontScale(this));
        b.setMinHeight(dp(52));
        b.setAllCaps(false);
        if (accent) {
            b.setBackground(rounded(ACCENT, 14));
            b.setTextColor(Color.WHITE);
        } else {
            b.setBackground(rounded(Color.WHITE, 14));
            b.setTextColor(ACCENT);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private View headerBand(String title, int heightDp) {
        FrameLayout f = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp));
        lp.bottomMargin = dp(12);
        f.setLayoutParams(lp);
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.zellige_band);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        f.addView(iv, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        TextView t = txt(title, 22, Color.WHITE, true);
        t.setPadding(dp(16), 0, dp(16), dp(10));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        tp.gravity = Gravity.BOTTOM | Gravity.START;
        t.setLayoutParams(tp);
        f.addView(t);
        return f;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(CARD, 16));
        int p = dp(16);
        c.setPadding(p, p, p, p);
        c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        if (title != null) {
            TextView h = txt(title, 17, TEXT, true);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            hp.bottomMargin = dp(8);
            h.setLayoutParams(hp);
            c.addView(h);
        }
        return c;
    }

    private LinearLayout pageBox() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean fr = L.isFr(this);
        getWindow().getDecorView().setLayoutDirection(fr ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        GuardianCore.trialFirstSeen(this);

        LinearLayout rootCol = new LinearLayout(this);
        rootCol.setOrientation(LinearLayout.VERTICAL);
        rootCol.setBackgroundColor(BG);

        ScrollView sv = new ScrollView(this);
        LinearLayout scrollRoot = new LinearLayout(this);
        scrollRoot.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        scrollRoot.setPadding(pad, pad, pad, pad);
        sv.addView(scrollRoot);

        // ---------- Onboarding ----------
        onboardBox = new LinearLayout(this);
        onboardBox.setOrientation(LinearLayout.VERTICAL);
        String[] pages = L.onboardingPages(this);
        TextView appSub = txt(pick("حارس مدفوعاتك من الاحتيال — تنبيه وتوجيه، لا منع ولا قراءة أسرار",
                "Votre gardien anti-fraude — alertes et conseils, sans blocage ni lecture de secrets"), 15, SUB, false);
        pageText = txt(pages[0], 16, TEXT, false);
        pageDots = txt("● ○ ○", 16, ACCENT, false);
        nextBtn = bigBtn(pick("التالي", "Suivant"), true, v -> {
            if (page < pages.length - 1) {
                page++;
                pageText.setText(pages[page]);
                pageDots.setText(page == 1 ? "○ ● ○" : "○ ○ ●");
                nextBtn.setText(pick("ابدأ التفعيل", "Commencer l'activation"));
            } else {
                finishOnboarding();
            }
        });
        Button skipBtn = bigBtn(pick("تخطي الشرح", "Passer"), false, v -> finishOnboarding());
        pageText.setPadding(0, dp(24), 0, dp(16));
        onboardBox.addView(headerBand("GuardPay DZ", 88));
        onboardBox.addView(appSub);
        onboardBox.addView(pageText);
        onboardBox.addView(pageDots);
        onboardBox.addView(nextBtn);
        onboardBox.addView(skipBtn);
        scrollRoot.addView(onboardBox);

        // ---------- Main scaffold ----------
        mainBox = new LinearLayout(this);
        mainBox.setOrientation(LinearLayout.VERTICAL);

        pageHome = buildHomePage();
        pagePerms = buildPermsPage();
        pageSettings = buildSettingsPage();
        mainBox.addView(pageHome);
        mainBox.addView(pagePerms);
        mainBox.addView(pageSettings);
        scrollRoot.addView(mainBox);

        rootCol.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        rootCol.addView(buildNavBar());

        boolean seen = getSharedPreferences("guardian", MODE_PRIVATE).getBoolean("onboarding_seen", false);
        onboardBox.setVisibility(seen ? View.GONE : View.VISIBLE);
        mainBox.setVisibility(seen ? View.VISIBLE : View.GONE);
        showPage(0);

        setContentView(rootCol);
        HealthJobService.schedule(this);
    }

    private LinearLayout buildNavBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(CARD);
        bar.setElevation(dp(6));
        int p = dp(8);
        bar.setPadding(p, p, p, p);
        String[] labels = {L.t(this, "nav_home"), L.t(this, "nav_perms"), L.t(this, "nav_tips"), L.t(this, "nav_settings")};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setTextSize(13 * GuardianCore.fontScale(this));
            b.setAllCaps(false);
            b.setMinHeight(dp(56));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                if (idx == 2) {
                    startActivity(new Intent(this, TipsActivity.class));
                } else {
                    showPage(idx == 3 ? 2 : idx);
                }
            });
            navBtns[i] = b;
            bar.addView(b);
        }
        return bar;
    }

    private void showPage(int p) {
        pageHome.setVisibility(p == 0 ? View.VISIBLE : View.GONE);
        pagePerms.setVisibility(p == 1 ? View.VISIBLE : View.GONE);
        pageSettings.setVisibility(p == 2 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < navBtns.length; i++) {
            Button b = navBtns[i];
            if (b == null) continue;
            int shown = (i == 2) ? -1 : (i == 3 ? 2 : i);
            boolean sel = (shown == p);
            b.setBackground(rounded(sel ? ACCENT : Color.TRANSPARENT, 14));
            b.setTextColor(sel ? Color.WHITE : SUB);
            if (sel) b.setTypeface(b.getTypeface(), android.graphics.Typeface.BOLD);
        }
        if (p == 1) refreshPerms();
        if (p == 0) refreshStatus();
    }

    private LinearLayout buildHomePage() {
        LinearLayout c = pageBox();
        c.addView(headerBand("GuardPay DZ", 76));
        LinearLayout header = card(null);
        trialView = txt("", 14, SUB, false);
        header.addView(trialView);
        c.addView(header);

        LinearLayout statusCard = card(L.t(this, "status_title"));
        statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        statusCard.addView(statusBox);
        c.addView(statusCard);

        LinearLayout actions = card(L.t(this, "actions_title"));
        actions.addView(bigBtn(L.t(this, "open_settings") + " — Accessibility", true,
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        c.addView(actions);

        LinearLayout scan = card(L.t(this, "scan_title"));
        scan.addView(bigBtn(L.t(this, "audit_btn"), true, v -> showAudit()));
        bodyView = txt(pick("نتائج الفحص ستظهر هنا.", "Les résultats s'afficheront ici."), 13, SUB, false);
        bodyView.setPadding(0, dp(12), 0, 0);
        scan.addView(bodyView);
        c.addView(scan);

        LinearLayout learn = card(L.t(this, "learn_title"));
        learn.addView(bigBtn(L.t(this, "tips_btn"), true, v -> startActivity(new Intent(this, TipsActivity.class))));
        learn.addView(bigBtn(L.t(this, "sub_btn"), false, v -> startActivity(new Intent(this, PaywallActivity.class))));
        learn.addView(bigBtn(L.t(this, "reonboard_btn"), false, v -> {
            page = 0;
            String[] pages = L.onboardingPages(this);
            pageText.setText(pages[0]);
            pageDots.setText("● ○ ○");
            nextBtn.setText(pick("التالي", "Suivant"));
            mainBox.setVisibility(View.GONE);
            onboardBox.setVisibility(View.VISIBLE);
        }));
        c.addView(learn);

        LinearLayout sim = card(L.t(this, "sim_title"));
        sim.addView(bigBtn(pick("فتح الضحية الاصطناعية العادية", "Ouvrir la victime synthétique"), false, v -> startVictim("normal")));
        sim.addView(bigBtn(pick("ضحية بشاشة حساسة", "Victime écran sensible"), false, v -> startVictim("sensitive")));
        sim.addView(bigBtn(pick("نافذة متراكبة فوق الضحية", "Fenêtre superposée sur la victime"), false, v -> startVictim("overlay")));
        c.addView(sim);
        return c;
    }

    private boolean listedContains(String part) {
        try {
            String s = Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services");
            return s != null && s.contains(part);
        } catch (Exception e) {
            return false;
        }
    }

    private LinearLayout permCard(String title, String why, String how, String status, boolean ok, String btn, View.OnClickListener l) {
        LinearLayout c = card(title);
        c.addView(txt(L.t(this, "why") + " " + why, 14, TEXT, false));
        c.addView(txt(L.t(this, "how") + " " + how, 14, TEXT, false));
        TextView st = txt(L.t(this, "status_now") + ": " + status, 14, ok ? ACCENT : WARN, true);
        st.setPadding(0, dp(8), 0, 0);
        c.addView(st);
        c.addView(bigBtn(btn, true, l));
        return c;
    }

    private LinearLayout buildPermsPage() {
        LinearLayout c = pageBox();
        c.addView(txt(L.t(this, "perm_title"), 20, TEXT, true));
        TextView intro = txt(L.t(this, "perm_intro"), 14, SUB, false);
        intro.setPadding(0, dp(8), 0, dp(12));
        c.addView(intro);
        c.addView(bigBtn(L.t(this, "refresh"), true, v -> refreshPerms()));
        permsBox = new LinearLayout(this);
        permsBox.setOrientation(LinearLayout.VERTICAL);
        c.addView(permsBox);
        return c;
    }

    private void refreshPerms() {
        if (permsBox == null) return;
        permsBox.removeAllViews();
        boolean evListed = listedContains("GuardianA11yEvents");
        boolean fullListed = listedContains("GuardianA11yFull");
        permsBox.addView(permCard(
                pick("مراقبة فتح البنوك (Accessibility — أحداث)", "Surveillance des banques (événements)"),
                pick("معرفة متى يُفتح BaridiMob/ECCP لربط الخطر بالسياق (مكالمة، تحكم عن بعد، نافذة فوق البنك). الأحداث فقط: حزمة ووقت وصنف، دون محتوى الشاشة.",
                        "Savoir quand BaridiMob/ECCP s'ouvrent pour lier le risque au contexte (appel, contrôle à distance, fenêtre superposée). Événements seulement : paquet, heure et classe."),
                pick("افتح الإعدادات ← الخدمات المثبتة ← فعّل «مراقبة فتح البنوك» واسمح لأي تحذير مقيد إن ظهر.",
                        "Ouvrez les réglages, activez le service du Gardien (événements) et autorisez tout avertissement affiché."),
                evListed ? L.t(this, "listed_on") : L.t(this, "listed_off"), evListed, L.t(this, "open_settings"),
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        permsBox.addView(permCard(
                pick("كشف النوافذ المتراكبة (تجريبي)", "Détection des fenêtres superposées (expérimental)"),
                pick("رؤية النوافذ الظاهرة فوق البنك ونسبتها لصاحبها. أوسع من الأحداث ويحتاج عناية إفصاحية.",
                        "Voir les fenêtres au-dessus de la banque et les attribuer à leur application."),
                pick("من نفس قائمة Accessibility فعّل خدمة «كشف النوافذ المتراكبة».",
                        "Dans la même liste Accessibility, activez le service de superposition."),
                fullListed ? L.t(this, "listed_on") : L.t(this, "listed_off"), fullListed, L.t(this, "open_settings"),
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        permsBox.addView(permCard(
                pick("فحص روابط ورسائل الإشعارات", "Analyse des notifications (liens et motifs)"),
                pick("اكتشاف روابط مقلدة ورسائل تطلب رمزاً قبل أن تتفاعل معها. النص يُفحص عابراً ولا يُخزَّن.",
                        "Détecter les liens imités et les demandes de codes avant toute action. Texte examiné en mémoire seulement."),
                pick("افتح إعدادات مستمع الإشعارات وفعّل الحارس واسمح له بالوصول.",
                        "Ouvrez les réglages du listener et activez le Gardien."),
                GuardianCore.isNlsListed(this) ? L.t(this, "listed_on") : L.t(this, "listed_off"), GuardianCore.isNlsListed(this), L.t(this, "open_settings"),
                v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        boolean notifOk = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        permsBox.addView(permCard(
                pick("عرض التنبيهات على الشاشة", "Affichage des alertes à l'écran"),
                pick("التنبيهات لا تصل إن لم يُمنح إذن الإشعارات.", "Les alertes n'arrivent pas sans cette permission."),
                pick("اطلب الإذن من الزر التالي ووافق على الحوار.", "Demandez la permission avec le bouton ci-dessous."),
                notifOk ? L.t(this, "granted") : L.t(this, "not_granted"), notifOk, L.t(this, "request_perm"),
                v -> { if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7); }));
        boolean phoneOk = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        permsBox.addView(permCard(
                pick("حالة المكالمة (اختياري)", "État de l'appel (optionnel)"),
                pick("ربط «مكالمة جارية + بنك مفتوح» وهو نمط الاحتيال الهاتفي الأول. بدونه تعمل بقية الميزات.",
                        "Lier « appel en cours + banque ouverte », schéma principal de fraude téléphonique."),
                pick("اطلب الإذن — يمكنك رفضه وستبقى بقية الحماية عاملة.", "Demandez la permission — le reste de la protection fonctionne sans."),
                phoneOk ? L.t(this, "granted") : L.t(this, "not_granted"), phoneOk, L.t(this, "request_perm"),
                v -> { if (Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 8); }));
        boolean battOk = GuardianCore.isIgnoringBattery(this);
        permsBox.addView(permCard(
                pick("العمل في الخلفية (البطارية)", "Fonctionnement en arrière-plan (batterie)"),
                pick("بعض الأجهزة تقتل الخدمات في الخلفية. الاستثناء يجعل التنبيهات تصل في وقتها.",
                        "Certains appareils tuent les services en arrière-plan. L'exception garantit les alertes à temps."),
                pick("افتح إعدادات البطارية واختر «بلا قيود» لهذا التطبيق.",
                        "Ouvrez les réglages de batterie et choisissez « Sans restriction »."),
                battOk ? L.t(this, "granted") : L.t(this, "not_granted"), battOk, L.t(this, "open_settings"),
                v -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    } catch (Exception e) {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
                    }
                }));
    }

    private Bitmap makeQr(String text) {
        try {
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 512, 512);
            int mod = m.getWidth();
            int scale = Math.max(1, 512 / mod);
            int out = mod * scale;
            Bitmap bmp = Bitmap.createBitmap(out, out, Bitmap.Config.ARGB_8888);
            int[] px = new int[out * out];
            for (int y = 0; y < out; y++) {
                for (int x = 0; x < out; x++) {
                    px[y * out + x] = m.get(x / scale, y / scale) ? Color.BLACK : Color.WHITE;
                }
            }
            bmp.setPixels(px, 0, out, 0, 0, out, out);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private LinearLayout buildSettingsPage() {
        LinearLayout c = pageBox();
        c.addView(txt(L.t(this, "settings_title"), 20, TEXT, true));

        LinearLayout langCard = card(L.t(this, "language_label"));
        langCard.addView(bigBtn("العربية", !L.isFr(this), v -> {
            L.setLang(this, "ar");
            recreate();
        }));
        langCard.addView(bigBtn("Français", L.isFr(this), v -> {
            L.setLang(this, "fr");
            recreate();
        }));
        c.addView(langCard);

        LinearLayout seniorCard = card(L.t(this, "senior_label"));
        boolean senior = GuardianCore.isSenior(this);
        seniorCard.addView(txt(pick("نص أكبر وأزرار أوضح لتسهيل القراءة والاستعمال.", "Texte plus grand et boutons plus lisibles."), 14, SUB, false));
        seniorCard.addView(bigBtn(L.t(this, "senior_label") + ": " + (senior ? L.t(this, "on") : L.t(this, "off")), senior, v -> {
            GuardianCore.setSenior(this, !GuardianCore.isSenior(this));
            recreate();
        }));
        c.addView(seniorCard);

        LinearLayout subCard = card(L.t(this, "sub_btn"));
        subCard.addView(bigBtn(L.t(this, "sub_btn"), true, v -> startActivity(new Intent(this, PaywallActivity.class))));
        c.addView(subCard);

        LinearLayout shareCard = card(L.t(this, "share_title"));
        if (qrBitmap == null) qrBitmap = makeQr(OPTIN_URL);
        if (qrBitmap != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(qrBitmap);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(dp(180), dp(180));
            qlp.gravity = Gravity.CENTER_HORIZONTAL;
            iv.setLayoutParams(qlp);
            iv.setContentDescription("QR GuardPay DZ");
            shareCard.addView(iv);
        }
        TextView linkView = txt(OPTIN_URL, 13, ACCENT, false);
        linkView.setTextIsSelectable(true);
        linkView.setPadding(0, dp(12), 0, dp(4));
        shareCard.addView(linkView);
        shareCard.addView(bigBtn(L.t(this, "copy_link"), true, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("GuardPay DZ", OPTIN_URL));
            Toast.makeText(this, L.t(this, "copied"), Toast.LENGTH_SHORT).show();
        }));
        shareCard.addView(bigBtn(L.t(this, "share_link"), false, v -> {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, "GuardPay DZ — " + OPTIN_URL);
            startActivity(Intent.createChooser(send, L.t(this, "share_link")));
        }));
        c.addView(shareCard);

        LinearLayout misc = card(null);
        misc.addView(bigBtn(L.t(this, "privacy_btn"), false, v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))));
        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        misc.addView(txt((L.isFr(this) ? "Version" : "النسخة") + ": " + ver, 13, SUB, false));
        c.addView(misc);
        return c;
    }

    private void finishOnboarding() {
        getSharedPreferences("guardian", MODE_PRIVATE).edit().putBoolean("onboarding_seen", true).apply();
        onboardBox.setVisibility(View.GONE);
        mainBox.setVisibility(View.VISIBLE);
        refreshStatus();
    }

    private void startVictim(String variant) {
        Intent i = new Intent(this, VictimActivity.class);
        i.putExtra("variant", variant);
        startActivity(i);
    }

    private void refreshStatus() {
        if (statusBox == null) return;
        trialView.setText(GuardianCore.isTrialExpired(this)
                ? L.t(this, "trial_expired")
                : String.format(L.t(this, "trial_active"), GuardianCore.trialDaysLeft(this)));
        statusBox.removeAllViews();
        for (String l : GuardianCore.healthLines(this)) {
            boolean bad = l.contains("غير") || l.contains("منتهية") || l.contains("قديمة");
            TextView row = txt("●  " + l, 14, bad ? WARN : TEXT, false);
            row.setPadding(0, dp(2), 0, dp(2));
            statusBox.addView(row);
        }
    }

    private void showAudit() {
        List<String> lines = GuardianCore.auditPackages(this);
        StringBuilder sb = new StringBuilder();
        for (String l : lines) sb.append(l).append("\n");
        bodyView.setText(sb.toString().trim());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        if (pagePerms != null && pagePerms.getVisibility() == View.VISIBLE) refreshPerms();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        refreshStatus();
        if (pagePerms != null && pagePerms.getVisibility() == View.VISIBLE) refreshPerms();
    }
}
