package dz.guardian.app;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;

public class OverlayService extends Service {
    private WindowManager wm;
    private TextView view;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            view = new TextView(this);
            view.setText("OVERLAY-TEST");
            view.setBackgroundColor(Color.RED);
            view.setTextColor(Color.WHITE);
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, 120, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP;
            wm.addView(view, lp);
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try { if (view != null && view.isAttachedToWindow()) wm.removeView(view); } catch (Exception ignored) {}
                stopSelf();
            }, 15000);
        } catch (Exception ignored) {
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        try { if (view != null && view.isAttachedToWindow()) wm.removeView(view); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
