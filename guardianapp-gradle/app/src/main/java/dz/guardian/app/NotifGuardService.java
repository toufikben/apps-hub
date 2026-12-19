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
        // The title is a first-class part of what the person reads, not a decoration. Only
        // the body used to be scanned, so a lure split across the two fields - the link or
        // the request in the title, ordinary text below it - was never judged at all. Read
        // them as the one message the user actually sees.
        String titleText = titleOf(sbn.getNotification());
        String body = extract(sbn.getNotification());
        String text = (titleText + " " + body).trim();
        if (text.isEmpty()) return;
        String low = text.toLowerCase(Locale.ROOT);
        boolean secretAsk = GuardianCore.isSecretAsk(low);
        // A message can carry several links: a benign one first and the bank-looking one
        // after it. Scanning only the first URL (or only the first few characters) let an
        // attacker prepend "https://example.com" and slip the imitation past the check.
        String url = "";
        String host = "";
        boolean imitation = false;
        Matcher m = URL_RE.matcher(text);
        // A shortener, a bare IP or a punycode host hides where the link goes, but hiding is
        // not impersonation: a bit.ly link to a shop, or a router's admin page, is not the
        // bank. Only a host that actually imitates a bank brand earns the phishing alert.
        // The scoring path (isSuspiciousLinkText) still catches a shortener whose PATH
        // carries a bank token, because there bank resemblance is the prerequisite.
        while (m.find()) {
            String cand = m.group();
            String candHost = hostOf(cand);
            if (GuardianCore.isImitationHost(candHost)
                    || GuardianCore.isSuspiciousLinkText(cand.toLowerCase(Locale.ROOT))) {
                url = cand;
                host = candHost;
                imitation = true;
                break;
            }
            if (url.isEmpty()) { url = cand; host = candHost; }
        }
        Log.i("GuardianNls", pkg + " secret=" + secretAsk + " imit=" + imitation + " host=" + host);
        boolean fired = false;
        boolean trustedSender = GuardianCore.PKG_BARIDIMOB.equals(pkg) || GuardianCore.PKG_ECCP.equals(pkg)
                || "android".equals(pkg) || pkg.startsWith("com.android.systemui");
        boolean isMsg = Notification.CATEGORY_MESSAGE.equals(sbn.getNotification().category);
        boolean fakeBank = GuardianCore.isFakeBankNotification(trustedSender, isMsg,
                titleText.toLowerCase(Locale.ROOT), low);
        if (secretAsk && imitation) {
            fired = true;
            GuardianCore.alertCooldown(this, "secretlink_" + host, "تنبيه: رسالة سرّ ورابط مشبوه",
                    "هذه الرسالة تطلب مشاركة رمز تحقق أو رقم سري وتحتوي رابطاً (" + host + ") لا يطابق النطاقات الرسمية. لا تشارك أي رمز ولا تنقر الرابط — بريد الجزائر لا يطلب السرّ أبداً في رسالة.",
                    10 * 60 * 1000);
        } else if (secretAsk) {
            fired = true;
            GuardianCore.alertCooldown(this, "secretpat", "تنبيه: رسالة تطلب سرّاً",
                    "هذه الرسالة تطلب مشاركة رمز تحقق أو رقم سري. بريد الجزائر لا يطلب مشاركتهما أبداً في رسالة. لا تردّ ولا تنقر أي رابط فيها.",
                    10 * 60 * 1000);
        } else if (imitation) {
            fired = true;
            GuardianCore.alertCooldown(this, "phishdom_" + host, "تنبيه: رابط يقلّد نطاقاً رسمياً",
                    "الرابط في هذه الرسالة (" + host + ") لا يطابق النطاقات الرسمية المعلنة (poste.dz). لا تفتحه، وافتح BaridiMob/ECCP الرسميين مباشرة فقط.",
                    10 * 60 * 1000);
        }
        if (fakeBank && !fired) {
            GuardianCore.alertCooldownApp(this, "fakebanknotif_" + pkg, "تنبيه: إشعار مزيف ينتحل البنك",
                    "وصل إشعار من تطبيق ليس البنك الرسمي (" + GuardianCore.displayName(this, pkg)
                            + ") يدّعي أمراً بنكياً عاجلاً باسم BaridiMob/بريدي موب. لا تفتح روابطه ولا تردّ عليه — افتح تطبيق BaridiMob الرسمي بنفسك من درج التطبيقات." + GuardianCore.FIND_APP_HINT,
                    10 * 60 * 1000, pkg);
        }
    }

    // The title used to be read inline at the one place that needed it. It is now part of the
    // scanned text as well, so it is read once, safely, and shared.
    private String titleOf(Notification n) {
        try {
            Bundle ex = n.extras;
            if (ex == null) return "";
            CharSequence t = ex.getCharSequence(Notification.EXTRA_TITLE);
            return t == null ? "" : t.toString();
        } catch (Exception e) {
            return "";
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
        // Delegates to the same normalizer the detector uses: a notification URL still carries
        // its "https://" prefix here, while every pure-logic test feeds linkRiskScore a bare
        // host. A private java.net.URI copy meant a prefixed URL was scored with its scheme as
        // part of the "host" and could never match the official/benign lists.
        return GuardianCore.hostOf(url);
    }
}
