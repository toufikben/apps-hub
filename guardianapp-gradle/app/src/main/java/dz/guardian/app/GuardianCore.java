package dz.guardian.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.provider.Settings;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class GuardianCore {
    public static final String PKG_BARIDIMOB = "ru.bpc.mobilebank.bpc";
    public static final String PKG_ECCP = "dz.poste.eccp";
    public static final String PIN_BARIDIMOB = "1BB7D37D8E38A69CBAAB9D265681FB31AB882FFF FF875A47421B7EAB47F1B2".replace(" ", "");
    public static final String PIN_ECCP = "43EA3BD12975F389B7B743A3712C06ECE4465263D9AE08E0140FE1C129717280".replace(" ", "");

    public static final Set<String> RAT_PACKAGES = new HashSet<>();
    static {
        RAT_PACKAGES.add("com.anydesk.anydesk");
    }
    public static final Set<String> OFFICIAL_DOMAINS = new HashSet<>();
    static {
        OFFICIAL_DOMAINS.add("poste.dz");
        OFFICIAL_DOMAINS.add("algerieposte.dz");
        OFFICIAL_DOMAINS.add("eccp.poste.dz");
    }

    private static final String[] SECRET_WORDS = {
            "رمز التحقق", "الرقم السري", "رمز otp", "كود التحقق", "كلمة سر تطبيقك",
            "code otp", "code-otp", "codeotp", "code de vérification", "code reçu", "envoyez le code",
            "communiquez le code", "le pin de votre carte",
            "الكود اللي وصلك", "ابعتلي الرقم السري", "ابعث رمز التحقق", "lcode li wslek", "ab3etli rramz"
    };
    private static final String[] SHORTENERS = {"bit.ly", "tinyurl.com", "t.co", "goo.su"};

    public static boolean isSecretAsk(String lowerText) {
        if (lowerText == null) return false;
        for (String w : SECRET_WORDS) {
            if (lowerText.contains(w.toLowerCase(java.util.Locale.ROOT))) return true;
        }
        return false;
    }

    public static boolean isImitationHost(String hostLower) {
        if (hostLower == null || hostLower.isEmpty()) return false;
        String h = hostLower.toLowerCase(java.util.Locale.ROOT);
        if (h.startsWith("www.")) h = h.substring(4);
        for (String off : OFFICIAL_DOMAINS) {
            if (h.equals(off) || h.endsWith("." + off)) return false;
        }
        for (String sh : SHORTENERS) {
            if (h.equals(sh)) return true;
        }
        return h.contains("poste") || h.contains("baridimob")
                || h.contains("edahabia") || h.contains("ccp");
    }

    public static boolean pinMatches(String actualHexNoColons, String expectedHexNoColons) {
        return expectedHexNoColons != null && actualHexNoColons != null
                && expectedHexNoColons.equalsIgnoreCase(actualHexNoColons.replace(":", ""));
    }

    public static volatile boolean callActive = false;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("guardian", Context.MODE_PRIVATE);
    }

    public static synchronized void alert(Context ctx, String title, String body) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            String ch = "guardian_alerts";
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(ch, "تنبيهات الحارس", NotificationManager.IMPORTANCE_HIGH));
            }
            Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
            if (open == null) open = new Intent();
            PendingIntent pi = PendingIntent.getActivity(ctx, 1, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(ctx, ch)
                    .setSmallIcon(android.R.drawable.stat_sys_warning)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify((int) (System.currentTimeMillis() % 100000), n);
        } catch (Exception ignored) {
        }
    }

    public static synchronized void alertCooldown(Context ctx, String key, String title, String body, long cooldownMs) {
        SharedPreferences p = prefs(ctx);
        long now = System.currentTimeMillis();
        long last = p.getLong("cd_" + key, 0);
        if (now - last < cooldownMs) return;
        p.edit().putLong("cd_" + key, now).apply();
        alert(ctx, title, body);
    }

    public static void stampRat(Context ctx) {
        prefs(ctx).edit().putLong("last_rat_fg", System.currentTimeMillis()).apply();
    }

    public static long lastRat(Context ctx) {
        return prefs(ctx).getLong("last_rat_fg", 0);
    }

    public static boolean isBank(String pkg) {
        return PKG_BARIDIMOB.equals(pkg) || PKG_ECCP.equals(pkg);
    }

    static String sha256Hex(Signature s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.toByteArray());
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02X", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static List<String> auditPackages(Context ctx) {
        List<String> out = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        out.add("فحص توقيع البنكين الرسميين:");
        out.add(checkPin(pm, PKG_BARIDIMOB, PIN_BARIDIMOB));
        out.add(checkPin(pm, PKG_ECCP, PIN_ECCP));
        out.add("");
        List<String> risks = new ArrayList<>();
        try {
            try {
                String holder = android.provider.Telephony.Sms.getDefaultSmsPackage(ctx);
                out.add("حامل SMS الافتراضي: " + (holder == null ? "(لا شيء)" : holder) + (ctx.getPackageName().equals(holder) ? "" : " (ليس الحارس)"));
            } catch (Throwable t) {
                out.add("تعذر قراءة حامل SMS الافتراضي على هذا الإصدار");
            }
            String ime = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            out.add("لوحة المفاتيح الافتراضية: " + ime);
            DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            List<ComponentName> admins = dpm.getActiveAdmins();
            out.add("تطبيقات مسؤول الجهاز: " + (admins == null || admins.isEmpty() ? "(لا شيء)" : admins.toString()));
        } catch (Exception e) {
            out.add("تعذر جزء من الفحص: " + e.getClass().getSimpleName());
        }
        try {
            String a11y = Settings.Secure.getString(ctx.getContentResolver(), "enabled_accessibility_services");
            out.add("خدمات وصول مفعّلة في النظام: " + (a11y == null ? "(لا شيء)" : a11y));
            if (a11y != null && !a11y.contains(ctx.getPackageName())) {
                risks.add("الحارس نفسه غير مدرج في خدمات الوصول المفعّلة");
            }
        } catch (Exception ignored) {
        }
        try {
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            int overlayCount = 0;
            for (ApplicationInfo ai : apps) {
                try {
                    if (pm.checkPermission("android.permission.SYSTEM_ALERT_WINDOW", ai.packageName) == PackageManager.PERMISSION_GRANTED
                            && !ai.packageName.equals(ctx.getPackageName())) {
                        overlayCount++;
                    }
                } catch (Exception ignored) {
                }
            }
            out.add("تطبيقات أخرى بإذن الظهور فوق التطبيقات (مُعلن): " + overlayCount + " — راجعها في فحص الإعدادات اليدوي");
        } catch (Exception e) {
            out.add("تعذر عدّ صلاحيات التراكب المعلنة");
        }
        out.addAll(risks);
        return out;
    }

    private static String checkPin(PackageManager pm, String pkg, String pin) {
        try {
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
            if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null) {
                Signature[] cur = pi.signingInfo.getApkContentsSigners();
                if (cur != null) {
                    for (Signature s : cur) {
                        String h = sha256Hex(s);
                        if (pin.equalsIgnoreCase(h)) return pkg + ": التوقيع يطابق الرسمي";
                        return pkg + ": تحذير — التوقيع لا يطابق الرسمي (" + h.substring(0, Math.min(16, h.length())) + "…)";
                    }
                }
            }
            return pkg + ": تعذر قراءة التوقيع على هذا الإصدار";
        } catch (Exception e) {
            return pkg + ": غير مثبت أو خطأ قراءة (" + e.getClass().getSimpleName() + ")";
        }
    }

    public static List<String> healthLines(Context ctx) {
        List<String> lines = new ArrayList<>();
        String a11yList = null;
        try {
            a11yList = Settings.Secure.getString(ctx.getContentResolver(), "enabled_accessibility_services");
        } catch (Exception ignored) {
        }
        boolean a11yOn = a11yList != null && a11yList.contains(ctx.getPackageName());
        lines.add("مراقبة فتح البنوك (Accessibility): " + (a11yOn ? "مدرجة مفعّلة في النظام" : "غير مفعّلة — فعّلها من الإعدادات"));
        String nlsList = null;
        try {
            nlsList = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        } catch (Exception ignored) {
        }
        boolean nlsOn = nlsList != null && nlsList.contains(ctx.getPackageName());
        lines.add("فحص روابط ورسائل الإشعارات: " + (nlsOn ? "مفعّل" : "غير مفعّل — فعّله من إعدادات الإشعارات"));
        boolean notif = ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        lines.add("إذن عرض التنبيهات: " + (notif ? "ممنوح" : "غير ممنوح — التنبيهات قد لا تظهر"));
        try {
            android.os.PowerManager pm2 = (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            boolean ignoreBatt = pm2.isIgnoringBatteryOptimizations(ctx.getPackageName());
            lines.add("إعفاء البطارية: " + (ignoreBatt ? "مستثنى من التحسين" : "غير مستثنى — قد تُقتل الخدمات في الخلفية على هذا الجهاز"));
        } catch (Exception e) {
            lines.add("حالة البطارية: تعذر قراءتها على هذا الإصدار");
        }
        lines.add("وضع فحص الروابط: قواعد محلية فقط (بلا مُزوّد قوائم تهديد خارجي) — لا يُقال «آمن» أبداً");
        lines.add("حالة مكالمة (اختياري): " + (ctx.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
                ? "إذن الهاتف ممنوح" : "غير ممنوح — ميزة سياق المكالمة معطلة بهدوء"));
        return lines;
    }
}
