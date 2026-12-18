package dz.guardian.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.List;

public class HealthJobService extends JobService {

    public static final int JOB_ID = 77;

    public static void schedule(Context ctx) {
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            // schedule() with an existing job id REPLACES it and restarts the period, and
            // schedule() is called on every app open (MainActivity) and on boot. Someone who
            // opened the app twice within 15 minutes therefore kept pushing the first health
            // check back forever and never saw a "a protection is off" warning. Only enqueue
            // when this job is not already scheduled.
            if (js.getPendingJob(JOB_ID) != null) return;
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(ctx, HealthJobService.class))
                    .setPeriodic(15 * 60 * 1000)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) {
        }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        // The checks walk every installed package and compare bank icons, which takes far
        // longer than a job is allowed to block the service main thread. Returning false
        // after running them inline risked the job being killed mid-run (and, when it ran
        // while the app was open, a UI stall). Hand the work to a worker thread, keep the
        // job alive, and report completion.
        new Thread(() -> {
            try {
                runChecks();
            } catch (Exception ignored) {
            } finally {
                new Handler(Looper.getMainLooper()).post(() -> jobFinished(params, false));
            }
        }, "guardian-health").start();
        return true;
    }

    private void runChecks() {
        GuardianCore.checkBankSignaturesAlert(this);
        GuardianCore.checkInstalledRisksAlert(this);
        GuardianCore.checkCapabilityChangesAlert(this);
        List<String> lines = GuardianCore.healthLines(this);
        StringBuilder bad = new StringBuilder();
        for (String l : lines) {
            if (l == null) continue;
            if (l.contains("غير مفعّلة") || l.contains("غير ممنوح") || l.contains("غير مستثنى") || l.contains("معطلة")) {
                bad.append(l).append("\n");
            }
        }
        if (bad.length() > 0) {
            GuardianCore.alertCooldown(this, "health", "الحارس: ميزة متوقفة تحتاج انتباهك",
                    bad.toString().trim() + "\nافتح لوحة الحارس لمعالجة السبب. التنبيهات بهذه الميزات لن تصلك حتى تُفعَّل.",
                    6 * 60 * 60 * 1000);
        }
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
