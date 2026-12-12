package dz.guardian.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(246, 247, 249);
    private static final int CARD = Color.WHITE;
    private static final int TEXT = Color.rgb(23, 32, 42);
    private static final int SUB = Color.rgb(91, 107, 123);
    private static final int ACCENT = Color.rgb(14, 124, 102);
    private static final int WARN = Color.rgb(183, 121, 31);

    private LinearLayout onboardBox;
    private LinearLayout dashBox;
    private LinearLayout statusBox;
    private TextView trialView;
    private TextView bodyView;
    private TextView pageText;
    private TextView pageDots;
    private Button nextBtn;
    private int page = 0;

    private static final String[] PAGES = {
            "ماذا يفعل الحارس؟\n\nيراقب فتح BaridiMob وECCP وينبّهك عند مؤشرات الاحتيال:\n• نافذة غريبة فوق البنك\n• تطبيق تحكم عن بعد قبل فتح البنك\n• رسالة تطلب رمز تحقق أو رقماً سرياً\n• رابط يقلّد نطاقات poste.dz الرسمية",
            "ما لا يفعله — بصراحة\n\nالحارس لا يمنع أي تحويلة، ولا يقرأ كلمة سرك أو PIN أو OTP، ولا يرسل أي بيانات خارج هاتفك. دوره كسر لحظة الخداع بتنبيه مسبَّب في الثانية المناسبة، والإجراء الصحيح الأخير بيدك دائماً: أغلق المكالمة، لا تشارك أي رمز، أوقف الخدمة من الشباك الآلي واتصل بـ1530 عند الشك.",
            "الصلاحيات ولماذا\n\n• Accessibility: معرفة متى يُفتح البنك ورصد النوافذ فوقه (أحداث فقط في الوضع الأساسي).\n• الإشعارات: فحص عابر في الذاكرة لروابط وأنماط الاحتيال، بلا تخزين.\n• الهاتف (اختياري): ربط المكالمة الجارية بفتح البنك.\nيمكنك إيقاف أي صلاحية في أي وقت، وسيعرض الحارس حالته بصدق دون ادعاء حماية كاذبة."
    };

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
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setLineSpacing(0, 1.25f);
        return t;
    }

    private Button bigBtn(String s, boolean accent, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(16);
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

    private View headerBand(String title) {
        FrameLayout f = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(76));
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GuardianCore.trialFirstSeen(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        sv.addView(root);

        // ---------- Onboarding ----------
        onboardBox = new LinearLayout(this);
        onboardBox.setOrientation(LinearLayout.VERTICAL);
        View appTitle = headerBand("GuardPay DZ");
        TextView appSub = txt("حارس مدفوعاتك من الاحتيال — تنبيه وتوجيه، لا منع ولا قراءة أسرار", 15, SUB, false);
        pageText = txt(PAGES[0], 16, TEXT, false);
        pageDots = txt("● ○ ○", 16, ACCENT, false);
        nextBtn = bigBtn("التالي", true, v -> {
            if (page < PAGES.length - 1) {
                page++;
                pageText.setText(PAGES[page]);
                pageDots.setText(page == 1 ? "○ ● ○" : "○ ○ ●");
                nextBtn.setText("ابدأ التفعيل");
            } else {
                finishOnboarding();
            }
        });
        Button skipBtn = bigBtn("تخطي الشرح", false, v -> finishOnboarding());
        int[] paddings = {dp(0)};
        appTitle.setPadding(0, paddings[0], 0, dp(4));
        pageText.setPadding(0, dp(24), 0, dp(16));
        onboardBox.addView(appTitle);
        onboardBox.addView(appSub);
        onboardBox.addView(pageText);
        onboardBox.addView(pageDots);
        onboardBox.addView(nextBtn);
        onboardBox.addView(skipBtn);
        root.addView(onboardBox);

        // ---------- Dashboard ----------
        dashBox = new LinearLayout(this);
        dashBox.setOrientation(LinearLayout.VERTICAL);
        dashBox.addView(headerBand("GuardPay DZ"));
        LinearLayout header = card(null);
        trialView = txt("", 14, SUB, false);
        header.addView(trialView);
        dashBox.addView(header);

        LinearLayout statusCard = card("حالة حمايتك الآن");
        statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        statusCard.addView(statusBox);
        dashBox.addView(statusCard);

        LinearLayout actions = card("التفعيل والصلاحيات");
        actions.addView(bigBtn("طلب إذن عرض التنبيهات", true, v -> {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }));
        actions.addView(bigBtn("طلب إذن حالة المكالمة (اختياري)", false, v -> {
            if (Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 8);
        }));
        actions.addView(bigBtn("فتح إعدادات Accessibility", false, v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        actions.addView(bigBtn("فتح إعدادات Notification Listener", false, v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        dashBox.addView(actions);

        LinearLayout scan = card("فحص الجهاز والتوقيع");
        scan.addView(bigBtn("افحص توقيع البنكين وأخطار الجهاز", true, v -> showAudit()));
        bodyView = txt("نتائج الفحص ستظهر هنا.", 13, SUB, false);
        bodyView.setPadding(0, dp(12), 0, 0);
        scan.addView(bodyView);
        dashBox.addView(scan);

        LinearLayout learn = card("تعلّم واحمِ نفسك");
        learn.addView(bigBtn("نصائح الحماية وطرق السرقة", true, v -> startActivity(new Intent(this, TipsActivity.class))));
        learn.addView(bigBtn("الاشتراك والتجربة المجانية", false, v -> startActivity(new Intent(this, PaywallActivity.class))));
        learn.addView(bigBtn("إعادة شرح البداية", false, v -> {
            page = 0;
            pageText.setText(PAGES[0]);
            pageDots.setText("● ○ ○");
            nextBtn.setText("التالي");
            dashBox.setVisibility(View.GONE);
            onboardBox.setVisibility(View.VISIBLE);
        }));
        dashBox.addView(learn);

        LinearLayout sim = card("محاكاة اختبار (للتجربة فقط)");
        sim.addView(bigBtn("فتح الضحية الاصطناعية العادية", false, v -> startVictim("normal")));
        sim.addView(bigBtn("ضحية بشاشة حساسة", false, v -> startVictim("sensitive")));
        sim.addView(bigBtn("نافذة متراكبة فوق الضحية", false, v -> startVictim("overlay")));
        dashBox.addView(sim);

        root.addView(dashBox);

        boolean seen = getSharedPreferences("guardian", MODE_PRIVATE).getBoolean("onboarding_seen", false);
        onboardBox.setVisibility(seen ? View.GONE : View.VISIBLE);
        dashBox.setVisibility(seen ? View.VISIBLE : View.GONE);

        setContentView(sv);
        HealthJobService.schedule(this);
    }

    private void finishOnboarding() {
        getSharedPreferences("guardian", MODE_PRIVATE).edit().putBoolean("onboarding_seen", true).apply();
        onboardBox.setVisibility(View.GONE);
        dashBox.setVisibility(View.VISIBLE);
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
                ? "انتهت التجربة المجانية — اشترك من صفحة الاشتراك لاستعادة التنبيهات"
                : "التجربة المجانية: متبقٍّ " + GuardianCore.trialDaysLeft(this) + " أيام");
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
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        refreshStatus();
    }
}
