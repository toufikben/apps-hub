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
    private static volatile long lastBankSeenMs = 0;
    private static volatile String lastBankPkg = null;
    private static volatile int lastSimState = -1;
    private static android.content.Context appCtx = null;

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
            String imePkg = GuardianCore.currentImePackage(this);
            if (!GuardianCore.isKnownImePackage(this, imePkg)) {
                GuardianCore.alertCooldown(this, "ime_unknown", "تنبيه: لوحة مفاتيح غير معروفة",
                        "لوحة المفاتيح الافتراضية الحالية (" + imePkg + ") ليست من اللوحات المعروفة. لوحة خبيثة قد تسجّل ما تكتبه — غيّرها من إعدادات النظام إلى لوحة معروفة قبل إدخال أي سرّ.",
                        10 * 60 * 1000);
            }
            try {
                String holder = android.provider.Telephony.Sms.getDefaultSmsPackage(this);
                android.content.SharedPreferences sp2 = getSharedPreferences("guardian", MODE_PRIVATE);
                String prevHolder = sp2.getString("sms_holder_pkg", null);
                if (prevHolder == null && holder != null) {
                    sp2.edit().putString("sms_holder_pkg", holder).apply();
                } else if (prevHolder != null && holder != null && !prevHolder.equals(holder)
                        && !GuardianCore.isKnownSmsHolder(holder)) {
                    sp2.edit().putString("sms_holder_pkg", holder).apply();
                    GuardianCore.alertCooldown(this, "smsholder", "تنبيه: تغيّر تطبيق الرسائل الافتراضي",
                            "تغيّر تطبيق الرسائل الافتراضي إلى (" + holder + ") أثناء فتح البنك. إن لم تفعل ذلك بنفسك فهذا خطر — راجع إعدادات التطبيقات الافتراضية فوراً.",
                            10 * 60 * 1000);
                }
            } catch (Exception ignored) {
            }
            try {
                android.app.admin.DevicePolicyManager dpm2 = (android.app.admin.DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
                java.util.List<android.content.ComponentName> admins2 = dpm2.getActiveAdmins();
                if (admins2 != null) {
                    for (android.content.ComponentName cn : admins2) {
                        String apkg = cn.getPackageName();
                        if (!apkg.equals(getPackageName()) && !GuardianCore.isKnownAdminPackage(apkg)) {
                            GuardianCore.alertCooldown(this, "admin_" + apkg, "تنبيه: تطبيق بصلاحية مسؤول جهاز غريب",
                                    "التطبيق " + apkg + " يملك صلاحية مسؤول الجهاز أثناء فتح البنك. راجعه في إعدادات الأمان — تطبيقات المسؤول قد تمنع إزالتها وتتجسس.",
                                    10 * 60 * 1000);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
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
            if (GuardianCore.isVpnActive(this)) {
                GuardianCore.alertCooldown(this, "vpn_bank", "تنبيه سياقي من الحارس",
                        "شبكة VPN مفعّلة أثناء فتح التطبيق المالي. إن لم تكن أنت من فعّلها فقد تمرّ عملياتك عبر خادم غريب — عطّل VPN أو بدّل إلى بيانات الهاتف قبل أي تحويلة.",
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
            boolean sawAutofill = false;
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
                if (GuardianCore.isAutofillWindowPackage(rootPkg)) { sawAutofill = true; continue; }
                String imePkgNow = GuardianCore.currentImePackage(this);
                if (imePkgNow != null && imePkgNow.equals(rootPkg)) continue;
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
            if (sawAutofill) {
                long ratT = GuardianCore.lastRat(this);
                boolean riskyCtx = GuardianCore.callActive
                        || (ratT > 0 && System.currentTimeMillis() - ratT < 5 * 60 * 1000);
                if (riskyCtx) {
                    GuardianCore.alertCooldown(this, "autofill_ctx", "تنبيه: لا تملأ الحقول الآن",
                            "تظهر بطاقة ملء تلقائي من النظام لكن سياقك الحالي خطير (مكالمة أو تطبيق تحكم عن بعد قريب). لا تدخل كلمة سر ولا رمز OTP الآن — أغلق المكالمة/الجلسة أولاً.",
                            10 * 60 * 1000);
                }
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        appCtx = getApplicationContext();
        try {
            if (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    && android.os.Build.VERSION.SDK_INT >= 31) {
                TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
                tm.registerTelephonyCallback(exec, new CallCb());
            }
        } catch (Exception ignored) {
        }
    }

    private static class CallCb extends TelephonyCallback implements TelephonyCallback.CallStateListener, TelephonyCallback.ActiveDataSubscriptionIdListener {
        @Override
        public void onCallStateChanged(int state) {
            GuardianCore.callActive = state != TelephonyManager.CALL_STATE_IDLE;
        }

        @Override
        public void onActiveDataSubscriptionIdChanged(int subId) {
            onSimChanged(subId);
        }
    }

    static void onSimChanged(int state) {
        int prev = lastSimState;
        lastSimState = state;
        if (prev != -1 && prev != state && state != TelephonyManager.SIM_STATE_UNKNOWN
                && lastBankPkg != null && System.currentTimeMillis() - lastBankSeenMs < 5 * 60 * 1000) {
            if (appCtx != null) GuardianCore.alertCooldown(appCtx, "simchange", "تنبيه: تغيّرت حالة الشريحة",
                    "تغيّرت حالة شريحة الهاتف أثناء فتح التطبيق المالي. إن لم تبدّل أنت الشريحة مؤخراً، تحقق فوراً من مشغّلك وحسابك — تبديل الشريحة الاحتيالي يستولي على رسائل التحقق.",
                    10 * 60 * 1000);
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
