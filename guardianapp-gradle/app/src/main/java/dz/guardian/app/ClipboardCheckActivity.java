package dz.guardian.app;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

public class ClipboardCheckActivity extends Activity {

    static String resultText(String kind, boolean fr) {
        if (kind == null) {
            return fr ? "Presse-papiers : aucun schéma dangereux détecté"
                    : "الحافظة الحالية: لا نمط خطير ظاهر";
        }
        return fr ? "Alerte : schéma sensible dans le presse-papiers"
                : "تنبيه: نمط حساس في الحافظة الحالية — راجع التنبيه";
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String kind = GuardianCore.checkClipboardNow(this);
        Toast.makeText(this, resultText(kind, L.isFr(this)), Toast.LENGTH_LONG).show();
        finish();
    }
}
