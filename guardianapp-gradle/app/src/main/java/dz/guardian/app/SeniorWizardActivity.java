package dz.guardian.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** One-permission-at-a-time activation wizard, large targets for seniors.
 *  Android forbids enabling Accessibility/NotificationListener programmatically;
 *  each step deep-links the exact system screen and re-checks status on return. */
public class SeniorWizardActivity extends Activity {
    private LinearLayout root;
    private int step = 0;
    private static final int STEPS = 6;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float fs() {
        return Math.max(1.2f, GuardianCore.fontScale(this));
    }

    private String pick(String ar, String fr) {
        return L.isFr(this) ? fr : ar;
    }

    private TextView bigText(String s, int sp, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp * fs());
        t.setTextColor(color);
        t.setLineSpacing(0, 1.3f);
        if (bold) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        return t;
    }

    private Button bigButton(String label, int bg, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(19 * fs());
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(14));
        g.setColor(bg);
        b.setBackground(g);
        b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(64));
        lp.topMargin = dp(14);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private TextView statusPill(boolean ok) {
        TextView t = bigText(pick("الحالة الآن: ", "État actuel : ") + (ok
                ? pick("مفعّلة ✓", "activée ✓") : pick("غير مفعّلة بعد", "pas encore activée")),
                17, true, ok ? Color.rgb(10, 95, 78) : Color.rgb(160, 60, 20));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(24));
        g.setColor(ok ? Color.rgb(214, 242, 228) : Color.rgb(250, 231, 214));
        t.setBackground(g);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        t.setLayoutParams(lp);
        return t;
    }

    private boolean listedContains(String part) {
        try {
            String s = Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services");
            // Chromium-style exact match: our package AND that exact service class. The old
            // String.contains(part) also matched a foreign package whose class name merely
            // mentioned ours, so the wizard showed "activated ✓" for a step that was off.
            return GuardianCore.serviceEntryListed(s, getPackageName(), part);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean stepDone(int s) {
        switch (s) {
            case 0: return listedContains("GuardianA11yEvents");
            case 1: return listedContains("GuardianA11yFull");
            case 2: return GuardianCore.isNlsListed(this);
            case 3: return Build.VERSION.SDK_INT < 33
                    || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
            case 4: return GuardianCore.isIgnoringBattery(this);
            case 5: return checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
            default: return false;
        }
    }

    private void openBatteryDirect() {
        try {
            startActivity(GuardianCore.batteryExemptionIntent(this));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
            }
        }
    }

    private void showStep() {
        root.removeAllViews();
        root.setAlpha(0f);
        root.setTranslationY(dp(12));
        root.animate().alpha(1f).translationY(0f).setDuration(220).start();
        if (step >= STEPS) {
            root.addView(bigText(pick("انتهى الدليل", "Guide terminé"), 26, true, Color.rgb(10, 95, 78)));
            TextView intro = bigText(pick("هذه حالة كل خطوة الآن. ما لم يتم يمكنك إعادته من صفحة الصلاحيات في أي وقت.",
                    "Voici l'état de chaque étape. Ce qui manque peut être refait depuis la page des permissions."), 17, false, Color.rgb(23, 32, 42));
            intro.setPadding(0, dp(10), 0, 0);
            root.addView(intro);
            String[] names = {
                    pick("مراقبة فتح البنوك", "Surveillance des banques"),
                    pick("كشف النافذة فوق البنك", "Fenêtres superposées"),
                    pick("فحص الروابط والرسائل", "Liens et messages"),
                    pick("عرض التنبيهات", "Affichage des alertes"),
                    pick("العمل في الخلفية", "Arrière-plan (batterie)"),
                    pick("حالة المكالمة (اختياري)", "État de l'appel (optionnel)")};
            for (int i = 0; i < STEPS; i++) {
                root.addView(statusLine(names[i], stepDone(i)));
            }
            root.addView(bigButton(pick("تم، إغلاق", "Terminé, fermer"), Color.rgb(10, 95, 78), v -> finish()));
            return;
        }
        TextView prog = bigText(pick("خطوة ", "Étape ") + (step + 1) + pick(" من ", " sur ") + STEPS,
                15, true, Color.rgb(110, 120, 130));
        root.addView(prog);
        String title, why, doText, actionLabel;
        View.OnClickListener action;
        switch (step) {
            case 0:
                title = pick("مراقبة فتح البنوك", "Surveillance des banques");
                why = pick("يعرف الحارس متى تفتح BaridiMob لينبّهك فقط عند وجود خطر.", "Le Gardien sait quand vous ouvrez BaridiMob pour vous alerter seulement en cas de risque.");
                doText = pick("اضغط الزر الكبير. في قائمة النظام ابحث عن «مراقبة فتح البنوك» ثم فعّل الزر بجانبها. إن ظهر تحذير اضغط «السماح».",
                        "Appuyez sur le grand bouton. Dans la liste du système, trouvez « Surveillance des banques » et activez son interrupteur. Si un avertissement apparaît, appuyez sur « Autoriser ».");
                actionLabel = pick("فتح الإعدادات", "Ouvrir les réglages");
                action = v -> GuardianCore.showA11yDisclosure(this, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
                break;
            case 1:
                title = pick("كشف النافذة فوق البنك", "Fenêtres superposées");
                why = pick("يكشف أي نافذة غريبة تظهر فوق تطبيق البنك.", "Détecte toute fenêtre étrangère au-dessus de la banque.");
                doText = pick("من نفس القائمة فعّل خدمة «كشف النوافذ المتراكبة».",
                        "Dans la même liste, activez le service de superposition.");
                actionLabel = pick("فتح الإعدادات", "Ouvrir les réglages");
                action = v -> GuardianCore.showA11yDisclosure(this, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
                break;
            case 2:
                title = pick("فحص الروابط والرسائل", "Liens et messages");
                why = pick("يكشف الروابط المقلدة والرسائل التي تطلب رمز التحقق.", "Détecte les liens imités et les demandes de codes.");
                doText = pick("في القائمة فعّل «فحص روابط الإشعارات» واسمح بالوصول.", "Activez « Analyse des notifications » et autorisez l'accès.");
                actionLabel = pick("فتح الإعدادات", "Ouvrir les réglages");
                action = v -> GuardianCore.showNotifDisclosure(this, () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)), null);
                break;
            case 3:
                title = pick("عرض التنبيهات", "Affichage des alertes");
                why = pick("بدونها لا تصلك تنبيهات الحماية على الشاشة.", "Sans elle, les alertes de protection n'arrivent pas.");
                doText = pick("اضغط الزر ثم «السماح» في حوار النظام.", "Appuyez sur le bouton puis sur « Autoriser ».");
                actionLabel = Build.VERSION.SDK_INT >= 33 ? pick("طلب إذن التنبيهات", "Demander la permission")
                        : pick("مدمج في النظام", "Intégré au système");
                action = v -> { if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7); };
                break;
            case 4:
                title = pick("العمل في الخلفية", "Arrière-plan (batterie)");
                why = pick("بعض الهواتف تقتل الحارس في الخلفية فلا تصلك التنبيهات.", "Certains téléphones tuent le Gardien en arrière-plan.");
                doText = GuardianCore.isColorOsLike()
                        ? pick("اضغط الزر. في صفحة التطبيق اضغط «البطارية» ثم اختر «عدم التقييد».",
                                "Appuyez sur le bouton. Sur la page de l'application, ouvrez « Batterie » puis choisissez « Sans restriction ».")
                        : pick("اضغط الزر ووافق على استثناء التطبيق من تقييد البطارية.", "Appuyez sur le bouton et acceptez l'exception de batterie.");
                actionLabel = pick("استثناء من البطارية", "Exclure de la batterie");
                action = v -> openBatteryDirect();
                break;
            default:
                title = pick("حالة المكالمة (اختياري)", "État de l'appel (optionnel)");
                why = pick("ينبّهك عند اجتماع مكالمة جارية مع فتح البنك — نمط الاحتيال الهاتفي.", "Vous alerte quand un appel et la banque se superposent — fraude téléphonique.");
                doText = pick("اضغط الزر ثم «السماح». يمكنك التخطي وتبقى بقية الحماية تعمل.", "Appuyez sur le bouton puis « Autoriser ». Vous pouvez passer : le reste fonctionne.");
                actionLabel = pick("طلب إذن الهاتف", "Demander la permission téléphone");
                action = v -> requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 8);
                break;
        }
        TextView t = bigText(title, 26, true, Color.rgb(10, 95, 78));
        // Locale-independent page marker on a leaf view, so the CI gate can prove the
        // wizard itself is on screen without breaking TalkBack's reading of the page.
        t.setContentDescription("GuardPayWizard");
        t.setPadding(0, dp(10), 0, 0);
        root.addView(t);
        TextView w = bigText(why, 18, false, Color.rgb(23, 32, 42));
        w.setPadding(0, dp(8), 0, 0);
        root.addView(w);
        TextView d = bigText(doText, 18, false, Color.rgb(23, 32, 42));
        d.setPadding(0, dp(12), 0, 0);
        root.addView(d);
        root.addView(statusPill(stepDone(step)));
        root.addView(bigButton(actionLabel, Color.rgb(47, 127, 193), action));
        root.addView(bigButton(step == STEPS - 1
                        ? pick("عرض الحالة النهائية ←", "Voir l'état final →")
                        : pick("التالي ←", "Suivant →"),
                Color.rgb(10, 95, 78), v -> { step++; showStep(); }));
        TextView skip = bigText(pick("رجوع", "Retour"), 16, true, Color.rgb(110, 120, 130));
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(0, dp(16), 0, 0);
        if (step > 0) {
            skip.setOnClickListener(v -> { step--; showStep(); });
            root.addView(skip);
        }
    }

    private TextView statusLine(String name, boolean ok) {
        TextView t = bigText(name + " — " + (ok ? pick("مفعّلة ✓", "activée ✓") : pick("غير مفعّلة", "non activée")),
                18, true, ok ? Color.rgb(10, 95, 78) : Color.rgb(160, 60, 20));
        t.setPadding(0, dp(10), 0, 0);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Rotating the phone destroyed the activity and rebuilt it at step 1, so a senior
        // halfway through a 6-step guide was thrown back to the start of it. Nothing in the
        // guide is destructive, but the step is real progress and it is kept.
        if (savedInstanceState != null) {
            step = savedInstanceState.getInt("wizard_step", 0);
            if (step < 0) step = 0;
            if (step > STEPS) step = STEPS;
        }
        getWindow().getDecorView().setLayoutDirection(L.isFr(this) ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.rgb(246, 247, 249));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        // Marker goes on a real TextView after the step is built (see showStep): a
        // content description on this container would both hide the whole page from
        // TalkBack and fail the uiautomator page gate.
        int p = dp(22);
        root.setPadding(p, p, p, p);
        sv.addView(root);
        setContentView(sv);
        showStep();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("wizard_step", step);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (root != null) showStep();
    }

    // A runtime-permission dialog never pauses this activity, so onResume cannot refresh the
    // pill after the user grants or refuses. Without this the wizard kept showing "not
    // activated yet" for a permission that had just been granted - in a security app that
    // reads as "the step failed", and the user taps again or gives up.
    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (root != null) showStep();
    }
}
