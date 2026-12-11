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
        check("secret-benign", !GuardianCore.isSecretAsk("اجتماع العائلة غداً الساعة الثامنة"));
        check("imit-poste-fake", GuardianCore.isImitationHost("poste-dz-secure.test"));
        check("imit-baridimob", GuardianCore.isImitationHost("baridimob-update.test"));
        check("imit-shortener", GuardianCore.isImitationHost("bit.ly"));
        check("official-poste", !GuardianCore.isImitationHost("www.poste.dz"));
        check("official-eccp", !GuardianCore.isImitationHost("eccp.poste.dz"));
        check("benign-example", !GuardianCore.isImitationHost("example.com"));
        check("pin-match", GuardianCore.pinMatches("1B:B7:D3:7D", GuardianCore.PIN_BARIDIMOB.substring(0, 8)));
        check("pin-mismatch", !GuardianCore.pinMatches("00:11:22:33", GuardianCore.PIN_BARIDIMOB.substring(0, 8)));
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}
