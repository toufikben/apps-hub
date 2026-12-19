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
// scrollable screen shown right BEFORE its own permission request (accessibility or
// notification listener — one capability per screen, never bundled). Two explicit
// choices; Back = refusal and never counts as consent (the persisted consent flag
// stays unset). Language: the in-app choice (ar/fr) when set, otherwise the device
// language with English support — so a reviewer on an English device reads the
// disclosure in English without changing app settings.
public class DisclosureActivity extends Activity {
    // Which dedicated disclosure to show: GuardianCore.DISCLOSURE_A11Y (default) or
    // GuardianCore.DISCLOSURE_NOTIF. Play requires the AccessibilityService disclosure
    // to be separate from any other sensitive-data disclosure, so each capability gets
    // its own screen, its own copy and its own persisted consent flag.
    public static final String EXTRA_KIND = "disclosure_kind";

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

    private String kind() {
        String k = getIntent() != null ? getIntent().getStringExtra(EXTRA_KIND) : null;
        return GuardianCore.DISCLOSURE_NOTIF.equals(k) ? GuardianCore.DISCLOSURE_NOTIF : GuardianCore.DISCLOSURE_A11Y;
    }

    private String lang() {
        String pref = getSharedPreferences("guardian", MODE_PRIVATE).getString("lang", null);
        return GuardianCore.disclosureLang(pref, Locale.getDefault().getLanguage());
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
        String[] tx = GuardianCore.disclosureTexts(kind(), lang());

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
        for (int i = 5; i <= 8; i++) {
            if (tx[i] != null && !tx[i].isEmpty()) content.addView(body(tx[i], base));
        }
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
        getSharedPreferences("guardian", MODE_PRIVATE).edit()
                .putBoolean(GuardianCore.disclosurePrefKey(kind()), true).apply();
        Runnable cb = GuardianCore.pendingDisclosureAccept;
        GuardianCore.clearPendingDisclosure();
        try { if (cb != null) cb.run(); } catch (Exception ignored) { }
        finish();
    }

    private void declineFlow() {
        synchronized (this) {
            if (handled) return;
            handled = true;
        }
        try {
            Toast.makeText(this, GuardianCore.disclosureTexts(kind(), lang())[13], Toast.LENGTH_LONG).show();
        } catch (Exception ignored) { }
        Runnable cb = GuardianCore.pendingDisclosureDecline;
        GuardianCore.clearPendingDisclosure();
        try { if (cb != null) cb.run(); } catch (Exception ignored) { }
        finish();
    }

    @Override
    protected void onDestroy() {
        // Leaving the screen any other way (the system reclaimed it, the task was
        // swiped away) must not leave the process thinking a disclosure is still on
        // screen: that flag is what stops a second one from ever being shown. An
        // unanswered request has no continuation to run any more, so it is dropped.
        //
        // A rotation is not leaving the screen. This activity has no configChanges
        // attribute, so turning the phone destroys it and builds a fresh instance with
        // handled=false; clearing here would have thrown the pending continuation away
        // and "أوافق" would then open nothing at all. Keep it across a configuration
        // change, drop it only when the screen is really gone.
        if (!handled && !isChangingConfigurations()) GuardianCore.clearPendingDisclosure();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // Navigation away is refusal, never consent (Play User Data policy).
        declineFlow();
    }
}
