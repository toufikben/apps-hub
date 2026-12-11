package dz.guardian.app;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

public class GuardianA11yEvents extends AccessibilityService {
    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (GuardianCore.RAT_PACKAGES.contains(pkg)) {
            GuardianCore.stampRat(this);
        }
        if (GuardianCore.isBank(pkg) && e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            long rat = GuardianCore.lastRat(this);
            if (rat > 0 && System.currentTimeMillis() - rat < 5 * 60 * 1000) {
                GuardianCore.alertCooldown(this, "rat", "تنبيه سياقي من الحارس",
                        "تطبيق تحكم عن بعد كان في المقدمة قبل فتح التطبيق المالي مباشرة. إن كنت تتحدث مع «دعم» يطلب منك شيئاً فأغلق المكالمة وافصل الجلسة الآن ولا تشارك أي رمز.",
                        10 * 60 * 1000);
            }
            if (GuardianCore.callActive) {
                GuardianCore.alertCooldown(this, "call", "تنبيه سياقي من الحارس",
                        "أنت في مكالمة والتطبيق المالي مفتوح. بريد الجزائر لا يطلب أبداً رمز OTP أو PIN هاتفياً — أغلق المكالمة إن طلب منك أحدهم سرّاً.",
                        10 * 60 * 1000);
            }
        }
    }

    @Override
    public void onInterrupt() {
    }
}
