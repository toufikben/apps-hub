package dz.guardian.app;

import java.util.Locale;

public class LogicTest {
    private static int pass = 0;
    private static int fail = 0;

    private static void check(String name, boolean cond) {
        if (cond) { pass++; System.out.println("PASS " + name); }
        else { fail++; System.out.println("FAIL " + name); }
    }

    public static void main(String[] args) {
        check("secret-ar", GuardianCore.isSecretAsk("شارك رمز التحقق الذي وصلك الآن".toLowerCase(Locale.ROOT)));
        check("secret-fr", GuardianCore.isSecretAsk("envoyez le code otp maintenant"));
        check("secret-darja", GuardianCore.isSecretAsk("ab3etli rramz esseri"));
        check("secret-hyphen", GuardianCore.isSecretAsk("envoyez-le-code-otp-maintenant"));
        check("secret-benign", !GuardianCore.isSecretAsk("اجتماع العائلة غداً الساعة الثامنة"));
        check("imit-poste-fake", GuardianCore.isImitationHost("poste-dz-secure.test"));
        check("imit-baridimob", GuardianCore.isImitationHost("baridimob-update.test"));
        check("imit-shortener", GuardianCore.isImitationHost("bit.ly"));
        check("official-poste", !GuardianCore.isImitationHost("www.poste.dz"));
        check("official-eccp", !GuardianCore.isImitationHost("eccp.poste.dz"));
        check("benign-example", !GuardianCore.isImitationHost("example.com"));
        check("imit-typosquat", GuardianCore.isImitationHost("p0ste-dz.test"));
        check("imit-ip-host", GuardianCore.isImitationHost("192.168.0.1"));
        check("imit-punycode", GuardianCore.isImitationHost("xn--poste-9na.test"));
        check("official-subdomain", !GuardianCore.isImitationHost("mail.eccp.poste.dz"));
        check("editdist-one", GuardianCore.editDistance("poste", "p0ste") == 1);
        check("autofill-android", GuardianCore.isAutofillWindowPackage("android"));
        check("autofill-gms", GuardianCore.isAutofillWindowPackage("com.google.android.gms"));
        check("autofill-evil", !GuardianCore.isAutofillWindowPackage("com.evil.overlay"));
        check("ime-google", GuardianCore.isKnownImePackage("com.google.android.inputmethod.latin"));
        check("ime-samsung", GuardianCore.isKnownImePackage("com.samsung.android.honeyboard"));
        check("ime-evil", !GuardianCore.isKnownImePackage("com.evil.keyboard"));
        check("ime-null", !GuardianCore.isKnownImePackage(null));
        check("ime-aosp", GuardianCore.isKnownImePackage("com.android.inputmethod.latin"));
        check("ime-samsung-evil-prefix", !GuardianCore.isKnownImePackage("com.samsung.evil.keyboard"));
        check("trial-fresh", !GuardianCore.trialExpired(0, 99999999999L));
        check("trial-day5", !GuardianCore.trialExpired(1000000L, 1000000L + 5L * 24 * 3600 * 1000));
        check("trial-day11", GuardianCore.trialExpired(1000000L, 1000000L + 11L * 24 * 3600 * 1000));
        check("sms-holder-google", GuardianCore.isKnownSmsHolder("com.google.android.apps.messaging"));
        check("sms-holder-evil", !GuardianCore.isKnownSmsHolder("com.evil.sms"));
        check("admin-system", GuardianCore.isKnownAdminPackage("com.android.settings"));
        check("admin-evil", !GuardianCore.isKnownAdminPackage("com.evil.admin"));
        check("pin-match", GuardianCore.pinMatches("1B:B7:D3:7D", GuardianCore.PIN_BARIDIMOB.substring(0, 8)));
        check("pin-mismatch", !GuardianCore.pinMatches("00:11:22:33", GuardianCore.PIN_BARIDIMOB.substring(0, 8)));
        check("pin-eccp-len64", GuardianCore.PIN_ECCP.length() == 64);
        check("pin-baridimob-len64", GuardianCore.PIN_BARIDIMOB.length() == 64 && !GuardianCore.PIN_BARIDIMOB_SUSPECT);
        check("voip-whatsapp", GuardianCore.isVoipPackage("com.whatsapp"));
        check("voip-telegram", GuardianCore.isVoipPackage("org.telegram.messenger"));
        check("voip-signal", GuardianCore.isVoipPackage("org.thoughtcrime.securesms"));
        check("voip-evil", !GuardianCore.isVoipPackage("com.evil.caller"));
        check("voip-null", !GuardianCore.isVoipPackage(null));
        check("window-recent", GuardianCore.withinWindow(1000L, 1000L + 4 * 60 * 1000L, GuardianCore.CTX_WINDOW_MS));
        check("window-stale", !GuardianCore.withinWindow(1000L, 1000L + 6 * 60 * 1000L, GuardianCore.CTX_WINDOW_MS));
        check("window-zero", !GuardianCore.withinWindow(0L, 5000L, GuardianCore.CTX_WINDOW_MS));
        check("autofill-svc-android", GuardianCore.isKnownAutofillPackage("android"));
        check("autofill-svc-gms", GuardianCore.isKnownAutofillPackage("com.google.android.gms"));
        check("autofill-svc-evil", !GuardianCore.isKnownAutofillPackage("com.evil.autofill"));
        check("capture-ar", GuardianCore.looksLikeCapturePrompt("هل تريد مشاركة الشاشة"));
        check("capture-en", GuardianCore.looksLikeCapturePrompt("Start casting your screen now"));
        check("capture-fr", GuardianCore.looksLikeCapturePrompt("Partager votre écran avec cette application"));
        check("capture-benign", !GuardianCore.looksLikeCapturePrompt("اجتمعنا مساء أمس في البيت"));
        check("proxy-set", GuardianCore.isProxyConfigured("192.168.1.50", "8080"));
        check("proxy-empty", !GuardianCore.isProxyConfigured("", ""));
        check("proxy-nullhost", !GuardianCore.isProxyConfigured("null", "8080"));
        check("proxy-localhost", !GuardianCore.isProxyConfigured("127.0.0.1", "8080"));
        check("proxy-badport", !GuardianCore.isProxyConfigured("example.com", "99999"));
        check("luhn-valid", GuardianCore.luhnValid("4242424242424242"));
        check("luhn-invalid", !GuardianCore.luhnValid("4242424242424241"));
        check("iban-mod97-valid", GuardianCore.ibanMod97Valid("DZ960001000000001000000088"));
        check("iban-mod97-invalid", !GuardianCore.ibanMod97Valid("DZ000001000000001000000088"));
        check("clip-link-imit", "LINK".equals(GuardianCore.clipboardRiskKind("رابطي https://poste-dz-secure.test/login")));
        check("clip-link-official", GuardianCore.clipboardRiskKind("https://www.poste.dz/page") == null);
        check("clip-iban", "IBAN".equals(GuardianCore.clipboardRiskKind("DZ96 0001 0000 0000 1000 0000 88")));
        check("clip-card", "CARD".equals(GuardianCore.clipboardRiskKind("بطاقتي 4242 4242 4242 4242 شكراً")));
        check("clip-card-invalid", GuardianCore.clipboardRiskKind("رقم الطلب 4242 4242 4242 4241") == null);
        check("clip-benign", GuardianCore.clipboardRiskKind("اجتماع العائلة غداً الساعة الثامنة") == null);
        check("clip-null", GuardianCore.clipboardRiskKind(null) == null);
        check("display-label-pkg", "Nexo TV (com.example.nexotv)".equals(GuardianCore.displayNameForAlert("Nexo TV", "com.example.nexotv")));
        check("display-label-eq-pkg", "com.example.nexotv".equals(GuardianCore.displayNameForAlert("com.example.nexotv", "com.example.nexotv")));
        check("display-label-empty", "com.example.nexotv".equals(GuardianCore.displayNameForAlert("", "com.example.nexotv")));
        check("display-label-null", "com.example.nexotv".equals(GuardianCore.displayNameForAlert(null, "com.example.nexotv")));
        check("reboot-perm-yes", GuardianCore.requestsRebootPermission(new String[]{"android.permission.INTERNET", "android.permission.REBOOT"}));
        check("reboot-perm-no", !GuardianCore.requestsRebootPermission(new String[]{"android.permission.INTERNET"}));
        check("reboot-perm-null", !GuardianCore.requestsRebootPermission(null));
        check("cap-profile-overlay", GuardianCore.isScreenCapableProfile(true, new String[]{"android.permission.SYSTEM_ALERT_WINDOW"}));
        check("cap-profile-boot", GuardianCore.isScreenCapableProfile(true, new String[]{"android.permission.RECEIVE_BOOT_COMPLETED"}));
        check("cap-profile-noa11y", !GuardianCore.isScreenCapableProfile(false, new String[]{"android.permission.SYSTEM_ALERT_WINDOW"}));
        check("cap-profile-plain", !GuardianCore.isScreenCapableProfile(true, new String[]{"android.permission.INTERNET"}));
        check("cap-profile-null", !GuardianCore.isScreenCapableProfile(true, null));
        check("mimic-label-yes", GuardianCore.isBankLabelMimic("BaridiMob Pro", "com.example.fakebank"));
        check("mimic-label-ar", GuardianCore.isBankLabelMimic("بريدي موب الجديد", "com.example.x"));
        check("mimic-label-official", !GuardianCore.isBankLabelMimic("BaridiMob", GuardianCore.PKG_BARIDIMOB));
        check("mimic-label-benign", !GuardianCore.isBankLabelMimic("WhatsApp", "com.whatsapp"));
        check("fakebank-notif-yes", GuardianCore.isFakeBankNotification(false, "baridimob: تم إيقاف حسابك تحقق الآن"));
        check("fakebank-notif-trusted", !GuardianCore.isFakeBankNotification(true, "baridimob: تم إيقاف حسابك تحقق الآن"));
        check("fakebank-notif-benign", !GuardianCore.isFakeBankNotification(false, "بريدي موب: وصلتك حوالة جديدة"));
        check("fakebank-notif-nobank", !GuardianCore.isFakeBankNotification(false, "تم إيقاف الاشتراك تحقق الآن"));
        check("secret-proximity", GuardianCore.isSecretAsk("أعطني الرمز من فضلك الآن".toLowerCase(Locale.ROOT)));
        check("secret-benign-code", !GuardianCore.isSecretAsk("الرمز البريدي لمدينتي هو 16000"));
        check("linkscore-phish", GuardianCore.isSuspiciousLinkText("https://secure-login.dzpost.xyz/verify"));
        check("linkscore-benign", !GuardianCore.isSuspiciousLinkText("https://example.com/login"));
        check("linkscore-official", !GuardianCore.isSuspiciousLinkText("https://www.poste.dz/login"));
        check("imit-confusable", GuardianCore.isImitationHost("p\u043este-dz.test"));
        check("clip-suspicious-link2", "LINK".equals(GuardianCore.clipboardRiskKind("رابطي https://secure-login.dzpost.xyz/verify")));
        check("ime-play-clean", GuardianCore.imeInstallerTrusted("com.android.vending", new String[]{"android.permission.INTERNET"}));
        check("ime-play-sms", !GuardianCore.imeInstallerTrusted("com.android.vending", new String[]{"android.permission.READ_SMS"}));
        check("ime-other-clean", !GuardianCore.imeInstallerTrusted("com.example.store", new String[]{"android.permission.INTERNET"}));
        check("capture-proximity-ar", GuardianCore.looksLikeCapturePrompt("هل تريد عرض شاشتك على هذا الجهاز؟"));
        check("capture-benign-screen", !GuardianCore.looksLikeCapturePrompt("شاشة الهاتف كبيرة ومريحة"));
        check("mimic-spaced", GuardianCore.isBankLabelMimic("Baridi Mob", "com.example.x"));
        check("mimic-zero", GuardianCore.isBankLabelMimic("Baridim0b", "com.example.x"));
        check("combo-sms-overlay", GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_SMS", "android.permission.SYSTEM_ALERT_WINDOW"}));
        check("combo-sms-only", !GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_SMS"}));
        check("combo-null", !GuardianCore.hasDangerousCombo(null));
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}
