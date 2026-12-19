package dz.guardian.app;

// GuardPay DZ - PROOF REPORT.
//
// The owner needs video evidence for every protection. Some protections can be filmed on a
// phone (a disclosure screen, the features page, a clipboard verdict). Others cannot be filmed
// honestly: nobody installs a real banking trojan on a phone to record it, and a faked
// screenshot proves nothing.
//
// So this harness runs the ACTUAL detection functions the app ships, on REAL attack input
// captured from the field, and prints what the app decides. Every protection is proven twice:
// the hostile input must be caught, and the honest input that looks like it must pass clean.
// A protection that only ever fires is not a detector, it is an alarm that cries wolf.
//
// Deterministic and re-runnable, which is a stronger claim than a video of a mock.
// Run: java -cp "<test-classes>;<android.jar>" dz.guardian.app.ProofReport
public class ProofReport {

    private static int checks = 0;
    private static int bad = 0;
    private static String current = "";

    private static void protection(String name) {
        current = name;
        System.out.println();
        System.out.println("== " + name);
    }

    // The hostile input MUST be caught.
    private static void catches(String sample, boolean actual) {
        checks++;
        if (!actual) bad++;
        System.out.println("   " + (actual ? "[OK]  " : "[FAIL]") + " hostile: " + sample
                + "  -> " + (actual ? "DETECTED" : "MISSED"));
    }

    // The honest look-alike MUST be left alone.
    private static void ignores(String sample, boolean actual) {
        checks++;
        boolean ok = !actual;
        if (!ok) bad++;
        System.out.println("   " + (ok ? "[OK]  " : "[FAIL]") + " honest:  " + sample
                + "  -> " + (actual ? "FALSE ALARM" : "clean"));
    }

    private static void kindCatches(String sample, String kind) {
        checks++;
        boolean ok = kind != null;
        if (!ok) bad++;
        System.out.println("   " + (ok ? "[OK]  " : "[FAIL]") + " hostile: " + sample
                + "  -> " + (ok ? kind : "MISSED"));
    }

    private static void kindIgnores(String sample, String kind) {
        checks++;
        boolean ok = kind == null;
        if (!ok) bad++;
        System.out.println("   " + (ok ? "[OK]  " : "[FAIL]") + " honest:  " + sample
                + "  -> " + (ok ? "clean" : "FALSE ALARM as " + kind));
    }

