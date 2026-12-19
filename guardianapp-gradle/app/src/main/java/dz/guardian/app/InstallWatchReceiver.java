package dz.guardian.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class InstallWatchReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null || intent.getData() == null) return;
        boolean added = Intent.ACTION_PACKAGE_ADDED.equals(intent.getAction());
        boolean removed = Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction());
        if (!added && !removed) return;
        String pkg = intent.getData().getSchemeSpecificPart();
        if (removed) {
            // Uninstall, or the remove half of an update. The service keeps per-package
            // verdict caches (install recency, screen capability, a11y declarers), and a
            // reinstall gives the package a new firstInstallTime. Without this the old
            // verdict would survive the reinstall and the app would never be re-checked.
            Log.i("GuardianInstall", "PACKAGE_REMOVED " + pkg);
            GuardianCore.forgetPackageCaches(pkg);
            // An update also fires PACKAGE_REMOVED (with EXTRA_REPLACING) and the package is
            // still there afterwards, so its "this app was on screen" stamp must survive.
            // Only a real uninstall drops the stamps that name this package.
            if (!intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                GuardianCore.forgetPackageStamps(ctx, pkg);
            }
            return;
        }
        // PACKAGE_ADDED fires again for updates (EXTRA_REPLACING). An update is not a
        // new install: re-running the "this app can watch your screen" alert on every
        // Play update would train the user to ignore real alerts. Genuine capability
        // changes after an update are caught by checkCapabilityChangesAlert instead.
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
            // Still not a fresh install, but the package's declarations may have changed
            // with this update (a service added or dropped), so the derived verdicts expire.
            GuardianCore.forgetPackageCaches(pkg);
            return;
        }
        Log.i("GuardianInstall", "PACKAGE_ADDED " + pkg);
        GuardianCore.onPackageInstalled(ctx, pkg);
    }
}
