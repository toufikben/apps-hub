package dz.guardian.app;

import android.app.Notification;
import android.os.Bundle;
import android.util.Log;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NotifGuardService extends NotificationListenerService {
    private static final Pattern URL_RE = Pattern.compile("https?://[^\\s]+", Pattern.CASE_INSENSITIVE);

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.equals(getPackageName())) return;
        String text = extract(sbn.getNotification());
        if (text == null || text.isEmpty()) return;
        String low = text.toLowerCase(Locale.ROOT);
        boolean secretAsk = GuardianCore.isSecretAsk(low);
        Matcher m = URL_RE.matcher(text);
        String url = m.find() ? m.group() : "";
        String host = hostOf(url);
        boolean imitation = !url.isEmpty() && (host.isEmpty() || GuardianCore.isImitationHost(host));
        Log.i("GuardianNls", pkg + " secret=" + secretAsk + " imit=" + imitation);
        if (secretAsk && imitation) {
            GuardianCore.alertCooldown(this, "secretlink_" + host, "تنبيه: رسالة سرّ ورابط مشبوه",
                    "هذه الرسالة تطلب مشاركة رمز تحقق أو رقم سري وتحتوي رابطاً (" + host + ") لا يطابق النطاقات الرسمية. لا تشارك أي رمز ولا تنقر الرابط — بريد الجزائر لا يطلب السرّ أبداً في رسالة.",
                    10 * 60 * 1000);
        } else if (secretAsk) {
            GuardianCore.alertCooldown(this, "secretpat", "تنبيه: رسالة تطلب سرّاً",
                    "هذه الرسالة تطلب مشاركة رمز تحقق أو رقم سري. بريد الجزائر لا يطلب مشاركتهما أبداً في رسالة. لا تردّ ولا تنقر أي رابط فيها.",
                    10 * 60 * 1000);
        } else if (imitation) {
            GuardianCore.alertCooldown(this, "phishdom_" + host, "تنبيه: رابط يقلّد نطاقاً رسمياً",
                    "الرابط في هذه الرسالة (" + host + ") لا يطابق النطاقات الرسمية المعلنة (poste.dz). لا تفتحه، وافتح BaridiMob/ECCP الرسميين مباشرة فقط.",
                    10 * 60 * 1000);
        }
    }

    private String extract(Notification n) {
        try {
            Bundle ex = n.extras;
            if (ex == null) return "";
            CharSequence b = ex.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (b == null) b = ex.getCharSequence(Notification.EXTRA_TEXT);
            if (b == null || b.toString().isEmpty()) {
                android.os.Parcelable[] msgs = ex.getParcelableArray(Notification.EXTRA_MESSAGES);
                if (msgs != null && msgs.length > 0) {
                    StringBuilder sb = new StringBuilder();
                    for (android.os.Parcelable p : msgs) {
                        if (p instanceof Bundle) {
                            CharSequence t = ((Bundle) p).getCharSequence("text");
                            if (t != null) sb.append(t).append("\n");
                        }
                    }
                    if (sb.length() > 0) b = sb.toString();
                }
            }
            if (b == null) b = ex.getCharSequence(Notification.EXTRA_TITLE);
            return b == null ? "" : b.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private String hostOf(String url) {
        try {
            java.net.URI u = new java.net.URI(url);
            String h = u.getHost();
            return h == null ? "" : h.toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            return "";
        }
    }
}
