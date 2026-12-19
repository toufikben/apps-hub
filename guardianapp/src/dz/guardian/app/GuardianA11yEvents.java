package dz.guardian.app;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

public class GuardianA11yEvents extends AccessibilityService {
    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (GuardianCore.RAT_PACKAGES.contains(pkg)) {
            GuardianCore.stampRat(this, pkg, "ratcontrol");
        } else if (GuardianCore.isScreenCapableCached(this, pkg)) {
            GuardianCore.stampRat(this, pkg, "screencap");
        } else if (GuardianCore.isRecentInstallCached(this, pkg)) {
            GuardianCore.stampRat(this, pkg, "recentinstall");
        }
        if (GuardianCore.isVoipPackage(pkg)) {
            GuardianCore.stampVoip(this, pkg);
        }
        if (GuardianCore.isBank(pkg) && e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            long rat = GuardianCore.lastRat(this);
            if (rat > 0 && System.currentTimeMillis() - rat < 5 * 60 * 1000) {
                GuardianCore.alertCooldown(this, "rat", "تنبيه حماية من الحارس",
                        GuardianCore.ratReasonWording(GuardianCore.lastRatReason(this),
                                GuardianCore.displayName(this, GuardianCore.lastRatPkg(this)))
                                + ". إن كنت تتحدث مع «دعم» يطلب منك شيئاً فأغلق المكالمة وافصل الجلسة الآن ولا تشارك أي رمز.",
                        10 * 60 * 1000);
            }
            if (GuardianCore.callActive) {
                GuardianCore.alertCooldown(this, "call", "تنبيه حماية من الحارس",
                        "أنت في مكالمة والتطبيق المالي مفتوح. بريد الجزائر لا يطلب أبداً رمز OTP أو PIN هاتفياً — أغلق المكالمة إن طلب منك أحدهم سرّاً.",
                        10 * 60 * 1000);
            }
            long voipT = GuardianCore.lastVoip(this);
            boolean voipRecent = GuardianCore.withinWindow(voipT, System.currentTimeMillis(), GuardianCore.CTX_WINDOW_MS);
            boolean audioVoip = GuardianCore.isVoipAudioActive(this);
            if (voipRecent || audioVoip) {
                String detail = audioVoip
                        ? "صوت مكالمة إنترنت نشط الآن على الجهاز"
                        : "تطبيق مكالمات إنترنت (" + GuardianCore.displayName(this, GuardianCore.lastVoipPkg(this)) + ") كان مفتوحاً قبل قليل";
                GuardianCore.alertCooldown(this, "voip", "تنبيه حماية من الحارس",
                        detail + " أثناء فتح التطبيق المالي. المحتالون يستعملون مكالمات واتساب/تليغرام للضغط عليك لتنفيذ تحويلة — بريد الجزائر لا يطلب أبداً رمز OTP أو PIN هاتفياً، ولا تنفّذ شيئاً تحت الضغط.",
                        10 * 60 * 1000);
            }
        }
    }

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        GuardianCore.registerClipboardWatch(this, "a11y_events");
    }

    @Override
    public void onDestroy() {
        // Without this the events service never released its clipboard owner, so the
        // listener outlived the service (and, with owner counting, kept a dead owner
        // slot forever after a restart loop).
        GuardianCore.unregisterClipboardWatch(this, "a11y_events");
        super.onDestroy();
    }

    @Override
    public void onInterrupt() {
    }
}
