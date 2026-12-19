package dz.guardian.app;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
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
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(246, 247, 249);
    private static final int CARD = Color.WHITE;
    private static final int TEXT = Color.rgb(23, 32, 42);
    private static final int SUB = Color.rgb(91, 107, 123);
    private static final int ACCENT = Color.rgb(14, 124, 102);
    private static final int ACCENT_DARK = Color.rgb(10, 95, 78);
    private static final int WARN = Color.rgb(183, 121, 31);
    private static final int DANGER = Color.rgb(192, 57, 43);
    private static final int OK_BG = Color.rgb(227, 242, 238);
    private static final int BAD_BG = Color.rgb(253, 236, 234);
    // QR/share currently uses the internal-test link; replace with the public store URL when production is published.
    // Real store listing, not the internal-test track: once the production build is live a
    // tester-only link shows "not found" to everyone the user shares it with.
    private static final String OPTIN_URL = "https://play.google.com/store/apps/details?id=dz.guardian.app";
    private static final String PRIVACY_URL = "https://toufikben.github.io/guardianpay-privacy/";

    private LinearLayout onboardBox;
    private LinearLayout mainBox;
    private LinearLayout navBar;
    private LinearLayout pageHome;
    private LinearLayout pagePerms;
    private LinearLayout pageTips;
    private boolean tipsBuilt = false;
    private boolean permsBuilt = false;
    private boolean settingsBuilt = false;
    private LinearLayout pageSettings;
    private LinearLayout statusBox;
    private LinearLayout permsBox;
    private TextView trialView;
    private LinearLayout auditBox;
    private TextView pageText;
    private TextView pageDots;
    private TextView countView;
    private TextView lastCheckView;
    private Button nextBtn;
    private Button[] navBtns = new Button[4];
    private View pulseDot;
    private View pulseRing;
    private View pulseRing2;
    private ValueAnimator pulseAnim;
    private long lastRefreshMs = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            if (pagePerms != null && pagePerms.getVisibility() == View.VISIBLE) refreshPerms();
            handler.postDelayed(this, 30000);
        }
    };
    private final Runnable tick1s = new Runnable() {
        @Override
        public void run() {
            if (lastCheckView != null && pageHome != null && pageHome.getVisibility() == View.VISIBLE
                    && lastRefreshMs > 0) {
                long s = (System.currentTimeMillis() - lastRefreshMs) / 1000;
                if (s < 60) {
                    lastCheckView.setText(pick("آخر تحديث الحالة: قبل " + s + " ثانية", "Dernier contrôle : il y a " + s + " s"));
                } else {
                    lastCheckView.setText(pick("آخر تحديث الحالة: قبل " + (s / 60) + " دقيقة", "Dernier contrôle : il y a " + (s / 60) + " min"));
                }
            }
            handler.postDelayed(this, 1000);
        }
    };
    private int page = 0;
    private boolean destroyed = false;
    private int shownCount = 0;
    private boolean trialPromptShown = false;
    private long lastClipAutoCheckMs = 0;
    private int auditRenderGen = 0;
    private boolean pageShownOnce = false;
    private Bitmap qrBitmap = null;
    private boolean qrTried = false;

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

    private GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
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
        int h = GuardianCore.isSenior(this) ? 60 : 52;
        b.setMinHeight(dp(h));
        b.setAllCaps(false);
        if (accent) {
            b.setBackground(rounded(ACCENT, 14));
            b.setTextColor(Color.WHITE);
        } else {
            b.setBackground(rounded(Color.WHITE, 14));
            b.setTextColor(ACCENT);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(h));
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        b.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            } else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
            return false;
        });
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
        iv.setContentDescription(null);
        f.addView(iv, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        TextView t = txt(title, 22, Color.WHITE, true);
        t.setShadowLayer(8, 0, 2, Color.argb(170, 0, 0, 0));
        t.setPadding(dp(16), 0, dp(16), dp(10));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        tp.gravity = Gravity.BOTTOM | Gravity.START;
        t.setLayoutParams(tp);
        f.addView(t);
        return f;
    }

    private View heroBand() {
        FrameLayout f = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(84));
        lp.bottomMargin = dp(12);
        f.setLayoutParams(lp);
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.zellige_band);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        iv.setContentDescription(null);
        f.addView(iv, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        TextView t = txt("GuardPay DZ", 24, Color.WHITE, true);
        t.setShadowLayer(8, 0, 2, Color.argb(170, 0, 0, 0));
        t.setPadding(dp(16), 0, dp(16), dp(10));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        tp.gravity = Gravity.BOTTOM | Gravity.START;
        t.setLayoutParams(tp);
        f.addView(t);
        FrameLayout pulseBox = new FrameLayout(this);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(dp(48), dp(48));
        pp.gravity = Gravity.TOP | Gravity.END;
        pp.topMargin = dp(10);
        pp.rightMargin = dp(10);
        pp.leftMargin = dp(10);
        pulseBox.setLayoutParams(pp);
        pulseRing = new View(this);
        pulseRing.setBackground(oval(Color.rgb(120, 220, 190)));
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(dp(28), dp(28));
        rp.gravity = Gravity.CENTER;
        pulseBox.addView(pulseRing, rp);
        pulseRing2 = new View(this);
        pulseRing2.setBackground(oval(Color.rgb(120, 220, 190)));
        FrameLayout.LayoutParams rp2 = new FrameLayout.LayoutParams(dp(28), dp(28));
        rp2.gravity = Gravity.CENTER;
        pulseBox.addView(pulseRing2, rp2);
        pulseDot = new View(this);
        pulseDot.setBackground(oval(Color.WHITE));
        FrameLayout.LayoutParams dotp = new FrameLayout.LayoutParams(dp(12), dp(12));
        dotp.gravity = Gravity.CENTER;
        pulseBox.addView(pulseDot, dotp);
        f.addView(pulseBox);
        return f;
    }

    private void startPulse() {
        if (pulseAnim != null && pulseAnim.isRunning()) return;
        if (pulseRing == null || pulseDot == null) return;
        pulseAnim = ValueAnimator.ofFloat(0f, 1f);
        pulseAnim.setDuration(2000);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.setRepeatMode(ValueAnimator.RESTART);
        pulseAnim.addUpdateListener(a -> {
            float fr = (Float) a.getAnimatedValue();
            float p1 = fr;
            float p2 = (fr + 0.5f) % 1f;
            float s1 = 0.55f + p1 * 1.15f;
            pulseRing.setScaleX(s1);
            pulseRing.setScaleY(s1);
            pulseRing.setAlpha(0.75f * (1f - p1));
            if (pulseRing2 != null) {
                float s2 = 0.55f + p2 * 1.15f;
                pulseRing2.setScaleX(s2);
                pulseRing2.setScaleY(s2);
                pulseRing2.setAlpha(0.75f * (1f - p2));
            }
            float ds = 1f + 0.10f * (float) Math.sin(fr * 2 * Math.PI);
            pulseDot.setScaleX(ds);
            pulseDot.setScaleY(ds);
        });
        pulseAnim.start();
    }

    private void stopPulse() {
        if (pulseAnim != null) {
            pulseAnim.cancel();
            pulseAnim = null;
        }
        if (pulseRing != null) {
            pulseRing.setScaleX(1f);
            pulseRing.setScaleY(1f);
            pulseRing.setAlpha(0.85f);
        }
        if (pulseRing2 != null) {
            pulseRing2.setScaleX(1f);
            pulseRing2.setScaleY(1f);
            pulseRing2.setAlpha(0f);
        }
        if (pulseDot != null) {
            pulseDot.setScaleX(1f);
            pulseDot.setScaleY(1f);
        }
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

    private TextView pill(String s, boolean ok) {
        TextView t = txt(s, 12, ok ? ACCENT_DARK : DANGER, true);
        t.setBackground(rounded(ok ? OK_BG : BAD_BG, 20));
        t.setPadding(dp(10), dp(4), dp(10), dp(4));
        return t;
    }

    private LinearLayout featureRow(String name, String status, boolean ok) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(6), 0, dp(6));
        TextView dot = txt("●", 13, ok ? ACCENT : WARN, true);
        r.addView(dot);
        TextView nm = txt(name, 14, TEXT, false);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        np.setMargins(dp(8), 0, dp(8), 0);
        nm.setLayoutParams(np);
        r.addView(nm);
        r.addView(pill(status, ok));
        return r;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean fr = L.isFr(this);
        getWindow().getDecorView().setLayoutDirection(fr ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        GuardianCore.trialFirstSeen(this);
        // Pin the default-SMS baseline before the accessibility service can ever need it.
        GuardianCore.baselineSmsHolder(this);
        handler.postDelayed(() -> {
            // Deferred startup work must not run for an activity that is already gone:
            // registering the clipboard owner here would re-add "main" AFTER onDestroy
            // released it, leaving an owner slot that nothing can ever clear again — the
            // same permanent-listener leak from the other direction.
            if (isFinishing() || destroyed) return;
            GuardianCore.registerClipboardWatch(this, "main");
            HealthJobService.schedule(this);
            // Re-check the Play purchase here AND only here once per app open, so a
            // refunded subscription actually stops the paid alerts.
            BillingRefresh.verifyAsync(this);
        }, 1500);

        LinearLayout rootCol = new LinearLayout(this);
        rootCol.setOrientation(LinearLayout.VERTICAL);
        rootCol.setBackgroundColor(BG);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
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
                pageText.animate().cancel();
                pageText.setAlpha(0f);
                pageText.animate().alpha(1f).setDuration(250).start();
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
        pagePerms = pageBox(); // built lazily on first open: startup stays fast on full devices
        pageTips = pageBox();
        pageSettings = pageBox();
        mainBox.addView(pageHome);
        mainBox.addView(pagePerms);
        mainBox.addView(pageTips);
        mainBox.addView(pageSettings);
        scrollRoot.addView(mainBox);

        rootCol.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        navBar = buildNavBar();
        rootCol.addView(navBar);

        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            rootCol.setOnApplyWindowInsetsListener((v, insets) -> {
                int b = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
                int t = insets.getInsets(WindowInsets.Type.systemBars()).top;
                v.setPadding(0, t, 0, b);
                return WindowInsets.CONSUMED;
            });
        }

        boolean seen = getSharedPreferences("guardian", MODE_PRIVATE).getBoolean("onboarding_seen", false);
        onboardBox.setVisibility(seen ? View.GONE : View.VISIBLE);
        mainBox.setVisibility(seen ? View.VISIBLE : View.GONE);
        navBar.setVisibility(seen ? View.VISIBLE : View.GONE);
        showPage(0);

        setContentView(rootCol);

        // First-launch prominent disclosure BEFORE onboarding and any permission
        // request (Play User Data policy). Shown on EVERY launch until the user
        // affirmatively consents, so a reviewer who declined/backed out still sees it
        // again before any accessibility permission can be requested.
        // Accept -> onboarding pager (already behind); decline/back -> enter limited
        // (onboarding marked seen; request-point gates re-show this dialog later).
        if (!GuardianCore.isA11yDisclosureAccepted(this)) {
            rootCol.post(() -> GuardianCore.showA11yDisclosure(this,
                    () -> { },
                    () -> {
                        getSharedPreferences("guardian", MODE_PRIVATE).edit().putBoolean("onboarding_seen", true).apply();
                        enterMainAfterOnboarding();
                    }));
        }
    }

    private LinearLayout buildNavBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(CARD);
        bar.setElevation(dp(6));
        int p = dp(8);
        bar.setPadding(p, p, p, p);
        // Display order is home, perms, settings, tips — so the labels and the destination
        // are built from the same array. Previously the label array was in tab order while
        // the click index and the "selected" highlight used page order, so the two middle
        // tabs were labelled and highlighted as each other.
        final int[] pages = {0, 1, 2, 3};
        String[] labels = {L.t(this, "nav_home"), L.t(this, "nav_perms"), L.t(this, "nav_settings"), L.t(this, "nav_tips")};
        for (int i = 0; i < pages.length; i++) {
            final int target = pages[i];
            Button b = new Button(this);
            b.setText(labels[i]);
            // Locale-independent nav tag for the CI driver: it taps these by content-desc
            // instead of by visible label, so the gate still works on an FR or EN device.
            b.setContentDescription("GuardPayNav" + target);
            b.setTextSize(13 * GuardianCore.fontScale(this));
            b.setAllCaps(false);
            b.setMaxLines(1);
            b.setMinHeight(dp(56));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> showPage(target));
            navBtns[i] = b;
            bar.addView(b);
        }
        return bar;
    }

    private void staggerIn(android.view.ViewGroup parent) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(14));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 40L).setDuration(260).start();
        }
    }

    private void moveChildren(LinearLayout from, LinearLayout to) {
        for (int i = from.getChildCount() - 1; i >= 0; i--) {
            View ch = from.getChildAt(i);
            from.removeView(ch);
            to.addView(ch, 0);
        }
    }

    private void ensureTipsBuilt() {
        if (tipsBuilt || pageTips == null) return;
        tipsBuilt = true;
        moveChildren(buildTipsPage(), pageTips);
    }

    private void ensurePermsBuilt() {
        if (permsBuilt || pagePerms == null) return;
        permsBuilt = true;
        moveChildren(buildPermsPage(), pagePerms);
    }

    private void ensureSettingsBuilt() {
        if (settingsBuilt || pageSettings == null) return;
        settingsBuilt = true;
        moveChildren(buildSettingsPage(), pageSettings);
    }

    private void showPage(int p) {
        if (pageHome == null) return;
        if (p == 3) ensureTipsBuilt();
        if (p == 1) ensurePermsBuilt();
        if (p == 2) ensureSettingsBuilt();
        pageHome.setVisibility(p == 0 ? View.VISIBLE : View.GONE);
        pagePerms.setVisibility(p == 1 ? View.VISIBLE : View.GONE);
        pageSettings.setVisibility(p == 2 ? View.VISIBLE : View.GONE);
        pageTips.setVisibility(p == 3 ? View.VISIBLE : View.GONE);
        LinearLayout shown = (p == 0 ? pageHome : (p == 1 ? pagePerms : (p == 3 ? pageTips : pageSettings)));
        if (!pageShownOnce) {
            // First frame: no entrance animations (they read as freeze on slower devices).
            pageShownOnce = true;
            shown.setAlpha(1f);
            shown.setTranslationX(0f);
        } else {
            shown.setAlpha(0f);
            shown.setTranslationX(L.isFr(this) ? dp(24) : -dp(24));
            shown.animate().alpha(1f).translationX(0f).setDuration(220).start();
            staggerIn(shown);
        }
        for (int i = 0; i < navBtns.length; i++) {
            Button b = navBtns[i];
            if (b == null) continue;
            boolean sel = i == p;
            b.setBackground(rounded(sel ? ACCENT : Color.TRANSPARENT, 14));
            b.setTextColor(sel ? Color.WHITE : SUB);
            b.setTypeface(b.getTypeface(), sel ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            b.animate().scaleX(sel ? 1.07f : 1f).scaleY(sel ? 1.07f : 1f).setDuration(180).start();
        }
        if (p == 1) refreshPerms();
        if (p == 0) refreshStatus();
    }

    private LinearLayout buildHomePage() {
        LinearLayout c = pageBox();
        c.addView(heroBand());
        LinearLayout header = card(null);
        trialView = txt("", 14, SUB, false);
        header.addView(trialView);
        c.addView(header);

        LinearLayout statusCard = card(L.t(this, "status_title"));
        countView = txt("", 20, ACCENT_DARK, true);
        statusCard.addView(countView);
        statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        statusCard.addView(statusBox);
        lastCheckView = txt("", 12, SUB, false);
        lastCheckView.setPadding(0, dp(8), 0, 0);
        statusCard.addView(lastCheckView);
        c.addView(statusCard);

        LinearLayout scan = card(L.t(this, "scan_title"));
        scan.addView(bigBtn(L.t(this, "audit_btn"), true, v -> showAudit()));
        scan.addView(bigBtn(pick("افحص ما نسخته الآن (الحافظة)", "Vérifier le presse-papiers maintenant"), false, v -> {
            String kind = GuardianCore.checkClipboardNow(this);
            Toast.makeText(this, GuardianCore.clipboardVerdict(kind, L.isFr(this)), Toast.LENGTH_LONG).show();
        }));
        auditBox = new LinearLayout(this);
        auditBox.setOrientation(LinearLayout.VERTICAL);
        TextView auditHint = txt(pick("نتائج الفحص ستظهر هنا منظمة: التوقيع أولاً، ثم ما يحتاج انتباهك، ثم التفاصيل.",
                "Les résultats apparaîtront organisés : signatures d'abord, puis points d'attention, puis détails."), 13, SUB, false);
        auditHint.setPadding(0, dp(12), 0, 0);
        auditBox.addView(auditHint);
        scan.addView(auditBox);
        c.addView(scan);

        LinearLayout learn = card(L.t(this, "learn_title"));
        learn.addView(bigBtn(L.t(this, "tips_btn"), true, v -> showPage(3)));
        learn.addView(bigBtn(L.t(this, "sub_btn"), false, v -> startActivity(new Intent(this, PaywallActivity.class))));
        c.addView(learn);
        return c;
    }

    private boolean listedContains(String part) {
        try {
            String s = Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services");
            // Our package AND that exact service class. contains() also matched a foreign
            // package whose class name merely mentioned ours, so the home status card could
            // count a step as active while our service was off.
            return GuardianCore.serviceEntryListed(s, getPackageName(), part);
        } catch (Exception e) {
            return false;
        }
    }

    private LinearLayout permCard(String title, String why, String how, String status, boolean ok, String btn, View.OnClickListener l) {
        LinearLayout c = card(title);
        c.addView(txt(L.t(this, "why") + " " + why, 14, TEXT, false));
        c.addView(txt(L.t(this, "how") + " " + how, 14, TEXT, false));
        c.addView(bigBtn(btn, true, l));
        TextView st = pill(L.t(this, "status_now") + ": " + status, ok);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.gravity = Gravity.CENTER_HORIZONTAL;
        sp.topMargin = dp(8);
        st.setLayoutParams(sp);
        c.addView(st);
        return c;
    }

    private void tipsSection(LinearLayout root, String title, String text) {
        LinearLayout c = card(title);
        // Each tip is its own separated chip so ordinary readers can follow one idea at a time.
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            TextView t = txt(line, 14, TEXT, false);
            t.setBackground(rounded(Color.rgb(238, 244, 241), 12));
            t.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            t.setLayoutParams(lp);
            c.addView(t);
        }
        root.addView(c);
    }

    private LinearLayout buildTipsPage() {
        LinearLayout c = pageBox();
        if (L.isFr(this)) {
            tipsSection(c, "Comment volent-ils votre argent ?",
                    "1) Usurpation + code OTP : un faux employé demande le code, change votre numéro enregistré et transfère vos fonds CCP. Cas algérien documenté : 740 victimes.\n\n"
                            + "2) Phishing : SMS et pages imitant l'officiel, liens comme poste-dz-secure.\n\n"
                            + "3) Faux applications : copie de BaridiMob hors Play avec une autre signature.\n\n"
                            + "4) Logiciels d'accessibilité malveillants : ils voient l'écran, enregistrent la frappe et affichent une fausse fenêtre sur la banque.\n\n"
                            + "5) Contrôle à distance : un faux « support » vous fait installer AnyDesk et voit le code arriver.\n\n"
                            + "6) SIM swap : prise de contrôle de votre numéro chez l'opérateur.\n\n"
                            + "7) SS7 et failles serveur : hors de portée de votre téléphone — corrections chez la banque et les opérateurs.\n\n"
                            + "8) Paiements trompeurs : fausses récompenses qui vous font payer.");
            tipsSection(c, "Carte de remplissage au-dessus de la banque",
                    "L'e-mail enregistré s'affiche en suggestion : quiconque voit votre écran (proche, partage d'écran, contrôle à distance) connaît votre identifiant. Le mot de passe reste masqué, mais un clavier malveillant peut enregistrer chaque frappe. La carte légitime vient du système Android et du gestionnaire Google ; une carte similaire venant d'une autre application est un danger. Le Gardien distingue la carte système légitime et ne vous alerte pas dessus seule, mais vous avertit si elle apparaît dans un contexte risqué (appel en cours ou contrôle à distance récent).");
            tipsSection(c, "Applications de streaming hors Play et fausses alertes (avertissements publiés)",
                    "Des applications de films/TV installées hors Play Store (noms signalés : Nexo TV, Drama Spool, VeloxTV, Time Movies…) peuvent cacher un contrôle à distance et voler votre BaridiMob. Règle simple : une application vidéo qui demande SMS, accessibilité, lecture des notifications ou accès au téléphone est suspecte — supprimez-la définitivement, éteignez le téléphone, retirez la SIM, et reformatez-le si nécessaire.\n\n"
                            + "Une fausse alerte imitant BaridiMob (« dépense inhabituelle… » avec un bouton « ouvrir ») est une tromperie : ne touchez jamais son bouton, fermez tout et ouvrez vous-même l'application officielle depuis le tiroir d'applications.\n\n"
                            + "Le Gardien signale ces applications dans son audit (nom connu installé hors Play, ou nom de streaming avec permissions dangereuses), les lecteurs de notifications tiers, un VPN actif à l'ouverture de la banque, et l'absence de verrouillage d'écran. Évitez aussi le Wi-Fi public pour vos opérations, activez le verrouillage d'applications si disponible, et évitez les téléphones rootés.");
            tipsSection(c, "Conseils d'or",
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
            return c;
        }
        tipsSection(c, "كيف يسرقون أموالك؟",
                "1) الانتحال وسرقة الرمز: يتصل بك منتحل صفة موظف بريد أو درك ويطلب OTP أو PIN «لإصلاح» حسابك، ثم يغيّر رقم هاتفك المسجل ويحوّل أموال CCP. هذه هي الطريقة الأولى في الجزائر بأدلة رسمية (قضية 740 ضحية).\n\n"
                        + "2) التصيد: رسائل SMS أو صفحات فيسبوك مزيفة تشبه الرسمي تطلب بياناتك، وروابط تقليد مثل poste-dz-secure.\n\n"
                        + "3) تطبيقات مزيفة: نسخة BaridiMob من خارج Play بتوقيع مختلف.\n\n"
                        + "4) حصينات خبيثة: تطلب صلاحية Accessibility فترى الشاشة وتسجل الكتابة وتسرق الرسائل وتعرض نافذة مزيفة فوق البنك.\n\n"
                        + "5) التحكم عن بعد: «دعم» وهمي يقنعك بتثبيت AnyDesk فيرى شاشتك لحظة وصول الرمز.\n\n"
                        + "6) تبديل الشريحة SIM swap: يستولي على رقمك عند المشغل فتصله رموزك.\n\n"
                        + "7) اعتراض SS7 وثغرات الخوادم: خارج يد هاتفك وحارسك — إصلاحها عند البنك والمشغلين.\n\n"
                        + "8) خداع الدفع: عروض ومسابقات وهمية تدفعك لتحويل تأمين أو ثمن وهمي.");
        tipsSection(c, "بطاقة البريد وكلمة السر المحفوظتان فوق البنك — هل تُسرق؟",
                "نعم، قد تُستعمل ضدك بهذه الطرق:\n"
                        + "• البريد المحفوظ يظهر كنص مقترح فوق أي تطبيق — كل من يرى شاشتك (شخص بجانبك، مشاركة شاشة، RAT) يعرف اسم مستخدمك ويسهل عليه التصيد الموجه لك.\n"
                        + "• كلمة السر تظهر كنقاط عند الكتابة لكن لوحة مفاتيح خبيثة أو حصين وصول قد يلتقط كل ضغطة.\n"
                        + "• نافذة مقلدة تشبه بطاقة الملء التلقائي قد تخدعك لتدخل بياناتك فيها.\n\n"
                        + "الحماية: لا تحفظ كلمة سر البنك في المتصفح، استعمل كلمة فريدة، وفعّل بصمة التطبيق إن وفرها البنك. بطاقة الملء الشرعية تأتي من نظام Android وإدارة كلمات Google؛ أي بطاقة من تطبيق غريب فوق بنكك هي خطر. الحارس يميّز بطاقة النظام الشرعية ولا ينبّه عليها وحدها، لكنه ينبّهك إن ظهرت مع سياق خطير (مكالمة جارية أو تحكم عن بعد).");
        tipsSection(c, "تطبيقات بث جانبية وتنبيهات مزيفة (تحذير منشور 2026)",
                "تطبيقات أفلام وبث محمّلة من خارج Play بأسماء مثل Nexo TV وDrama Spool وVeloxTV وTime Movies قد تخفي تحكماً عن بُعد لسرقة أموال بريدي موب — وردت في تحذيرات منشورة واسعة الانتشار.\n\n"
                        + "القاعدة: أي تطبيق فيديو يطلب صلاحيات SMS أو إمكانية الوصول أو قراءة الإشعارات أو إذن الهاتف فهو مشبوه — احذفه نهائياً، أطفئ الهاتف وانزع الشريحة، وأعد تهيئة الهاتف إن لزم، ثم افهم كيف ثُبّت.\n\n"
                        + "تنبيه مزيف متنكّر بشكل BaridiMob («تم اكتشاف مصروف غير عادي…» وزر «يفتح»): لا تضغط أبداً، أغلق كل شيء وافتح التطبيق الرسمي بنفسك من درج التطبيقات.\n\n"
                        + "أيضاً: لا عمليات بنكية على Wi-Fi عام أو VPN غريب، فعّل قفل التطبيقات إن توفر، وتجنب الهواتف المخترقة (Root) — الحارس يفحص قفل الشاشة وقارئي الإشعارات والشبكة الحالية في صفحتَي الصحة والفحص.");
        tipsSection(c, "ماذا يفعل الحارس لكل طريقة؟",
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
        tipsSection(c, "نصائح ذهبية",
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
        return c;
    }

    private LinearLayout buildPermsPage() {
        LinearLayout c = pageBox();
        TextView title = txt(L.t(this, "perm_title"), 20, TEXT, true);
        // Marker lives on a real child, not on the page box: the lazily built pages are
        // moved into their slot with moveChildren(), which moves children and drops the
        // container's own content description.
        title.setContentDescription("GuardPayPermsPage");
        c.addView(title);
        TextView intro = txt(L.t(this, "perm_intro"), 14, SUB, false);
        intro.setPadding(0, dp(8), 0, dp(12));
        c.addView(intro);
        c.addView(bigBtn(pick("دليل التفعيل خطوة بخطوة (مناسب لكبار السن)", "Guide pas à pas (adapté aux seniors)"), true,
                v -> startActivity(new Intent(this, SeniorWizardActivity.class))));
        c.addView(bigBtn(L.t(this, "refresh"), true, v -> refreshPerms()));
        permsBox = new LinearLayout(this);
        permsBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pp.topMargin = dp(12);
        permsBox.setLayoutParams(pp);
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
                v -> GuardianCore.showA11yDisclosure(this, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))));
        permsBox.addView(permCard(
                pick("كشف النوافذ المتراكبة (تجريبي)", "Détection des fenêtres superposées (expérimental)"),
                pick("رؤية النوافذ الظاهرة فوق البنك ونسبتها لصاحبها. أوسع من الأحداث ويحتاج عناية إفصاحية.",
                        "Voir les fenêtres au-dessus de la banque et les attribuer à leur application."),
                pick("من نفس قائمة Accessibility فعّل خدمة «كشف النوافذ المتراكبة».",
                        "Dans la même liste Accessibility, activez le service de superposition."),
                fullListed ? L.t(this, "listed_on") : L.t(this, "listed_off"), fullListed, L.t(this, "open_settings"),
                v -> GuardianCore.showA11yDisclosure(this, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))));
        permsBox.addView(permCard(
                pick("فحص روابط ورسائل الإشعارات", "Analyse des notifications (liens et motifs)"),
                pick("اكتشاف روابط مقلدة ورسائل تطلب رمزاً قبل أن تتفاعل معها. النص يُفحص عابراً ولا يُخزَّن.",
                        "Détecter les liens imités et les demandes de codes avant toute action. Texte examiné en mémoire seulement."),
                pick("افتح إعدادات مستمع الإشعارات وفعّل الحارس واسمح له بالوصول.",
                        "Ouvrez les réglages du listener et activez le Gardien."),
                GuardianCore.isNlsListed(this) ? L.t(this, "listed_on") : L.t(this, "listed_off"), GuardianCore.isNlsListed(this), L.t(this, "open_settings"),
                v -> GuardianCore.showNotifDisclosure(this, () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)), null)));
        boolean notifOk = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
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
                GuardianCore.isColorOsLike()
                        ? pick("في صفحة التطبيق اضغط «البطارية» ثم اختر «عدم التقييد».",
                                "Sur la page de l'application, ouvrez « Batterie » puis choisissez « Sans restriction ».")
                        : pick("يظهر حوار مباشر من النظام — وافق على استثناء التطبيق من تقييد البطارية.",
                                "Une boîte de dialogue système s'ouvre : acceptez l'exception de batterie."),
                battOk ? L.t(this, "granted") : L.t(this, "not_granted"), battOk, L.t(this, "open_settings"),
                v -> {
                    try {
                        startActivity(GuardianCore.batteryExemptionIntent(this));
                    } catch (Exception e) {
                        try {
                            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                        } catch (Exception e2) {
                            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
                        }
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
        langCard.addView(bigBtn("العربية — ar", !L.isFr(this), v -> {
            L.setLang(this, "ar");
            recreate();
        }));
        langCard.addView(bigBtn("Français — fr", L.isFr(this), v -> {
            L.setLang(this, "fr");
            recreate();
        }));
        c.addView(langCard);

        LinearLayout seniorCard = card(L.t(this, "senior_label"));
        seniorCard.addView(txt(pick("نص أكبر وأزرار أوضح لتسهيل القراءة والاستعمال.", "Texte plus grand et boutons plus lisibles."), 14, SUB, false));
        boolean senior = GuardianCore.isSenior(this);
        seniorCard.addView(bigBtn(L.t(this, "senior_label") + ": " + (senior ? L.t(this, "on") : L.t(this, "off")), senior, v -> {
            GuardianCore.setSenior(this, !GuardianCore.isSenior(this));
            recreate();
        }));
        c.addView(seniorCard);

        LinearLayout subCard = card(L.t(this, "sub_btn"));
        subCard.addView(bigBtn(L.t(this, "sub_btn"), true, v -> startActivity(new Intent(this, PaywallActivity.class))));
        c.addView(subCard);

        LinearLayout featuresCard = card(pick("كل ميزات الحارس", "Toutes les fonctionnalités"));
        featuresCard.addView(txt(pick("قائمة كاملة بما يراقبه الحارس ويكشفه آلياً، مرتبة بالموضوعات (شرح الأساليب والنصائح في صفحة النصائح).",
                "Liste complète de ce que le Gardien surveille et détecte automatiquement, classée par thèmes (les méthodes et conseils sont dans la page Conseils)."), 14, SUB, false));
        featuresCard.addView(bigBtn(pick("عرض كل الميزات", "Voir toutes les fonctionnalités"), true, v -> startActivity(new Intent(this, FeaturesActivity.class))));
        c.addView(featuresCard);

        LinearLayout shareCard = card(L.t(this, "share_title"));
        if (!qrTried) {
            qrTried = true;
            qrBitmap = makeQr(OPTIN_URL);
        }
        if (qrBitmap != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(qrBitmap);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setContentDescription("QR GuardPay DZ");
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(dp(180), dp(180));
            qlp.gravity = Gravity.CENTER_HORIZONTAL;
            iv.setLayoutParams(qlp);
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
        misc.addView(bigBtn(L.t(this, "reonboard_btn"), false, v -> {
            page = 0;
            String[] pages = L.onboardingPages(this);
            pageText.setText(pages[0]);
            pageDots.setText("● ○ ○");
            nextBtn.setText(pick("التالي", "Suivant"));
            mainBox.setVisibility(View.GONE);
            navBar.setVisibility(View.GONE);
            onboardBox.setVisibility(View.VISIBLE);
        }));
        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        TextView verView = txt((L.isFr(this) ? "Version" : "النسخة") + ": " + ver, 13, SUB, false);
        verView.setPadding(0, dp(12), 0, 0);
        misc.addView(verView);
        TextView credit = txt(pick("زخارف الزليج: رسوم أصلية مستوحاة من نماذج قدّمها مالك التطبيق",
                "Motifs de zellige : dessins originaux inspirés des modèles fournis par le propriétaire"), 11, SUB, false);
        credit.setPadding(0, dp(8), 0, 0);
        misc.addView(credit);
        c.addView(misc);
        return c;
    }

    private void finishOnboarding() {
        getSharedPreferences("guardian", MODE_PRIVATE).edit().putBoolean("onboarding_seen", true).apply();
        // Prominent disclosure at first entry (before any permission request): the
        // two-choice consent dialog gates onboarding completion. Accept or decline
        // (incl. back) both enter the app; decline keeps accessibility features off
        // until the permissions page re-shows this dialog.
        GuardianCore.showA11yDisclosure(this, this::enterMainAfterOnboarding, this::enterMainAfterOnboarding);
    }

    private void enterMainAfterOnboarding() {
        onboardBox.setVisibility(View.GONE);
        mainBox.setVisibility(View.VISIBLE);
        navBar.setVisibility(View.VISIBLE);
        showPage(0);
        refreshStatus();
    }

    private void refreshStatus() {
        if (statusBox == null) return;
        trialView.setText(GuardianCore.isStorePremium(this)
                ? pick("اشتراك المتجر نشط ✓", "Abonnement Play actif ✓")
                : GuardianCore.isTrialExpired(this)
                ? L.t(this, "trial_expired")
                : String.format(L.t(this, "trial_active"), GuardianCore.trialDaysLeft(this)));
        boolean ev = listedContains("GuardianA11yEvents");
        boolean full = listedContains("GuardianA11yFull");
        boolean nls = GuardianCore.isNlsListed(this);
        boolean notif = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        boolean phone = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        boolean batt = GuardianCore.isIgnoringBattery(this);
        String patch = Build.VERSION.SECURITY_PATCH == null ? "" : Build.VERSION.SECURITY_PATCH;
        boolean patchOk = true;
        try {
            patchOk = patch.length() < 4 || Integer.parseInt(patch.substring(0, 4)) >= 2024;
        } catch (Exception ignored) {
        }
        Object[][] rows = {
                {pick("مراقبة فتح البنوك (Accessibility)", "Surveillance des banques"), ev},
                {pick("كشف النوافذ المتراكبة", "Fenêtres superposées"), full},
                {pick("فحص روابط ورسائل الإشعارات", "Analyse des notifications"), nls},
                {pick("عرض التنبيهات", "Affichage des alertes"), notif},
                {pick("حالة المكالمة (اختياري)", "État de l'appel (optionnel)"), phone},
                {pick("العمل في الخلفية (البطارية)", "Arrière-plan (batterie)"), batt},
        };
        statusBox.removeAllViews();
        int active = 0;
        for (Object[] r : rows) {
            boolean ok = (Boolean) r[1];
            if (ok) active++;
            statusBox.addView(featureRow((String) r[0], ok ? L.t(this, "listed_on") : L.t(this, "listed_off"), ok));
        }
        statusBox.addView(featureRow(pick("تصحيحات أندرويد", "Correctifs Android"), patch, patchOk));
        if (patchOk) active++;
        final int act = active;
        final int tot = rows.length + 1;
        if (countView != null) {
            ValueAnimator va = ValueAnimator.ofInt(shownCount, act);
            va.setDuration(600);
            va.addUpdateListener(a -> countView.setText(a.getAnimatedValue() + " / " + tot + " " + pick("ميزة مفعّلة", "fonctions actives")));
            va.start();
            shownCount = act;
        }
        if (lastCheckView != null) {
            lastRefreshMs = System.currentTimeMillis();
            String now = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
            lastCheckView.setText(pick("آخر تحديث الحالة: ", "Dernier contrôle : ") + now);
        }
    }

    private TextView auditChip(String s, int bg) {
        TextView t = txt(s, 14, TEXT, false);
        t.setBackground(rounded(bg, 12));
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        t.setLayoutParams(lp);
        return t;
    }

    private void auditSectionTitle(String s, int color) {
        TextView t = txt(s, 15, color, true);
        t.setPadding(0, dp(12), 0, dp(6));
        auditBox.addView(t);
    }

    private boolean isDangerLine(String l) {
        if (l.contains("لا شيء")) return false;
        // Localized danger wording, so a French device gets the same attention section as
        // an Arabic one. Before this, only the Arabic phrases were recognised, so every
        // line of a French audit — including "à revoir", "supprimez-la" and the proxy
        // warning — was filed under "other details" and never reached "points d'attention".
        return l.contains("تحذير") || l.contains("يقلّد") || l.contains("غير معروفة")
                || l.contains("غير معروف") || l.contains("احذفها") || l.contains("REBOOT")
                || l.contains("مشبوه") || l.contains("راجعها") || l.contains("احذفه")
                || l.contains("à revoir") || l.contains("à examiner")
                || l.contains("supprimez") || l.contains("supprimer")
                || l.contains("suspect") || l.contains("imité") || l.contains("imitée")
                || l.contains("inconnu") || l.contains("inconnue")
                || l.contains("Vérifiez") || l.contains("danger");
    }

    private void renderAudit(List<String> lines) {
        if (auditBox == null) return;
        auditBox.removeAllViews();
        List<String> sig = new ArrayList<>();
        List<String> danger = new ArrayList<>();
        List<String> rest = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i).trim();
            if (l.isEmpty()) continue;
            if (i <= 2) sig.add(l);
            else if (isDangerLine(l)) danger.add(l);
            else rest.add(l);
        }
        auditSectionTitle(pick("توقيع البنكين الرسميين", "Signatures officielles des banques"), ACCENT_DARK);
        for (String l : sig) {
            if (l.contains("فحص توقيع")) continue;
            boolean ok = l.contains("يطابق الرسمي") && !l.contains("تحذير");
            auditBox.addView(auditChip(l, ok ? Color.rgb(232, 245, 240) : Color.rgb(253, 235, 233)));
        }
        // Frame-batched rendering (Choreographer): the audit can produce 100+ chips; adding
        // them all in one frame freezes/janks the UI. Heavy computation already runs on a
        // background thread in showAudit(); now view creation is paced one batch per frame
        // so the interface stays responsive ("never freeze the UI"). A generation counter
        // aborts a stale chain if the user re-runs the audit mid-render.
        final int gen = ++auditRenderGen;
        final java.util.ArrayDeque<Runnable> frameSteps = new java.util.ArrayDeque<>();
        final int BATCH = 12;
        if (!danger.isEmpty()) {
            frameSteps.add(() -> auditSectionTitle(pick("تحتاج انتباهك", "Points d'attention"), Color.rgb(192, 57, 43)));
            for (int i = 0; i < danger.size(); i += BATCH) {
                final List<String> sub = new ArrayList<>(danger.subList(i, Math.min(danger.size(), i + BATCH)));
                frameSteps.add(() -> { for (String l : sub) auditBox.addView(auditChip(l, Color.rgb(253, 235, 233))); });
            }
        }
        frameSteps.add(() -> auditSectionTitle(pick("تفاصيل الجهاز الأخرى", "Autres détails de l'appareil"), ACCENT_DARK));
        for (int i = 0; i < rest.size(); i += BATCH) {
            final List<String> sub = new ArrayList<>(rest.subList(i, Math.min(rest.size(), i + BATCH)));
            frameSteps.add(() -> { for (String l : sub) auditBox.addView(auditChip(l, Color.rgb(238, 244, 241))); });
        }
        final android.view.Choreographer.FrameCallback[] chain = new android.view.Choreographer.FrameCallback[1];
        chain[0] = frameTimeNanos -> {
            if (gen != auditRenderGen) return;
            Runnable r = frameSteps.poll();
            if (r != null) {
                r.run();
                android.view.Choreographer.getInstance().postFrameCallback(chain[0]);
            }
        };
        android.view.Choreographer.getInstance().postFrameCallback(chain[0]);
    }

    private void showAudit() {
        if (auditBox == null) return;
        auditBox.removeAllViews();
        auditBox.addView(auditChip(pick("جارٍ فحص الجهاز والتوقيع... قد يستغرق ثوانٍ على جهاز ممتلئ بالتطبيقات.",
                "Analyse de l'appareil en cours... quelques secondes possibles."), Color.rgb(238, 244, 241)));
        final android.content.Context appCtx = getApplicationContext();
        new Thread(() -> {
            // Fresh detection on demand, not only on the next periodic health job.
            try { GuardianCore.checkBankSignaturesAlert(appCtx); } catch (Exception ignored) { }
            try { GuardianCore.checkInstalledRisksAlert(appCtx); } catch (Exception ignored) { }
            try { GuardianCore.checkCapabilityChangesAlert(appCtx); } catch (Exception ignored) { }
            List<String> lines = GuardianCore.auditPackages(appCtx);
            runOnUiThread(() -> renderAudit(lines));
        }).start();
    }

    private void autoClipboardCheck() {
        long nowMs = System.currentTimeMillis();
        if (nowMs - lastClipAutoCheckMs <= 20000) return;
        lastClipAutoCheckMs = nowMs;
        try { GuardianCore.checkClipboardNow(this); } catch (Exception ignored) { }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // Clipboard reads are denied until this window actually HAS focus; onResume
        // can fire before focus arrives, which silently returned an empty clip.
        if (hasFocus) autoClipboardCheck();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.postDelayed(() -> autoClipboardCheck(), 700);
        refreshStatus();
        if (pagePerms != null && pagePerms.getVisibility() == View.VISIBLE) refreshPerms();
        startPulse();
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 30000);
        handler.removeCallbacks(tick1s);
        handler.postDelayed(tick1s, 1000);
        if (!trialPromptShown && mainBox != null && mainBox.getVisibility() == View.VISIBLE
                && GuardianCore.shouldPromptTrialExpired(this) && !GuardianCore.isStorePremium(this)) {
            trialPromptShown = true;
            GuardianCore.markTrialPromptShown(this);
            new android.app.AlertDialog.Builder(this)
                    .setTitle(pick("انتهت التجربة المجانية", "Essai gratuit terminé"))
                    .setMessage(pick("لاستعادة تنبيهات الحماية كاملة اشترك في GuardPay DZ. بدون اشتراك تبقى التنبيهات متوقفة، ويمكنك متابعة النصائح والإعدادات هنا.",
                            "Pour restaurer toutes les alertes, abonnez-vous à GuardPay DZ. Sans abonnement, les alertes restent suspendues ; conseils et réglages restent accessibles ici."))
                    .setPositiveButton(pick("الاشتراك الآن", "S'abonner"),
                            (d, w) -> startActivity(new Intent(this, PaywallActivity.class)))
                    .setNegativeButton(pick("لاحقاً", "Plus tard"), null)
                    .show();
        }
    }

    @Override
    protected void onPause() {
        stopPulse();
        handler.removeCallbacks(ticker);
        handler.removeCallbacks(tick1s);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopPulse();
        destroyed = true;
        // Removes the status tickers AND the one-shot startup block (registerClipboardWatch,
        // HealthJobService.schedule, BillingRefresh) plus the deferred clipboard check, so no
        // pending message can touch this activity or re-acquire the clipboard owner after it
        // is gone.
        handler.removeCallbacksAndMessages(null);
        // The clipboard watch is owner-refcounted: this activity registers "main" in
        // onCreate, so it must release it here. Without this the listener outlived the
        // screen it was registered for and kept an owner slot that nothing could ever
        // clear, so the watch could never be torn down even with every a11y service off.
        GuardianCore.unregisterClipboardWatch(this, "main");
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        refreshStatus();
        if (pagePerms != null && pagePerms.getVisibility() == View.VISIBLE) refreshPerms();
    }
}
