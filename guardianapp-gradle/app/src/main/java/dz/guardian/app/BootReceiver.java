package dz.guardian.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            GuardianCore.stampBoot(ctx);
            GuardianCore.baselineSmsHolder(ctx);
            HealthJobService.schedule(ctx);
            // Only speak up when something is actually off. Notifying after every boot - the
            // previous behaviour - meant the notification arrived on healthy phones too, and
            // the screen it points at ("check that monitoring is still enabled") had nothing
            // to report. Two Settings reads are cheap enough for a receiver; the full
            // healthLines() scan is not, and it is not needed to answer this question.
            String a11y = null;
            String nls = null;
            try {
                a11y = android.provider.Settings.Secure.getString(
                        ctx.getContentResolver(), "enabled_accessibility_services");
                nls = android.provider.Settings.Secure.getString(
                        ctx.getContentResolver(), "enabled_notification_listeners");
            } catch (Exception ignored) {
            }
            boolean a11yOn = GuardianCore.serviceListed(a11y, ctx.getPackageName());
            boolean nlsOn = GuardianCore.serviceListed(nls, ctx.getPackageName());
            if (GuardianCore.shouldNudgeAfterBoot(a11yOn, nlsOn)) {
                String missing = !a11yOn && !nlsOn ? "مراقبة فتح البنوك وفحص الإشعارات"
                        : (!a11yOn ? "مراقبة فتح البنوك" : "فحص الإشعارات");
                GuardianCore.alert(ctx, "الحارس: " + missing + " متوقفة بعد إعادة التشغيل",
                        "بعض الأجهزة توقف خدمات الحماية بعد الإقلاع. اضغط هذا التنبيه، ثم تبويب «الصلاحيات»، وأعد تفعيل: "
                                + missing + ".");
            }
        }
    }
}
