package dz.guardian.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class PaywallActivity extends Activity {
    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable rounded(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(r));
        g.setColor(color);
        return g;
    }

    private TextView txt(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setLineSpacing(0, 1.3f);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.rgb(246, 247, 249));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        root.setPadding(p, p, p, p);
        sv.addView(root);

        root.addView(txt("اشتراك GuardPay DZ", 24, Color.rgb(23, 32, 42), true));
        boolean expired = GuardianCore.isTrialExpired(this);
        String status = expired
                ? "انتهت التجربة المجانية (10 أيام). التنبيهات متوقفة الآن حتى الاشتراك."
                : "تجربتك المجانية نشطة: متبقٍّ " + GuardianCore.trialDaysLeft(this) + " أيام من 10.";
        TextView st = txt(status, 16, expired ? Color.rgb(192, 57, 43) : Color.rgb(91, 107, 123), false);
        st.setPadding(0, dp(8), 0, dp(20));
        root.addView(st);

        LinearLayout monthly = card();
        monthly.addView(txt("شهري", 18, Color.rgb(23, 32, 42), true));
        monthly.addView(txt("300 دج / شهر", 26, Color.rgb(14, 124, 102), true));
        monthly.addView(txt("كل تنبيهات الحماية: روابط مقلدة، طلبات رموز، نوافذ فوق البنك، تتابع تحكم عن بعد، فحص الجهاز.", 15, Color.rgb(91, 107, 123), false));
        Button bm = planButton("اختر الشهري");
        monthly.addView(bm);
        root.addView(monthly);

        LinearLayout yearly = card();
        yearly.addView(txt("سنوي — الأفضل قيمة", 18, Color.rgb(23, 32, 42), true));
        yearly.addView(txt("2499 دج / سنة", 26, Color.rgb(14, 124, 102), true));
        yearly.addView(txt("وفّر نحو 30% مقارنة بالشهري. نفس كل الميزات.", 15, Color.rgb(91, 107, 123), false));
        Button by = planButton("اختر السنوي");
        yearly.addView(by);
        root.addView(yearly);

        TextView note = txt("الدفع يتم عبر Google Play Billing بعد إنشاء منتجات الاشتراك في الكونسول وتفعيلها — الأزرار معطلة عمداً حتى ذلك الحين حتى لا يُعد بشراء غير موجود. الأسعار المقترحة قابلة للتعديل من المالك قبل الإطلاق العام (تحقق من توفر عملة DZD في حساب المدفوعات).", 13, Color.rgb(91, 107, 123), false);
        note.setPadding(0, dp(16), 0, 0);
        root.addView(note);

        setContentView(sv);
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(Color.WHITE, 16));
        int pad = dp(16);
        c.setPadding(pad, pad, pad, pad);
        c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        return c;
    }

    private Button planButton(String s) {
        Button b = new Button(this);
        b.setText(s + " — قريباً عبر Play");
        b.setTextSize(16);
        b.setAllCaps(false);
        b.setEnabled(false);
        b.setBackground(rounded(Color.rgb(14, 124, 102), 14));
        b.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(12);
        b.setLayoutParams(lp);
        return b;
    }

}
