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
        check("secret-ar", GuardianCore.isSecretAsk("Ø´Ø§Ø±Ùƒ Ø±Ù…Ø² Ø§Ù„ØªØ­Ù‚Ù‚ Ø§Ù„Ø°ÙŠ ÙˆØµÙ„Ùƒ Ø§Ù„Ø¢Ù†".toLowerCase(Locale.ROOT)));
        check("secret-fr", GuardianCore.isSecretAsk("envoyez le code otp maintenant"));
        check("secret-darja", GuardianCore.isSecretAsk("ab3etli rramz esseri"));
        check("secret-hyphen", GuardianCore.isSecretAsk("envoyez-le-code-otp-maintenant"));
        check("secret-benign", !GuardianCore.isSecretAsk("Ø§Ø¬ØªÙ…Ø§Ø¹ Ø§Ù„Ø¹Ø§Ø¦Ù„Ø© ØºØ¯Ø§Ù‹ Ø§Ù„Ø³Ø§Ø¹Ø© Ø§Ù„Ø«Ø§Ù…Ù†Ø©"));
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
        check("capture-ar", GuardianCore.looksLikeCapturePrompt("Ù‡Ù„ ØªØ±ÙŠØ¯ Ù…Ø´Ø§Ø±ÙƒØ© Ø§Ù„Ø´Ø§Ø´Ø©"));
        check("capture-en", GuardianCore.looksLikeCapturePrompt("Start casting your screen now"));
        check("capture-fr", GuardianCore.looksLikeCapturePrompt("Partager votre Ã©cran avec cette application"));
        check("capture-benign", !GuardianCore.looksLikeCapturePrompt("Ø§Ø¬ØªÙ…Ø¹Ù†Ø§ Ù…Ø³Ø§Ø¡ Ø£Ù…Ø³ ÙÙŠ Ø§Ù„Ø¨ÙŠØª"));
        check("proxy-set", GuardianCore.isProxyConfigured("192.168.1.50", "8080"));
        check("proxy-empty", !GuardianCore.isProxyConfigured("", ""));
        check("proxy-nullhost", !GuardianCore.isProxyConfigured("null", "8080"));
        check("proxy-localhost", !GuardianCore.isProxyConfigured("127.0.0.1", "8080"));
        check("proxy-badport", !GuardianCore.isProxyConfigured("example.com", "99999"));
        check("luhn-valid", GuardianCore.luhnValid("4242424242424242"));
        check("luhn-invalid", !GuardianCore.luhnValid("4242424242424241"));
        check("iban-mod97-valid", GuardianCore.ibanMod97Valid("DZ960001000000001000000088"));
        check("iban-mod97-invalid", !GuardianCore.ibanMod97Valid("DZ000001000000001000000088"));
        check("clip-link-imit", "LINK".equals(GuardianCore.clipboardRiskKind("Ø±Ø§Ø¨Ø·ÙŠ https://poste-dz-secure.test/login")));
        check("clip-link-official", GuardianCore.clipboardRiskKind("https://www.poste.dz/page") == null);
        check("clip-iban", "IBAN".equals(GuardianCore.clipboardRiskKind("DZ96 0001 0000 0000 1000 0000 88")));
        check("clip-card", "CARD".equals(GuardianCore.clipboardRiskKind("Ø¨Ø·Ø§Ù‚ØªÙŠ 4242 4242 4242 4242 Ø´ÙƒØ±Ø§Ù‹")));
        check("clip-card-invalid", GuardianCore.clipboardRiskKind("Ø±Ù‚Ù… Ø§Ù„Ø·Ù„Ø¨ 4242 4242 4242 4241") == null);
        check("clip-benign", GuardianCore.clipboardRiskKind("Ø§Ø¬ØªÙ…Ø§Ø¹ Ø§Ù„Ø¹Ø§Ø¦Ù„Ø© ØºØ¯Ø§Ù‹ Ø§Ù„Ø³Ø§Ø¹Ø© Ø§Ù„Ø«Ø§Ù…Ù†Ø©") == null);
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
        check("mimic-label-ar", GuardianCore.isBankLabelMimic("Ø¨Ø±ÙŠØ¯ÙŠ Ù…ÙˆØ¨ Ø§Ù„Ø¬Ø¯ÙŠØ¯", "com.example.x"));
        check("mimic-label-official", !GuardianCore.isBankLabelMimic("BaridiMob", GuardianCore.PKG_BARIDIMOB));
        check("mimic-label-benign", !GuardianCore.isBankLabelMimic("WhatsApp", "com.whatsapp"));
        check("fakebank-notif-yes", GuardianCore.isFakeBankNotification(false, "baridimob", "ØªÙ… Ø¥ÙŠÙ‚Ø§Ù Ø­Ø³Ø§Ø¨Ùƒ ØªØ­Ù‚Ù‚ Ø§Ù„Ø¢Ù†", false));
        check("fakebank-notif-trusted", !GuardianCore.isFakeBankNotification(true, "baridimob", "ØªÙ… Ø¥ÙŠÙ‚Ø§Ù Ø­Ø³Ø§Ø¨Ùƒ ØªØ­Ù‚Ù‚ Ø§Ù„Ø¢Ù†", false));
        check("fakebank-notif-benign", !GuardianCore.isFakeBankNotification(false, "Ø¨Ø±ÙŠØ¯ÙŠ Ù…ÙˆØ¨", "ÙˆØµÙ„ØªÙƒ Ø­ÙˆØ§Ù„Ø© Ø¬Ø¯ÙŠØ¯Ø©", false));
        check("fakebank-notif-nobank", !GuardianCore.isFakeBankNotification(false, "Ø§Ø´ØªØ±Ø§ÙƒÙƒ", "ØªÙ… Ø¥ÙŠÙ‚Ø§Ù Ø§Ù„Ø§Ø´ØªØ±Ø§Ùƒ ØªØ­Ù‚Ù‚ Ø§Ù„Ø¢Ù†", false));
        check("fakebank-notif-fr", GuardianCore.isFakeBankNotification(false, "baridimob", "compte bloquÃ©, vÃ©rifiez vite", false));
        check("fakebank-notif-bodyonly", !GuardianCore.isFakeBankNotification(false, "opencode chat", "Ù†ØªØ­Ù‚Ù‚ Ù…Ù† baridimob Ø§Ù„Ø¢Ù† ØªØ­Ù‚Ù‚", false));
        check("fakebank-notif-messagecat", !GuardianCore.isFakeBankNotification(false, "baridimob", "ØªÙ… Ø¥ÙŠÙ‚Ø§Ù Ø­Ø³Ø§Ø¨Ùƒ", true));
        check("fakebank-notif-titleonly", GuardianCore.isFakeBankNotification(false, "baridimob", "ØªÙ… Ø¥ÙŠÙ‚Ø§Ù Ø­Ø³Ø§Ø¨Ùƒ", false));
        check("secret-proximity", GuardianCore.isSecretAsk("Ø£Ø¹Ø·Ù†ÙŠ Ø§Ù„Ø±Ù…Ø² Ù…Ù† ÙØ¶Ù„Ùƒ Ø§Ù„Ø¢Ù†".toLowerCase(Locale.ROOT)));
        check("secret-benign-code", !GuardianCore.isSecretAsk("Ø§Ù„Ø±Ù…Ø² Ø§Ù„Ø¨Ø±ÙŠØ¯ÙŠ Ù„Ù…Ø¯ÙŠÙ†ØªÙŠ Ù‡Ùˆ 16000"));
        check("linkscore-phish", GuardianCore.isSuspiciousLinkText("https://poste-secure-login.xyz/verify"));
        check("linkscore-benign", !GuardianCore.isSuspiciousLinkText("https://example.com/login"));
        check("linkscore-official", !GuardianCore.isSuspiciousLinkText("https://www.poste.dz/login"));
        // False-positive guards: non-bank URLs must never be labelled fake bank links.
        check("link-google-search-bankword-zero", GuardianCore.linkRiskScore("https://www.google.com/search?q=poste+login") == 0);
        check("link-google-account-zero", GuardianCore.linkRiskScore("https://mail.google.com/account") == 0);
        check("link-orange-login-digit-zero", GuardianCore.linkRiskScore("https://webmail.orange.dz/login2") == 0);
        check("link-random-account-zero", GuardianCore.linkRiskScore("https://example.com/account/1234") == 0);
        check("link-compostelle-zero", GuardianCore.linkRiskScore("https://compostelle.fr/login") == 0);
        check("link-whatsapp-zero", GuardianCore.linkRiskScore("https://chat.whatsapp.com/abc123") == 0);
        check("link-youtube-zero", GuardianCore.linkRiskScore("https://m.youtube.com/watch?v=abc") == 0);
        // Bank imitations (the attacker's variable) must still be caught.
        check("link-fake-bank", GuardianCore.isSuspiciousLinkText("https://poste-dz-secure.test/login"));
        check("link-bank-sus-tld", GuardianCore.isSuspiciousLinkText("https://poste.xyz/login"));
        check("link-bank-in-subdomain", GuardianCore.isSuspiciousLinkText("https://poste.dz.evil.example/login"));
        check("link-typosquat", GuardianCore.isSuspiciousLinkText("https://eccq-dz.example/login"));
        check("link-poste-tyc", GuardianCore.isSuspiciousLinkText("https://www.poste.tyc.xyz"));
        check("link-shortener-alone-zero", GuardianCore.linkRiskScore("https://bit.ly/abc123") == 0);
        check("link-shortener-bank", GuardianCore.isSuspiciousLinkText("https://bit.ly/eccp-login"));
        check("link-redirect-to-fake", GuardianCore.isSuspiciousLinkText("https://www.google.com/url?q=https://poste-dz-secure.test/login"));
        check("link-redirect-to-official-zero", GuardianCore.linkRiskScore("https://www.google.com/url?q=https://www.poste.dz/") == 0);
        check("extract-fake-in-arabic", GuardianCore.extractUrls("Ø§Ø¶ØºØ· Ù‡Ù†Ø§ https://poste-dz-secure.test/login Ø§Ù„Ø¢Ù†").stream().anyMatch(GuardianCore::isSuspiciousLinkText));
        check("extract-official-benign", GuardianCore.extractUrls("Ø§Ù„Ù…ÙˆÙ‚Ø¹ Ø§Ù„Ø±Ø³Ù…ÙŠ www.poste.dz/login").stream().noneMatch(GuardianCore::isSuspiciousLinkText));
        check("extract-none", GuardianCore.extractUrls("Ù„Ø§ Ø±ÙˆØ§Ø¨Ø· Ù‡Ù†Ø§ Ø¥Ø·Ù„Ø§Ù‚Ø§").isEmpty());
        check("extract-bare-domain", GuardianCore.extractUrls("Ø±Ø§Ø¨Ø· baridimob-verify.xyz/x").stream().anyMatch(GuardianCore::isSuspiciousLinkText));
        check("screenkey-same-host", GuardianCore.screenLinkCooldownKey("https://www.poste-dz-secure.test/login").equals(GuardianCore.screenLinkCooldownKey("poste-dz-secure.test/x")));
        check("screenkey-diff-host", !GuardianCore.screenLinkCooldownKey("https://algerie-poste.top/a").equals(GuardianCore.screenLinkCooldownKey("https://poste-dz-secure.test/a")));
        check("screenkey-no-plaintext", !GuardianCore.screenLinkCooldownKey("https://poste-dz-secure.test/a").contains("poste"));
        check("linkscore-qrco-eccp", GuardianCore.isSuspiciousLinkText("https://qrco.de/ECCP-ALGERIA"));
        check("wifiadb-on", GuardianCore.wirelessDebuggingRisk(1));
        check("wifiadb-off", !GuardianCore.wirelessDebuggingRisk(0));
        check("adbports-5555", GuardianCore.parseAdbListenPorts("   0: 0100007F:15B3 00000000:0000 0A 00000000:00000000 00:00000000 00000000  2000        0 12345 1 0000000000000000 100 0 0 10 0").contains(5555));
        check("adbports-anyport", GuardianCore.parseAdbListenPorts("   1: 00000000000000000000000001000000:9C40 00000000000000000000000000000000:0000 0A 00000000:00000000 00:00000000 00000000     0        0 22222 1 0000000000000000 100 0 0 10 0").contains(40000));
        check("adbports-ignore-others", GuardianCore.parseAdbListenPorts("   2: 0100007F:1F90 00000000:0000 0A 00000000:00000000 00:00000000 00000000 10099        0 33333 1 0000000000000000 100 0 0 10 0\n   3: 0100007F:15B3 00000000:0000 01 00000000:00000000 00:00000000 00000000  2000        0 44444 1 0000000000000000 100 0 0 10 0").isEmpty());
        check("adbports-null", GuardianCore.parseAdbListenPorts(null).isEmpty());
        check("nfc-relay-ar", GuardianCore.looksLikeNfcRelayPrompt("Ø¶Ø¹ Ø§Ù„Ø¨Ø·Ø§Ù‚Ø© Ø§Ù„Ø°Ù‡Ø¨ÙŠØ© Ù‚Ø±Ø¨ Ø§Ù„Ù‡Ø§ØªÙ"));
        check("nfc-relay-en", GuardianCore.looksLikeNfcRelayPrompt("hold your card near your phone"));
        check("nfc-benign", !GuardianCore.looksLikeNfcRelayPrompt("Ø¨Ø·Ø§Ù‚ØªÙƒ Ø§Ù„Ø°Ù‡Ø¨ÙŠØ© Ø¬Ø§Ù‡Ø²Ø© ÙÙŠ Ø§Ù„Ø¨Ù†Ùƒ"));
        check("hijack-claimant", GuardianCore.isLinkHijackClaimant("com.evil.bankclone", "dz.guardian.app"));
        check("hijack-browser-excluded", !GuardianCore.isLinkHijackClaimant("com.android.chrome", "dz.guardian.app"));
        check("hijack-bank-excluded", !GuardianCore.isLinkHijackClaimant(GuardianCore.PKG_BARIDIMOB, "dz.guardian.app"));
        check("browser-known", GuardianCore.isKnownBrowserPackage("org.mozilla.firefox"));
        check("imit-confusable", GuardianCore.isImitationHost("p\u043este-dz.test"));
        check("clip-suspicious-link2", "LINK".equals(GuardianCore.clipboardRiskKind("Ø±Ø§Ø¨Ø·ÙŠ https://poste-secure-login.xyz/verify")));
        check("ime-play-clean", GuardianCore.imeInstallerTrusted("com.android.vending", new String[]{"android.permission.INTERNET"}));
        check("ime-play-sms", !GuardianCore.imeInstallerTrusted("com.android.vending", new String[]{"android.permission.READ_SMS"}));
        check("ime-other-clean", !GuardianCore.imeInstallerTrusted("com.example.store", new String[]{"android.permission.INTERNET"}));
        check("capture-proximity-ar", GuardianCore.looksLikeCapturePrompt("Ù‡Ù„ ØªØ±ÙŠØ¯ Ø¹Ø±Ø¶ Ø´Ø§Ø´ØªÙƒ Ø¹Ù„Ù‰ Ù‡Ø°Ø§ Ø§Ù„Ø¬Ù‡Ø§Ø²ØŸ"));
        check("capture-benign-screen", !GuardianCore.looksLikeCapturePrompt("Ø´Ø§Ø´Ø© Ø§Ù„Ù‡Ø§ØªÙ ÙƒØ¨ÙŠØ±Ø© ÙˆÙ…Ø±ÙŠØ­Ø©"));
        check("mimic-spaced", GuardianCore.isBankLabelMimic("Baridi Mob", "com.example.x"));
        check("mimic-zero", GuardianCore.isBankLabelMimic("Baridim0b", "com.example.x"));
        check("combo-sms-overlay", GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_SMS", "android.permission.SYSTEM_ALERT_WINDOW"}));
        check("combo-sms-only", !GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_SMS"}));
        check("combo-calllog-boot", !GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_CALL_LOG", "android.permission.RECEIVE_BOOT_COMPLETED"}));
        check("combo-sms-boot-alone", !GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_SMS", "android.permission.RECEIVE_BOOT_COMPLETED"}));
        check("combo-null", !GuardianCore.hasDangerousCombo(null));
        int[] all128 = new int[64];
        java.util.Arrays.fill(all128, 128);
        int[] half = new int[64];
        for (int i = 0; i < 32; i++) half[i] = 255;
        int[] halfInv = new int[64];
        for (int i = 32; i < 64; i++) halfInv[i] = 255;
        check("ahash-uniform", GuardianCore.averageHashFromGray(all128) == -1L);
        check("ahash-distance64", GuardianCore.hammingDistance(GuardianCore.averageHashFromGray(half), GuardianCore.averageHashFromGray(halfInv)) == 64);
        check("ahash-near-self", GuardianCore.iconNearlyIdentical(GuardianCore.averageHashFromGray(half), GuardianCore.averageHashFromGray(half)));
        check("ahash-far", !GuardianCore.iconNearlyIdentical(GuardianCore.averageHashFromGray(half), GuardianCore.averageHashFromGray(halfInv)));
        check("ahash-null", GuardianCore.averageHashFromGray(null) == 0L);
        check("disclosure-lang-en-device", "en".equals(GuardianCore.disclosureLang(null, "en")));
        check("disclosure-lang-fr-device", "fr".equals(GuardianCore.disclosureLang(null, "fr")));
        check("disclosure-lang-ar-device", "ar".equals(GuardianCore.disclosureLang(null, "ar")));
        check("disclosure-lang-pref-fr-wins", "fr".equals(GuardianCore.disclosureLang("fr", "en")));
        check("disclosure-lang-pref-ar-wins", "ar".equals(GuardianCore.disclosureLang("ar", "en")));
        check("disclosure-lang-other-device-en", "en".equals(GuardianCore.disclosureLang(null, "de")));
        check("disclosure-lang-unknown-device-en", "en".equals(GuardianCore.disclosureLang(null, "es")));
        check("disclosure-lang-null-safe-en", "en".equals(GuardianCore.disclosureLang(null, null)));
        // Play requires the AccessibilityService disclosure to be SEPARATE from any
        // other sensitive-data disclosure: the accessibility copy must never mention
        // the notification listener, and the notification copy must never mention the
        // accessibility data types. Locked here so a future edit cannot re-bundle them.
        String a11yEn = String.join(" ", GuardianCore.disclosureTexts(GuardianCore.DISCLOSURE_A11Y, "en"));
        String a11yFr = String.join(" ", GuardianCore.disclosureTexts(GuardianCore.DISCLOSURE_A11Y, "fr"));
        String a11yAr = String.join(" ", GuardianCore.disclosureTexts(GuardianCore.DISCLOSURE_A11Y, "ar"));
        String notifEn = String.join(" ", GuardianCore.disclosureTexts(GuardianCore.DISCLOSURE_NOTIF, "en"));
        String notifFr = String.join(" ", GuardianCore.disclosureTexts(GuardianCore.DISCLOSURE_NOTIF, "fr"));
        String notifAr = String.join(" ", GuardianCore.disclosureTexts(GuardianCore.DISCLOSURE_NOTIF, "ar"));
        check("disclosure-a11y-en-names-installed-apps", a11yEn.contains("Installed apps"));
        check("disclosure-a11y-en-names-other-actions", a11yEn.contains("Other actions"));
        check("disclosure-a11y-en-no-notification", !a11yEn.toLowerCase().contains("notification"));
        check("disclosure-a11y-fr-no-notification", !a11yFr.toLowerCase().contains("notification"));
        check("disclosure-a11y-ar-no-notification", !a11yAr.contains("Ø¥Ø´Ø¹Ø§Ø±"));
        check("disclosure-notif-en-no-accessibility", !notifEn.toLowerCase().contains("accessibility"));
        check("disclosure-notif-fr-no-accessibility", !notifFr.toLowerCase().contains("accessibilit"));
        check("disclosure-notif-ar-no-accessibility-service", !notifAr.contains("Ø®Ø¯Ù…Ø© Ø§Ù„ÙˆØµÙˆÙ„"));
        check("disclosure-notif-en-names-notification-texts", notifEn.contains("Notification texts"));
        check("disclosure-pref-keys-differ", !GuardianCore.disclosurePrefKey(GuardianCore.DISCLOSURE_A11Y)
                .equals(GuardianCore.disclosurePrefKey(GuardianCore.DISCLOSURE_NOTIF)));
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}

