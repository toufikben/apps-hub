package dz.guardian.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            GuardianCore.stampBoot(ctx);
            HealthJobService.schedule(ctx);
            GuardianCore.alert(ctx, "الحارس: الهاتف أُعيد تشغيله للتو",
                    "افتح لوحة الحارس مرة واحدة للتأكد أن مراقبة فتح البنوك وفحص الإشعارات ما زالتا مفعّلتين — بعض الأجهزة توقفهما بعد الإقلاع، ويفتح الحارس صفحة الصلاحيات لتصحيح ذلك بنقرة.");
        }
    }
}
