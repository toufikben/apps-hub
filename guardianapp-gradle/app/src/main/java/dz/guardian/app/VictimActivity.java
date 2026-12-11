package dz.guardian.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

public class VictimActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String variant = getIntent().getStringExtra("variant");
        if (variant == null) variant = "normal";
        Window w = getWindow();
        try {
            if ("secure".equals(variant)) {
                w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            } else if ("sensitive".equals(variant) && Build.VERSION.SDK_INT >= 30) {
                w.getDecorView().setAccessibilityDataSensitive(1);
            } else if ("filter".equals(variant)) {
                w.getDecorView().setFilterTouchesWhenObscured(true);
            }
        } catch (Exception ignored) {
        }
        TextView tv = new TextView(this);
        tv.setText("VICTIM variant=" + variant + "\nSynthetic test screen (not a bank)");
        tv.setTextSize(20);
        setContentView(tv);
        if ("overlay".equals(variant)) {
            startService(new Intent(this, OverlayService.class));
        }
    }
}
