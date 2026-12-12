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

    private String pick(String ar, String fr) {
        return L.isFr(this) ? fr : ar;
    }

    private TextView txt(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size * GuardianCore.fontScale(this));
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setLineSpacing(0, 1.3f);
        return t;
    }

    private GradientDrawable rounded(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(r));
        g.setColor(color);
        return g;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(L.isFr(this) ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.rgb(246, 247, 249));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        root.setPadding(p, p, p, p);
        sv.addView(root);

        root.addView(txt(pick("اشتراك GuardPay DZ", "Abonnement GuardPay DZ"), 24, Color.rgb(23, 32, 42), true));
        boolean expired = GuardianCore.isTrialExpired(this);
        String status = expired
                ? pick("انتهت التجربة المجانية (10 أيام). التنبيهات متوقفة الآن حتى الاشتراك.",
                        "L'essai gratuit (10 jours) est terminé. Les alertes sont suspendues jusqu'à l'abonnement.")
                : pick("تجربتك المجانية نشطة: متبقٍّ " + GuardianCore.trialDaysLeft(this) + " أيام من 10.",
                        "Votre essai gratuit est actif : plus que " + GuardianCore.trialDaysLeft(this) + " jours sur 10.");
        TextView st = txt(status, 16, expired ? Color.rgb(192, 57, 43) : Color.rgb(91, 107, 123), false);
        st.setPadding(0, dp(8), 0, dp(20));
        root.addView(st);

        LinearLayout monthly = card();
        monthly.addView(txt(pick("شهري", "Mensuel"), 18, Color.rgb(23, 32, 42), true));
        monthly.addView(txt(pick("300 دج / شهر", "300 DA / mois"), 26, Color.rgb(14, 124, 102), true));
        monthly.addView(txt(pick("كل تنبيهات الحماية: روابط مقلدة، طلبات رموز، نوافذ فوق البنك، تتابع تحكم عن بعد، فحص الجهاز.",
                "Toutes les alertes : liens imités, demandes de codes, fenêtres sur la banque, séquence de contrôle à distance, analyse de l'appareil."), 15, Color.rgb(91, 107, 123), false));
        monthly.addView(planButton(pick("اختر الشهري", "Choisir le mensuel")));
        root.addView(monthly);

        LinearLayout yearly = card();
        yearly.addView(txt(pick("سنوي — الأفضل قيمة", "Annuel — meilleur rapport"), 18, Color.rgb(23, 32, 42), true));
        yearly.addView(txt(pick("2499 دج / سنة", "2499 DA / an"), 26, Color.rgb(14, 124, 102), true));
        yearly.addView(txt(pick("وفّر نحو 30% مقارنة بالشهري. نفس كل الميزات.",
                "Économisez environ 30% par rapport au mensuel. Mêmes fonctions."), 15, Color.rgb(91, 107, 123), false));
        yearly.addView(planButton(pick("اختر السنوي", "Choisir l'annuel")));
        root.addView(yearly);

        LinearLayout lifetime = card();
        lifetime.addView(txt(pick("دائم — مرة واحدة", "Permanent — paiement unique"), 18, Color.rgb(23, 32, 42), true));
        lifetime.addView(txt(pick("9900 دج مرة واحدة", "9900 DA une fois"), 26, Color.rgb(14, 124, 102), true));
        lifetime.addView(txt(pick("بلا تجديد شهري: ادفع مرة واحدة واستمتع دائماً. نفس كل الميزات.",
                "Sans renouvellement : payez une fois, profitez pour toujours. Mêmes fonctions."), 15, Color.rgb(91, 107, 123), false));
        lifetime.addView(planButton(pick("اختر الدائم", "Choisir le permanent")));
        root.addView(lifetime);

        TextView note = txt(pick("الدفع يتم عبر Google Play Billing بعد إنشاء منتجات الاشتراك في الكونسول وتفعيلها — الأزرار معطلة عمداً حتى ذلك الحين حتى لا يُعد بشراء غير موجود. الأسعار المقترحة قابلة للتعديل من المالك قبل الإطلاق العام (تحقق من توفر عملة DZD في حساب المدفوعات).",
                "Le paiement passera par Google Play Billing après création des produits d'abonnement dans la Console — les boutons restent désactivés jusque-là pour ne promettre aucun achat inexistant. Prix proposés modifiables par le propriétaire avant le lancement public (vérifier la disponibilité du DZD dans le compte paiements)."), 13, Color.rgb(91, 107, 123), false);
        note.setPadding(0, dp(16), 0, 0);
        root.addView(note);

        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(300).start();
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
        b.setText(s + pick(" — قريباً عبر Play", " — bientôt via Play"));
        b.setTextSize(16 * GuardianCore.fontScale(this));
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
