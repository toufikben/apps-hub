package dz.guardian.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class InstallWatchReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null || intent.getData() == null) return;
        if (!Intent.ACTION_PACKAGE_ADDED.equals(intent.getAction())) return;
        // PACKAGE_ADDED fires again for updates (EXTRA_REPLACING). An update is not a
        // new install: re-running the "this app can watch your screen" alert on every
        // Play update would train the user to ignore real alerts. Genuine capability
        // changes after an update are caught by checkCapabilityChangesAlert instead.
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return;
        String pkg = intent.getData().getSchemeSpecificPart();
        Log.i("GuardianInstall", "PACKAGE_ADDED " + pkg);
        GuardianCore.onPackageInstalled(ctx, pkg);
    }
}
