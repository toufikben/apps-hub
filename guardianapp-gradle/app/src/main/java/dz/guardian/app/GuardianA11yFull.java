package dz.guardian.app;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GuardianA11yFull extends AccessibilityService {
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private volatile long lastBankSeenMs = 0;
    private volatile String lastBankPkg = null;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        int type = e.getEventType();
        boolean bank = GuardianCore.isBank(pkg);
        if (GuardianCore.RAT_PACKAGES.contains(pkg)) {
            GuardianCore.stampRat(this);
        }
        if (bank) {
            lastBankSeenMs = System.currentTimeMillis();
            lastBankPkg = pkg;
        } else if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED
                && lastBankPkg != null
                && System.currentTimeMillis() - lastBankSeenMs < 60 * 1000) {
            // Overlay appeared AFTER the bank was already open: re-check windows now.
            final String bp = lastBankPkg;
            exec.execute(() -> checkOverlay(bp));
            return;
        }
        if (!bank) return;
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            long rat = GuardianCore.lastRat(this);
            if (rat > 0 && System.currentTimeMillis() - rat < 5 * 60 * 1000) {
                GuardianCore.alertCooldown(this, "rat2", "تنبيه سياقي من الحارس",
                        "تطبيق تحكم عن بعد كان في المقدمة قبل فتح التطبيق المالي مباشرة. أغلق المكالمة وافصل الجلسة ولا تشارك أي رمز.",
                        10 * 60 * 1000);
            }
            if (GuardianCore.callActive) {
                GuardianCore.alertCooldown(this, "call2", "تنبيه سياقي من الحارس",
                        "أنت في مكالمة والتطبيق المالي مفتوح. بريد الجزائر لا يطلب أبداً رمز OTP أو PIN هاتفياً.",
                        10 * 60 * 1000);
            }
            // Enumeration ALWAYS off the callback thread (measured: ~5s stalls on secure bank windows).
            exec.execute(() -> checkOverlay(pkg));
        }
    }

    private void checkOverlay(String bankPkg) {
        try {
            List<AccessibilityWindowInfo> wins = getWindows();
            if (wins == null) return;
            for (AccessibilityWindowInfo wi : wins) {
                String rootPkg = null;
                try {
                    if (wi.getRoot() != null && wi.getRoot().getPackageName() != null) {
                        rootPkg = wi.getRoot().getPackageName().toString();
                    }
                } catch (Exception ignored) {
                }
                if (rootPkg == null) continue;
                if (rootPkg.equals(bankPkg)) continue;
                if (rootPkg.equals(getPackageName())) continue;
                if (rootPkg.startsWith("com.android.systemui")) continue;
                if ((wi.getType() == AccessibilityWindowInfo.TYPE_APPLICATION
                        || wi.getType() == AccessibilityWindowInfo.TYPE_SYSTEM)
                        && wi.getLayer() > 0) {
                    Rect r = new Rect();
                    wi.getBoundsInScreen(r);
                    GuardianCore.alertCooldown(this, "overlay_" + rootPkg, "تنبيه: نافذة غريبة فوق البنك",
                            "تطبيق " + rootPkg + " يعرض نافذة فوق التطبيق المالي. النوافذ المتراكبة فوق البنوك وسيلة احتيال شائعة — لا تدخل أي بيانات، أغلق البنك وراجع إعدادات «الظهور فوق التطبيقات» لذلك التطبيق.",
                            10 * 60 * 1000);
                }
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        try {
            if (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    && android.os.Build.VERSION.SDK_INT >= 31) {
                TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
                tm.registerTelephonyCallback(exec, new CallCb());
            }
        } catch (Exception ignored) {
        }
    }

    private static class CallCb extends TelephonyCallback implements TelephonyCallback.CallStateListener {
        @Override
        public void onCallStateChanged(int state) {
            GuardianCore.callActive = state != TelephonyManager.CALL_STATE_IDLE;
        }
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        exec.shutdown();
        super.onDestroy();
    }
}