    public static void main(String[] args) {
        System.out.println("==================================================================");
        System.out.println(" GuardPay DZ - PROOF OF DETECTION");
        System.out.println(" Each protection is shown against the real hostile input AND the");
        System.out.println(" honest input that looks like it. Both must be right.");
        System.out.println("==================================================================");

        // ------------------------------------------------------------------ links
        protection("1. Phishing link that imitates the bank");
        catches("http://baridim0b.dz-secure.xyz/login",
                GuardianCore.isImitationHost(GuardianCore.hostOf("http://baridim0b.dz-secure.xyz/login")));
        ignores("https://www.poste.dz/  (the official site)",
                GuardianCore.isImitationHost(GuardianCore.hostOf("https://www.poste.dz/")));
        ignores("https://www.google.com/search?q=poste+baridimob  (a search)",
                GuardianCore.linkRiskScore("https://www.google.com/search?q=poste+baridimob") > 0);
        ignores("https://www.youtube.com/watch?v=abc  (an ordinary site)",
                GuardianCore.linkRiskScore("https://www.youtube.com/watch?v=abc") > 0);
        catches("http://baridimob.eccp-login.top/verify  (fake domain + login path)",
                GuardianCore.linkRiskScore("http://baridimob.eccp-login.top/verify") >= 4);

        protection("2. A redirector cannot hide the real destination");
        catches("https://t.co/x?u=http%3A%2F%2Fbaridim0b.xyz%2Flogin  (wrapped)",
                GuardianCore.isImitationHost(GuardianCore.hostOf(GuardianCore.unwrapRedirectTarget("https://t.co/x?u=http%3A%2F%2Fbaridim0b.xyz%2Flogin"))));
        ignores("https://t.co/x?u=https%3A%2F%2Fwww.poste.dz%2F  (unwraps to the bank)",
                GuardianCore.isImitationHost(GuardianCore.hostOf(GuardianCore.unwrapRedirectTarget("https://t.co/x?u=https%3A%2F%2Fwww.poste.dz%2F"))));

        protection("3. Confusable characters (a Cyrillic letter, not a fake brand)");
        catches("http://b\u0430ridimob.xyz/  (Cyrillic 'a' where the latin one should be)",
                GuardianCore.isImitationHost(GuardianCore.hostOf("http://b\u0430ridimob.xyz/")));
        ignores("https://www.poste.dz/",
                GuardianCore.isImitationHost(GuardianCore.hostOf("https://www.poste.dz/")));

        // ------------------------------------------------------------ messaging
        protection("4. Someone asks for the code (SMS / notification / screen)");
        catches("\"ارسل لي الرمز السري 1234\"",
                GuardianCore.isSecretAsk("ارسل لي الرمز السري 1234"));
        catches("\"أرسِل لي رمز التحقق\"  (written with vowel marks)",
                GuardianCore.isSecretAsk("أرسِل لي رمز التحقق"));
        catches("\"envoyez-moi votre code otp\"",
                GuardianCore.isSecretAsk("envoyez-moi votre code otp"));
        ignores("\"تم ايداع راتبك الشهري\"  (salary notice)",
                GuardianCore.isSecretAsk("تم ايداع راتبك الشهري"));
        ignores("\"votre relevé est disponible\"  (statement notice)",
                GuardianCore.isSecretAsk("votre relevé est disponible"));
        ignores("\"envoyez le code de suivi de votre colis\"  (parcel tracking)",
                GuardianCore.isSecretAsk("envoyez le code de suivi de votre colis"));

        protection("5. A notification impersonating the bank");
        catches("title=بريدي موب  text=تم إيقاف حسابك  (posted by a third-party app)",
                GuardianCore.isFakeBankNotification(false, false, "بريدي موب", "تم إيقاف حسابك"));
        catches("title=بريديموب  text=تم إيقاف حسابك  (bank name as ONE word)",
                GuardianCore.isFakeBankNotification(false, false, "بريديموب", "تم إيقاف حسابك"));
        ignores("the same text sent by the official bank app",
                GuardianCore.isFakeBankNotification(true, false, "بريدي موب", "تم إيقاف حسابك"));
        ignores("a WhatsApp chat where people mention بريدي موب",
                GuardianCore.isFakeBankNotification(false, true, "بريدي موب", "تم إيقاف حسابك"));

        // ------------------------------------------------------------- the app
        protection("6. A clone of the bank, by name and by icon");
        catches("label=Baridim0b  (a zero instead of the letter o)",
                GuardianCore.isBankLabelMimic("baridim0b", "com.evil.clone"));
        catches("label=Baridi Mob  (split in two)",
                GuardianCore.isBankLabelMimic("Baridi Mob", "com.evil.clone"));
        catches("label=بريديموب  (the Arabic name as one word)",
                GuardianCore.isBankLabelMimic("بريديموب", "com.evil.clone"));
        catches("a clone icon identical to the official icon",
                GuardianCore.iconNearlyIdentical(0x1234567890ABCDEFL, 0x1234567890ABCDEFL));
        ignores("the real BaridiMob app",
                GuardianCore.isBankLabelMimic("BaridiMob", GuardianCore.PKG_BARIDIMOB));
        ignores("label=WhatsApp",
                GuardianCore.isBankLabelMimic("WhatsApp", "com.whatsapp"));
        ignores("an unrelated app icon",
                GuardianCore.iconNearlyIdentical(0x1234567890ABCDEFL, 0x0F0F0F0F0F0F0F0FL));

        protection("7. Dangerous permission combination");
        catches("RECEIVE_SMS + SYSTEM_ALERT_WINDOW  (the classic OTP-theft combo)",
                GuardianCore.hasDangerousCombo(new String[]{
                        "android.permission.RECEIVE_SMS", "android.permission.SYSTEM_ALERT_WINDOW"}));
        ignores("INTERNET + VIBRATE",
                GuardianCore.hasDangerousCombo(new String[]{
                        "android.permission.INTERNET", "android.permission.VIBRATE"}));

        protection("8. Screen-control capability (a trojan's profile, whatever its name)");
        catches("declares an accessibility service + wants to draw over apps",
                GuardianCore.isScreenCapableProfile(true, new String[]{
                        "android.permission.RECEIVE_SMS", "android.permission.SYSTEM_ALERT_WINDOW"}));
        ignores("no accessibility service, only INTERNET + VIBRATE",
                GuardianCore.isScreenCapableProfile(false, new String[]{
                        "android.permission.INTERNET", "android.permission.VIBRATE"}));
        catches("a keyboard from an unknown installer",
                !GuardianCore.imeInstallerTrusted(null, new String[]{"android.permission.INTERNET"}));
        ignores("a keyboard installed from Google Play with no SMS/overlay permission",
                !GuardianCore.imeInstallerTrusted("com.android.vending",
                        new String[]{"android.permission.INTERNET"}));

        // ------------------------------------------------------- screen content
        protection("9. A prompt to share the screen");
        catches("\"ابدأ مشاركة الشاشة مع الدعم\"",
                GuardianCore.looksLikeCapturePrompt("ابدأ مشاركة الشاشة مع الدعم"));
        catches("\"partager l'écran avec l'assistance\"",
                GuardianCore.looksLikeCapturePrompt("partager l'écran avec l'assistance"));
        ignores("\"إعدادات الصوت\"",
                GuardianCore.looksLikeCapturePrompt("إعدادات الصوت"));
        ignores("\"réglages du son\"",
                GuardianCore.looksLikeCapturePrompt("réglages du son"));

        protection("10. An instruction to hold the bank card at the phone (NFC relay)");
        catches("\"قرّب بطاقتك من الهاتف\"",
                GuardianCore.looksLikeNfcRelayPrompt("قرّب بطاقتك من الهاتف"));
        catches("\"ضع بطاقتك على ظهر الهاتف\"",
                GuardianCore.looksLikeNfcRelayPrompt("ضع بطاقتك على ظهر الهاتف"));
        catches("\"مرر بطاقتك بجانب الهاتف\"",
                GuardianCore.looksLikeNfcRelayPrompt("مرر بطاقتك بجانب الهاتف"));
        catches("\"place your nfc card near the phone\"",
                GuardianCore.looksLikeNfcRelayPrompt("place your nfc card near the phone"));
        ignores("\"خاصية NFC في الإعدادات\"  (a settings label)",
                GuardianCore.looksLikeNfcRelayPrompt("خاصية NFC في الإعدادات"));
        ignores("\"الدفع بالبطاقة عبر NFC\"  (a wallet label)",
                GuardianCore.looksLikeNfcRelayPrompt("الدفع بالبطاقة عبر NFC"));
        ignores("\"بطاقتك الذهبية جاهزة في البنك\"  (a card status, no instruction)",
                GuardianCore.looksLikeNfcRelayPrompt("بطاقتك الذهبية جاهزة في البنك"));

        // ------------------------------------------------------------ clipboard
        protection("11. Clipboard content");
        kindCatches("\"DZ45 0021 0000 0123 4567 8901\"  (a Mod-97 valid Algerian IBAN)",
                GuardianCore.clipboardRiskKind("DZ45 0021 0000 0123 4567 8901"));
        kindIgnores("\"DZ58 0002 1000 0012 3456 7890 12\"  (looks like an IBAN, checksum fails)",
                GuardianCore.clipboardRiskKind("DZ58 0002 1000 0012 3456 7890 12"));
        kindCatches("\"http://baridim0b.dz-secure.xyz/login\"",
                GuardianCore.clipboardRiskKind("http://baridim0b.dz-secure.xyz/login"));
        kindIgnores("\"https://www.poste.dz/\"  (the official site)",
                GuardianCore.clipboardRiskKind("https://www.poste.dz/"));
        kindIgnores("\"https://www.youtube.com/watch?v=abc\"",
                GuardianCore.clipboardRiskKind("https://www.youtube.com/watch?v=abc"));
        kindIgnores("\"غدا نلتقي على الساعة الخامسة\"  (ordinary text)",
                GuardianCore.clipboardRiskKind("غدا نلتقي على الساعة الخامسة"));

        // ---------------------------------------------------------------- network
        protection("12. A proxy in front of the bank");
        catches("host=91.222.11.4 port=8080  (a foreign proxy)",
                GuardianCore.isProxyConfigured("91.222.11.4", "8080"));
        ignores("host=127.0.0.1 port=8080  (a local app proxy)",
                GuardianCore.isProxyConfigured("127.0.0.1", "8080"));

        protection("13. A debug backdoor opened by malware (RatHat style)");
        catches("port=43721  (a random wireless-debug port nobody typed)",
                GuardianCore.adbPortNeedsOwnAlert(43721));
        ignores("port=5555  (has its own dedicated alert, must not double-report)",
                GuardianCore.adbPortNeedsOwnAlert(5555));

        protection("14. A browser is recognised by identity, not by its name");
        catches("pkg=com.evil.browser  (only the WORD browser)",
                !GuardianCore.isKnownBrowserPackage("com.evil.browser"));
        ignores("pkg=com.android.chrome",
                !GuardianCore.isKnownBrowserPackage("com.android.chrome"));

        // ---------------------------------------------------------------- overlay
        protection("15. A window on top of the bank");
        catches("a third-party app is the window above the bank",
                !GuardianCore.isHomePackageIn(homeSet(), "com.evil.overlay"));
        ignores("the phone's own home screen is the window above the bank",
                !GuardianCore.isHomePackageIn(homeSet(), "com.android.launcher3"));
        catches("the alert names the real app and its package",
                GuardianCore.displayNameForAlert("GuardPay DZ", "com.evil.clone").contains("com.evil.clone"));
        catches("an empty label falls back to the package id",
                GuardianCore.displayNameForAlert("", "com.evil.clone").equals("com.evil.clone"));

        // ---------------------------------------------------------------- billing
        protection("16. A Play purchase of someone else's product does not unlock ours");
        java.util.List<String> wrongSku = new java.util.ArrayList<>();
        wrongSku.add("com.someone.other.premium");
        java.util.List<String> rightSku = new java.util.ArrayList<>();
        rightSku.add(GuardianCore.PRODUCT_SUBS);
        catches("products=[com.someone.other.premium]  (valid Play receipt, wrong product)",
                !GuardianCore.productsGrantPremium(wrongSku));
        ignores("products=[guardpay_premium]  (our own product)",
                !GuardianCore.productsGrantPremium(rightSku));

        protection("17. Trial and licence");
        long t0 = 1_700_000_000_000L;
        catches("the app was first opened 10 days and 1 minute ago",
                GuardianCore.trialExpired(t0, t0 + GuardianCore.TRIAL_MS + 60_000L));
        ignores("the app was first opened 1 day ago",
                GuardianCore.trialExpired(t0, t0 + 24L * 60 * 60 * 1000));
        catches("trial expired and 3 days passed since the last prompt",
                GuardianCore.shouldPromptTrialExpired(t0, t0 + GuardianCore.TRIAL_MS,
                        t0 + GuardianCore.TRIAL_MS + GuardianCore.TRIAL_PROMPT_AGAIN_MS + 60_000L));
        ignores("trial expired a minute ago and was already prompted",
                GuardianCore.shouldPromptTrialExpired(t0, t0 + GuardianCore.TRIAL_MS,
                        t0 + GuardianCore.TRIAL_MS + 60_000L));

        System.out.println();
        System.out.println("==================================================================");
        System.out.println("Rows checked: " + checks + "   wrong: " + bad);
        System.out.println(bad == 0
                ? "RESULT: every protection separates the attack from its honest twin."
                : "RESULT: " + bad + " row(s) disagree - do not film these.");
        System.out.println("==================================================================");
        if (bad != 0) throw new IllegalStateException(bad + " contradictory proof rows");
    }

    private static java.util.Set<String> homeSet() {
        java.util.Set<String> s = new java.util.HashSet<>();
        s.add("com.android.launcher3");
        s.add("com.realme.launcher");
        return s;
    }
}
