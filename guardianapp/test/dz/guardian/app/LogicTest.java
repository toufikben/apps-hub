package dz.guardian.app;

import java.util.Arrays;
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
        // "pin" is a whole English word, not a substring: matching it inside "opinion",
        // "spinner" and "pins" made ordinary mail fire "someone is asking for your secret".
        check("secret-benign-opinion", !GuardianCore.isSecretAsk("please share your opinion about the new app"));
        check("secret-benign-opinion-poll", !GuardianCore.isSecretAsk("send me the opinion poll"));
        check("secret-benign-spinner", !GuardianCore.isSecretAsk("share the spinner result with the team"));
        check("secret-benign-pins", !GuardianCore.isSecretAsk("share your pins and needles story"));
        check("secret-benign-petition", !GuardianCore.isSecretAsk("petition: say no to pin"));
        check("secret-benign-fr-opinion", !GuardianCore.isSecretAsk("merci de partager votre opinion sur notre service"));
        // The real request must still fire, in every form it is written.
        check("secret-real-pin", GuardianCore.isSecretAsk("share the pin now"));
        check("secret-real-pin-verb", GuardianCore.isSecretAsk("give me your pin"));
        check("secret-real-otp-en", GuardianCore.isSecretAsk("send me the otp code"));
        check("secret-real-otp-punct", GuardianCore.isSecretAsk("envoyez-moi votre code otp"));
        check("secret-real-confirm-fr", GuardianCore.isSecretAsk("envoyez le code de confirmation"));
        // Arabic glues the article and the conjunction onto the noun; that must keep working.
        check("secret-ar-waw-prefixed", GuardianCore.isSecretAsk("\u0648\u0627\u0631\u0633\u0644 \u0644\u064a \u0631\u0645\u0632 \u0627\u0644\u062a\u062d\u0642\u0642"));
        check("imit-poste-fake", GuardianCore.isImitationHost("poste-dz-secure.test"));
        check("imit-baridimob", GuardianCore.isImitationHost("baridimob-update.test"));
        check("imit-shortener-not-imitation", !GuardianCore.isImitationHost("bit.ly"));
        check("anon-shortener", GuardianCore.isAnonymizedHost("bit.ly"));
        check("official-poste", !GuardianCore.isImitationHost("www.poste.dz"));
        check("official-eccp", !GuardianCore.isImitationHost("eccp.poste.dz"));
        check("benign-example", !GuardianCore.isImitationHost("example.com"));
        check("imit-typosquat", GuardianCore.isImitationHost("p0ste-dz.test"));
        check("imit-ip-not-imitation", !GuardianCore.isImitationHost("192.168.0.1"));
        check("anon-ip", GuardianCore.isAnonymizedHost("192.168.0.1"));
        check("imit-puny-bank-kept", GuardianCore.isImitationHost("xn--poste-9na.test"));
        // A hidden host is a risk factor, not an accusation. The clipboard and the
        // notification path now say phishing only when the host imitates the bank.
        check("anon-plain-domain", !GuardianCore.isAnonymizedHost("example.com"));
        check("anon-null", !GuardianCore.isAnonymizedHost(null));
        check("clip-shortener-alone-clean", GuardianCore.clipboardRiskKind("https://bit.ly/abc123") == null);
        check("clip-shortener-bank-yes", "LINK".equals(GuardianCore.clipboardRiskKind("https://bit.ly/eccp-login")));
        check("clip-ip-alone-clean", GuardianCore.clipboardRiskKind("http://192.168.0.1/admin") == null);
        check("clip-imitation-yes", "LINK".equals(GuardianCore.clipboardRiskKind("https://poste-dz-secure.test/login")));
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
        check("ime-google-prefix-spoof", !GuardianCore.isKnownImePackage("com.google.android.inputmethod.anything"));
        check("ime-aosp-prefix-spoof", !GuardianCore.isKnownImePackage("com.android.inputmethod.evil"));
        check("ime-unreadable-no-alert", !GuardianCore.shouldAlertUnknownIme(null, false));
        check("ime-empty-no-alert", !GuardianCore.shouldAlertUnknownIme("", false));
        check("ime-blank-no-alert", !GuardianCore.shouldAlertUnknownIme("   ", false));
        check("ime-unknown-alerts", GuardianCore.shouldAlertUnknownIme("com.evil.keyboard", false));
        check("ime-known-no-alert", !GuardianCore.shouldAlertUnknownIme("com.google.android.inputmethod.latin", true));
        check("trial-fresh", !GuardianCore.trialExpired(0, 99999999999L));
        check("trial-day5", !GuardianCore.trialExpired(1000000L, 1000000L + 5L * 24 * 3600 * 1000));
        check("trial-day11", GuardianCore.trialExpired(1000000L, 1000000L + 11L * 24 * 3600 * 1000));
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
        // Round 10: a copied link usually carries no scheme. Every one of these returned
        // null before the fix, which made the app say "no dangerous pattern" about a
        // phishing address it had never actually judged.
        check("clip-noscheme-bank", "LINK".equals(GuardianCore.clipboardRiskKind("baridimob-secure-login.dz-verify.top/account")));
        check("clip-noscheme-hyphen", "LINK".equals(GuardianCore.clipboardRiskKind("www.poste-dz-secure.xyz/verify")));
        check("clip-noscheme-sub", "LINK".equals(GuardianCore.clipboardRiskKind("eccp.poste.eccp-login.top")));
        check("clip-noscheme-shortener", "LINK".equals(GuardianCore.clipboardRiskKind("bit.ly/eccp-login")));
        check("clip-noscheme-bareip", "LINK".equals(GuardianCore.clipboardRiskKind("192.168.1.9/baridimob")));
        // ...but ordinary prose and innocent look-alikes must stay clean, or the check
        // becomes noise the user learns to ignore.
        check("clip-noscheme-prose", GuardianCore.clipboardRiskKind("j'ouvre poste.fr demain matin") == null);
        check("clip-noscheme-official", GuardianCore.clipboardRiskKind("eccp.poste.dz") == null);
        check("clip-noscheme-version", GuardianCore.clipboardRiskKind("version 1.2.3 stable, lance 22h30") == null);
        check("clip-noscheme-shortener-alone", GuardianCore.clipboardRiskKind("bit.ly/abc123") == null);
        check("clip-noscheme-search", GuardianCore.clipboardRiskKind("google.com/search?q=poste") == null);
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
        // A label must NAME the bank. Substrings of ordinary words (accept, mail) are not
        // an imitation, and the two common Arabic words no longer accuse a mail or loyalty app.
        check("mimic-label-substring-no", !GuardianCore.isBankLabelMimic("Accept Pro", "com.example.accept"));
        check("mimic-label-ar-common-no", !GuardianCore.isBankLabelMimic("بريدي", "com.example.mail"));
        check("mimic-label-ar-gold-no", !GuardianCore.isBankLabelMimic("الذهبية", "com.example.gold"));
        check("mimic-label-ar-full-yes", GuardianCore.isBankLabelMimic("بريدي موب", "com.example.f"));
        check("mimic-label-null", !GuardianCore.isBankLabelMimic(null, "com.example.f"));
        check("mimic-label-null-pkg", !GuardianCore.isBankLabelMimic("BaridiMob", null));
        check("fakebank-notif-yes", GuardianCore.isFakeBankNotification(false, false, "baridimob", "تم إيقاف حسابك تحقق الآن"));
        check("fakebank-notif-trusted", !GuardianCore.isFakeBankNotification(true, false, "baridimob", "تم إيقاف حسابك تحقق الآن"));
        check("fakebank-notif-benign", !GuardianCore.isFakeBankNotification(false, false, "بريدي موب", "وصلتك حوالة جديدة"));
        check("fakebank-notif-nobank", !GuardianCore.isFakeBankNotification(false, false, "اشتراكك", "تم إيقاف الاشتراك تحقق الآن"));
        check("fakebank-notif-fr", GuardianCore.isFakeBankNotification(false, false, "baridimob", "compte bloqué, vérifiez vite"));
        check("fakebank-notif-bodyonly", !GuardianCore.isFakeBankNotification(false, false, "opencode chat", "نتحقق من baridimob الآن تحقق"));
        check("fakebank-notif-messagecat", !GuardianCore.isFakeBankNotification(false, true, "baridimob", "تم إيقاف حسابك"));
        check("fakebank-notif-titleonly", GuardianCore.isFakeBankNotification(false, false, "baridimob", "تم إيقاف حسابك"));
        // The title brand test is now whole-word for latin tokens: an ordinary notification
        // whose title merely contains the letters "ccp" is not impersonating the bank.
        check("fakebank-title-word-yes", GuardianCore.titleNamesBank("baridimob"));
        check("fakebank-title-eccp", GuardianCore.titleNamesBank("eccp alerte"));
        check("fakebank-title-ccp-word", GuardianCore.titleNamesBank("ccp: action requise"));
        check("fakebank-title-substring-no", !GuardianCore.titleNamesBank("accept cp"));
        check("fakebank-title-null", !GuardianCore.titleNamesBank(null));
        check("secret-proximity", GuardianCore.isSecretAsk("أعطني الرمز من فضلك الآن".toLowerCase(Locale.ROOT)));
        check("secret-benign-code", !GuardianCore.isSecretAsk("الرمز البريدي لمدينتي هو 16000"));
        // "code" is not a secret noun by itself: a delivery notice or a promo code plus
        // "envoyez" is ordinary trade language, not an OTP request.
        check("secret-tracking-code-clean", !GuardianCore.isSecretAsk("envoyez le code de suivi de votre colis"));
        check("secret-promo-code-clean", !GuardianCore.isSecretAsk("envoyez le code promo pour profiter"));
        check("secret-otp-fr-still", GuardianCore.isSecretAsk("envoyez le code otp maintenant"));
        check("secret-pin-fr-still", GuardianCore.isSecretAsk("donnez-moi le pin de votre carte"));
        check("secret-code-verify-fr", GuardianCore.isSecretAsk("communiquez le code de vérification"));
        check("secret-null", !GuardianCore.isSecretAsk(null));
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
        // Round 10: a bank WORD in a domain is not an accusation. These are real, ordinary
        // sites that a newspaper/telecom reader can legitimately open; flagging them was the
        // same false alarm that trained the user to ignore the genuine one.
        check("fp-lemonde-poste", GuardianCore.linkRiskScore("https://www.lemonde-poste.fr/article") == 0);
        check("fp-ma-poste-info", GuardianCore.linkRiskScore("https://blog.ma-poste-info.com") == 0);
        check("fp-eccp-review", GuardianCore.linkRiskScore("https://www.eccp-banking-review.com/news") == 0);
        check("fp-poste-maroc", GuardianCore.linkRiskScore("https://www.poste-maroc.ma") == 0);
        check("fp-algerie-poste-actu", GuardianCore.linkRiskScore("https://news.algerie-poste-actu.com") == 0);
        check("fp-laposte-fr", GuardianCore.linkRiskScore("https://www.laposte.fr/suivi") == 0);
        check("fp-bankword-in-path", GuardianCore.linkRiskScore("https://stackoverflow.com/questions/1-poste-2") == 0);
        check("fp-baridi-community", GuardianCore.linkRiskScore("https://forum.baridi-community.dz") == 0);
        // ...while every lure shape is still caught.
        check("lure-poste-secure", GuardianCore.isSuspiciousLinkText("https://www.secure-poste.xyz"));
        check("lure-baridimob-login", GuardianCore.isSuspiciousLinkText("https://www.baridimob-login.dz"));
        check("lure-poste-verif", GuardianCore.isSuspiciousLinkText("https://algerie-poste-verif.top"));
        check("lure-eccp-secure", GuardianCore.isSuspiciousLinkText("https://eccp-secure.top"));
        check("lure-m-poste-secure", GuardianCore.isSuspiciousLinkText("https://m-poste-secure.xyz"));
        // A hyphenated host must be extracted WHOLE, not split into invented domains.
        check("extract-keeps-hyphen-domain",
                GuardianCore.extractUrls("https://baridimob-secure-login.dz-verify.top/account")
                        .contains("https://baridimob-secure-login.dz-verify.top/account"));
        check("extract-no-fragment", GuardianCore.extractUrls("www.poste-dz-secure.xyz/verify")
                .stream().noneMatch(u -> u.equals("www.poste")));
        // Round 10: the notification body used its own "https?://" pattern, so a lure written
        // without a scheme - which is how people forward them - was never examined. The
        // notification path must now judge the same text the screen and clipboard judge.
        check("notif-schemeless-lure", GuardianCore.extractUrls(
                "خدمة البريد: baridimob-secure-login.dz-verify.top/account")
                .stream().anyMatch(GuardianCore::isSuspiciousLinkText));
        check("notif-schemeless-clean", GuardianCore.extractUrls(
                "خدمة البريد: eccp.poste.dz متاحة الآن")
                .stream().noneMatch(GuardianCore::isSuspiciousLinkText));
        // Round 10: the audit page was written in Arabic only, so a French phone showed an
        // Arabic report and the French phrases already present in the danger predicate could
        // never match. The predicate is shared now, so it must recognise BOTH languages and
        // must never promote a "nothing found" line into the attention section.
        check("audit-danger-ar-proxy", GuardianCore.auditLineIsDanger("بروكسي نظام عام مفعّل (1.2.3.4:8080) — إن لم تضبطه أنت فاعتبر الجهاز مخترقاً"));
        check("audit-danger-fr-proxy", GuardianCore.auditLineIsDanger("Proxy système global actif (1.2.3.4:8080) — si ce n'est pas vous, vérifiez-le"));
        check("audit-danger-fr-revoir", GuardianCore.auditLineIsDanger("Services d'accessibilité tiers (à revoir) : [Foo]"));
        check("audit-danger-fr-mimic", GuardianCore.auditLineIsDanger("Application imitant le nom de la banque : [BaridiMob Plus]"));
        check("audit-danger-fr-signature", GuardianCore.auditLineIsDanger("BaridiMob : ATTENTION — ce n'est pas l'application officielle (signature différente : AB)"));
        check("audit-clean-ar-nothing", !GuardianCore.auditLineIsDanger("خدمات وصول لأطراف أخرى (راجعها): لا شيء غريب"));
        check("audit-clean-fr-nothing", !GuardianCore.auditLineIsDanger("Services d'accessibilité tiers (à revoir) : rien d'inhabituel"));
        check("audit-clean-fr-sms-none", !GuardianCore.auditLineIsDanger("Application SMS par défaut : (aucune)"));
        check("audit-clean-official-sign", !GuardianCore.auditLineIsDanger("BaridiMob : signature officielle"));
        check("audit-clean-ar-official-sign", !GuardianCore.auditLineIsDanger("BaridiMob: التوقيع يطابق الرسمي"));

        check("link-redirect-to-fake", GuardianCore.isSuspiciousLinkText("https://www.google.com/url?q=https://poste-dz-secure.test/login"));
        check("link-redirect-to-official-zero", GuardianCore.linkRiskScore("https://www.google.com/url?q=https://www.poste.dz/") == 0);
        check("extract-fake-in-arabic", GuardianCore.extractUrls("اضغط هنا https://poste-dz-secure.test/login الآن").stream().anyMatch(GuardianCore::isSuspiciousLinkText));
        check("extract-official-benign", GuardianCore.extractUrls("الموقع الرسمي www.poste.dz/login").stream().noneMatch(GuardianCore::isSuspiciousLinkText));
        check("extract-none", GuardianCore.extractUrls("لا روابط هنا إطلاقا").isEmpty());
        check("extract-bare-domain", GuardianCore.extractUrls("رابط baridimob-verify.xyz/x").stream().anyMatch(GuardianCore::isSuspiciousLinkText));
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
        check("adbport-5555-own-alert", !GuardianCore.adbPortNeedsOwnAlert(5555));
        check("adbport-other-alert", GuardianCore.adbPortNeedsOwnAlert(4444));
        check("adbport-40000-alert", GuardianCore.adbPortNeedsOwnAlert(40000));
        check("adbport-0-alert", GuardianCore.adbPortNeedsOwnAlert(0));
        check("nfc-relay-ar", GuardianCore.looksLikeNfcRelayPrompt("ضع البطاقة الذهبية قرب الهاتف"));
        check("nfc-relay-en", GuardianCore.looksLikeNfcRelayPrompt("hold your card near your phone"));
        check("nfc-benign", !GuardianCore.looksLikeNfcRelayPrompt("بطاقتك الذهبية جاهزة في البنك"));
        // "NFC" next to a card word is not a lure by itself: ordinary phone settings and
        // wallet screens say exactly that. An instruction to move the card must be present.
        check("nfc-benign-settings-fr", !GuardianCore.looksLikeNfcRelayPrompt("nfc et paiement par carte"));
        check("nfc-benign-wallet-fr", !GuardianCore.looksLikeNfcRelayPrompt("payer par carte avec nfc"));
        check("nfc-benign-wallet-en", !GuardianCore.looksLikeNfcRelayPrompt("nfc card not supported on this device"));
        check("nfc-still-lure-fr", GuardianCore.looksLikeNfcRelayPrompt("approchez votre carte du t\u00e9l\u00e9phone nfc"));
        check("nfc-still-lure-en", GuardianCore.looksLikeNfcRelayPrompt("place your nfc card near the phone"));
        // Arabic is written with optional vowel marks and inflects every word. These are the
        // literal lures a card-relay app shows; the old fixed-phrase list read the two most
        // natural ones as clean.
        check("nfc-ar-possessive", GuardianCore.looksLikeNfcRelayPrompt("\u0642\u0631\u0651\u0628 \u0628\u0637\u0627\u0642\u062a\u0643 \u0645\u0646 \u0627\u0644\u0647\u0627\u062a\u0641"));
        check("nfc-ar-card-back", GuardianCore.looksLikeNfcRelayPrompt("\u0636\u0639 \u0628\u0637\u0627\u0642\u062a\u0643 \u0639\u0644\u0649 \u0638\u0647\u0631 \u0627\u0644\u0647\u0627\u062a\u0641"));
        check("nfc-ar-beside-phone", GuardianCore.looksLikeNfcRelayPrompt("\u0645\u0631\u0631 \u0628\u0637\u0627\u0642\u062a\u0643 \u0628\u062c\u0627\u0646\u0628 \u0627\u0644\u0647\u0627\u062a\u0641"));
        check("nfc-ar-possessive-no-marks", GuardianCore.looksLikeNfcRelayPrompt("\u0642\u0631\u0628 \u0628\u0637\u0627\u0642\u062a\u0643 \u0645\u0646 \u0627\u0644\u0647\u0627\u062a\u0641"));
        // Card word without a hold/place verb is not a lure, however close the phone is.
        check("nfc-ar-card-status-only", !GuardianCore.looksLikeNfcRelayPrompt("\u0628\u0637\u0627\u0642\u062a\u0643 \u0627\u0644\u0630\u0647\u0628\u064a\u0629 \u062c\u0627\u0647\u0632\u0629 \u0641\u064a \u0627\u0644\u0628\u0646\u0643"));
        check("nfc-ar-wallet-no-verb", !GuardianCore.looksLikeNfcRelayPrompt("\u0627\u0644\u062f\u0641\u0639 \u0628\u0627\u0644\u0628\u0637\u0627\u0642\u0629 \u0639\u0628\u0631 nfc \u0641\u064a \u0627\u0644\u0647\u0627\u062a\u0641"));
        // A request for a code typed with harakat matched nothing before.
        check("secret-ar-vocalized", GuardianCore.isSecretAsk("\u0623\u0631\u0633\u0650\u0644 \u0644\u064a \u0631\u0645\u0632 \u0627\u0644\u062a\u062d\u0642\u0642"));
        check("secret-ar-vocalized-benign", !GuardianCore.isSecretAsk("\u062a\u0645 \u0627\u064a\u062f\u0627\u0639 \u0631\u0627\u062a\u0628\u0643 \u0627\u0644\u0634\u0647\u0631\u064a"));
        // The Arabic bank name written as ONE word escaped name-mimicry detection entirely.
        check("mimic-ar-one-word", GuardianCore.isBankLabelMimic("\u0628\u0631\u064a\u062f\u064a\u0645\u0648\u0628", "com.example.oneword"));
        check("mimic-ar-one-word-vocalized", GuardianCore.isBankLabelMimic("\u0628\u0631\u064a\u062f\u0650\u064a\u0645\u0648\u0628", "com.example.onewordv"));
        check("mimic-ar-one-word-benign", !GuardianCore.isBankLabelMimic("\u0628\u0631\u064a\u062f", "com.example.mailonly"));
        check("notif-ar-one-word-title", GuardianCore.titleNamesBank("\u0628\u0631\u064a\u062f\u064a\u0645\u0648\u0628"));
        check("hijack-claimant", GuardianCore.isLinkHijackClaimant("com.evil.bankclone", "dz.guardian.app"));
        check("hijack-browser-excluded", !GuardianCore.isLinkHijackClaimant("com.android.chrome", "dz.guardian.app"));
        check("hijack-bank-excluded", !GuardianCore.isLinkHijackClaimant(GuardianCore.PKG_BARIDIMOB, "dz.guardian.app"));
        check("browser-known", GuardianCore.isKnownBrowserPackage("org.mozilla.firefox"));
        check("browser-chrome", GuardianCore.isKnownBrowserPackage("com.android.chrome"));
        check("browser-vendor-segment", GuardianCore.isKnownBrowserPackage("com.google.android.browser"));
        check("browser-spoof-substring-no", !GuardianCore.isKnownBrowserPackage("com.evil.browser"));
        check("browser-spoof-chrome-no", !GuardianCore.isKnownBrowserPackage("com.evil.chrome"));
        check("browser-spoof-opera-no", !GuardianCore.isKnownBrowserPackage("net.fake.opera.app"));
        check("browser-spoof-hijack", GuardianCore.isLinkHijackClaimant("com.evil.browser", "dz.guardian.app"));
        check("imit-confusable", GuardianCore.isImitationHost("p\u043este-dz.test"));
        // A Cyrillic р is a latin p. Mapping it to x made "роste.dz" normalize to "xoste.dz"
        // and the brand token vanished - the exact substitution an attacker uses.
        check("confusable-cyr-er-is-p", GuardianCore.normalizeConfusables("p\u043este").equals("poste"));
        check("confusable-cyr-ha-is-x", GuardianCore.normalizeConfusables("\u0445erox").equals("xerox"));
        check("confusable-cyr-e-is-e", GuardianCore.normalizeConfusables("\u0435ccp").equals("eccp"));
        check("confusable-digit-zero", GuardianCore.normalizeConfusables("p0ste").equals("poste"));
        check("imit-cyr-er-brand", GuardianCore.isImitationHost("p\u043este-secure.test"));
        // Whole tokens only: compostelle contains the letters of poste but is a French town,
        // and accusing it of impersonating the bank was a false alarm on an ordinary site.
        check("imit-compostelle-benign", !GuardianCore.isImitationHost("compostelle.fr"));
        check("imit-compostelle-benign-2", !GuardianCore.isImitationHost("www.compostelle.com"));
        check("imit-poste-token-still", GuardianCore.isImitationHost("poste-dz-secure.test"));
        check("imit-ccp-token", GuardianCore.isImitationHost("ccp-verify.test"));
        // The notification listener feeds URLs that still carry their scheme; the pure scorer
        // expects a bare host. Both entry points must normalize identically, or a prefixed
        // URL scores its own scheme and can never match the official/benign lists.
        check("host-prefixed-strips-scheme", "poste.dz".equals(GuardianCore.hostOf("https://poste.dz/home")));
        check("host-prefixed-official-benign", GuardianCore.isOfficialOrSafeHost(GuardianCore.hostOf("https://www.poste.dz/a")));
        check("host-prefixed-imitation", GuardianCore.isImitationHost(GuardianCore.hostOf("https://poste-dz-secure.xyz/verify")));
        check("clip-suspicious-link2", "LINK".equals(GuardianCore.clipboardRiskKind("رابطي https://poste-secure-login.xyz/verify")));
        check("ime-play-clean", GuardianCore.imeInstallerTrusted("com.android.vending", new String[]{"android.permission.INTERNET"}));
        check("ime-play-sms", !GuardianCore.imeInstallerTrusted("com.android.vending", new String[]{"android.permission.READ_SMS"}));
        check("ime-other-clean", !GuardianCore.imeInstallerTrusted("com.example.store", new String[]{"android.permission.INTERNET"}));
        check("capture-proximity-ar", GuardianCore.looksLikeCapturePrompt("هل تريد عرض شاشتك على هذا الجهاز؟"));
        check("capture-benign-screen", !GuardianCore.looksLikeCapturePrompt("شاشة الهاتف كبيرة ومريحة"));
        check("mimic-spaced", GuardianCore.isBankLabelMimic("Baridi Mob", "com.example.x"));
        check("mimic-zero", GuardianCore.isBankLabelMimic("Baridim0b", "com.example.x"));
        check("combo-sms-overlay", GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_SMS", "android.permission.SYSTEM_ALERT_WINDOW"}));
        check("combo-sms-only", !GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_SMS"}));
        check("combo-calllog-boot", !GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_CALL_LOG", "android.permission.RECEIVE_BOOT_COMPLETED"}));
        check("combo-sms-boot-alone", !GuardianCore.hasDangerousCombo(new String[]{"android.permission.READ_SMS", "android.permission.RECEIVE_BOOT_COMPLETED"}));
        check("combo-null", !GuardianCore.hasDangerousCombo(null));
        check("overlay-declared", GuardianCore.declaresOverlayPermission(new String[]{"android.permission.SYSTEM_ALERT_WINDOW"}));
        check("overlay-among-others", GuardianCore.declaresOverlayPermission(new String[]{"android.permission.INTERNET", "android.permission.SYSTEM_ALERT_WINDOW"}));
        check("overlay-not-declared", !GuardianCore.declaresOverlayPermission(new String[]{"android.permission.INTERNET"}));
        check("overlay-null", !GuardianCore.declaresOverlayPermission(null));
        check("overlay-empty", !GuardianCore.declaresOverlayPermission(new String[]{}));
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
        check("disclosure-a11y-ar-no-notification", !a11yAr.contains("إشعار"));
        check("disclosure-notif-en-no-accessibility", !notifEn.toLowerCase().contains("accessibility"));
        check("disclosure-notif-fr-no-accessibility", !notifFr.toLowerCase().contains("accessibilit"));
        check("disclosure-notif-ar-no-accessibility-service", !notifAr.contains("خدمة الوصول"));
        check("disclosure-notif-en-names-notification-texts", notifEn.contains("Notification texts"));
        check("disclosure-pref-keys-differ", !GuardianCore.disclosurePrefKey(GuardianCore.DISCLOSURE_A11Y)
                .equals(GuardianCore.disclosurePrefKey(GuardianCore.DISCLOSURE_NOTIF)));
        // Paid state must be re-verified against Play: a refunded/cancelled subscriber
        // used to keep paid alerts forever because only the paywall screen refreshed it.
        long nowMs = 1_700_000_000_000L;
        long dayMs = 24L * 60 * 60 * 1000;
        check("premium-off", !GuardianCore.premiumTrusted(false, false, nowMs, nowMs));
        check("premium-fresh-sub", GuardianCore.premiumTrusted(true, false, nowMs - dayMs, nowMs));
        check("premium-stale-sub", !GuardianCore.premiumTrusted(true, false, nowMs - 31 * dayMs, nowMs));
        check("premium-month-old-sub-still-trusted", GuardianCore.premiumTrusted(true, false, nowMs - 20 * dayMs, nowMs));
        check("premium-lifetime-never-expires", GuardianCore.premiumTrusted(true, true, nowMs - 400 * dayMs, nowMs));
        check("premium-never-checked", !GuardianCore.premiumTrusted(true, false, 0, nowMs));
        check("premium-lifetime-off-still-off", !GuardianCore.premiumTrusted(false, true, nowMs, nowMs));
        // Merge rule for a Play re-check where the two queries fail independently. The old
        // rule bailed out only when BOTH failed, so a failed subscription query plus a
        // successful lifetime query wrote a paying monthly subscriber down as free.
        check("merge-subs-failed-keeps-premium", GuardianCore.refreshedPremium(false, false, false, true));
        check("merge-subs-failed-lifetime-wins", GuardianCore.refreshedPremium(false, false, true, false));
        check("merge-subs-ok-downgrades", !GuardianCore.refreshedPremium(true, false, false, true));
        check("merge-subs-ok-active", GuardianCore.refreshedPremium(true, true, false, false));
        check("merge-lifetime-failed-keeps", GuardianCore.refreshedLifetime(false, false, true));
        check("merge-lifetime-ok-downgrades", !GuardianCore.refreshedLifetime(true, false, true));
        check("merge-lifetime-ok-active", GuardianCore.refreshedLifetime(true, true, false));
        // Health-card trial line must never tell a paying subscriber that their trial ended
        // (the health list and the paywall disagreed for a subscriber past day 10).
        check("trial-line-premium", GuardianCore.trialLine(true, true, 0).contains("نشط"));
        check("trial-line-paid-not-expired-wording", !GuardianCore.trialLine(true, true, 0).contains("منتهية"));
        check("trial-line-expired", GuardianCore.trialLine(false, true, 0).contains("منتهية"));
        check("trial-line-active", GuardianCore.trialLine(false, false, 4).contains("4"));
        // Clipboard listener is shared by MainActivity + both accessibility services; it must
        // survive until the LAST owner releases it, not the first one torn down.
        java.util.Set<String> owners = new java.util.HashSet<>();
        owners.add("main");
        owners.add("a11y_full");
        check("clip-needed-two-owners", GuardianCore.clipboardWatchStillNeeded(owners));
        owners.remove("main");
        check("clip-needed-last-owner", GuardianCore.clipboardWatchStillNeeded(owners));
        owners.remove("a11y_full");
        check("clip-released-all", !GuardianCore.clipboardWatchStillNeeded(owners));
        check("clip-released-null", !GuardianCore.clipboardWatchStillNeeded(null));
        // A blocked notification must not count as a delivered alert: when it did, the
        // cooldown stamp was written, notify() returned normally and the warning was lost
        // for the whole window while the app believed the user had been warned.
        check("alert-deliver-ok", GuardianCore.canDeliverAlert(true, true));
        check("alert-deliver-no-perm", !GuardianCore.canDeliverAlert(false, true));
        check("alert-deliver-disabled", !GuardianCore.canDeliverAlert(true, false));
        check("alert-deliver-both-blocked", !GuardianCore.canDeliverAlert(false, false));
        // The health alarm must not fire for an optional extra the user never opted into:
        // it used to raise "a protection is off" every 6h for the call-context permission,
        // which trains people to dismiss the alerts that actually matter.
        check("health-a11y-off", GuardianCore.healthNeedsAttention("مراقبة فتح البنوك (Accessibility): غير مفعّلة — فعّلها من الإعدادات"));
        check("health-notif-denied", GuardianCore.healthNeedsAttention("إذن عرض التنبيهات: غير ممنوح — التنبيهات قد لا تظهر"));
        check("health-battery", GuardianCore.healthNeedsAttention("إعفاء البطارية: غير مستثنى — قد تُقتل الخدمات في الخلفية على هذا الجهاز"));
        check("health-ok-line", !GuardianCore.healthNeedsAttention("فحص روابط ورسائل الإشعارات: مفعّل"));
        check("health-optional-skipped", !GuardianCore.healthNeedsAttention("حالة مكالمة (اختياري): غير ممنوح — ميزة سياق المكالمة معطلة بهدوء"));
        check("health-null", !GuardianCore.healthNeedsAttention(null));
        // A signed purchase proves Play sold something, not that it was ours.
        check("premium-prod-subs", GuardianCore.productsGrantPremium(Arrays.asList(GuardianCore.PRODUCT_SUBS)));
        check("premium-prod-lifetime", GuardianCore.productsGrantPremium(Arrays.asList(GuardianCore.PRODUCT_LIFETIME)));
        check("premium-prod-other", !GuardianCore.productsGrantPremium(Arrays.asList("some.other.sku")));
        check("premium-prod-empty", !GuardianCore.productsGrantPremium(Arrays.asList()));
        check("premium-prod-null", !GuardianCore.productsGrantPremium(null));
        // Unreadable clipboard is not a clean clipboard: saying "nothing dangerous" when the
        // read was blocked is a false reassurance inside a security app.
        check("clip-unreadable-ar", GuardianCore.clipboardVerdict(GuardianCore.CLIP_UNREADABLE, false).contains("تعذّرت"));
        check("clip-unreadable-fr", GuardianCore.clipboardVerdict(GuardianCore.CLIP_UNREADABLE, true).contains("impossible"));
        check("clip-clean-ar", GuardianCore.clipboardVerdict(null, false).contains("لا نمط خطير"));
        check("clip-clean-not-unreadable", !GuardianCore.clipboardVerdict(null, false).contains("تعذّرت"));
        check("clip-unreadable-distinct", !GuardianCore.clipboardVerdict(GuardianCore.CLIP_UNREADABLE, false)
                .equals(GuardianCore.clipboardVerdict(null, false)));
        check("clip-risk-ar", GuardianCore.clipboardVerdict("http_link", false).contains("تنبيه"));
        check("clip-risk-fr", GuardianCore.clipboardVerdict("http_link", true).contains("Alerte"));
        // The bank-open sentence must describe what was actually detected: three stamps used
        // to collapse into "an app that can see your screen", which is false for an app that
        // merely asked for SMS+overlay.
        String ratCap = GuardianCore.ratReasonWording("screencap", "AppX");
        String ratPerm = GuardianCore.ratReasonWording("dangerperms", "AppX");
        String ratCtl = GuardianCore.ratReasonWording("ratcontrol", "AppX");
        check("rat-cap-says-screen", ratCap.contains("رؤية الشاشة"));
        check("rat-cap-not-sms", !ratCap.contains("رسائل SMS"));
        check("rat-perm-says-sms", ratPerm.contains("رسائل SMS"));
        check("rat-perm-not-screen", !ratPerm.contains("رؤية الشاشة"));
        check("rat-ctl-says-remote", ratCtl.contains("تحكم عن بعد"));
        check("rat-ctl-no-sms", !ratCtl.contains("رسائل SMS"));
        check("rat-unknown-defaults", GuardianCore.ratReasonWording("weird", "AppX").contains("تحكم عن بعد"));
        check("rat-label-included", ratCtl.contains("AppX"));
        check("rat-null-label-ok", !GuardianCore.ratReasonWording("ratcontrol", null).contains("()"));
        String ratRecent = GuardianCore.ratReasonWording("recentinstall", "AppX");
        check("rat-recent-distinct-from-danger", !ratRecent.equals(ratPerm));
        check("rat-recent-distinct-from-cap", !ratRecent.equals(ratCap));
        check("rat-recent-distinct-from-ctl", !ratRecent.equals(ratCtl));
        check("rat-recent-names-app", ratRecent.contains("AppX"));
        check("rat-recent-unmodified", ratRecent.equals(GuardianCore.ratReasonWording("recentinstall", "AppX")));
        check("sub-change-basic", GuardianCore.isSubscriptionChange(1, 2));
        check("sub-change-same", !GuardianCore.isSubscriptionChange(3, 3));
        check("sub-change-first-read", !GuardianCore.isSubscriptionChange(-1, 1));
        check("sub-change-zero-id-is-real", GuardianCore.isSubscriptionChange(0, 1));
        check("sub-change-no-id-now", !GuardianCore.isSubscriptionChange(1, -1));
        check("sub-lost", GuardianCore.isSubscriptionLost(1, -1));
        check("sub-lost-from-nothing", !GuardianCore.isSubscriptionLost(-1, -1));
        check("sub-lost-when-still-there", !GuardianCore.isSubscriptionLost(1, 2));
        check("sub-zero-then-lost", GuardianCore.isSubscriptionLost(0, -1));
        // DisclosureActivity indexes tx[0..13] directly, so a short array would crash the very
        // screen Play requires (and only for one language/capability combination, which no
        // emulator run with a single locale would ever catch).
        for (String k : new String[]{GuardianCore.DISCLOSURE_A11Y, GuardianCore.DISCLOSURE_NOTIF}) {
            for (String lg : new String[]{"ar", "fr", "en"}) {
                check("disc-len-" + k + "-" + lg, GuardianCore.disclosureTexts(k, lg).length == 14);
            }
        }
        check("disc-a11y-en-no-notif", !GuardianCore.disclosureTexts(GuardianCore.DISCLOSURE_A11Y, "en")[3].toLowerCase(Locale.ROOT).contains("notification listener"));
        check("disc-notif-en-no-a11y-read", !GuardianCore.disclosureTexts(GuardianCore.DISCLOSURE_NOTIF, "en")[3].toLowerCase(Locale.ROOT).contains("screen of other apps are read"));
        check("disc-lang-pref-fr", GuardianCore.disclosureLang("fr", "ar").equals("fr"));
        check("disc-lang-device-fallback", GuardianCore.disclosureLang(null, "de").equals("en"));
        check("disc-pref-key-a11y", GuardianCore.disclosurePrefKey(GuardianCore.DISCLOSURE_A11Y).equals("a11y_disclosure_ok"));
        check("disc-pref-key-notif", GuardianCore.disclosurePrefKey(GuardianCore.DISCLOSURE_NOTIF).equals("notif_disclosure_ok"));
        // The post-boot nudge must stay silent on a healthy phone: an alert that fires after
        // every reboot, even when nothing is off, is the one people learn to swipe away.
        check("boot-nudge-healthy-silent", !GuardianCore.shouldNudgeAfterBoot(true, true));
        check("boot-nudge-a11y-off", GuardianCore.shouldNudgeAfterBoot(false, true));
        check("boot-nudge-nls-off", GuardianCore.shouldNudgeAfterBoot(true, false));
        check("boot-nudge-both-off", GuardianCore.shouldNudgeAfterBoot(false, false));
        check("svc-listed-empty-null", !GuardianCore.serviceListed(null, "dz.guardian.app"));
        check("svc-listed-empty-str", !GuardianCore.serviceListed("", "dz.guardian.app"));
        check("svc-listed-null-pkg", !GuardianCore.serviceListed("dz.guardian.app/.X", null));
        check("svc-listed-yes", GuardianCore.serviceListed("other.svc/.A:dz.guardian.app/.GuardianA11yFull", "dz.guardian.app"));
        check("svc-listed-no", !GuardianCore.serviceListed("other.svc/.A", "dz.guardian.app"));
        // A package whose name merely CONTAINS ours must not read as "Guardian is on":
        // the health card, the wizard and the boot nudge all trust this answer.
        check("svc-similar-pkg-not-on", !GuardianCore.serviceListed("dz.guardian.app.fake/.Svc", "dz.guardian.app"));
        check("svc-classname-not-on", !GuardianCore.serviceListed("other.app/.dz.guardian.app.Helper", "dz.guardian.app"));
        check("svc-first-entry", GuardianCore.serviceListed("dz.guardian.app/.GuardianA11yFull:other.app/.A", "dz.guardian.app"));
        check("svc-space-padded", GuardianCore.serviceListed("other.app/.A: dz.guardian.app/.GuardianA11yFull ", "dz.guardian.app"));
        // The autofill seat reads the bank login and the card number as they are typed:
        // a vendor-style package name must not excuse it from the alarm on its own.
        check("autofill-samsung-name-not-trusted", !GuardianCore.isKnownAutofillPackage("com.samsung.keyboard"));
        check("autofill-coloros-name-not-trusted", !GuardianCore.isKnownAutofillPackage("com.coloros.autofill"));
        check("autofill-android-with-class", GuardianCore.isKnownAutofillPackage("android/.AutoFill"));
        // A baseline written before a risk kind existed is incomplete, so its first read
        // must absorb silently. Inferring that from entry prefixes made a phone with no
        // D:/L:/I: entry stay legacy forever and announce every password manager once.
        check("risk-baseline-v0-legacy", GuardianCore.riskBaselineIsLegacy(0));
        check("risk-baseline-v1-legacy", GuardianCore.riskBaselineIsLegacy(1));
        check("risk-baseline-current-not-legacy", !GuardianCore.riskBaselineIsLegacy(GuardianCore.RISK_BASELINE_VERSION));
        check("risk-baseline-future-not-legacy", !GuardianCore.riskBaselineIsLegacy(GuardianCore.RISK_BASELINE_VERSION + 1));
        // System dialogs must never be reported as "an app is drawing over your bank".
        // The permissions prompt is the most common window on top of the bank, and calling it
        // a strange overlay accuses the phone itself while hiding the real warning.
        check("sysdlg-permctrl", GuardianCore.isSystemDialogPackage("com.android.permissioncontroller"));
        check("sysdlg-google-permctrl", GuardianCore.isSystemDialogPackage("com.google.android.permissioncontroller"));
        check("sysdlg-installer", GuardianCore.isSystemDialogPackage("com.android.packageinstaller"));
        check("sysdlg-intentresolver", GuardianCore.isSystemDialogPackage("com.android.intentresolver"));
        check("sysdlg-android", GuardianCore.isSystemDialogPackage("android"));
        check("sysdlg-systemui-prefix", GuardianCore.isSystemDialogPackage("com.android.systemui.something"));
        check("sysdlg-null", !GuardianCore.isSystemDialogPackage(null));
        check("sysdlg-empty", !GuardianCore.isSystemDialogPackage(""));
        check("sysdlg-real-app", !GuardianCore.isSystemDialogPackage("com.evil.overlay"));
        // A package that merely CONTAINS a system name is not a system package: the real
        // overlay malware naming itself com.android.packageinstaller.evil must still be caught.
        check("sysdlg-prefix-spoof", !GuardianCore.isSystemDialogPackage("com.android.packageinstaller.evil"));
        // A vendor-looking package name is not a proof of origin. These four cases decide
        // whether an app that CALLS itself com.android.* gets every install alert skipped.
        String[] clean = {"android.permission.INTERNET", "android.permission.VIBRATE"};
        String[] smsOverlay = {"android.permission.READ_SMS", "android.permission.SYSTEM_ALERT_WINDOW"};
        String[] a11ySink = {"android.permission.BIND_ACCESSIBILITY_SERVICE"};
        check("prefix-trust-systemapp", GuardianCore.prefixTrustIsEnough("com.android.foo", true, null, smsOverlay));
        check("prefix-trust-play-clean", GuardianCore.prefixTrustIsEnough("com.android.foo", false, "com.android.vending", clean));
        check("prefix-trust-play-danger", !GuardianCore.prefixTrustIsEnough("com.android.foo", false, "com.android.vending", smsOverlay));
        check("prefix-trust-sideload", !GuardianCore.prefixTrustIsEnough("com.android.foo", false, null, clean));
        check("prefix-trust-a11y-sink", !GuardianCore.prefixTrustIsEnough("com.google.android.foo", false, "com.android.vending", a11ySink));
        check("prefix-trust-null-pkg", !GuardianCore.prefixTrustIsEnough(null, false, "com.android.vending", clean));
        // The home screen is not a window hanging OVER the bank: pressing HOME replaces the
        // bank instead of covering it, so naming the launcher as a strange overlay accuses
        // the phone itself.
        java.util.Set<String> homes = new java.util.HashSet<>();
        homes.add("com.android.launcher3");
        homes.add("com.realme.launcher");
        check("home-excluded", GuardianCore.isHomePackageIn(homes, "com.android.launcher3"));
        check("home-excluded-vendor", GuardianCore.isHomePackageIn(homes, "com.realme.launcher"));
        check("home-other-app-not-excluded", !GuardianCore.isHomePackageIn(homes, "com.evil.overlay"));
        check("home-null-pkg", !GuardianCore.isHomePackageIn(homes, null));
        check("home-null-set", !GuardianCore.isHomePackageIn(null, "com.android.launcher3"));
        check("home-empty-set", !GuardianCore.isHomePackageIn(new java.util.HashSet<String>(), "com.android.launcher3"));
        // The SMS holder and device-admin seats now need the package to be found on the
        // phone. A missing or empty id is never trusted, and no context means no proof.
        check("clean-null-ctx", !GuardianCore.playInstallsClean(null, "com.android.sms"));
        check("clean-null-pkg", !GuardianCore.playInstallsClean(null, null));
        check("sms-holder-null-ctx", !GuardianCore.isKnownSmsHolder(null, "com.android.sms"));
        check("sms-holder-null-pkg", !GuardianCore.isKnownSmsHolder(null, null));
        check("admin-null-ctx", !GuardianCore.isKnownAdminPackage(null, "com.android.sms"));
        check("admin-null-pkg", !GuardianCore.isKnownAdminPackage(null, null));
        // The expired-trial prompt must survive an Activity recreate: dismissing it is
        // persisted, and it only comes back after TRIAL_PROMPT_AGAIN_MS. Never before the
        // trial actually ends, and always at least once when it ends.
        long seen = 1_000_000_000_000L;
        long day = 24L * 60 * 60 * 1000;
        check("trial-prompt-first-time", GuardianCore.shouldPromptTrialExpired(seen, 0, seen + 11 * day));
        check("trial-prompt-not-yet", !GuardianCore.shouldPromptTrialExpired(seen, 0, seen + 9 * day));
        check("trial-prompt-dismissed-today", !GuardianCore.shouldPromptTrialExpired(seen, seen + 11 * day, seen + 11 * day + 60_000));
        check("trial-prompt-returns-later", GuardianCore.shouldPromptTrialExpired(seen, seen + 11 * day, seen + 15 * day));
        check("trial-prompt-never-seen-start", !GuardianCore.shouldPromptTrialExpired(0, 0, seen));
        check("trial-prompt-interval", GuardianCore.TRIAL_PROMPT_AGAIN_MS == 3 * day);
        // A stamp left behind by an uninstalled app must not raise an alert naming it.
        check("stamp-belongs-same", GuardianCore.stampBelongsTo("com.evil.app", "com.evil.app"));
        check("stamp-belongs-other", !GuardianCore.stampBelongsTo("com.other.app", "com.evil.app"));
        check("stamp-belongs-empty", !GuardianCore.stampBelongsTo("", "com.evil.app"));
        check("stamp-belongs-null-stamp", !GuardianCore.stampBelongsTo(null, "com.evil.app"));
        check("stamp-belongs-null-removed", !GuardianCore.stampBelongsTo("com.evil.app", null));
        // Wizard step 0/1: our package AND that exact service class. A foreign package whose
        // class name merely contains ours must not read as activated.
        check("svc-entry-exact", GuardianCore.serviceEntryListed(
                "dz.guardian.app/dz.guardian.app.GuardianA11yEvents", "dz.guardian.app", "GuardianA11yEvents"));
        check("svc-entry-other-service", !GuardianCore.serviceEntryListed(
                "dz.guardian.app/dz.guardian.app.GuardianA11yFull", "dz.guardian.app", "GuardianA11yEvents"));
        check("svc-entry-foreign-pkg-same-class", !GuardianCore.serviceEntryListed(
                "com.other.x/com.other.GuardianA11yEvents", "dz.guardian.app", "GuardianA11yEvents"));
        check("svc-entry-class-merely-contains", !GuardianCore.serviceEntryListed(
                "dz.guardian.app/dz.guardian.app.GuardianA11yEventsX", "dz.guardian.app", "GuardianA11yEvents"));
        check("svc-entry-second-of-two", GuardianCore.serviceEntryListed(
                "com.other.x/com.other.Svc:dz.guardian.app/dz.guardian.app.GuardianA11yFull",
                "dz.guardian.app", "GuardianA11yFull"));
        check("svc-entry-empty-null", !GuardianCore.serviceEntryListed(null, "dz.guardian.app", "GuardianA11yEvents"));
        // The home status card counts a step as active only for OUR package and that exact
        // class, so a foreign package whose class name merely mentions ours cannot make the
        // card claim protection is on.
        check("svc-entry-foreign-mention", !GuardianCore.serviceEntryListed(
                "com.evil.app/dz.guardian.app.GuardianA11yEvents",
                "dz.guardian.app", "GuardianA11yEvents"));
        check("svc-entry-sibling-class", !GuardianCore.serviceEntryListed(
                "dz.guardian.app/.GuardianA11yEventsExtra",
                "dz.guardian.app", "GuardianA11yEvents"));
        check("svc-entry-real", GuardianCore.serviceEntryListed(
                "dz.guardian.app/.GuardianA11yEvents",
                "dz.guardian.app", "GuardianA11yEvents"));
        check("svc-entry-multi", GuardianCore.serviceEntryListed(
                "dz.guardian.app/.GuardianA11yEvents:dz.guardian.app/.GuardianA11yFull",
                "dz.guardian.app", "GuardianA11yFull"));
        check("svc-entry-no-slash", !GuardianCore.serviceEntryListed(
                "dz.guardian.app.GuardianA11yEvents", "dz.guardian.app", "GuardianA11yEvents"));
        // Install-risk cooldown keys are per KIND as well as per package: a weaker verdict
        // must never silence a stronger one for the same package.
        check("riskkey-kind-included", GuardianCore.riskCooldownKey("R:com.evil.app")
                .equals("risknew_R_com.evil.app"));
        check("riskkey-differs-by-kind", !GuardianCore.riskCooldownKey("C:com.evil.app")
                .equals(GuardianCore.riskCooldownKey("L:com.evil.app")));
        check("riskkey-crash-capture", GuardianCore.riskCooldownKey("L:com.evil.app")
                .equals("risknew_L_com.evil.app"));
        check("riskkey-no-colon", GuardianCore.riskCooldownKey("lonely").equals("risknew__lonely"));
        check("riskkey-null", GuardianCore.riskCooldownKey(null).equals("risknew__"));
        // A disclosure screen that is already up must not be stacked on: the second
        // request only takes over the continuation.
        check("disclosure-single-first", GuardianCore.shouldStartDisclosureScreen(false));
        check("disclosure-single-no-stack", !GuardianCore.shouldStartDisclosureScreen(true));
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}
