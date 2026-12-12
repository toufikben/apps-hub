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
        String pkg = intent.getData().getSchemeSpecificPart();
        Log.i("GuardianInstall", "PACKAGE_ADDED " + pkg);
        GuardianCore.onPackageInstalled(ctx, pkg);
    }
}
