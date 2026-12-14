package dz.guardian.app;

import android.app.PendingIntent;
import android.content.Intent;
import android.service.quicksettings.TileService;

public class ClipboardTileService extends TileService {

    @Override
    public void onClick() {
        super.onClick();
        Intent i = new Intent(this, ClipboardCheckActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            PendingIntent pi = PendingIntent.getActivity(this, 7, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            startActivityAndCollapse(pi);
        } else {
            startActivityAndCollapse(i);
        }
    }
}
