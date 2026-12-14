package dz.guardian.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import java.util.List;

public class HealthJobService extends JobService {
    public static void schedule(Context ctx) {
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(JOB_SCHEDULER_SERVICE);
            JobInfo job = new JobInfo.Builder(77, new ComponentName(ctx, HealthJobService.class))
                    .setPeriodic(15 * 60 * 1000)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) {
        }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        try {
            GuardianCore.checkBankSignaturesAlert(this);
            GuardianCore.checkInstalledRisksAlert(this);
            GuardianCore.checkCapabilityChangesAlert(this);
            List<String> lines = GuardianCore.healthLines(this);
            StringBuilder bad = new StringBuilder();
            for (String l : lines) {
                if (l.contains("غير مفعّلة") || l.contains("غير ممنوح") || l.contains("غير مستثنى") || l.contains("معطلة")) {
                    bad.append(l).append("\n");
                }
            }
            if (bad.length() > 0) {
                GuardianCore.alertCooldown(this, "health", "الحارس: ميزة متوقفة تحتاج انتباهك",
                        bad.toString().trim() + "\nافتح لوحة الحارس لمعالجة السبب. التنبيهات بهذه الميزات لن تصلك حتى تُفعَّل.",
                        6 * 60 * 60 * 1000);
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
