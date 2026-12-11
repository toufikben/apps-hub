package dz.guardian.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

public class MainActivity extends Activity {
    private TextView statusView;
    private TextView bodyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("الحارس — نسخة MVP تجريبية\nتنبيه وتوجيه فقط: لا يمنع أي تحويلة ولا يقرأ PIN/OTP\n");
        title.setTextSize(17);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setTextSize(13);
        root.addView(statusView);

        root.addView(btn("طلب إذن عرض التنبيهات", v -> {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }));
        root.addView(btn("طلب إذن حالة المكالمة (اختياري)", v -> {
            if (Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 8);
        }));
        root.addView(btn("فتح إعدادات Accessibility", v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        root.addView(btn("فتح إعدادات Notification Listener", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        root.addView(btn("فحص توقيع البنكين وأخطار الجهاز", v -> showAudit()));
        root.addView(btn("محاكاة: فتح الضحية الاصطناعية العادية", v -> startVictim("normal")));
        root.addView(btn("محاكاة: ضحية بشاشة حساسة", v -> startVictim("sensitive")));
        root.addView(btn("محاكاة: نافذة متراكبة فوق الضحية", v -> startVictim("overlay")));
        root.addView(btn("محاكاة: إشعار تصيّد تجريبي من المجس", v -> {
            GuardianCore.alert(this, "محاكاة", "شارك رمز التحقق الذي وصلك الآن لنكمل تفعيل حسابك — هذا إشعار محاكاة من الحارس نفسه لاختبار العرض فقط.");
        }));
        root.addView(btn("تحديث حالة الخدمات", v -> refreshStatus()));

        bodyView = new TextView(this);
        bodyView.setTextSize(12);
        ScrollView sv = new ScrollView(this);
        sv.addView(bodyView);
        root.addView(sv);

        setContentView(root);
        HealthJobService.schedule(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private Button btn(String s, android.view.View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setOnClickListener(l);
        return b;
    }

    private void startVictim(String variant) {
        Intent i = new Intent(this, VictimActivity.class);
        i.putExtra("variant", variant);
        startActivity(i);
    }

    private void refreshStatus() {
        StringBuilder sb = new StringBuilder("حالة الميزات الآن:\n");
        for (String l : GuardianCore.healthLines(this)) sb.append("• ").append(l).append("\n");
        statusView.setText(sb.toString());
    }

    private void showAudit() {
        List<String> lines = GuardianCore.auditPackages(this);
        StringBuilder sb = new StringBuilder();
        for (String l : lines) sb.append(l).append("\n");
        bodyView.setText(sb.toString());
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        refreshStatus();
    }

    @Override
    public void onPause() {
        super.onPause();
        refreshStatus();
    }

    @SuppressWarnings("unused")
    private boolean hasNotifPerm() {
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }
}
