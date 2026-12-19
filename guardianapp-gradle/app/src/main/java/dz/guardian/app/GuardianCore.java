package dz.guardian.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.media.AudioManager;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.util.Base64;

import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class GuardianCore {
    public static final String PKG_BARIDIMOB = "ru.bpc.mobilebank.bpc";
    public static final String PKG_ECCP = "dz.poste.eccp";
    public static final String PIN_BARIDIMOB = "1BB7D37D8E38A69CBACAAB9D265681FB31AB882FFFFF875A47421B7EAB47F1B2";
    // Full 64-char hash confirmed 2026-12-13 from owner's Play-installed copy (audit screenshot):
    // the earlier 62-char stored pin had dropped "CA" after position 18 during phase-0 capture.
    public static final boolean PIN_BARIDIMOB_SUSPECT = false;
    public static final String PIN_ECCP = "43EA3BD12975F389B7B743A3712C06ECE4465263D9AE08E0140FE1C129717280".replace(" ", "");

    public static final Set<String> RAT_PACKAGES = new HashSet<>();
    static {
        RAT_PACKAGES.add("com.anydesk.anydeskandroid"); // real Play package (verified on device 2026-12-14)
        RAT_PACKAGES.add("com.anydesk.anydesk"); // legacy/sideloaded variant
        RAT_PACKAGES.add("com.teamviewer.teamviewer.market.mobile");
        RAT_PACKAGES.add("com.microsoft.rdp");
        RAT_PACKAGES.add("com.google.chromeremotedesktop");
        RAT_PACKAGES.add("com.airdroid.cast");
    }
    public static final Set<String> VOIP_PACKAGES = new HashSet<>();
    static {
        VOIP_PACKAGES.add("com.whatsapp");
        VOIP_PACKAGES.add("com.whatsapp.w4b");
        VOIP_PACKAGES.add("org.telegram.messenger");
        VOIP_PACKAGES.add("org.thoughtcrime.securesms");
        VOIP_PACKAGES.add("com.viber.voip");
        VOIP_PACKAGES.add("com.facebook.orca");
        VOIP_PACKAGES.add("com.skype.raider");
        VOIP_PACKAGES.add("imo.android.imoim");
    }
    public static final long CTX_WINDOW_MS = 5 * 60 * 1000L;
    public static final long ALERT_COOLDOWN_MS = 10 * 60 * 1000L;
    public static final String LIST_VERSION = "2026-12-13";
    public static final String PRODUCT_SUBS = "guardpay_premium";
    public static final String PRODUCT_LIFETIME = "guardpay_lifetime";
    public static final String LICENSE_PUBLIC_KEY = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAj8pTP8B12u2ltPWH/Epdxpdwf7sfQEhBZF9geJjOQzlPRZNOMq7qjvJehFoHAg40dqmbeMv58yo2SodiEmZNcLuC0TQgW6CZ/eXacv1KIibH5FdGxiUnhslzFRmh96zGpNxpB7HtErRR3+svzkPhxBCtnij6jv/7k2DB7VPlfDC6QditlC54jkQKlrYmknrsOLA8bp0tkeDTQzKmyv04GnGl++w0Ho8vVx33UGCoEhIyX+N4OvrE9IeLnjbzed+wfWYcWcWXDg/dFgSb3FJbxww7RYTNs4YZuaHYSIgB3PR3cQRl9S9yh3O33r8hp0ZtWidXudBSz5qHDiL9k6ROrwIDAQAB";

    public static void setStorePremium(Context c, boolean premium, boolean lifetime, String productId) {
        setStorePremium(c, premium, lifetime, productId, true);
    }

    // verifiedNow=false means the state was carried over because a Play query failed. Such a
    // carry-over must not stamp `premium_checked_at`: a failed query proves nothing, and
    // bumping the stamp would let an unverified (possibly refunded) purchase stay trusted
    // for another 30 days on every app open.
    public static void setStorePremium(Context c, boolean premium, boolean lifetime, String productId, boolean verifiedNow) {
        SharedPreferences.Editor e = prefs(c).edit()
                .putBoolean("premium_store", premium)
                .putBoolean("premium_lifetime", lifetime)
                .putString("premium_product", productId == null ? "" : productId);
        if (verifiedNow) e.putLong("premium_checked_at", System.currentTimeMillis());
        e.apply();
    }

    // Raw flag, ignoring the trust window: used only as the "previous" side of a refresh.
    public static boolean rawStorePremium(Context c) {
        return prefs(c).getBoolean("premium_store", false);
    }

    // A Play subscription can end without the app ever running: refund, chargeback,
    // payment failure or simply the user cancelling. The purchase state lives in Play,
    // and the only place that read it used to be PaywallActivity — so a stale
    // `premium_store` flag kept alerts running forever for someone who no longer pays.
    // BillingRefresh re-verifies on every app open. The window below is deliberately
    // long: a PAYING user who simply did not open the app for a month must never lose
    // their alerts, so only a flag nobody confirmed for 30 days stops being trusted.
    private static final long PREMIUM_TRUST_MS = 30L * 24 * 60 * 60 * 1000;

    public static boolean isStorePremium(Context c) {
        SharedPreferences p = prefs(c);
        return premiumTrusted(p.getBoolean("premium_store", false),
                p.getBoolean("premium_lifetime", false),
                p.getLong("premium_checked_at", 0),
                System.currentTimeMillis());
    }

    // Pure decision so the expiry rule is JVM-testable (no Context, no clock inside).
    public static boolean premiumTrusted(boolean flag, boolean lifetime, long checkedAt, long now) {
        if (!flag) return false;
        // Lifetime purchases never expire and are not re-checked against Play.
        if (lifetime) return true;
        if (checkedAt <= 0) return false;
        return now - checkedAt < PREMIUM_TRUST_MS;
    }

    // Merge rule for a Play re-check where each query can fail independently. When a query
    // answered, its verdict wins; when it failed, the previous value survives. Written as a
    // pure function because the browser-facing version of this rule (return only when BOTH
    // queries failed) silently downgraded paying subscribers.
    public static boolean refreshedLifetime(boolean inappOk, boolean inappActive, boolean previousLifetime) {
        return inappOk ? inappActive : previousLifetime;
    }

    public static boolean refreshedPremium(boolean subsOk, boolean subsActive, boolean lifetime, boolean previousPremium) {
        if (subsOk) return subsActive || lifetime;
        return lifetime || previousPremium;
    }

    public static boolean isLifetimePremium(Context c) {
        return prefs(c).getBoolean("premium_lifetime", false);
    }

    // A signed purchase only proves *Play* sold something — not that it was one of our
    // products. A stale or repurposed purchase token (product renamed, removed base plan,
    // test purchase from another SKU) is correctly signed and arrives as PURCHASED, so the
    // signature check alone used to unlock premium for anything. Membership is decided here.
    public static boolean productsGrantPremium(java.util.List<String> products) {
        if (products == null) return false;
        return products.contains(PRODUCT_SUBS) || products.contains(PRODUCT_LIFETIME);
    }

    public static boolean verifyPurchaseSignature(String signedData, String signatureB64) {
        try {
            byte[] keyBytes = Base64.decode(LICENSE_PUBLIC_KEY, Base64.DEFAULT);
            PublicKey pub = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(keyBytes));
            java.security.Signature sig = java.security.Signature.getInstance("SHA1withRSA");
            sig.initVerify(pub);
            sig.update(signedData.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return sig.verify(Base64.decode(signatureB64, Base64.DEFAULT));
        } catch (Exception e) {
            return false;
        }
    }
    public static final Set<String> OFFICIAL_DOMAINS = new HashSet<>();
    static {
        OFFICIAL_DOMAINS.add("poste.dz");
        OFFICIAL_DOMAINS.add("algerieposte.dz");
        OFFICIAL_DOMAINS.add("eccp.poste.dz");
    }

    // Well-known benign hosts: a link on one of these is never itself a fake bank link.
    // Only a bank-imitating URL embedded in a redirect parameter is unwrapped and judged.
    public static final Set<String> SAFE_HOSTS = new HashSet<>();
    static {
        SAFE_HOSTS.add("google.com"); SAFE_HOSTS.add("gstatic.com");
        SAFE_HOSTS.add("googleusercontent.com"); SAFE_HOSTS.add("youtube.com");
        SAFE_HOSTS.add("googlevideo.com"); SAFE_HOSTS.add("android.com");
        SAFE_HOSTS.add("wikipedia.org"); SAFE_HOSTS.add("wikimedia.org");
        SAFE_HOSTS.add("facebook.com"); SAFE_HOSTS.add("fb.com");
        SAFE_HOSTS.add("instagram.com"); SAFE_HOSTS.add("whatsapp.com");
        SAFE_HOSTS.add("whatsapp.net"); SAFE_HOSTS.add("twitter.com");
        SAFE_HOSTS.add("x.com"); SAFE_HOSTS.add("linkedin.com");
        SAFE_HOSTS.add("microsoft.com"); SAFE_HOSTS.add("live.com");
        SAFE_HOSTS.add("outlook.com"); SAFE_HOSTS.add("office.com");
        SAFE_HOSTS.add("apple.com"); SAFE_HOSTS.add("icloud.com");
        SAFE_HOSTS.add("github.com"); SAFE_HOSTS.add("amazon.com");
        SAFE_HOSTS.add("netflix.com"); SAFE_HOSTS.add("tiktok.com");
        SAFE_HOSTS.add("snapchat.com"); SAFE_HOSTS.add("telegram.org");
        SAFE_HOSTS.add("viber.com"); SAFE_HOSTS.add("yahoo.com");
        SAFE_HOSTS.add("bing.com"); SAFE_HOSTS.add("duckduckgo.com");
    }

    private static final String[] SECRET_WORDS = {
            "رمز التحقق", "الرقم السري", "رمز otp", "كود التحقق", "كلمة سر تطبيقك",
            "code otp", "code-otp", "codeotp", "code de vérification", "code reçu",
            "envoyez le code secret", "envoyez le code otp",
            "communiquez le code", "le pin de votre carte",
            "الكود اللي وصلك", "ابعتلي الرقم السري", "ابعث رمز التحقق", "lcode li wslek", "ab3etli rramz"
    };
    private static final String[] SHORTENERS = {
            "bit.ly", "tinyurl.com", "t.co", "goo.su", "qrco.de", "rebrand.ly",
            "cutt.ly", "shorturl.at", "is.gd", "v.gd", "ow.ly", "buff.ly",
            "rb.gy", "t.ly", "tiny.cc", "short.io", "bl.ink", "lnkd.in", "s.id"
    };

    // A needle at least this long is specific enough to match anywhere; shorter ones are
    // matched as whole Latin words. See hasToken(): the 3-letter "pin" fired on "opinion".
    private static final int KEYPHRASE_MIN_LEN = 5;
    private static final java.util.regex.Pattern ASCII_ONLY_RE =
            java.util.regex.Pattern.compile("^[a-z0-9 .'-]+$");

    // Proximity rule inputs. "code" is NOT a secret noun on its own: a delivery notice
    // ("code de suivi", "code promo", a tracking number) plus "envoyez" is ordinary trade
    // language, and treating it as an OTP request fired the "a message is asking for your
    // secret" alert on routine SMS. A request must carry a secret noun that only a real
    // credential uses, or the explicit OTP / PIN / password phrase.
    private static final String[] SECRET_NOUNS = {
            "رمز", "الرقم السري", "كلمة السر", "كلمة سر", "otp", "pin",
            "code de vérification", "code de confirmation", "code secret",
            "mot de passe", "mot de passe à usage unique"
    };

    private static final String[] SECRET_VERBS = {
            "شارك", "ابعث", "ابعت", "أرسل", "ارسل", "أعط", "اعط", "قل لي", "زودني", "اكتب لي",
            "envoyez", "envoie", "communiquez", "donnez", "partagez", "donne", "transmettez",
            "send", "share", "give me", "tell me", "provide"
    };

    // Arabic glues its prepositions and articles to the front of a word (الرمز, ورمز) and its
    // pronouns to the back, so an Arabic needle has to match as a substring. Latin script does
    // not: there "pin" is a whole word, and matching it as a substring made "opinion",
    // "spinner" and "pins and needles" secret nouns, so an ordinary English sentence
    // ("please share your opinion", "send me the opinion poll") raised "a message is asking
    // for your secret". That is a false alarm in the one alert that must never cry wolf.
    // Short Latin tokens therefore match on word boundaries; Arabic keeps substring matching.
    private static boolean hasToken(String text, String needle) {
        if (needle == null || needle.isEmpty()) return false;
        String n = stripArabicMarks(needle);
        if (n.isEmpty()) return false;
        if (n.length() >= KEYPHRASE_MIN_LEN) return text.contains(n);
        if (!ASCII_ONLY_RE.matcher(n).find()) return text.contains(n);
        return java.util.regex.Pattern.compile(
                "(?<![a-z0-9])" + java.util.regex.Pattern.quote(n) + "(?![a-z0-9])").matcher(text).find();
    }

    public static boolean isSecretAsk(String lowerText) {
        if (lowerText == null) return false;
        // Vowel marks are optional in writing and every one of these lists is literal: a
        // request typed with harakat ("أرسِل لي رمز التحقق") matched nothing at all. Compare
        // on the mark-stripped form so spelling variation cannot hide a request for a code.
        String text = stripArabicMarks(lowerText);
        for (String w : SECRET_WORDS) {
            if (hasToken(text, w)) return true;
        }
        boolean noun = false, verb = false;
        for (String n : SECRET_NOUNS) if (hasToken(text, n)) { noun = true; break; }
        if (!noun) return false;
        for (String v : SECRET_VERBS) if (hasToken(text, v)) { verb = true; break; }
        return verb;
    }

    public static String normalizeConfusables(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\u0430': c = 'a'; break; // Cyrillic а
                case '\u0435': c = 'e'; break; // Cyrillic е
                case '\u043E': c = 'o'; break; // Cyrillic о
                // A Cyrillic р is a lowercase latin p, not an x: the earlier mapping made
                // "роste.dz" normalize to "xoste.dz" and the brand token disappeared, which
                // is the exact substitution the attacker relies on.
                case '\u0440': c = 'p'; break; // Cyrillic р
                case '\u0445': c = 'x'; break; // Cyrillic х
                case '\u0441': c = 'c'; break; // Cyrillic с
                case '\u0456': c = 'i'; break; // Cyrillic і
                case '\u0455': c = 's'; break; // Cyrillic ѕ
                case '\u0443': c = 'y'; break; // Cyrillic у
                case '\u0458': c = 'j'; break; // Cyrillic ј
                case '\u0501': c = 'd'; break; // Cyrillic ԁ
                case '0': c = 'o'; break;
                case '1': c = 'l'; break;
                default: break;
            }
            out.append(c);
        }
        return out.toString();
    }

    // A host that hides where it goes: a shortener, a bare IP or punycode. That is a risk
    // FACTOR, never proof — a bit.ly link to a shop, or a router's 192.168.x.x admin page,
    // is not impersonating a bank. This used to be ORed into isImitationHost, so every
    // message carrying a short link was accused of imitating an official domain, which is
    // exactly the false alarm that trains a user to ignore the real one.
    public static boolean isAnonymizedHost(String host) {
        if (host == null || host.isEmpty()) return false;
        String h = host.toLowerCase(java.util.Locale.ROOT);
        for (String sh : SHORTENERS) {
            if (h.equals(sh) || h.startsWith(sh + "/")) return true;
        }
        if (host.matches("^\\d+\\.\\d+\\.\\d+\\.\\d+$")) return true;
        return host.contains("xn--");
    }

    public static boolean isImitationHost(String hostLower) {
        if (hostLower == null || hostLower.isEmpty()) return false;
        String h = hostLower.toLowerCase(java.util.Locale.ROOT);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        if (h.startsWith("www.")) h = h.substring(4);
        for (String off : OFFICIAL_DOMAINS) {
            if (h.equals(off) || h.endsWith("." + off)) return false;
        }
        String hn = normalizeConfusables(h);
        // Whole tokens, not substrings: "poste-dz-secure" is an imitation, but
        // "compostelle.fr" merely CONTAINS the letters of poste and is a real French town.
        // Substring matching here accused ordinary sites of impersonating the bank.
        if (hasBankToken(hn)) return true;
        String[] tokens = {"poste", "algerieposte", "eccp", "baridimob", "edahabia"};
        for (String part : hn.split("[^a-z0-9]+")) {
            if (part.length() < 4) continue;
            for (String tok : tokens) {
                int maxDist = tok.length() >= 8 ? 2 : 1;
                if (Math.abs(part.length() - tok.length()) <= maxDist
                        && editDistance(part, tok) <= maxDist) return true;
            }
        }
        return false;
    }

    private static final String[] SUS_TLDS = {".xyz", ".top", ".tk", ".click", ".buzz", ".site", ".online", ".live", ".fun", ".shop", ".store"};
    private static final String[] PATH_RISK = {"login", "verify", "secure", "update", "confirm", "signin", "sign-in", "wallet", "account", "blocked", "suspend"};

    // Words an imitator bolts onto the brand to make a bank-lookalike label look like a
    // bank page ("poste-secure", "eccp-login", "baridimob-verify"). Sharing a label with one
    // of these is what separates "poste-dz-secure.xyz" from an ordinary "lemonde-poste.fr".
    private static final String[] LURE_WORDS = {
            "login", "signin", "verify", "verif", "verification", "secure", "security", "update",
            "confirm", "account", "compte", "wallet", "payment", "paiement", "support",
            "blocked", "suspend", "suspendu", "auth", "otp", "code", "mobile", "app",
            "service", "client", "espace", "portail", "portal", "official", "officiel",
            "refund", "remboursement", "unlock", "recover", "access", "connect",
            "connexion", "identif", "valide", "valid", "activation", "activer"
    };

    // A bank word in the host only accuses when the host also carries a shape that imitates
    // the bank. Without this, every page that merely mentions the word poste in its domain
    // (a newspaper, a travel blog, the Moroccan post office) raised a bank-phishing alert.
    static boolean hostLureShape(String hostRaw) {
        if (hostRaw == null || hostRaw.isEmpty()) return false;
        String h = hostRaw.toLowerCase(java.util.Locale.ROOT);
        if (h.startsWith("www.")) h = h.substring(4);
        // Punycode hides what the domain really says, so it always counts as a lure shape.
        if (h.contains("xn--")) return true;
        // A brand word living in a label together with a hooking word: poste-secure, eccp-login.
        String[] labels = h.split("\\.");
        for (String label : labels) {
            if (!hasBankToken(label)) continue;
            for (String w : LURE_WORDS) {
                if (label.contains(w)) return true;
            }
        }
        // A bare brand label directly under a non-official domain: "poste.xyz", "eccp.com".
        // The brand is standing alone pretending to BE the operator.
        for (String tok : new String[]{"poste", "eccp", "baridimob", "algerieposte", "edahabia"}) {
            if (h.equals(tok + ".dz")) return false;
            if (h.startsWith(tok + ".")) return true;
        }
        // A brand word stacked under a subdomain of a domain that is not the operator's, the
        // classic "poste.dz.evil.example" that reassures a reader who stops at the first label.
        for (String off : OFFICIAL_DOMAINS) {
            String dotted = "." + off;
            int at = h.indexOf(dotted);
            if (at >= 0 && at + dotted.length() < h.length()) return true;
        }
        return false;
    }

    // Host without scheme/userinfo/port/path, lowercased, leading www. stripped. Pure.
    public static String hostOf(String urlLower) {
        String u = urlLower == null ? "" : urlLower.toLowerCase(java.util.Locale.ROOT);
        int sc = u.indexOf("://");
        if (sc >= 0) u = u.substring(sc + 3);
        else if (u.startsWith("//")) u = u.substring(2);
        int at = u.indexOf('@');
        if (at >= 0) u = u.substring(at + 1);
        int slash = u.indexOf('/');
        if (slash >= 0) u = u.substring(0, slash);
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int hash = u.indexOf('#');
        if (hash >= 0) u = u.substring(0, hash);
        int colon = u.indexOf(':');
        if (colon > 0) u = u.substring(0, colon);
        while (u.endsWith(".")) u = u.substring(0, u.length() - 1);
        if (u.startsWith("www.")) u = u.substring(4);
        return u;
    }

    // The invariant bank brand tokens, matched as WHOLE tokens on the normalized text —
    // so "poste-dz-secure" matches but "compostelle" does not. This is the constant that
    // separates a bank imitation (the attacker's variable) from any other odd-looking URL.
    private static final java.util.regex.Pattern BANK_TOKEN_RE = java.util.regex.Pattern.compile(
            "(?:^|[^a-z])(baridimob|algerieposte|edahabia|poste|eccp|ccp)(?:[^a-z]|$)");

    private static boolean hasBankToken(String normalizedText) {
        return normalizedText != null && BANK_TOKEN_RE.matcher(normalizedText).find();
    }

    public static boolean isOfficialOrSafeHost(String host) {
        if (host == null || host.isEmpty()) return false;
        for (String off : OFFICIAL_DOMAINS) {
            if (host.equals(off) || host.endsWith("." + off)) return true;
        }
        for (String safe : SAFE_HOSTS) {
            if (host.equals(safe) || host.endsWith("." + safe)) return true;
        }
        return false;
    }

    private static boolean isShortenerOrIpOrPuny(String host) {
        for (String sh : SHORTENERS) if (host.equals(sh) || host.startsWith(sh + "/")) return true;
        if (host.matches("^\\d+\\.\\d+\\.\\d+\\.\\d+$")) return true;
        return host.contains("xn--");
    }

    // Near-miss typosquat of a bank token, label by label (e.g. "eccq", "baridim0b").
    public static boolean isTyposquatOfBankToken(String host) {
        if (host == null || host.isEmpty()) return false;
        String[] tokens = {"poste", "algerieposte", "eccp", "baridimob", "edahabia"};
        for (String part : host.split("[^a-z0-9]+")) {
            if (part.length() < 4) continue;
            for (String tok : tokens) {
                if (part.equals(tok)) continue;
                int maxDist = tok.length() >= 8 ? 2 : 1;
                if (Math.abs(part.length() - tok.length()) <= maxDist
                        && editDistance(part, tok) <= maxDist) return true;
            }
        }
        return false;
    }

    // Redirect wrappers on otherwise benign hosts (Google/Facebook/... href wrappers):
    // judge the embedded target instead of the wrapper host. Pure.
    private static final String[] REDIRECT_PARAMS = {"url=", "q=", "u=", "to=", "target=", "continue=", "redirect=", "link=", "next=", "r="};

    public static String unwrapRedirectTarget(String url) {
        if (url == null) return null;
        int q = url.indexOf('?');
        if (q < 0) return null;
        String query = url.substring(q + 1);
        for (String p : REDIRECT_PARAMS) {
            int i = query.indexOf(p);
            while (i >= 0) {
                String v = query.substring(i + p.length());
                int amp = v.indexOf('&');
                if (amp >= 0) v = v.substring(0, amp);
                try { v = java.net.URLDecoder.decode(v, "UTF-8"); } catch (Exception ignored) { }
                if (v.startsWith("//")) v = "https:" + v;
                if (v.length() > 8 && (v.startsWith("http://") || v.startsWith("https://"))) return v;
                i = query.indexOf(p, i + 1);
            }
        }
        return null;
    }

    // Behavior scoring for links whose exact domain the attacker invents daily. The
    // PREREQUISITE is bank resemblance: the host imitates a bank (brand token or a
    // near-miss typosquat) or, on a shortener/IP, the path/query carries a bank token.
    // A URL that does not resemble a bank NEVER scores, however odd it looks:
    // google.com/search?q=poste, mail.google.com/account or orange.dz/login2 are not
    // fake bank links. Official and known-benign hosts always score 0.
    public static int linkRiskScore(String urlLower) {
        if (urlLower == null || urlLower.isEmpty()) return 0;
        String u = normalizeConfusables(urlLower.toLowerCase(java.util.Locale.ROOT));
        String inner = unwrapRedirectTarget(u);
        if (inner != null) u = normalizeConfusables(inner.toLowerCase(java.util.Locale.ROOT));
        return scoreResolvedLink(u);
    }

    // Scores an already-unwrapped URL exactly once (no recursive redirect unwrapping),
    // so a redirect that embeds itself cannot loop.
    private static int scoreResolvedLink(String u) {
        String host = hostOf(u);
        if (host.isEmpty()) return 0;
        if (isOfficialOrSafeHost(host)) return 0;

        boolean hostBank = hasBankToken(host);
        boolean pathBank = false;
        int hIdx = u.indexOf(host);
        if (hIdx >= 0) pathBank = hasBankToken(u.substring(hIdx + host.length()));
        boolean squat = isTyposquatOfBankToken(host);
        if (!(hostBank || pathBank || squat)) return 0;

        // A bank word in the host is NOT an accusation by itself. "lemonde-poste.fr",
        // "ma-poste-info.com" and "poste-maroc.ma" carry the word poste and are ordinary
        // sites; flagging them taught the user to ignore the alert. The host must also
        // LOOK like it is trying to pass for the bank: the brand word sharing a label with
        // a hooking word (login, verify, secure...), a bare brand label under a domain that
        // is not the official one, a suspicious TLD, or a near-miss spelling.
        boolean lure = hostLureShape(host);

        int score = 0;
        if (hostBank && lure) score += 2;
        if (squat) score += 2;
        // A bank word in the PATH only accuses when the host hides it: a shortener or a
        // bare IP. bit.ly/eccp-login is a lure; stackoverflow.com/questions/1-poste-2 is not.
        if (pathBank && isAnonymizedHost(host)) score += 2;
        // Nothing in the base shape imitates the bank, so no additive signal may accuse it.
        // "blog.ma-poste-info.com" has two hyphens and a subdomain (2 points by addition)
        // yet is an ordinary site; scoring it was the same false alarm in another disguise.
        if (score == 0) return 0;
        if (isShortenerOrIpOrPuny(host)) score += 2;
        for (String tld : SUS_TLDS) {
            if (host.endsWith(tld)) { score += 1; break; }
        }
        for (String kw : PATH_RISK) {
            if (u.contains(kw)) { score += 1; break; }
        }
        int hyphens = 0;
        boolean digit = false;
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            if (c == '-') hyphens++;
            if (c >= '2' && c <= '9') digit = true;
        }
        if (hyphens >= 2) score += 1;
        if (digit) score += 1;
        if (host.split("\\.").length >= 3) score += 1;
        return score;
    }

    public static boolean isSuspiciousLinkText(String urlLower) {
        return linkRiskScore(urlLower) >= 2;
    }

    private static final java.util.regex.Pattern SCREEN_URL_RE = java.util.regex.Pattern.compile(
            "(?i)\\b(?:https?://)?(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,}(?:/[^\\s<>\"'\\])}]+)?");

    // Extract URL/domain-like tokens from arbitrary on-screen text (browser page, chat
    // bubble, address bar). Pure string logic (JVM-testable); scoring stays in linkRiskScore.
    public static List<String> extractUrls(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        java.util.regex.Matcher m = SCREEN_URL_RE.matcher(text);
        while (m.find() && out.size() < 10) {
            String u = m.group();
            while (!u.isEmpty() && ".,;:!?)]}\"'»،".indexOf(u.charAt(u.length() - 1)) >= 0) {
                u = u.substring(0, u.length() - 1);
            }
            if (u.length() >= 4 && !out.contains(u)) out.add(u);
        }
        return out;
    }

    // Per-HOST cooldown key (SHA-256 prefix of the normalized host, never the plaintext):
    // a single global 10-min key let the first alert suppress every later appearance of
    // any fake link, which read as "worked once, then never again". Different fake hosts
    // alert immediately; the same host re-alerts after 2 min.
    public static String screenLinkCooldownKey(String urlLower) {
        String h = urlLower == null ? "" : urlLower.toLowerCase(java.util.Locale.ROOT);
        int sc = h.indexOf("://");
        if (sc >= 0) h = h.substring(sc + 3);
        int slash = h.indexOf('/');
        if (slash >= 0) h = h.substring(0, slash);
        int colon = h.indexOf(':');
        if (colon > 0) h = h.substring(0, colon);
        if (h.startsWith("www.")) h = h.substring(4);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(h.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("screenlink_");
            for (int i = 0; i < 6; i++) sb.append(String.format("%02x", d[i]));
            return sb.toString();
        } catch (Exception e) {
            return "screenlink_" + h.hashCode();
        }
    }

    public static void alertScreenLinkRisk(Context ctx, String url) {
        alertCooldown(ctx, screenLinkCooldownKey(url), "تنبيه: رابط مشبوه ظاهر على الشاشة",
                "ظهر على الشاشة رابط يبدو مزيفاً (" + url + ") — لا تفتحه ولا تدخل فيه بياناتك. "
                        + "المواقع الرسمية الوحيدة: www.poste.dz و eccp.poste.dz. "
                        + "إن لم يطلب منك أحد هذا الرابط فتجاهله، وإن وصل في رسالة فأبلغ مرسله واحذفه.",
                2 * 60 * 1000L);
    }

    // Arabic is written with optional vowel marks (fatha, shadda, sukun...) that ordinary
    // text mixes freely: "قرّب" and "قرب", "بطاقتك" and "بطاقة" are the SAME words. Matching
    // the literal phrases below missed the natural spelling - "قرّب بطاقتك من الهاتف", the
    // exact wording a card-relay lure uses - because the shadda sat between the qaf and the
    // ra, and "بطاقتك" carries the possessive kaf instead of the ta-marbuta. A lure written
    // correctly therefore read as clean. Normalise before matching: drop the marks, unify the
    // alef/ya forms. Pure, so it stays JVM-testable.
    public static String stripArabicMarks(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u064B' && c <= '\u065F') continue;   // harakat (fathatan..hamza below)
            if (c == '\u0670' || c == '\u0640') continue;    // superscript alef, tatweel
            if (c >= '\u06D6' && c <= '\u06ED') continue;    // Quranic annotation marks
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') c = '\u0627'; // alef forms
            if (c == '\u0649') c = '\u064A';                 // alef maqsura -> ya
            b.append(c);
        }
        return b.toString().toLowerCase(java.util.Locale.ROOT);
    }

    // NFC-relay lures (NGate/SuperCard class): the victim is told to hold their bank card
    // near the phone so the malware harvests the tap and relays it to a criminal terminal.
    // Pure text rule, scanned on on-screen text in non-bank apps. FR/AR/EN variants.
    public static boolean looksLikeNfcRelayPrompt(String lower) {
        if (lower == null || lower.isEmpty()) return false;
        String t = stripArabicMarks(lower);
        // The card is recognised by its stem so every inflection counts: بطاقة، بطاقتك،
        // بطاقاتك، بالبطاقة. Below it is still paired with a phone word AND a hold/place verb,
        // so naming a card near a phone is never enough on its own.
        boolean cardWord = t.contains("بطاق") || t.contains("card") || t.contains("carte")
                || t.contains("edahabia") || t.contains("ذهبية");
        if (!cardWord) return false;
        // The lure is an INSTRUCTION to move the card to the phone. Bare "NFC" used to count
        // as the proximity half all by itself, so an ordinary phone-settings or wallet screen
        // ("NFC et paiement par carte", "NFC card not supported") was reported as a card-relay
        // attack - a false accusation of fraud aimed at the phone's own settings, which is the
        // fastest way to teach someone to ignore the alert that matters. A verb of holding,
        // placing or approaching must be present.
        //
        // Arabic puts those three ideas in any order and inflects every one of them: "قرّب
        // بطاقتك من الهاتف", "ضع البطاقة على ظهر الهاتف", "مرر بطاقتك بجانب الجوال". A list of
        // fixed phrases only caught the word order it was written in, so the two most natural
        // lures read as clean. The three ideas are therefore matched separately - card, phone,
        // and a hold/place verb - and one sentence carrying all three is a lure whatever the
        // order. Card alone, or card + phone with no verb, stays clean.
        boolean arHoldCard = cardWord && (t.contains("هاتف") || t.contains("جوال"))
                && (t.contains("قرب") || t.contains("ضع") || t.contains("مرر")
                    || t.contains("حط") || t.contains("الصق"));
        return arHoldCard
                || t.contains("قرب الهاتف") || t.contains("بجانب الهاتف") || t.contains("على ظهر الهاتف")
                || t.contains("ضع البطاق") || t.contains("قرّب البطاق") || t.contains("مرر البطاق")
                || t.contains("قرّبها") || t.contains("قرب بطاقتك")
                || t.contains("near your phone") || t.contains("place your card")
                || t.contains("hold your card") || t.contains("tap your card")
                || t.contains("touch your card") || t.contains("on the back of your phone")
                || (t.contains("votre carte") && (t.contains("approch") || t.contains("posez")
                    || t.contains("près du téléphone") || t.contains("contre le téléphone")))
                || ((t.contains("carte") || t.contains("card")) && t.contains("nfc")
                    && (t.contains("approch") || t.contains("pos") || t.contains("tap")
                        || t.contains("place") || t.contains("hold") || t.contains("touch")
                        || t.contains("passer") || t.contains("lire")));
    }

    public static void alertScreenNfcRisk(Context ctx) {
        alertCooldown(ctx, "screen_nfc", "تنبيه: تعليمات تمرير البطاقة قرب الهاتف",
                "ظهرت على الشاشة تعليمات تطلب تقريب بطاقتك البنكية من الهاتف — هذه حيلة ترحيل NFC "
                        + "لسرقة مدفوعاتك عن بُعد: التطبيق الخبيث يلتقط نقرة بطاقتك ويرحّلها لطرفية المجرم. "
                        + "لا تمرر بطاقتك لأي تطبيق أو «دعم» يطلب ذلك، وأغلق الشاشة الحالية فوراً.",
                ALERT_COOLDOWN_MS);
    }

    // Wireless debugging (Wi-Fi ADB): 2026 banking RATs (RatHat/ToxicPanda/TZRat) silently
    // enable it via abused accessibility, self-pair, and escape the app sandbox to a shell.
    // Snapshot-diff alerts on the 0->1 transition; static presence is an audit line.
    public static boolean wirelessDebuggingRisk(int enabled) {
        return enabled != 0;
    }

    public static boolean isWirelessDebuggingOn(Context c) {
        try {
            return wirelessDebuggingRisk(Settings.Global.getInt(c.getContentResolver(), "adb_wifi_enabled", 0));
        } catch (Exception e) {
            return false;
        }
    }

    // TZRat-style always-on adbd on fixed loopback port 5555. A normal phone never listens
    // there; a successful 300ms loopback connect is a strong shell-tunnel indicator.
    public static boolean isAdb5555Listening() {
        java.net.Socket s = null;
        try {
            s = new java.net.Socket();
            s.connect(new java.net.InetSocketAddress("127.0.0.1", 5555), 300);
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try { if (s != null) s.close(); } catch (Exception ignored) { }
        }
    }

    // System surfaces that legitimately draw a window OVER the bank: the permission dialog,
    // the package installer, the "open with" chooser and the system share/print sheets. They
    // are not applications and cannot be malware, so reporting them as "a strange window is
    // over your bank" is a false accusation aimed at the phone itself - and the permissions
    // prompt is the single most common window the user actually sees on top of the bank.
    // Pure, so the exclusion list is pinned by a test instead of by memory.
    private static final String[] SYSTEM_DIALOG_PACKAGES = {
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.intentresolver",
            "com.android.internal.app",
            "android",
            "com.android.settings",
            "com.android.shell",
            "com.android.printspooler",
            "com.android.documentsui",
            "com.google.android.documentsui",
            "com.android.providers.media",
            "com.android.certinstaller",
    };

    public static boolean isSystemDialogPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (pkg.startsWith("com.android.systemui")) return true;
        for (String s : SYSTEM_DIALOG_PACKAGES) {
            if (s.equals(pkg)) return true;
        }
        return false;
    }

    // The home screen is not a window hanging OVER the bank: pressing HOME puts it in place
    // of the bank, and the bank is no longer on screen at all. Without this exclusion the
    // launcher was named as "a strange window over your bank" every time someone went home
    // while the bank was open - an accusation aimed at the phone itself, and the fastest way
    // to teach a user to dismiss the warning that matters.
    public static boolean isHomePackageIn(Set<String> homePkgs, String pkg) {
        return homePkgs != null && pkg != null && homePkgs.contains(pkg);
    }

    // Installed launcher packages. Small set, resolved on demand by the window check.
    public static Set<String> homePackages(Context ctx) {
        Set<String> out = new HashSet<>();
        if (ctx == null) return out;
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> ris = ctx.getPackageManager().queryIntentActivities(i, 0);
            if (ris != null) {
                for (ResolveInfo ri : ris) {
                    if (ri != null && ri.activityInfo != null
                            && ri.activityInfo.packageName != null) {
                        out.add(ri.activityInfo.packageName);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    // Port-agnostic adbd listener scan: parse /proc/net/tcp(+tcp6) LISTEN entries owned by
    // root/shell uids (adbd runs as shell/root) — any port, not just the fixed 5555 tunnel.
    // Pure parser (JVM-testable); reading may be restricted on some builds -> fail-open empty.
    public static java.util.List<Integer> parseAdbListenPorts(String procContent) {
        java.util.List<Integer> out = new ArrayList<>();
        if (procContent == null || procContent.isEmpty()) return out;
        for (String line : procContent.split("\\n")) {
            String[] f = line.trim().split("\\s+");
            if (f.length < 8) continue;
            if (!"0A".equals(f[3])) continue; // TCP_LISTEN only
            int uid;
            int port;
            try {
                uid = Integer.parseInt(f[7]);
                String local = f[1];
                int colon = local.lastIndexOf(':');
                if (colon < 0) continue;
                port = Integer.parseInt(local.substring(colon + 1), 16);
            } catch (Exception e) {
                continue;
            }
            if (uid != 0 && uid != 2000) continue; // root / shell (adbd)
            if (port <= 0 || out.contains(port)) continue;
            out.add(port);
            if (out.size() >= 6) break;
        }
        return out;
    }

    public static java.util.List<Integer> findAdbListenPorts() {
        StringBuilder sb = new StringBuilder();
        for (String path : new String[]{"/proc/net/tcp", "/proc/net/tcp6"}) {
            try {
                byte[] buf = new byte[65536];
                java.io.InputStream in = new java.io.FileInputStream(path);
                int n = in.read(buf);
                in.close();
                if (n > 0) sb.append(new String(buf, 0, n, java.nio.charset.StandardCharsets.UTF_8));
            } catch (Exception ignored) {
            }
        }
        return parseAdbListenPorts(sb.toString());
    }

    // One event must not arrive as two notifications. Port 5555 has its own richer alert
    // (it names the TZRat tunnel), and the generic "a new debugging port is listening"
    // alert used to fire for it as well - so a single activation produced two warnings and
    // the second one re-listed the very port the first had already explained. Only ports
    // without a dedicated alert need the generic one.
    public static boolean adbPortNeedsOwnAlert(int port) {
        return port != 5555;
    }

    // A browser is recognised by IDENTITY, not by a substring of its package name. The old
    // `p.contains("browser")` excused any package that merely carried the word, so
    // com.evil.browser was struck off the link-hijack witness list by its own name. The
    // exact set is the spine; a browser-segment match is accepted only under a known
    // browser vendor prefix, so a package cannot buy that status by naming itself.
    private static final java.util.Set<String> KNOWN_BROWSERS = new java.util.HashSet<>();
    static {
        KNOWN_BROWSERS.add("com.android.chrome");
        KNOWN_BROWSERS.add("com.chrome.beta");
        KNOWN_BROWSERS.add("com.chrome.dev");
        KNOWN_BROWSERS.add("com.chrome.canary");
        KNOWN_BROWSERS.add("org.mozilla.firefox");
        KNOWN_BROWSERS.add("org.mozilla.firefox_beta");
        KNOWN_BROWSERS.add("org.mozilla.focus");
        KNOWN_BROWSERS.add("com.opera.browser");
        KNOWN_BROWSERS.add("com.opera.mini.native");
        KNOWN_BROWSERS.add("com.brave.browser");
        KNOWN_BROWSERS.add("com.microsoft.emmx");
        KNOWN_BROWSERS.add("com.sec.android.app.sbrowser");
        KNOWN_BROWSERS.add("com.android.webview");
        KNOWN_BROWSERS.add("com.google.android.webview");
        KNOWN_BROWSERS.add("com.duckduckgo.mobile.android");
        KNOWN_BROWSERS.add("com.vivaldi.browser");
        KNOWN_BROWSERS.add("com.kiwibrowser.browser");
        KNOWN_BROWSERS.add("com.ucmobile.intl");
        KNOWN_BROWSERS.add("com.uc.browser.en");
        KNOWN_BROWSERS.add("org.chromium.android_webview");
        KNOWN_BROWSERS.add("com.ecosia.android");
    }

    private static final String[] BROWSER_VENDOR_PREFIXES = {
            "com.android.", "com.google.android.", "org.mozilla.", "com.opera.",
            "com.brave.", "com.microsoft.", "com.sec.android.", "com.samsung.android.",
            "com.duckduckgo.", "com.vivaldi.", "com.kiwibrowser.", "com.ucmobile.",
            "org.chromium."};

    private static final java.util.Set<String> BROWSER_SEGMENTS = new java.util.HashSet<>(
            java.util.Arrays.asList("chrome", "chromium", "firefox", "browser", "opera",
                    "brave", "edge", "sbrowser", "webview", "vivaldi", "focus"));

    public static boolean isKnownBrowserPackage(String pkg) {
        if (pkg == null) return false;
        String p = pkg.toLowerCase(java.util.Locale.ROOT);
        if (KNOWN_BROWSERS.contains(p)) return true;
        boolean vendor = false;
        for (String v : BROWSER_VENDOR_PREFIXES) {
            if (p.startsWith(v)) { vendor = true; break; }
        }
        if (!vendor) return false;
        for (String seg : p.split("\\.")) {
            if (BROWSER_SEGMENTS.contains(seg)) return true;
        }
        return false;
    }

    // Pure claimant filter: anything that is not the bank, not us, and not a browser.
    public static boolean isLinkHijackClaimant(String pkg, String ownPkg) {
        return pkg != null && !pkg.isEmpty() && !isBank(pkg)
                && !pkg.equals(ownPkg) && !isKnownBrowserPackage(pkg);
    }

    // Apps that claim the OFFICIAL bank hosts in VIEW intents, minus generic handlers:
    // a claimant resolving for poste.dz but NOT for a random canary host is host-specific
    // (link hijacking), while browsers/generic handlers resolve for both.
    public static Set<String> findLinkHijackClaimants(Context ctx) {
        Set<String> out = new HashSet<>();
        try {
            PackageManager pm = ctx.getPackageManager();
            Set<String> generic = new HashSet<>();
            try {
                Intent canary = new Intent(Intent.ACTION_VIEW, Uri.parse("https://guardian-canary.invalid/"));
                List<ResolveInfo> cl = pm.queryIntentActivities(canary, PackageManager.MATCH_ALL);
                if (cl != null) for (ResolveInfo ri : cl) generic.add(ri.activityInfo.packageName);
            } catch (Exception ignored) {
            }
            String[] bankUrls = {"https://www.poste.dz", "https://eccp.poste.dz"};
            for (String u : bankUrls) {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
                List<ResolveInfo> list = pm.queryIntentActivities(i, PackageManager.MATCH_ALL);
                if (list == null) continue;
                for (ResolveInfo ri : list) {
                    String pkg = ri.activityInfo.packageName;
                    if (generic.contains(pkg)) continue;
                    if (isLinkHijackClaimant(pkg, ctx.getPackageName())) out.add(pkg);
                }
                if (out.size() >= 5) break;
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static int editDistance(String a, String b) {
        if (a == null || b == null) return 99;
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev; prev = cur; cur = tmp;
        }
        return prev[b.length()];
    }

    public static boolean pinMatches(String actualHexNoColons, String expectedHexNoColons) {
        return expectedHexNoColons != null && actualHexNoColons != null
                && expectedHexNoColons.equalsIgnoreCase(actualHexNoColons.replace(":", ""));
    }

    public static final long TRIAL_MS = 10L * 24 * 60 * 60 * 1000;

    public static boolean trialExpired(long firstSeenMs, long nowMs) {
        return firstSeenMs > 0 && nowMs - firstSeenMs > TRIAL_MS;
    }

    public static long trialFirstSeen(Context c) {
        SharedPreferences p = prefs(c);
        long t = p.getLong("trial_first_seen", 0);
        if (t == 0) {
            t = System.currentTimeMillis();
            p.edit().putLong("trial_first_seen", t).apply();
        }
        return t;
    }

    public static boolean isTrialExpired(Context c) {
        return trialExpired(trialFirstSeen(c), System.currentTimeMillis());
    }

    public static long trialDaysLeft(Context c) {
        long left = trialFirstSeen(c) + TRIAL_MS - System.currentTimeMillis();
        return Math.max(0, left / (24 * 60 * 60 * 1000));
    }

    // The expired-trial dialog used to be gated by an Activity field alone, so every
    // recreate() (settings toggles do this) and every orientation change brought it back,
    // and a user who chose "later" was asked again seconds later. The dismissal is
    // persisted instead, and the prompt returns only after a few days — often enough to
    // be honest about the suspended alerts, rare enough not to nag.
    public static final long TRIAL_PROMPT_AGAIN_MS = 3L * 24 * 60 * 60 * 1000;

    public static boolean shouldPromptTrialExpired(long trialFirstSeenMs, long lastPromptMs, long nowMs) {
        if (!trialExpired(trialFirstSeenMs, nowMs)) return false;
        if (lastPromptMs <= 0) return true;
        return nowMs - lastPromptMs >= TRIAL_PROMPT_AGAIN_MS;
    }

    public static boolean shouldPromptTrialExpired(Context c) {
        return shouldPromptTrialExpired(trialFirstSeen(c), trialPromptDismissedAt(c),
                System.currentTimeMillis());
    }

    public static long trialPromptDismissedAt(Context c) {
        return prefs(c).getLong("trial_prompt_at", 0);
    }

    public static void markTrialPromptShown(Context c) {
        prefs(c).edit().putLong("trial_prompt_at", System.currentTimeMillis()).apply();
    }

    public static boolean isAutofillWindowPackage(String pkg) {
        return "android".equals(pkg) || "com.google.android.gms".equals(pkg);
    }

    public static boolean isVoipPackage(String pkg) {
        return pkg != null && VOIP_PACKAGES.contains(pkg);
    }

    public static boolean withinWindow(long lastMs, long nowMs, long windowMs) {
        return lastMs > 0 && nowMs - lastMs >= 0 && nowMs - lastMs < windowMs;
    }

    // The autofill seat is the single most dangerous read seat there is: whatever sits
    // there can read the bank's login fields and the card number as you type them. It used
    // to be "trusted" on the package NAME alone, so any app calling itself
    // com.samsung.keyboard or com.coloros.autofill was excused from the alarm. Only the
    // framework's own seat is trusted by name; everything else must clear the same proof
    // every other privileged seat needs - a real system app, or Play installed it AND it
    // asks for nothing dangerous.
    private static final String[] KNOWN_AUTOFILL_EXACT = {"android", "com.google.android.gms"};

    public static boolean isKnownAutofillPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String p = pkg;
        int s = p.indexOf('/');
        if (s > 0) p = p.substring(0, s);
        for (String ex : KNOWN_AUTOFILL_EXACT) {
            if (ex.equals(p)) return true;
        }
        return false;
    }

    public static boolean isKnownAutofillPackage(Context c, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (isKnownAutofillPackage(pkg)) return true;
        return isTrustedKnownPackage(c, pkg);
    }

    public static String autofillServicePackage(Context c) {
        try {
            String s = Settings.Secure.getString(c.getContentResolver(), "autofill_service");
            if (s == null || s.trim().isEmpty()) return null;
            int slash = s.indexOf('/');
            return slash > 0 ? s.substring(0, slash) : s.trim();
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean luhnValid(String digits) {
        if (digits == null || digits.length() < 13 || digits.length() > 19) return false;
        int sum = 0;
        boolean alt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            char ch = digits.charAt(i);
            if (ch < '0' || ch > '9') return false;
            int d = ch - '0';
            if (alt) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
            alt = !alt;
        }
        return sum % 10 == 0;
    }

    public static boolean ibanMod97Valid(String ibanNoSpacesUpper) {
        if (ibanNoSpacesUpper == null) return false;
        String s = ibanNoSpacesUpper.replace(" ", "").toUpperCase(java.util.Locale.ROOT);
        if (s.length() < 15 || s.length() > 34) return false;
        if (!s.matches("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}")) return false;
        String rearranged = s.substring(4) + s.substring(0, 4);
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < rearranged.length(); i++) {
            char ch = rearranged.charAt(i);
            if (ch >= '0' && ch <= '9') digits.append(ch);
            else digits.append(ch - 'A' + 10);
        }
        try {
            java.math.BigInteger n = new java.math.BigInteger(digits.toString());
            return n.mod(java.math.BigInteger.valueOf(97)).intValue() == 1;
        } catch (Exception e) {
            return false;
        }
    }

    // The URL WITH its path. Scoring a shortener whose PATH carries the bank name
    // (bit.ly/eccp-login) always scored 0 while the pattern stopped at the first '/', so the
    // path never reached the scorer. Both the clipboard and the notification path use this.
    private static final java.util.regex.Pattern URL_FULL_RE =
            java.util.regex.Pattern.compile("https?://[^\\s\"'<>]+", java.util.regex.Pattern.CASE_INSENSITIVE);
    // A host[:port][/path] with NO scheme, hyphens kept inside a label. Deliberately requires a
    // real TLD made of letters, so version strings ("1.2.3") and decimal numbers never match.
    private static final java.util.regex.Pattern SCHEMELESS_URL_RE = java.util.regex.Pattern.compile(
            "(?i)(?<![a-z0-9@._/-])(?:(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,}"
            + "|(?:\\d{1,3}\\.){3}\\d{1,3})"
            + "(?::\\d{2,5})?(?:/[^\\s<>\"'\\])}]*)?");

    private static final java.util.regex.Pattern IBAN_RE =
            java.util.regex.Pattern.compile("(?<![A-Z0-9])[A-Z]{2}[0-9]{2}(?:[ ]?[A-Z0-9]{4}){2,7}(?:[ ]?[A-Z0-9]{1,3})?(?![A-Z0-9])");
    private static final java.util.regex.Pattern CARD_RE =
            java.util.regex.Pattern.compile("(?<![0-9])(?:[0-9][ -]?){12,18}[0-9](?![0-9])");

    // Returns LINK / IBAN / CARD or null. Pure: input is read transiently, never stored by callers.
    public static String clipboardRiskKind(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        String t = text.trim();
        java.util.regex.Matcher um = URL_FULL_RE.matcher(t);
        while (um.find()) {
            String full = um.group();
            String host = hostOf(full);
            if (isImitationHost(host)) return "LINK";
            // An anonymized host on its own is not a bank imitation. It only counts when the
            // full URL ALSO carries a bank token (bit.ly/eccp-login), which linkRiskScore
            // requires; "google.com/search?q=poste" and a bare bit.ly stay clean.
            if (isAnonymizedHost(host) && isSuspiciousLinkText(full)) return "LINK";
            if (isSuspiciousLinkText(full)) return "LINK";
        }
        // People copy a host/path ("baridimob-login.dz-verify.top/account"), not always a full
        // URL with a scheme, and URL_FULL_RE above only matches "http(s)://..." so a schemeless
        // copy of a bank look-alike reported "no dangerous pattern". Only a host that actually
        // IMITATES a bank counts, and only when the token also carries a shape a real operator
        // does not use (hyphen, path, suspicious TLD, punycode, shortener): the bare text
        // "poste.fr" in an ordinary French sentence must stay clean.
        // extractUrls() cannot be reused here: its matcher stops a label at the first hyphen,
        // so "www.poste-dz-secure.xyz/verify" reduced to "www.poste" and escaped the check.
        java.util.regex.Matcher sm = SCHEMELESS_URL_RE.matcher(t);
        while (sm.find()) {
            String token = sm.group();
            String th = hostOf(token);
            if (th.isEmpty()) continue;
            if (isImitationHost(th) && !looksLikeBareBrandDomain(token, th)) return "LINK";
            // A shortener or bare IP on its own accuses nobody; it counts only when the PATH
            // also carries a bank token (bit.ly/eccp-login, 192.168.1.9/baridimob).
            if (isShortenerOrIpOrPuny(th) && hasBankToken(token.toLowerCase(java.util.Locale.ROOT))) return "LINK";
        }
        String upperNoSpaces = t.toUpperCase(java.util.Locale.ROOT).replace(" ", "").replace("-", "");
        java.util.regex.Matcher im = IBAN_RE.matcher(t.toUpperCase(java.util.Locale.ROOT));
        while (im.find()) {
            String cand = im.group().replace(" ", "").replace("-", "");
            if (ibanMod97Valid(cand)) return "IBAN";
        }
        if (ibanMod97Valid(upperNoSpaces.length() <= 34 ? upperNoSpaces : "")) return "IBAN";
        java.util.regex.Matcher cm = CARD_RE.matcher(t);
        while (cm.find()) {
            String digits = cm.group().replace(" ", "").replace("-", "");
            if (luhnValid(digits)) return "CARD";
        }
        return null;
    }

    // A schemeless token only counts when it has a shape a real operator's domain does not:
    // a path, a hyphen, digits, a suspicious TLD, punycode, or a shortener/bare IP. Without
    // this, pasting the sentence "j'ouvre poste.fr demain" into a password manager would raise
    // a bank-alert. A leaked copy of a phishing address ("baridimob-secure-login.dz-verify.top
    // /account") always has at least one of these.
    static boolean looksLikeBareBrandDomain(String token, String host) {
        if (host == null || host.isEmpty()) return true;
        String u = token.toLowerCase(java.util.Locale.ROOT);
        if (u.indexOf('/') >= 0) return false;
        if (u.indexOf('?') >= 0) return false;
        if (host.indexOf('-') >= 0) return false;
        if (isShortenerOrIpOrPuny(host)) return false;
        for (char c : host.toCharArray()) if (c >= '0' && c <= '9') return false;
        for (String tld : SUS_TLDS) if (host.endsWith(tld)) return false;
        return true;
    }

    private static final String[] CAPTURE_PROMPT_WORDS = {
            "مشاركة الشاشة", "بث الشاشة", "عرض الشاشة", "screen cast", "screen sharing",
            "cast your screen", "start casting", "هل تريد البث", "partager votre écran",
            "diffuser votre écran", "partage d'écran", "commencer la diffusion"
    };

    public static boolean looksLikeCapturePrompt(String text) {
        if (text == null || text.isEmpty()) return false;
        String low = text.toLowerCase(java.util.Locale.ROOT);
        for (String w : CAPTURE_PROMPT_WORDS) {
            if (low.contains(w)) return true;
        }
        // Proximity rule (wording-proof): a screen word near a sharing/casting word.
        String[] screenWords = {"شاشة", "شاشت", "screen", "écran", "ecran"};
        String[] shareWords = {"مشاركة", "بث", "عرض", "cast", "share", "sharing", "partager", "diffuser", "partage", "diffusion", "projection", "mirror"};
        boolean sw = false, sh = false;
        for (String w : screenWords) if (low.contains(w)) { sw = true; break; }
        for (String w : shareWords) if (low.contains(w)) { sh = true; break; }
        return sw && sh;
    }

    public static boolean isProxyConfigured(String host, String portStr) {
        if (host == null || portStr == null) return false;
        String h = host.trim().toLowerCase(java.util.Locale.ROOT);
        String p = portStr.trim();
        if (h.isEmpty() || p.isEmpty() || "null".equals(h)) return false;
        if ("127.0.0.1".equals(h) || "localhost".equals(h) || "::1".equals(h) || "10.0.2.2".equals(h)) return false;
        try {
            int port = Integer.parseInt(p);
            return port >= 1 && port <= 65535;
        } catch (Exception e) {
            return false;
        }
    }

    public static String globalProxyHostPort(Context c) {
        try {
            String combined = Settings.Global.getString(c.getContentResolver(), "http_proxy");
            if (combined != null && !combined.trim().isEmpty() && !"null".equals(combined.trim())) {
                int colon = combined.trim().lastIndexOf(':');
                if (colon > 0 && isProxyConfigured(combined.trim().substring(0, colon), combined.trim().substring(colon + 1))) {
                    return combined.trim();
                }
            }
            String host = Settings.Global.getString(c.getContentResolver(), "global_http_proxy_host");
            String port = Settings.Global.getString(c.getContentResolver(), "global_http_proxy_port");
            if (isProxyConfigured(host, port)) return host.trim() + ":" + port.trim();
            return "";
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean isVoipAudioActive(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            return am != null && am.getMode() == AudioManager.MODE_IN_COMMUNICATION;
        } catch (Exception e) {
            return false;
        }
    }

    private static final Set<String> KNOWN_IME = new HashSet<>();
    static {
        KNOWN_IME.add("com.google.android.inputmethod.latin");
        KNOWN_IME.add("com.samsung.android.honeyboard");
        KNOWN_IME.add("com.touchtype.swiftkey");
        KNOWN_IME.add("com.iflytek.inputmethod");
        KNOWN_IME.add("com.baidu.inputmethod");
        KNOWN_IME.add("com.oplus.keyboard");
        KNOWN_IME.add("com.android.inputmethod.latin");
        KNOWN_IME.add("com.google.android.inputmethod.pinyin");
    }

    // Exact identities only. The keyboard is the seat that sees every keystroke typed into
    // the bank, so an open prefix such as com.google.android.inputmethod. is not proof:
    // a Play listing can publish com.google.android.inputmethod.anything and be excused
    // from the alarm by its name alone. Unknown keyboards are not accused either - the
    // Context overload accepts one that Play installed with a clean permission profile.
    public static boolean isKnownImePackage(String pkg) {
        if (pkg == null) return false;
        String p = pkg;
        int s = p.indexOf('/');
        if (s > 0) p = p.substring(0, s);
        return KNOWN_IME.contains(p);
    }

    // An unreadable keyboard setting is not an unknown keyboard. currentImePackage() returns
    // null when the secure setting cannot be read (restricted profile, OEM quirks), and the
    // bank-open check passed that null straight to isKnownImePackage, which is false for null
    // - so the app accused "a keyboard we do not recognise" and printed an empty name, on a
    // device whose keyboard it simply could not see. Alert only on a package that was read.
    public static boolean shouldAlertUnknownIme(String imePkg, boolean knownIme) {
        if (imePkg == null) return false;
        if (imePkg.trim().isEmpty()) return false;
        return !knownIme;
    }

    public static boolean isSystemApp(Context c, String pkg) {
        if (c == null || pkg == null) return false;
        String p = pkg;
        int s = p.indexOf('/');
        if (s > 0) p = p.substring(0, s);
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(p, 0);
            return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
        } catch (Exception e) {
            return false;
        }
    }

    // A keyboard installed from Play Store with no SMS/overlay/boot requests is
    // behaviorally clean whatever its brand — trust the profile, not a name list.
    public static boolean imeInstallerTrusted(String installerPkg, String[] perms) {
        if (!"com.android.vending".equals(installerPkg)) return false;
        if (perms != null) {
            for (String p : perms) {
                if (p != null && (p.contains("READ_SMS") || p.contains("RECEIVE_SMS")
                        || p.contains("SYSTEM_ALERT_WINDOW") || p.contains("RECEIVE_BOOT_COMPLETED"))) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean isKnownImePackage(Context c, String pkg) {
        if (isKnownImePackage(pkg) || isSystemApp(c, pkg)) return true;
        if (c == null || pkg == null) return false;
        String p = pkg;
        int s = p.indexOf('/');
        if (s > 0) p = p.substring(0, s);
        try {
            PackageManager pm = c.getPackageManager();
            String installer = installerOf(pm, p);
            if (!"com.android.vending".equals(installer)) return false;
            PackageInfo pi = pm.getPackageInfo(p, PackageManager.GET_PERMISSIONS);
            return imeInstallerTrusted(installer, pi == null ? null : pi.requestedPermissions);
        } catch (Exception e) {
            return false;
        }
    }

    // Vendor prefixes are a naming convention, not a proof of origin: a Play listing can
    // publish under com.android.* or com.samsung.* and become "trusted" for free, which is
    // exactly the name the malware picks. A prefix therefore only SKIPS the alarm when the
    // package is a real system app, or when Play installed it AND it asks for nothing
    // dangerous. Pure: the installer and the permission list are the inputs.
    public static boolean prefixTrustIsEnough(String pkg, boolean systemApp, String installerPkg,
                                              String[] requestedPerms) {
        if (pkg == null) return false;
        if (systemApp) return true;
        if (requestedPerms != null) {
            for (String p : requestedPerms) {
                if (p != null && (p.contains("READ_SMS") || p.contains("RECEIVE_SMS")
                        || p.contains("SEND_SMS") || p.contains("SYSTEM_ALERT_WINDOW")
                        || p.contains("BIND_ACCESSIBILITY_SERVICE")
                        || p.contains("CAPTURE_VIDEO_OUTPUT"))) {
                    return false;
                }
            }
        }
        return "com.android.vending".equals(installerPkg);
    }

    public static boolean isTrustedKnownPackage(Context c, String pkg) {
        if (pkg == null) return false;
        boolean system = isSystemApp(c, pkg);
        if (system) return true;
        boolean prefixed = pkg.startsWith("com.android.") || pkg.startsWith("com.google.android.")
                || pkg.startsWith("com.samsung.") || pkg.startsWith("com.oplus.")
                || pkg.startsWith("com.coloros.");
        if (!prefixed) return false;
        if (c == null) return false;
        String[] perms = null;
        String installer = null;
        try {
            PackageManager pm = c.getPackageManager();
            installer = installerOf(pm, pkg);
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
            perms = pi == null ? null : pi.requestedPermissions;
        } catch (Exception ignored) {
        }
        // An unreadable package is not a trusted one.
        if (installer == null && perms == null) return false;
        return prefixTrustIsEnough(pkg, false, installer, perms);
    }

    public static String currentImePackage(Context c) {
        try {
            String ime = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ime == null) return null;
            int s = ime.indexOf('/');
            return s > 0 ? ime.substring(0, s) : ime;
        } catch (Exception e) {
            return null;
        }
    }

    public static float fontScale(Context c) {
        return prefs(c).getBoolean("senior_mode", false) ? 1.35f : 1.0f;
    }

    public static boolean isSenior(Context c) {
        return prefs(c).getBoolean("senior_mode", false);
    }

    public static void setSenior(Context c, boolean on) {
        prefs(c).edit().putBoolean("senior_mode", on).apply();
    }

    public static boolean isA11yListed(Context c) {
        try {
            String s = Settings.Secure.getString(c.getContentResolver(), "enabled_accessibility_services");
            return serviceListed(s, c.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isNlsListed(Context c) {
        try {
            String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
            return serviceListed(s, c.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isIgnoringBattery(Context c) {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isColorOsLike() {
        try {
            String s = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(java.util.Locale.ROOT);
            return s.contains("realme") || s.contains("oppo") || s.contains("oneplus");
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent batteryExemptionIntent(Context c) {
        if (isColorOsLike()) {
            return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + c.getPackageName()));
        }
        return new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + c.getPackageName()));
    }

    // The SMS holder and a device administrator are the two highest-value seats on the
    // phone: the first reads every OTP, the second cannot be uninstalled. Both used to be
    // "known" purely by package-name prefix, so malware published as com.android.sms
    // became trusted for free and the alert built to catch exactly its behaviour never
    // fired. Trust now comes from the package's place on the phone, not from its name.
    public static boolean isKnownSmsHolder(Context c, String pkg) {
        if (pkg == null) return false;
        String p = pkg;
        int s = p.indexOf('/');
        if (s > 0) p = p.substring(0, s);
        if (isSystemApp(c, p)) return true;
        return playInstallsClean(c, p);
    }

    // A subscription-id change is the only thing that can mean "the SIM moved". Both sides must be
    // known: an unknown previous id (-1, listener just registered) is a baseline, not an event, and
    // a first-ever reading is not a swap either. Pure so the rule is testable without Telephony.
    public static boolean isSubscriptionChange(int prevSubId, int nowSubId) {
        if (prevSubId < 0 || nowSubId < 0) return false;
        return prevSubId != nowSubId;
    }

    // The previous id was present and now there is none: the subscription went away (SIM removed
    // or the data subscription was cleared). That is a reportable transition too.
    public static boolean isSubscriptionLost(int prevSubId, int nowSubId) {
        return prevSubId >= 0 && nowSubId < 0;
    }

    // The first SMS-holder seen is treated as the user's own choice. GuardianA11yFull used to
    // record that baseline only while the bank was open, so any app that grabbed the default-SMS
    // seat BEFORE the first bank session simply became the baseline and was never reported. Pin
    // it as early as we can (app open, boot, service connection) so the baseline reflects the
    // phone as the user normally has it.
    public static void baselineSmsHolder(Context c) {
        if (c == null) return;
        try {
            SharedPreferences p = prefs(c);
            if (p.getString("sms_holder_pkg", null) != null) return;
            String holder = android.provider.Telephony.Sms.getDefaultSmsPackage(c);
            if (holder != null && !holder.isEmpty()) {
                p.edit().putString("sms_holder_pkg", holder).apply();
            }
        } catch (Exception ignored) {
        }
    }
    public static boolean isKnownAdminPackage(Context c, String pkg) {
        if (pkg == null) return false;
        String p = pkg;
        int s = p.indexOf('/');
        if (s > 0) p = p.substring(0, s);
        if (isSystemApp(c, p)) return true;
        return playInstallsClean(c, p);
    }

    // Play installed it AND it asks for none of the capabilities that turn a trusted app
    // into an attack tool. A package we cannot read is not a trusted one.
    public static boolean playInstallsClean(Context c, String pkg) {
        if (c == null || pkg == null) return false;
        try {
            PackageManager pm = c.getPackageManager();
            String installer = installerOf(pm, pkg);
            if (!"com.android.vending".equals(installer)) return false;
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
            String[] perms = pi == null ? null : pi.requestedPermissions;
            return prefixTrustIsEnough(pkg, false, installer, perms);
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isVpnActive(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network n = cm.getActiveNetwork();
            if (n == null) return false;
            NetworkCapabilities cap = cm.getNetworkCapabilities(n);
            return cap != null && cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
        } catch (Exception e) {
            return false;
        }
    }

    public static String networkKind(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return "تعذر قراءتها";
            Network n = cm.getActiveNetwork();
            if (n == null) return "غير متصل";
            NetworkCapabilities cap = cm.getNetworkCapabilities(n);
            if (cap == null) return "تعذر قراءتها";
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return "VPN مفعّل";
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "بيانات الهاتف";
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "إيثرنت";
            return "أخرى";
        } catch (Exception e) {
            return "تعذر قراءتها";
        }
    }

    public static boolean isDeviceSecure(Context c) {
        try {
            android.app.KeyguardManager km = (android.app.KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isDeviceSecure();
        } catch (Exception e) {
            return false;
        }
    }

    private static final String[] STREAM_KNOWN = {
            "nexo", "drama spool", "veloxtv", "time movies", "watchpvr", "viber shoot", "vibershoot", "piex"
    };

    private static String installerOf(PackageManager pm, String pkg) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                String s = pm.getInstallSourceInfo(pkg).getInstallingPackageName();
                if (s != null) return s;
            }
        } catch (Exception ignored) {
        }
        try {
            return pm.getInstallerPackageName(pkg);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean hasDangerousRequest(PackageManager pm, String pkg) {
        try {
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
            if (pi.requestedPermissions != null) {
                for (String p : pi.requestedPermissions) {
                    if (p.contains("READ_SMS") || p.contains("RECEIVE_SMS")
                            || p.contains("SYSTEM_ALERT_WINDOW") || p.contains("READ_PHONE_STATE")) return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static boolean isStreamSuspectApp(Context ctx, ApplicationInfo ai) {
        PackageManager pm = ctx.getPackageManager();
        String label;
        try {
            label = String.valueOf(pm.getApplicationLabel(ai)).toLowerCase(java.util.Locale.ROOT);
        } catch (Exception ignored) {
            return false;
        }
        boolean known = false;
        for (String k : STREAM_KNOWN) {
            if (label.contains(k)) { known = true; break; }
        }
        boolean generic = label.contains("iptv") || label.contains("movies") || label.contains("stream");
        if (!known && !generic) return false;
        if ("com.android.vending".equals(installerOf(pm, ai.packageName))) return false;
        return known || hasDangerousRequest(pm, ai.packageName);
    }

    public static String signerHash(Context ctx, String pkg) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
            if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null) {
                Signature[] cur = pi.signingInfo.getApkContentsSigners();
                if (cur != null && cur.length > 0) return sha256Hex(cur[0]);
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static void maybeAlertBankMismatch(Context ctx, String pkg, String resLine) {
        String hash = signerHash(ctx, pkg);
        if (PKG_BARIDIMOB.equals(pkg) && PIN_BARIDIMOB_SUSPECT && !hash.isEmpty()) {
            int prefix = 0;
            int max = Math.min(hash.length(), PIN_BARIDIMOB.length());
            while (prefix < max && Character.toLowerCase(hash.charAt(prefix)) == Character.toLowerCase(PIN_BARIDIMOB.charAt(prefix))) prefix++;
            // Official app shares a long prefix with the truncated stored pin (dropped chars);
            // a random clone signer will not. Suppress only the likely-official case.
            if (prefix >= 12) return;
        }
        SharedPreferences p = prefs(ctx);
        String key = "bankwarn_" + pkg;
        if (!hash.isEmpty() && hash.equals(p.getString(key, ""))) return;
        alertCooldownApp(ctx, "bankclone_" + pkg, "تنبيه خطير: تطبيق بنك بتوقيع مختلف",
                resLine + " لا تدخل فيه أبداً ولا تكتب فيه أي سرّ — احذفه واعتمد نسخة Play Store فقط." + FIND_APP_HINT,
                10 * 60 * 1000, pkg);
        if (!hash.isEmpty()) p.edit().putString(key, hash).apply();
    }

    public static void checkBankSignaturesAlert(Context ctx) {
        try {
            PackageManager pm = ctx.getPackageManager();
            String r1 = checkPin(pm, PKG_BARIDIMOB, PIN_BARIDIMOB);
            if (r1.contains("تحذير")) maybeAlertBankMismatch(ctx, PKG_BARIDIMOB, r1);
            String r2 = checkPin(pm, PKG_ECCP, PIN_ECCP);
            if (r2.contains("تحذير")) maybeAlertBankMismatch(ctx, PKG_ECCP, r2);
        } catch (Exception ignored) {
        }
    }

    // Bumped whenever a new risk id prefix joins the baseline. A baseline stored by an
    // older build is incomplete, so its first read must seed silently instead of alerting
    // over apps the user already had installed.
    static final int RISK_BASELINE_VERSION = 2;

    // Pure, JVM-testable: may this newly seen risk be announced, or is it only being
    // absorbed into an older baseline?
    public static boolean riskBaselineIsLegacy(int storedVersion) {
        return storedVersion < RISK_BASELINE_VERSION;
    }

    public static void checkInstalledRisksAlert(Context ctx) {
        try {
            Set<String> cur = new HashSet<>();
            for (String s : streamSuspects(ctx)) {
                int i = s.lastIndexOf('(');
                int j = s.lastIndexOf(')');
                if (i >= 0 && j > i) cur.add("S:" + s.substring(i + 1, j));
            }
            PackageManager pm = ctx.getPackageManager();
            for (String rat : RAT_PACKAGES) {
                try {
                    pm.getPackageInfo(rat, 0);
                    cur.add("R:" + rat);
                } catch (Exception ignored) {
                }
            }
            try {
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                    if (ai.packageName.equals(ctx.getPackageName())) continue;
                    try {
                        PackageInfo pi2 = pm.getPackageInfo(ai.packageName, PackageManager.GET_PERMISSIONS);
                        if (requestsRebootPermission(pi2.requestedPermissions)) cur.add("B:" + ai.packageName);
                        if (hasDangerousCombo(pi2.requestedPermissions)) cur.add("D:" + ai.packageName);
                        if (pi2.firstInstallTime > System.currentTimeMillis() - 90L * 24 * 3600 * 1000) {
                            String lab = String.valueOf(pm.getApplicationLabel(ai));
                            if (isBankLabelMimic(lab, ai.packageName)) cur.add("L:" + ai.packageName);
                            if (iconMatchesOfficialBank(ctx, ai.packageName)) cur.add("I:" + ai.packageName);
                        }
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception ignored) {
            }
            try {
                a11yDeclarersCache = null;
                capCache.clear();
                for (String cpkg : accessibilityServicePackages(ctx)) {
                    if (cpkg.equals(ctx.getPackageName()) || isSystemApp(ctx, cpkg)) continue;
                    try {
                        PackageInfo pi4 = pm.getPackageInfo(cpkg, PackageManager.GET_PERMISSIONS);
                        if (isScreenCapableProfile(true, pi4 == null ? null : pi4.requestedPermissions)) {
                            cur.add("C:" + cpkg);
                        }
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception ignored) {
            }
            SharedPreferences p = prefs(ctx);
            if (!p.contains("install_risks_prev")) {
                p.edit().putStringSet("install_risks_prev", cur)
                        .putInt("install_risks_v", RISK_BASELINE_VERSION).apply();
                return;
            }
            Set<String> prev = p.getStringSet("install_risks_prev", new HashSet<>());
            // Upgrade guard. A baseline written by an older build is incomplete: it was
            // collected before this kind of entry existed, so seeding it silently avoids a
            // one-time flood over apps that were already installed and already known. The
            // old test ("if any D:/L:/I: entry is present the baseline is modern") was wrong
            // for C: (accessibility + screen vision), which arrived after the first baseline:
            // a phone with no D:/L:/I: entry at all kept counting as legacy forever, and every
            // pre-existing password manager and accessibility tool was announced once as "an
            // app that can see your screen". The version is written explicitly now, so the
            // question is answered by the record instead of inferred from the content.
            boolean legacyBaseline = p.getInt("install_risks_v", 1) < RISK_BASELINE_VERSION;
            for (String id : cur) {
                if (prev.contains(id)) continue;
                if (legacyBaseline) continue;
                String pkg = id.substring(2);
                if (id.startsWith("R:")) {
                    alertCooldownApp(ctx, riskCooldownKey(id), "تنبيه: تطبيق تحكم عن بُعد مثبت",
                            "وُجد تطبيق تحكم/مشاركة شاشة مثبتاً: " + displayName(ctx, pkg) + ". إن لم تثبّته بنفسك لغرضك الخاص فراجعه واحذفه، ولا تفتح البنك أثناء جلسات فيه." + FIND_APP_HINT,
                            10 * 60 * 1000, pkg);
                } else if (id.startsWith("B:")) {
                    alertCooldownApp(ctx, riskCooldownKey(id), "تنبيه: تطبيق يطلب إعادة تشغيل الهاتف",
                            "وُجد تطبيق يطلب إذن إعادة تشغيل الهاتف (REBOOT): " + displayName(ctx, pkg) + ". تطبيق عادي لا يستطيع استعمال هذا الإذن وحده (محمي للنظام)، فوجوده علامة مشبوهة جداً — احذفه إن لم تعرفه." + FIND_APP_HINT,
                            10 * 60 * 1000, pkg);
                } else if (id.startsWith("C:")) {
                    alertCooldownApp(ctx, riskCooldownKey(id), "تنبيه: تطبيق قادر على رؤية شاشتك والتحكم بها",
                            "وُجد تطبيق مثبت حديثاً يملك قدرة رؤية الشاشة والتحكم بها (خدمة وصول + ظهور فوق التطبيقات/بدء تلقائي): " + displayName(ctx, pkg) + ". هكذا تعمل تطبيقات مشاركة الشاشة والتحكم عن بعد مهما اختلف اسمها. إن لم تثبّته بنفسك لغرض تعرفه فراجعه واحذفه، ولا تفتح البنك أثناء استخدامه." + FIND_APP_HINT,
                            10 * 60 * 1000, pkg);
                } else if (id.startsWith("L:")) {
                    alertCooldownApp(ctx, riskCooldownKey(id), "تنبيه خطير: تطبيق يقلّد اسم البنك",
                            "وُجد تطبيق مثبت يحمل اسم بنك (BaridiMob / بريدي موب / البطاقة الذهبية) لكن حزمته ليست حزمة التطبيق الرسمي: " + displayName(ctx, pkg) + ". التطبيق الرسمي الوحيد يُثبَّت من Play Store فقط. لا تدخل فيه أبداً واحذفه فوراً." + FIND_APP_HINT,
                            10 * 60 * 1000, pkg);
                } else if (id.startsWith("I:")) {
                    alertCooldownApp(ctx, riskCooldownKey(id), "تنبيه خطير: أيقونة تطابق أيقونة البنك الرسمي",
                            "وُجد تطبيق مثبت حديثاً أيقونته مطابقة تقريباً لأيقونة البنك الرسمي لكنه ليس هو: " + displayName(ctx, pkg) + ". التطبيق الرسمي الوحيد يُثبَّت من Play Store فقط. لا تدخل فيه أبداً واحذفه فوراً." + FIND_APP_HINT,
                            10 * 60 * 1000, pkg);
                } else if (id.startsWith("D:")) {
                    alertCooldownApp(ctx, riskCooldownKey(id), "تنبيه: تطبيق بصلاحيات خطرة مجتمعة",
                            "وُجد تطبيق مثبت حديثاً يجمع صلاحيات خطرة (رسائل SMS + ظهور فوق التطبيقات): " + displayName(ctx, pkg) + ". هذا التركيب نموذجي لتطبيقات التجسس والتحكم عن بعد مهما كان اسمها. راجعه واحذفه إن لم تعرفه." + FIND_APP_HINT,
                            10 * 60 * 1000, pkg);
                } else {
                    alertCooldownApp(ctx, riskCooldownKey(id), "تنبيه: تطبيق بث جانبي مشتبه",
                            "وُجد تطبيق بث مثبت: " + displayName(ctx, pkg) + "، من خارج Play. تطبيقات بث جانبية قد تخفي تحكماً عن بُعد لسرقة بريدي موب — راجعه واحذفه إن لم تعرفه." + FIND_APP_HINT,
                            10 * 60 * 1000, pkg);
                }
            }
            p.edit().putStringSet("install_risks_prev", cur).apply();
        } catch (Exception ignored) {
        }
    }

    public static void onPackageInstalled(Context ctx, String pkg) {
        if (pkg == null || pkg.equals(ctx.getPackageName())) return;
        // Invalidate first, before any branch can return: this package may have had its
        // verdicts cached by the running accessibility service, and a reinstall changes
        // firstInstallTime and can change its declared capabilities.
        a11yDeclarersCache = null;
        capCache.remove(pkg);
        forgetInstallCache(pkg);
        try {
            if (isBank(pkg)) {
                String pin = PKG_BARIDIMOB.equals(pkg) ? PIN_BARIDIMOB : PIN_ECCP;
                String res = checkPin(ctx.getPackageManager(), pkg, pin);
                if (res.contains("تحذير")) {
                    maybeAlertBankMismatch(ctx, pkg,
                            "ثُبّت للتو تطبيق يحمل اسم حزمة البنك الرسمية: " + displayName(ctx, pkg) + "، لكنه ليس التطبيق الرسمي (توقيعه مختلف).");
                }
                return;
            }
            if (RAT_PACKAGES.contains(pkg)) {
                stampRat(ctx, pkg, "ratcontrol");
                alertCooldownApp(ctx, "ratinstall_" + pkg, "تنبيه: ثُبّت تطبيق تحكم عن بُعد",
                        "ثُبّت للتو تطبيق تحكم/مشاركة شاشة: " + displayName(ctx, pkg) + ". إن لم تثبّته بنفسك لغرضك الخاص فاحذفه فوراً، ولا تفتح التطبيق المالي أثناء أي جلسة فيه." + FIND_APP_HINT,
                        10 * 60 * 1000, pkg);
                return;
            }
            if (isScreenCapableCached(ctx, pkg) && !isTrustedKnownPackage(ctx, pkg)) {
                alertCooldownApp(ctx, "capinstall_" + pkg, "تنبيه: تطبيق قادر على رؤية شاشتك والتحكم بها",
                        "ثُبّت للتو تطبيق يملك قدرة رؤية الشاشة والتحكم بها (خدمة وصول + ظهور فوق التطبيقات/بدء تلقائي): " + displayName(ctx, pkg) + ". هكذا تعمل تطبيقات مشاركة الشاشة والتحكم عن بعد مهما اختلف اسمها. إن لم تثبّته بنفسك لغرض تعرفه فاحذفه، ولا تفتح البنك أثناء استخدامه." + FIND_APP_HINT,
                        10 * 60 * 1000, pkg);
                stampRat(ctx, pkg, "screencap");
                return;
            }
            PackageManager pm = ctx.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            String labNow = String.valueOf(pm.getApplicationLabel(ai));
            if (isBankLabelMimic(labNow, pkg)) {
                alertCooldownApp(ctx, "mimicinstall_" + pkg, "تنبيه خطير: تطبيق يقلّد اسم البنك",
                        "ثُبّت للتو تطبيق يحمل اسم بنك (BaridiMob / بريدي موب / البطاقة الذهبية) لكن حزمته ليست حزمة التطبيق الرسمي: " + displayNameForAlert(labNow, pkg) + ". التطبيق الرسمي الوحيد يُثبَّت من Play Store فقط. لا تدخل فيه أبداً واحذفه فوراً." + FIND_APP_HINT,
                        10 * 60 * 1000, pkg);
                return;
            }
            if (iconMatchesOfficialBank(ctx, pkg)) {
                alertCooldownApp(ctx, "iconinstall_" + pkg, "تنبيه خطير: أيقونة تطابق أيقونة البنك الرسمي",
                        "ثُبّت للتو تطبيق أيقونته مطابقة تقريباً لأيقونة البنك الرسمي لكنه ليس هو: " + displayNameForAlert(labNow, pkg) + ". التطبيق الرسمي الوحيد يُثبَّت من Play Store فقط. لا تدخل فيه أبداً واحذفه فوراً." + FIND_APP_HINT,
                        10 * 60 * 1000, pkg);
                return;
            }
            try {
                PackageInfo piNow = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
                if (piNow != null && hasDangerousCombo(piNow.requestedPermissions)
                        && !isTrustedKnownPackage(ctx, pkg)) {
                    alertCooldownApp(ctx, "dangerinstall_" + pkg, "تنبيه: تطبيق بصلاحيات خطرة مجتمعة",
                            "ثُبّت للتو تطبيق يجمع صلاحيات خطرة (رسائل SMS + ظهور فوق التطبيقات): " + displayName(ctx, pkg) + ". هذا التركيب نموذجي لتطبيقات التجسس والتحكم عن بعد مهما كان اسمها. راجعه واحذفه إن لم تعرفه." + FIND_APP_HINT,
                            10 * 60 * 1000, pkg);
                    stampRat(ctx, pkg, "dangerperms");
                    return;
                }
            } catch (Exception ignored) {
            }
            if (isStreamSuspectApp(ctx, ai)) {
                String label = String.valueOf(pm.getApplicationLabel(ai));
                alertCooldownApp(ctx, "stream_" + pkg, "تنبيه: تطبيق بث جانبي مشتبه",
                        "ثُبّت للتو تطبيق بثّ: " + displayNameForAlert(label, pkg) + "، من خارج Play. تطبيقات بث جانبية قد تخفي تحكماً عن بُعد لسرقة بريدي موب — راجعه واحذفه إن لم تعرفه." + FIND_APP_HINT,
                        10 * 60 * 1000, pkg);
            }
        } catch (Exception ignored) {
        }
    }

    private static Set<String> splitColonPkgs(String setting) {
        Set<String> out = new HashSet<>();
        if (setting == null) return out;
        for (String ent : setting.split(":")) {
            String pkg = ent.contains("/") ? ent.substring(0, ent.indexOf('/')) : ent;
            pkg = pkg.trim();
            if (!pkg.isEmpty()) out.add(pkg);
        }
        return out;
    }

    private static void diffSetAlert(Context ctx, SharedPreferences p, String key, Set<String> nowSet,
                                     int mode, String title, String bodyPrefix) {
        if (!p.contains(key)) {
            p.edit().putStringSet(key, nowSet).apply();
            return;
        }
        Set<String> prev = p.getStringSet(key, new HashSet<>());
        for (String pkg : nowSet) {
            if (prev.contains(pkg) || pkg.equals(ctx.getPackageName())) continue;
            boolean trusted = (mode == 2) ? isKnownAdminPackage(ctx, pkg) : isTrustedKnownPackage(ctx, pkg);
            if (trusted) continue;
            alertCooldownApp(ctx, "capchg_" + mode + "_" + pkg, title,
                    bodyPrefix + displayName(ctx, pkg) + "." + FIND_APP_HINT,
                    ALERT_COOLDOWN_MS, pkg);
        }
        p.edit().putStringSet(key, nowSet).apply();
    }

    private static void diffSingleAlert(Context ctx, SharedPreferences p, String key, String nowVal,
                                        boolean suspicious, String title, String bodyPrefix) {
        if (!p.contains(key)) {
            p.edit().putString(key, nowVal == null ? "" : nowVal).apply();
            return;
        }
        String prev = p.getString(key, "");
        p.edit().putString(key, nowVal == null ? "" : nowVal).apply();
        if (nowVal != null && !nowVal.equals(prev) && suspicious) {
            alertCooldownApp(ctx, "capsingle_" + key, title,
                    bodyPrefix + displayName(ctx, nowVal) + "." + FIND_APP_HINT,
                    ALERT_COOLDOWN_MS, nowVal);
        }
    }

    // Snapshot-diff of dangerous capability grants: alert when a NEW unknown entry appears
    // (accessibility service enabled, notification listener, device admin, IME/SMS/autofill switch).
    public static void checkCapabilityChangesAlert(Context ctx) {
        try {
            SharedPreferences p = prefs(ctx);
            diffSetAlert(ctx, p, "snap_a11y",
                    splitColonPkgs(Settings.Secure.getString(ctx.getContentResolver(), "enabled_accessibility_services")),
                    0, "تنبيه: فُعّلت خدمة وصول جديدة",
                    "فُعّلت خدمة وصول جديدة في هاتفك: ");
            diffSetAlert(ctx, p, "snap_nls",
                    splitColonPkgs(Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners")),
                    1, "تنبيه: تطبيق جديد يقرأ إشعاراتك",
                    "تطبيق جديد بدأ يقرأ إشعاراتك: ");
            DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            Set<String> adminsNow = new HashSet<>();
            try {
                List<ComponentName> admins = dpm == null ? null : dpm.getActiveAdmins();
                if (admins != null) {
                    for (ComponentName cn : admins) adminsNow.add(cn.getPackageName());
                }
            } catch (Exception ignored) {
            }
            diffSetAlert(ctx, p, "snap_admins", adminsNow,
                    2, "تنبيه: صلاحية مسؤول جهاز جديدة",
                    "تطبيق بصلاحية مسؤول الجهاز ظهر حديثاً في هاتفك: ");
            String imeNow = currentImePackage(ctx);
            diffSingleAlert(ctx, p, "snap_ime", imeNow,
                    !isKnownImePackage(ctx, imeNow),
                    "تنبيه: تغيّرت لوحة المفاتيح الافتراضية",
                    "أصبحت لوحة المفاتيح الافتراضية: ");
            String smsNow = null;
            try {
                smsNow = android.provider.Telephony.Sms.getDefaultSmsPackage(ctx);
            } catch (Exception ignored) {
            }
            diffSingleAlert(ctx, p, "snap_sms", smsNow,
                    smsNow != null && !isKnownSmsHolder(ctx, smsNow),
                    "تنبيه: تغيّر تطبيق الرسائل الافتراضي",
                    "أصبح تطبيق الرسائل الافتراضي: ");
            String afNow = autofillServicePackage(ctx);
            diffSingleAlert(ctx, p, "snap_autofill", afNow,
                    afNow != null && !isKnownAutofillPackage(ctx, afNow),
                    "تنبيه: تغيّرت خدمة الملء التلقائي",
                    "أصبحت خدمة الملء التلقائي الافتراضية: ");
            // Wireless debugging silently turned ON (RAT self-pairing pattern): alert on 0->1.
            String wifiNow = isWirelessDebuggingOn(ctx) ? "1" : "0";
            String prevWifi = p.getString("snap_adbwifi", null);
            p.edit().putString("snap_adbwifi", wifiNow).apply();
            if ("0".equals(prevWifi) && "1".equals(wifiNow)) {
                alertCooldown(ctx, "adbwifi_on", "تنبيه: فُعّل التصحيح اللاسلكي بصمت",
                        "فُعّل «التصحيح عبر Wi-Fi» في هاتفك دون أن تفعّله بنفسك فيما يبدو. أحصنة طروادة بنكية حديثة (RatHat) تفعّله خفية عبر صلاحية الوصول ثم تقترن بهاتفك وتصبح بصلاحية shell على كامل الهاتف. أطفئه فوراً من خيارات المطور وراجع تطبيقات الوصول المفعّلة.",
                        ALERT_COOLDOWN_MS);
            }
            // Always-on adbd tunnel on loopback 5555 (TZRat pattern): alert on appearance.
            String portNow = isAdb5555Listening() ? "1" : "0";
            String prevPort = p.getString("snap_adb5555", null);
            p.edit().putString("snap_adb5555", portNow).apply();
            if ("0".equals(prevPort) && "1".equals(portNow)) {
                alertCooldown(ctx, "adb5555_on", "تنبيه: منفذ ADB ‏5555 مفتوح على هاتفك",
                        "يستمع منفذ تصحيح الأخطاء ‏5555 محلياً على هاتفك الآن — هذا نفق سيطرة خبيث معروف (TZRat) يبقي جلسة مطوّر للمجرم حتى بعد إعادة التشغيل. أطفئ خيارات المطور والتصحيح اللاسلكي فوراً وافحص تطبيقات الوصول.",
                        ALERT_COOLDOWN_MS);
            }
            // USB debugging / Developer Options silently turned ON (same self-enable pattern,
            // port-agnostic: the toggle is the invariant, not any fixed port number).
            String adbNow = "0";
            try {
                adbNow = Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.ADB_ENABLED, 0) != 0 ? "1" : "0";
            } catch (Exception ignored) { }
            String prevAdb = p.getString("snap_adb_enabled", null);
            p.edit().putString("snap_adb_enabled", adbNow).apply();
            if ("0".equals(prevAdb) && "1".equals(adbNow)) {
                alertCooldown(ctx, "adb_usb_on", "تنبيه: فُعّل تصحيح USB بصمت",
                        "فُعّل «تصحيح أخطاء USB» في هاتفك دون أن تفعّله بنفسك فيما يبدو. أحصنة طروادة حديثة تفعّل ADB بنفسها للسيطرة الكاملة على الهاتف. أطفئه فوراً من خيارات المطور إن لم تكن بحاجة له.",
                        ALERT_COOLDOWN_MS);
            }
            String devNow = "0";
            try {
                devNow = Settings.Global.getInt(ctx.getContentResolver(), "development_settings_enabled", 0) != 0 ? "1" : "0";
            } catch (Exception ignored) { }
            String prevDev = p.getString("snap_dev_opts", null);
            p.edit().putString("snap_dev_opts", devNow).apply();
            if ("0".equals(prevDev) && "1".equals(devNow)) {
                alertCooldown(ctx, "dev_opts_on", "تنبيه: فُعّلت خيارات المطور بصمت",
                        "فُعّلت «خيارات المطور» في هاتفك دون أن تفعّلها بنفسك فيما يبدو — هذه أول خطوة في سلسلة سيطرة الخبيثات الحديثة (RatHat) نحو ADB بصلاحية shell. أطفئها فوراً إن لم تكن مطوراً يعمل بها.",
                        ALERT_COOLDOWN_MS);
            }
            // Port-agnostic adbd listeners: any NEW root/shell LISTEN port in /proc/net/tcp.
            java.util.Set<String> portsNow = new HashSet<>();
            for (Integer pt : findAdbListenPorts()) portsNow.add("p" + pt);
            String prevPorts = p.getString("snap_adb_ports", null);
            java.util.Set<String> prevPortsSet = new HashSet<>();
            if (prevPorts != null && !prevPorts.isEmpty()) {
                prevPortsSet.addAll(java.util.Arrays.asList(prevPorts.split(",")));
            }
            p.edit().putString("snap_adb_ports", android.text.TextUtils.join(",", portsNow)).apply();
            if (prevPorts != null) {
                java.util.List<Integer> freshPorts = new ArrayList<>();
                for (String s : portsNow) {
                    if (!prevPortsSet.contains(s)) {
                        try {
                            int fp = Integer.parseInt(s.substring(1));
                            // 5555 already has its own dedicated alert below/above.
                            if (adbPortNeedsOwnAlert(fp)) freshPorts.add(fp);
                        } catch (Exception ignored) { }
                    }
                }
                if (!freshPorts.isEmpty()) {
                    alertCooldown(ctx, "adbport_new", "تنبيه: منفذ تصحيح جديد يستمع على هاتفك",
                            "بدأ منفذ تصحيح أخطاء (ADB) يستمع على منفذ " + freshPorts + " — نفق سيطرة محتمل بأي رقم منفذ. أطفئ خيارات المطور والتصحيح اللاسلكي فوراً إن لم تفعّله بنفسك.",
                            ALERT_COOLDOWN_MS);
                }
            }
            // Bank-link hijackers appearing after the baseline snapshot.
            diffSetAlert(ctx, p, "snap_linkhijack", findLinkHijackClaimants(ctx),
                    0, "تنبيه: تطبيق يدّعي روابط البنك الرسمية",
                    "تطبيق خطف روابط بنكية ظهر حديثاً: ");
        } catch (Exception ignored) {
        }
    }

    public static List<String> deviceRiskIndicators(Context c) {
        List<String> out = new ArrayList<>();
        try {
            if (Build.TAGS != null && Build.TAGS.contains("test-keys")) out.add("نظام تجريبي مفتوح (test-keys)");
        } catch (Exception ignored) {
        }
        try {
            int adb = Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0);
            if (adb != 0) out.add("تصحيح USB للمطورين (ADB) مفعّل — أطفئه إن لم تحتجه");
        } catch (Exception ignored) {
        }
        try {
            if (isWirelessDebuggingOn(c)) {
                out.add("تصحيح لاسلكي عبر Wi-Fi (ADB) مفعّل — أطفئه فوراً إن لم تفعّله بنفسك: أحصنة طروادة بنكية حديثة تفعّله بصمت للسيطرة على الهاتف بصلاحية shell");
            }
        } catch (Exception ignored) {
        }
        try {
            if (isAdb5555Listening()) {
                out.add("منفذ ADB ‏5555 مفتوح محلياً على الهاتف — علامة نفق سيطرة خبيث معروفة (TZRat)، أطفئ تصحيح الأخطاء من خيارات المطور");
            }
        } catch (Exception ignored) {
        }
        try {
            Set<String> hijackers = findLinkHijackClaimants(c);
            if (!hijackers.isEmpty()) {
                StringBuilder hb = new StringBuilder();
                for (String hp : hijackers) {
                    if (hb.length() > 0) hb.append("، ");
                    hb.append(displayName(c, hp));
                    if (hb.length() > 120) break;
                }
                out.add("تطبيقات تدّعي فتح روابط poste.dz الرسمية: " + hb + " — قد تخطف روابط البنك إلى صفحة مزيفة، راجعها واحذف الغريب منها");
            }
        } catch (Exception ignored) {
        }
        String[] paths = {"/system/bin/su", "/system/xbin/su", "/sbin/su",
                "/system/app/Superuser.apk", "/data/local/tmp/magisk", "/system/bin/magisk"};
        for (String p : paths) {
            try {
                if (new java.io.File(p).exists()) {
                    out.add("أثر Root محتمل (" + p + ")");
                    break;
                }
            } catch (Exception ignored) {
            }
        }
        try {
            int dev = Settings.Global.getInt(c.getContentResolver(), "development_settings_enabled", 0);
            if (dev != 0) out.add("خيارات المطور مفعّلة — أطفئها إن لم تحتجها (تصحيح الأخطاء بلا حاجة ثغرة تحكم كاملة)");
        } catch (Exception ignored) {
        }
        try {
            java.util.List<Integer> extraPorts = new ArrayList<>();
            for (Integer pt : findAdbListenPorts()) {
                if (pt != 5555) extraPorts.add(pt);
            }
            if (!extraPorts.isEmpty()) {
                out.add("منافذ تصحيح أخطاء (ADB) تستمع على الجهاز: " + extraPorts + " — راجعها، أي منفذ مفتوح بلا حاجة لك نفق سيطرة محتمل");
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static List<String> streamSuspects(Context ctx) {
        List<String> out = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        try {
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (ApplicationInfo ai : apps) {
                if (ai.packageName.equals(ctx.getPackageName())) continue;
                String label;
                try {
                    label = String.valueOf(pm.getApplicationLabel(ai)).toLowerCase(java.util.Locale.ROOT);
                } catch (Exception ignored) {
                    continue;
                }
                if (!isStreamSuspectApp(ctx, ai)) continue;
                out.add(label + " (" + ai.packageName + ")");
                if (out.size() >= 6) break;
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static volatile boolean callActive = false;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("guardian", Context.MODE_PRIVATE);
    }

    private static Bitmap appIconBitmap(Context ctx, String pkg) {
        try {
            Drawable d = ctx.getPackageManager().getApplicationIcon(pkg);
            if (d == null) return null;
            Bitmap b = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            d.setBounds(0, 0, 192, 192);
            d.draw(c);
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    public static synchronized void alert(Context ctx, String title, String body) {
        alertInternal(ctx, title, body, null);
    }

    // Pure decision, JVM-testable: an alert can only be shown when the runtime permission
    // (API 33+) is granted AND the app's notifications are not switched off. Outside these
    // two states notify() looks successful while nothing reaches the user.
    public static boolean canDeliverAlert(boolean permissionGranted, boolean notificationsEnabled) {
        return permissionGranted && notificationsEnabled;
    }

    public static synchronized boolean alertInternal(Context ctx, String title, String body, String iconPkg) {
        try {
            // Trial-over handling: replace the alert with the subscription notice at most once
            // per day. The "already reminded" stamp must be written only after a notice was
            // really posted: it used to be written before the delivery check, so when
            // notifications were blocked the app recorded the reminder it never showed and
            // stayed silent for the next 24h.
            boolean trialOverride = false;
            if (isTrialExpired(ctx) && !isStorePremium(ctx) && !title.startsWith("انتهت التجربة")) {
                SharedPreferences p = prefs(ctx);
                long now = System.currentTimeMillis();
                if (now - p.getLong("trial_reminder", 0) > 24 * 60 * 60 * 1000) {
                    trialOverride = true;
                    title = "انتهت التجربة المجانية";
                    body = "انتهت تجربة GuardPay المجانية (10 أيام). اشترك من صفحة الاشتراك داخل التطبيق لاستعادة التنبيهات.";
                } else {
                    return false;
                }
            }
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            String ch = "guardian_alerts";
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(ch, "تنبيهات الحارس", NotificationManager.IMPORTANCE_HIGH));
            }
            // A blocked notification is not a delivered alert. notify() succeeds and returns
            // normally even when POST_NOTIFICATIONS was denied (API 33+) or the user turned
            // the app's notifications off, so this used to report success, stamp the cooldown
            // and then stay silent for the whole window — the user lost the warning and the
            // app believed it had warned him. Report failure instead, so no cooldown is
            // written and the next event retries as soon as one can actually be shown.
            boolean permOk = Build.VERSION.SDK_INT < 33
                    || ctx.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
            boolean enabled = true;
            try { enabled = nm.areNotificationsEnabled(); } catch (Exception ignored) { }
            if (!canDeliverAlert(permOk, enabled)) {
                Log.i("GuardianAlert", "not posted: permission=" + permOk + " enabled=" + enabled);
                return false;
            }
            Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
            if (open == null) open = new Intent();
            PendingIntent pi = PendingIntent.getActivity(ctx, 1, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder nb = new Notification.Builder(ctx, ch)
                    .setSmallIcon(android.R.drawable.stat_sys_warning)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setContentIntent(pi)
                    .setAutoCancel(true);
            if (iconPkg != null) {
                Bitmap ib = appIconBitmap(ctx, iconPkg);
                if (ib != null) nb.setLargeIcon(ib);
            }
            Notification n = nb.build();
            nm.notify((int) (System.currentTimeMillis() % 100000), n);
            // Only now is it true that the user was told. Stamped here, after notify(), so a
            // swallowed notice can never claim the daily reminder was spent.
            if (trialOverride) {
                prefs(ctx).edit().putLong("trial_reminder", System.currentTimeMillis()).apply();
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static synchronized void alertCooldown(Context ctx, String key, String title, String body, long cooldownMs) {
        alertCooldownApp(ctx, key, title, body, cooldownMs, null);
    }

    public static synchronized void alertCooldownApp(Context ctx, String key, String title, String body, long cooldownMs, String iconPkg) {
        SharedPreferences p = prefs(ctx);
        long now = System.currentTimeMillis();
        long last = p.getLong("cd_" + key, 0);
        if (now - last < cooldownMs) return;
        // The stamp must only be written when an alert was really posted. It used to be
        // written first, so a subscription that had just ended swallowed the alert and then
        // blocked every retry for the whole cooldown window - the user lost the warning
        // entirely instead of seeing the trial-over notice.
        if (alertInternal(ctx, title, body, iconPkg)) {
            p.edit().putLong("cd_" + key, now).apply();
        }
    }

    public static void stampRat(Context ctx) {
        stampRat(ctx, null, "ratcontrol");
    }

    // The stamp used to carry only a timestamp, so three very different events - a known
    // remote-control package, an app with screen-control capability, and an app with a
    // dangerous permission combo - all produced the same sentence at bank open: "an app
    // that can see your screen". Accusing an SMS+overlay app of watching the screen is
    // simply false, and false specifics are what make people stop trusting the alerts.
    public static void stampRat(Context ctx, String pkg, String reason) {
        SharedPreferences.Editor e = prefs(ctx).edit()
                .putLong("last_rat_fg", System.currentTimeMillis());
        if (pkg != null && !pkg.isEmpty()) e.putString("last_rat_pkg", pkg);
        if (reason != null && !reason.isEmpty()) e.putString("last_rat_reason", reason);
        e.apply();
    }

    public static String lastRatPkg(Context ctx) {
        return prefs(ctx).getString("last_rat_pkg", "");
    }

    public static String lastRatReason(Context ctx) {
        return prefs(ctx).getString("last_rat_reason", "ratcontrol");
    }

    // Pure: the sentence the user reads must match what was actually detected.
    public static String ratReasonWording(String reason, String appLabel) {
        String who = appLabel == null || appLabel.isEmpty() ? "" : (" (" + appLabel + ")");
        if ("screencap".equals(reason)) {
            return "تطبيق يملك رؤية الشاشة والتحكم بها" + who + " كان مفتوحاً قبل فتح التطبيق المالي مباشرة";
        }
        if ("dangerperms".equals(reason)) {
            return "تطبيق بصلاحيات خطرة مجتمعة (رسائل SMS + ظهور فوق التطبيقات)" + who + " ثُبّت أو عمل قبل فتح التطبيق المالي مباشرة";
        }
        // The accessibility services cannot cheaply read another app's permission list, so all
        // they know is that the app was installed recently. They used to stamp "dangerperms"
        // anyway, and the bank-open alert then told the user the app combined SMS and overlay
        // permissions - a claim no code had checked. Say only what was actually seen.
        if ("recentinstall".equals(reason)) {
            return "تطبيق ثُبّت حديثاً على هاتفك" + who + " فُتح قبل التطبيق المالي مباشرة — التطبيقات المثبّتة حديثاً هي الأكثر استعمالاً في الاحتيال، راجعه إن لم تعرفه";
        }
        return "تطبيق تحكم عن بعد أو مشاركة شاشة" + who + " كان مفتوحاً قبل فتح التطبيق المالي مباشرة";
    }

    // Behavior profile (name-independent): an app that DECLARES an accessibility service and
    // also wants overlay/boot persistence can see and control the screen — the capability
    // every screen-sharing RAT needs, whatever its package name. Pure rule for JVM tests:
    public static boolean isScreenCapableProfile(boolean declaresA11y, String[] perms) {
        if (!declaresA11y || perms == null) return false;
        for (String p : perms) {
            if ("android.permission.SYSTEM_ALERT_WINDOW".equals(p)
                    || "android.permission.RECEIVE_BOOT_COMPLETED".equals(p)) return true;
        }
        return false;
    }

    private static volatile Set<String> a11yDeclarersCache = null;

    public static Set<String> accessibilityServicePackages(Context ctx) {
        if (a11yDeclarersCache != null) return a11yDeclarersCache;
        Set<String> out = new HashSet<>();
        try {
            List<ResolveInfo> list = ctx.getPackageManager().queryIntentServices(
                    new Intent("android.accessibilityservice.AccessibilityService"), 0);
            if (list != null) {
                for (ResolveInfo ri : list) {
                    if (ri != null && ri.serviceInfo != null && ri.serviceInfo.packageName != null) {
                        out.add(ri.serviceInfo.packageName);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        a11yDeclarersCache = out;
        return out;
    }

    private static final java.util.concurrent.ConcurrentHashMap<String, Boolean> capCache =
            new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean isScreenCapableCached(Context ctx, String pkg) {
        if (pkg == null || pkg.equals(ctx.getPackageName()) || isBank(pkg)) return false;
        Boolean hit = capCache.get(pkg);
        if (hit != null) return hit;
        boolean cap = false;
        try {
            if (accessibilityServicePackages(ctx).contains(pkg) && !isSystemApp(ctx, pkg)) {
                PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
                cap = isScreenCapableProfile(true, pi == null ? null : pi.requestedPermissions);
            }
        } catch (Exception ignored) {
        }
        capCache.put(pkg, cap);
        return cap;
    }

    // Latin brand tokens must be WHOLE words on the app label, for the same reason they are
    // whole words on a host: "MyBaridiMobBackup" is worth a look, but a label that merely
    // carries the letters is not. The Arabic side is stricter still — "بريدي" ("my mail") and
    // "الذهبية" ("the golden") are ordinary words, so a mail or loyalty app was accused of
    // copying the bank. Only the full bank phrases count.
    private static final java.util.regex.Pattern BANK_LABEL_TOKEN_RE = java.util.regex.Pattern.compile(
            "(?:^|[^a-z])(baridimob|edahabia|eccp)(?:[^a-z]|$)");

    public static boolean isBankLabelMimic(String labelLower, String pkg) {
        if (pkg == null || labelLower == null || isBank(pkg)) return false;
        String l = normalizeConfusables(stripArabicMarks(labelLower));
        if (BANK_LABEL_TOKEN_RE.matcher(l).find()) return true;
        if (l.contains("بريدي موب") || l.contains("البطاقة الذهبية")
                || l.contains("بريد الجزائر")) return true;
        // The Arabic bank name is also written as one word, and with the article attached:
        // بريديموب / البطاقةالذهبية. Matching only the spaced form let an app literally named
        // the bank in one Arabic word install silently as a known app.
        String arSquashed = l.replaceAll("[^\\u0600-\\u06FF]+", "");
        if (arSquashed.contains("بريديموب") || arSquashed.contains("البطاقةالذهبية")
                || arSquashed.contains("بريدالجزائر")) return true;
        // Fuzzy: spacing tricks ("Baridi Mob") and one-letter variants ("Baridim0b" normalized above).
        String slug = l.replaceAll("[^a-z0-9\u0600-\u06FF]+", " ");
        String joined = slug.replace(" ", "");
        if (joined.contains("baridimob") || joined.contains("edahabia")) return true;
        for (String part : slug.split(" ")) {
            if (part.length() < 5) continue;
            if (editDistance(part, "baridimob") <= 1 || editDistance(part, "edahabia") <= 1) return true;
        }
        return false;
    }

    public static boolean hasDangerousCombo(String[] perms) {
        if (perms == null) return false;
        boolean sms = false, overlay = false;
        for (String p : perms) {
            if (p == null) continue;
            if (p.contains("READ_SMS") || p.contains("RECEIVE_SMS")) sms = true;
            if (p.contains("SYSTEM_ALERT_WINDOW")) overlay = true;
        }
        return sms && overlay;
    }

    // SYSTEM_ALERT_WINDOW is a signature|appop permission, so PackageManager.checkPermission()
    // answers "granted" only for an app that holds it by signature - never for a normal app
    // the user allowed in Settings. Counting grants therefore always reported ~0 apps that
    // can draw over the bank. What the audit line claims is the DECLARED permission, so read
    // the declaration, exactly as hasDangerousCombo and isScreenCapableProfile already do.
    public static boolean declaresOverlayPermission(String[] perms) {
        if (perms == null) return false;
        for (String p : perms) {
            if (p != null && p.contains("SYSTEM_ALERT_WINDOW")) return true;
        }
        return false;
    }

    // This cache is read from the accessibility service, which can stay alive for days. A
    // plain Boolean cached "recent install = true" forever, so an app stopped being recent
    // and kept being treated as one, and a package cached as "not recent" stayed that way
    // long after a reinstall. Entries now carry the moment they were computed and expire.
    private static final long RECENT_CACHE_TTL_MS = 6L * 3600 * 1000;
    private static final java.util.concurrent.ConcurrentHashMap<String, long[]> recentCache =
            new java.util.concurrent.ConcurrentHashMap<>(); // pkg -> {flag, computedAt}

    public static boolean isRecentInstallCached(Context ctx, String pkg) {
        if (pkg == null || pkg.equals(ctx.getPackageName()) || isBank(pkg)) return false;
        long now = System.currentTimeMillis();
        long[] hit = recentCache.get(pkg);
        if (hit != null && now - hit[1] < RECENT_CACHE_TTL_MS) return hit[0] == 1L;
        boolean recent = false;
        try {
            if (!isSystemApp(ctx, pkg) && !isTrustedKnownPackage(ctx, pkg)) {
                PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, 0);
                recent = pi != null && pi.firstInstallTime > now - 7L * 24 * 3600 * 1000;
            }
        } catch (Exception ignored) {
        }
        recentCache.put(pkg, new long[]{recent ? 1L : 0L, now});
        return recent;
    }

    // Install/uninstall changes firstInstallTime, so any cached verdict for that package is
    // no longer the truth. Called from the install hook and the package broadcast path.
    public static void forgetInstallCache(String pkg) {
        if (pkg == null) {
            recentCache.clear();
            return;
        }
        recentCache.remove(pkg);
    }

    // Every per-package verdict derived from the package's OWN declarations must die with it:
    // install recency (firstInstallTime), screen capability (a11y declaration + permissions) and
    // the a11y declarer set (which packages declare a service at all). The install receiver
    // already promised all three in its comment but only cleared the first, so a reinstall, or
    // an update that adds or drops an accessibility service, kept the verdict from the old
    // package. Forgetting all three is the only version that matches the comment.
    public static void forgetPackageCaches(String pkg) {
        forgetInstallCache(pkg);
        a11yDeclarersCache = null;
        if (pkg == null) {
            capCache.clear();
            return;
        }
        capCache.remove(pkg);
    }

    // Pure: does this stored stamp talk about the package that just went away?
    // A missing stamp, or one naming another package, must be left alone.
    public static boolean stampBelongsTo(String stampedPkg, String removedPkg) {
        return stampedPkg != null && removedPkg != null
                && !stampedPkg.isEmpty() && stampedPkg.equals(removedPkg);
    }

    // The bank-open alerts read a 5-minute stamp plus the package name it carries. When the
    // flagged app is uninstalled that stamp stayed behind, so reopening the bank inside the
    // window raised an alert naming an app the user had already deleted — the worst kind of
    // false alarm in a security app. Removal now drops the stamp it owns. An update
    // (EXTRA_REPLACING) deliberately does NOT call this: the package is still installed.
    public static void forgetPackageStamps(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        SharedPreferences p = prefs(ctx);
        SharedPreferences.Editor e = p.edit();
        boolean touch = false;
        if (stampBelongsTo(p.getString("last_rat_pkg", ""), pkg)) {
            e.remove("last_rat_pkg").remove("last_rat_reason").remove("last_rat_fg");
            touch = true;
        }
        if (stampBelongsTo(p.getString("last_voip_pkg", ""), pkg)) {
            e.remove("last_voip_pkg").remove("last_voip_fg");
            touch = true;
        }
        if (touch) e.apply();
    }

    private static final String[] FAKE_BANK_URGENCY = {
            "تم إيقاف", "أوقف حسابك", "حسابك موقوف", "مصروف غير عادي", "عملية مشبوهة",
            "سيتم إغلاق", "suspended", "unusual activity", "action required", "verify your account",
            "compte bloqué", "compte suspendu", "compte verrouillé", "action requise"
    };

    // A bank-impersonating ALERT looks like it comes from the bank itself: the bank name
    // is in the notification TITLE and a strong urgency phrase is present. Chat messages
    // merely discussing the bank (any messenger) must never trip this — false positives
    // there destroy trust in every real alert.
    // The category check comes FIRST on purpose: it used to sit in the second position
    // while notification titles are passed next, so every call site was silently
    // comparing a title against `true`. The signature is now (…, isMessageCategory,
    // titleLower, textLower) with the boolean never adjacent to a String.
    // Brand matching on the TITLE: latin brand tokens must be whole words, so an ordinary
    // notification that merely contains the letters (an English or French word, a product
    // code) cannot be accused of impersonating the bank. The multi-word Arabic names are
    // unambiguous and stay plain matches.
    private static final java.util.regex.Pattern BANK_BRAND_TITLE_RE = java.util.regex.Pattern.compile(
            "(?:^|[^a-z])(baridimob|eccp|ccp)(?:[^a-z]|$)");

    public static boolean titleNamesBank(String titleLower) {
        if (titleLower == null) return false;
        String t = stripArabicMarks(titleLower);
        if (BANK_BRAND_TITLE_RE.matcher(t).find()) return true;
        String arSquashed = t.replaceAll("[^\\u0600-\\u06FF]+", "");
        return arSquashed.contains("بريديموب") || arSquashed.contains("البطاقةالذهبية");
    }

    public static boolean isFakeBankNotification(boolean trustedSender, boolean isMessageCategory,
                                                 String titleLower, String textLower) {
        if (trustedSender || isMessageCategory || titleLower == null) return false;
        if (!titleNamesBank(titleLower)) return false;
        String combined = titleLower + " " + (textLower == null ? "" : textLower);
        for (String u : FAKE_BANK_URGENCY) {
            if (combined.contains(u)) return true;
        }
        return false;
    }

    // Perceptual icon fingerprint (average hash): catches bank clones that copied the
    // official icon even when they changed their display name completely.
    public static long averageHashFromGray(int[] gray64) {
        if (gray64 == null || gray64.length != 64) return 0L;
        int sum = 0;
        for (int v : gray64) sum += v;
        int avg = sum / 64;
        long bits = 0;
        for (int i = 0; i < 64; i++) {
            if (gray64[i] >= avg) bits |= (1L << i);
        }
        return bits;
    }

    public static int hammingDistance(long a, long b) {
        return Long.bitCount(a ^ b);
    }

    public static boolean iconNearlyIdentical(long a, long b) {
        return hammingDistance(a, b) <= 6;
    }

    private static final java.util.concurrent.ConcurrentHashMap<String, Long> officialIconHashes =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static Long iconAverageHash(Context ctx, String pkg) {
        try {
            Bitmap b = appIconBitmap(ctx, pkg);
            if (b == null) return null;
            Bitmap small = Bitmap.createScaledBitmap(b, 8, 8, true);
            int[] px = new int[64];
            small.getPixels(px, 0, 8, 0, 0, 8, 8);
            int[] gray = new int[64];
            for (int i = 0; i < 64; i++) {
                int c = px[i];
                int r = (c >> 16) & 255, g = (c >> 8) & 255, bl = c & 255;
                gray[i] = (r * 299 + g * 587 + bl * 114) / 1000;
            }
            return averageHashFromGray(gray);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean iconMatchesOfficialBank(Context ctx, String pkg) {
        if (ctx == null || pkg == null || isBank(pkg)) return false;
        Long cand = iconAverageHash(ctx, pkg);
        if (cand == null) return false;
        for (String official : new String[]{PKG_BARIDIMOB, PKG_ECCP}) {
            Long off = officialIconHashes.get(official);
            if (off == null) {
                off = iconAverageHash(ctx, official);
                if (off != null) officialIconHashes.put(official, off);
            }
            if (off != null && iconNearlyIdentical(off, cand)) return true;
        }
        return false;
    }

    public static boolean requestsRebootPermission(String[] perms) {
        if (perms == null) return false;
        for (String p : perms) {
            if ("android.permission.REBOOT".equals(p)) return true;
        }
        return false;
    }

    public static void stampBoot(Context ctx) {
        try {
            int bc = -1;
            try {
                bc = Settings.Global.getInt(ctx.getContentResolver(), "boot_count", -1);
            } catch (Exception ignored) {
            }
            prefs(ctx).edit().putLong("last_boot_at", System.currentTimeMillis()).putInt("last_boot_count", bc).apply();
        } catch (Exception ignored) {
        }
    }

    public static long lastRat(Context ctx) {
        return prefs(ctx).getLong("last_rat_fg", 0);
    }

    public static void stampVoip(Context ctx, String pkg) {
        prefs(ctx).edit().putLong("last_voip_fg", System.currentTimeMillis())
                .putString("last_voip_pkg", pkg == null ? "" : pkg).apply();
    }

    public static long lastVoip(Context ctx) {
        return prefs(ctx).getLong("last_voip_fg", 0);
    }

    public static String lastVoipPkg(Context ctx) {
        return prefs(ctx).getString("last_voip_pkg", "");
    }

    public static void stampCapturePrompt(Context ctx) {
        prefs(ctx).edit().putLong("last_capture_prompt", System.currentTimeMillis()).apply();
    }

    public static long lastCapturePrompt(Context ctx) {
        return prefs(ctx).getLong("last_capture_prompt", 0);
    }

    // --- Clipboard watch (transient read only; content is never stored, only its SHA-256 for dedup) ---
    private static volatile ClipboardManager clipManagerRef = null;
    private static volatile ClipboardManager.OnPrimaryClipChangedListener clipListenerRef = null;

    // Owners of the single system clipboard listener. The listener is process-wide, but
    // MORE THAN ONE component needs it: MainActivity, GuardianA11yFull and
    // GuardianA11yEvents. With a plain on/off flag, whichever component was torn down
    // first (e.g. GuardianA11yFull.onDestroy when the user toggles only that service)
    // silently removed the listener the other service was still depending on. Owner
    // counting keeps the listener alive until the last owner releases it.
    private static final java.util.Set<String> clipOwners = new java.util.HashSet<>();

    public static synchronized void registerClipboardWatch(Context ctx) {
        registerClipboardWatch(ctx, "app");
    }

    public static synchronized void registerClipboardWatch(Context ctx, String owner) {
        try {
            clipOwners.add(owner == null ? "app" : owner);
            if (clipListenerRef != null) return;
            final Context app = ctx.getApplicationContext();
            ClipboardManager cm = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) return;
            ClipboardManager.OnPrimaryClipChangedListener listener = () -> handleClipboard(app);
            cm.addPrimaryClipChangedListener(listener);
            clipManagerRef = cm;
            clipListenerRef = listener;
        } catch (Exception ignored) {
        }
    }

    public static synchronized void unregisterClipboardWatch(Context ctx) {
        unregisterClipboardWatch(ctx, "app");
    }

    public static synchronized void unregisterClipboardWatch(Context ctx, String owner) {
        clipOwners.remove(owner == null ? "app" : owner);
        if (!clipOwners.isEmpty()) return;
        try {
            if (clipManagerRef != null && clipListenerRef != null) {
                clipManagerRef.removePrimaryClipChangedListener(clipListenerRef);
            }
        } catch (Exception ignored) {
        }
        clipManagerRef = null;
        clipListenerRef = null;
    }

    // Pure decision, JVM-testable: should the system listener still exist?
    public static boolean clipboardWatchStillNeeded(java.util.Collection<String> owners) {
        return owners != null && !owners.isEmpty();
    }

    private static String sha256HexOfText(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02X", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static void handleClipboard(Context ctx) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) return;
            boolean has = false;
            try {
                has = cm.hasPrimaryClip();
            } catch (Exception e) {
                Log.i("GuardianClip", "hasPrimaryClip blocked: " + e.getClass().getSimpleName());
                return;
            }
            Log.i("GuardianClip", "event fired has=" + has);
            if (!has) return;
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) {
                Log.i("GuardianClip", "clip null/empty (platform background restriction?)");
                return;
            }
            CharSequence cs = clip.getItemAt(0).coerceToText(ctx);
            if (cs == null) {
                Log.i("GuardianClip", "item not readable as text");
                return;
            }
            String text = cs.toString();
            String kind = clipboardRiskKind(text);
            Log.i("GuardianClip", "read kind=" + kind);
            if (kind == null) return;
            String hash = sha256HexOfText(text.trim());
            SharedPreferences p = prefs(ctx);
            long now = System.currentTimeMillis();
            if (!hash.isEmpty() && hash.equals(p.getString("last_clip_hash", ""))
                    && now - p.getLong("last_clip_hash_at", 0) < ALERT_COOLDOWN_MS) {
                return;
            }
            if (!hash.isEmpty()) {
                p.edit().putString("last_clip_hash", hash).putLong("last_clip_hash_at", now).apply();
            }
            alertClipboardRisk(ctx, kind);
        } catch (Exception e) {
            Log.i("GuardianClip", "handler exception: " + e.getClass().getSimpleName());
        }
    }

    private static void alertClipboardRisk(Context ctx, String kind) {
        String label;
        if ("LINK".equals(kind)) label = "رابط يقلّد جهة رسمية أو رابط مختصر مشبوه";
        else if ("IBAN".equals(kind)) label = "رقم حساب بنكي كامل (IBAN)";
        else label = "رقم بطاقة يبدو صحيحاً (13–19 رقماً)";
        long now = System.currentTimeMillis();
        long ratT = lastRat(ctx);
        long voipT = lastVoip(ctx);
        boolean risky = callActive || isVoipAudioActive(ctx)
                || withinWindow(ratT, now, CTX_WINDOW_MS) || withinWindow(voipT, now, CTX_WINDOW_MS);
        String body = "نسختَ للتو " + label + ". الحافظة تُقرأ من تطبيقات أخرى وتُسرَّق بصمت — "
                + "لا تلصقها في أي صفحة أو محادثة، وامسح الحافظة بعد الاستعمال المشروع. "
                + "لم يُحفظ النص المنسوخ نفسه — حُفظ فقط أثر رقمي لا يُقرأ منه النص، لمنع تكرار التنبيه ذاته.";
        if (risky) {
            body += " وضعك الحالي أخطر: مكالمة أو تطبيق تحكم/مكالمات قريب — أغلق المكالمة ولا تنفّذ أي تحويلة الآن.";
        }
        alertCooldown(ctx, "clip_" + kind, "تنبيه: محتوى حساس في الحافظة", body, ALERT_COOLDOWN_MS);
    }

    // Prominent disclosure gate (Play User Data policy). The AccessibilityService
    // disclosure MUST be a separate, dedicated disclosure and MUST NOT be bundled
    // with any other disclosure about personal or sensitive data. So the
    // Accessibility disclosure and the notification-listener disclosure are two
    // distinct screens, each shown right before its own permission request, each
    // with TWO explicit choices. Affirmative tap required; back never counts as
    // consent (the preference stays unset). Persisted once accepted.
    public static final String DISCLOSURE_A11Y = "accessibility";
    public static final String DISCLOSURE_NOTIF = "notifications";

    public static boolean isA11yDisclosureAccepted(Context ctx) {
        return prefs(ctx).getBoolean("a11y_disclosure_ok", false);
    }

    public static boolean isNotifDisclosureAccepted(Context ctx) {
        return prefs(ctx).getBoolean("notif_disclosure_ok", false);
    }

    public static boolean isDisclosureAccepted(Context ctx, String kind) {
        return DISCLOSURE_NOTIF.equals(kind) ? isNotifDisclosureAccepted(ctx) : isA11yDisclosureAccepted(ctx);
    }

    // Preference written by an affirmative tap of the given disclosure kind.
    public static String disclosurePrefKey(String kind) {
        return DISCLOSURE_NOTIF.equals(kind) ? "notif_disclosure_ok" : "a11y_disclosure_ok";
    }

    // Pending continuations for DisclosureActivity (single-process app): set before
    // launching the disclosure screen, consumed exactly once by its buttons/Back.
    public static Runnable pendingDisclosureAccept = null;
    public static Runnable pendingDisclosureDecline = null;

    // Disclosure language: explicit in-app choice (ar/fr) wins; otherwise follow the
    // device language. English is the fallback for any unsupported device language, so
    // a Play reviewer on e.g. Spanish/German still reads the disclosure in English
    // (with the literal data-type names) instead of Arabic. Pure function.
    public static String disclosureLang(String prefLang, String deviceLang) {
        if ("fr".equals(prefLang)) return "fr";
        if ("ar".equals(prefLang)) return "ar";
        if ("ar".equals(deviceLang)) return "ar";
        if ("fr".equals(deviceLang)) return "fr";
        return "en";
    }

    // Disclosure copy, pure and JVM-testable. Index map:
    //   0 title, 1 subtitle, 2 whyHeading, 3 whyBody, 4 whatHeading,
    //   5..8 bullets, 9 howHeading, 10 howBody, 11 accept, 12 decline, 13 toast.
    // An empty bullet is skipped by the UI. The AccessibilityService disclosure
    // deliberately never mentions the notification listener, and the notification
    // disclosure never mentions the AccessibilityService data types — Play requires
    // each capability to have its own separate, dedicated disclosure.
    public static String[] disclosureTexts(String kind, String lang) {
        if (DISCLOSURE_NOTIF.equals(kind)) return notifDisclosureTexts(lang);
        return a11yDisclosureTexts(lang);
    }

    private static String[] a11yDisclosureTexts(String lang) {
        if ("en".equals(lang)) {
            return new String[]{
                    "Accessibility service — your consent is required",
                    "GuardPay DZ — protection against banking fraud",
                    "Why GuardPay needs the Accessibility service",
                    "GuardPay DZ is an independent guardian that protects BaridiMob and ECCP users from fraud. To warn you in time, it uses the Android AccessibilityService API. We ask for your consent here, before anything is turned on. This screen is the dedicated disclosure for the AccessibilityService only.",
                    "What GuardPay reads through the AccessibilityService — on this device only",
                    "1. Installed apps: the list of apps installed on your device and when a banking app is opened — to spot fake banking apps and risky surrounding context.",
                    "2. Other actions: the text visible on your screen while you type or paste in other apps — for example links, requests for codes, or instructions that look like a scam — so it can warn you before you act.",
                    "3. Window events: which window is in front (for example a banking app), so alerts are attributed to the right app.",
                    "",
                    "How your data is used",
                    "Everything is checked only on your device, in memory. Texts read through the AccessibilityService are never stored, never sent to a server, never sold and never shared. You can turn the Accessibility service off at any time in Android Settings. Tap \u201CI agree and continue\u201D to consent. Tap \u201CI do not agree\u201D or press Back to refuse — refusal is never treated as consent, and you can agree later from the Permissions page.",
                    "I agree and continue",
                    "I do not agree",
                    "Without your consent, the Accessibility protections stay off."
            };
        }
        if ("fr".equals(lang)) {
            return new String[]{
                    "Service d'accessibilité — votre accord est requis",
                    "GuardPay DZ — protection contre la fraude bancaire",
                    "Pourquoi le Gardien a besoin du service d'accessibilité",
                    "GuardPay DZ est un gardien indépendant qui protège les utilisateurs de BaridiMob et ECCP contre la fraude. Pour vous alerter à temps, il utilise l'API AccessibilityService d'Android. Nous demandons votre accord ici, avant toute activation. Cet écran est l'information dédiée au seul service d'accessibilité.",
                    "Ce que le Gardien lit via le service d'accessibilité — sur cet appareil uniquement",
                    "1. Applications installées (Installed apps) : la liste des applications installées et les ouvertures des applications bancaires — pour repérer les fausses applis bancaires et les contextes à risque.",
                    "2. Autres actions (Other actions) : le texte visible à l'écran pendant que vous tapez ou collez dans d'autres applications — liens, demandes de codes, instructions ressemblant à une arnaque — pour vous alerter avant d'agir.",
                    "3. Événements de fenêtres : la fenêtre au premier plan (par exemple l'application bancaire), pour attribuer correctement les alertes.",
                    "",
                    "Comment vos données sont utilisées",
                    "Tout est vérifié uniquement sur votre appareil, en mémoire. Les textes lus via le service d'accessibilité ne sont jamais stockés, envoyés à un serveur, vendus ni partagés. Vous pouvez désactiver le service d'accessibilité à tout moment dans les réglages Android. Touchez \u00AB J'accepte et je continue \u00BB pour accepter ; \u00AB Je refuse \u00BB ou Retour vaut refus — jamais un accord — et vous pourrez accepter plus tard depuis la page Autorisations.",
                    "J'accepte et je continue",
                    "Je refuse",
                    "Sans votre accord, les protections d'accessibilité restent désactivées."
            };
        }
        return new String[]{
                "خدمة الوصول (Accessibility) — موافقتك مطلوبة",
                "GuardPay DZ — حماية من الاحتيال البنكي",
                "لماذا يحتاج الحارس إلى خدمة الوصول؟",
                "الحارس تطبيق مستقل يحمي مستخدمي بريدي موب وECCP من الاحتيال. لينبّهك في الوقت المناسب يستعمل واجهة خدمة وصول أندرويد (AccessibilityService). نطلب موافقتك هنا أولاً، قبل تشغيل أي شيء. هذه شاشة الإفصاح الخاصة بخدمة الوصول وحدها.",
                "ماذا يقرأ الحارس عبر خدمة الوصول؟ على هذا الجهاز فقط",
                "1. التطبيقات المثبتة (Installed apps): قائمة التطبيقات المثبتة على جهازك، وأوقات فتح التطبيقات البنكية — لكشف تطبيقات البنك المزيفة والسياق الخطر حولها.",
                "2. إجراءات أخرى (Other actions): النص الظاهر على الشاشة أثناء كتابتك أو لصقك في تطبيقات أخرى — مثل روابط أو طلبات رموز أو تعليمات تبدو كاحتيال — لينبّهك قبل أن تتصرف.",
                "3. أحداث النوافذ: النافذة الظاهرة في المقدمة (مثل تطبيق البنك) لنسب التنبيهات إلى أصحابها الحقيقيين.",
                "",
                "كيف تُستعمل بياناتك؟",
                "كل هذا يُفحص على جهازك فقط وفي الذاكرة. النصوص المقروءة عبر خدمة الوصول لا تُحفظ أبداً ولا تُرسل إلى خادم ولا تُباع ولا تُشارك. يمكنك إيقاف خدمة الوصول في أي وقت من إعدادات أندرويد. اضغط «أوافق وأكمل» للموافقة، واضغط «لا أوافق» أو زر الرجوع للرفض — الرفض ليس موافقة أبداً، ويمكنك الموافقة لاحقاً من صفحة الصلاحيات.",
                "أوافق وأكمل",
                "لا أوافق",
                "بدون موافقتك، تبقى حمايات خدمة الوصول معطّلة."
        };
    }

    private static String[] notifDisclosureTexts(String lang) {
        if ("en".equals(lang)) {
            return new String[]{
                    "Notification access — your consent is required",
                    "GuardPay DZ — protection against banking fraud",
                    "Why GuardPay needs notification access",
                    "GuardPay DZ offers an optional feature that inspects links and texts inside notifications for fraud patterns. It uses Android's notification listener. This screen is the dedicated disclosure for that notification feature only.",
                    "What GuardPay reads through the notification listener — on this device only",
                    "1. Notification texts: the text of notifications arriving on your device — to catch fake bank messages and fraudulent links before you tap them.",
                    "2. Only notifications: this feature does not read the screen of other apps.",
                    "",
                    "",
                    "How your data is used",
                    "Everything is checked only on your device, in memory. Notification texts are never stored, never sent to a server, never sold and never shared. You can turn notification access off at any time in Android Settings. Tap \u201CI agree and continue\u201D to consent. Tap \u201CI do not agree\u201D or press Back to refuse — refusal is never treated as consent, and you can agree later from the Permissions page.",
                    "I agree and continue",
                    "I do not agree",
                    "Without your consent, the notification scan stays off."
            };
        }
        if ("fr".equals(lang)) {
            return new String[]{
                    "Accès aux notifications — votre accord est requis",
                    "GuardPay DZ — protection contre la fraude bancaire",
                    "Pourquoi le Gardien a besoin de l'accès aux notifications",
                    "GuardPay DZ propose une fonction optionnelle qui examine les liens et les textes des notifications à la recherche d'arnaques. Elle utilise le lecteur de notifications d'Android. Cet écran est l'information dédiée à cette fonction de notifications uniquement.",
                    "Ce que le Gardien lit via le lecteur de notifications — sur cet appareil uniquement",
                    "1. Textes des notifications : le texte des notifications reçues — pour détecter les faux messages bancaires et les liens frauduleux avant que vous ne touchiez.",
                    "2. Notifications uniquement : cette fonction ne lit pas l'écran des autres applications.",
                    "",
                    "",
                    "Comment vos données sont utilisées",
                    "Tout est vérifié uniquement sur votre appareil, en mémoire. Les textes des notifications ne sont jamais stockés, envoyés à un serveur, vendus ni partagés. Vous pouvez désactiver l'accès aux notifications à tout moment dans les réglages Android. Touchez \u00AB J'accepte et je continue \u00BB pour accepter ; \u00AB Je refuse \u00BB ou Retour vaut refus — jamais un accord — et vous pourrez accepter plus tard depuis la page Autorisations.",
                    "J'accepte et je continue",
                    "Je refuse",
                    "Sans votre accord, l'analyse des notifications reste désactivée."
            };
        }
        return new String[]{
                "الوصول إلى الإشعارات — موافقتك مطلوبة",
                "GuardPay DZ — حماية من الاحتيال البنكي",
                "لماذا يحتاج الحارس إلى الوصول إلى الإشعارات؟",
                "يوفّر الحارس ميزة اختيارية تفحص الروابط والنصوص داخل الإشعارات بحثاً عن أنماط الاحتيال، وتستعمل مستمع إشعارات أندرويد. هذه شاشة الإفصاح المستقلة لهذه الميزة وحدها.",
                "ماذا يقرأ الحارس عبر مستمع الإشعارات؟ على هذا الجهاز فقط",
                "1. نصوص الإشعارات: نص الإشعارات الواصلة إلى جهازك — لكشف رسائل البنك المزيفة والروابط الاحتيالية قبل أن تضغط عليها.",
                "2. الإشعارات فقط: لا تقرأ هذه الميزة شاشة التطبيقات الأخرى.",
                "",
                "",
                "كيف تُستعمل بياناتك؟",
                "كل هذا يُفحص على جهازك فقط وفي الذاكرة. نصوص الإشعارات لا تُحفظ أبداً ولا تُرسل إلى خادم ولا تُباع ولا تُشارك. يمكنك إيقاف الوصول إلى الإشعارات في أي وقت من إعدادات أندرويد. اضغط «أوافق وأكمل» للموافقة، واضغط «لا أوافق» أو زر الرجوع للرفض — الرفض ليس موافقة أبداً، ويمكنك الموافقة لاحقاً من صفحة الصلاحيات.",
                "أوافق وأكمل",
                "لا أوافق",
                "بدون موافقتك، يبقى فحص الإشعارات معطّلاً."
        };
    }

    public static void showA11yDisclosure(final android.app.Activity act, final Runnable onAccept) {
        showA11yDisclosure(act, onAccept, null);
    }

    public static void showA11yDisclosure(final android.app.Activity act, final Runnable onAccept, final Runnable onDecline) {
        showDisclosure(act, DISCLOSURE_A11Y, onAccept, onDecline);
    }

    public static void showNotifDisclosure(final android.app.Activity act, final Runnable onAccept, final Runnable onDecline) {
        showDisclosure(act, DISCLOSURE_NOTIF, onAccept, onDecline);
    }

    // Dedicated full-screen disclosure (DisclosureActivity): app-styled, scrollable,
    // Why/What/How in plain language with the declared data types named verbatim,
    // device-language aware incl. English, and per-capability (accessibility vs
    // notification listener) so no two disclosures are ever bundled. Its buttons and
    // Back drive the pending continuations; Back = refusal, never consent.
    //
    // One screen at a time. The continuations are process-wide statics, so a second
    // request arriving while a disclosure was still on screen used to start ANOTHER
    // DisclosureActivity on top of it and overwrite the callbacks: the answer the user
    // gave on the visible screen then ran the newer caller's continuation, and the
    // first caller's flow (for example "open accessibility settings") was lost. A
    // request that arrives while the screen is up now only takes over the callbacks;
    // the screen already showing keeps working, and only one is ever stacked.
    private static boolean disclosureScreenPending = false;

    // Pure: should a new disclosure screen be started? A screen that is already on
    // screen keeps working; a new request only takes over the continuation.
    public static boolean shouldStartDisclosureScreen(boolean alreadyPending) {
        return !alreadyPending;
    }

    private static void showDisclosure(final android.app.Activity act, final String kind,
                                       final Runnable onAccept, final Runnable onDecline) {
        if (act == null) return;
        if (isDisclosureAccepted(act, kind)) { if (onAccept != null) onAccept.run(); return; }
        pendingDisclosureAccept = onAccept;
        pendingDisclosureDecline = onDecline;
        if (!shouldStartDisclosureScreen(disclosureScreenPending)) return;
        disclosureScreenPending = true;
        try {
            android.content.Intent i = new android.content.Intent(act, DisclosureActivity.class);
            i.putExtra(DisclosureActivity.EXTRA_KIND, kind);
            act.startActivity(i);
        } catch (Exception e) {
            disclosureScreenPending = false;
            pendingDisclosureAccept = null;
            pendingDisclosureDecline = null;
            try { if (onAccept != null) onAccept.run(); } catch (Exception ignored) { }
        }
    }

    // Called by DisclosureActivity the moment it has resolved (accept, decline or Back),
    // before the continuation runs, so a continuation that opens its own settings screen
    // does not leave the flag stuck and silently swallow every later disclosure.
    public static void clearPendingDisclosure() {
        disclosureScreenPending = false;
        pendingDisclosureAccept = null;
        pendingDisclosureDecline = null;
    }

    // User-initiated check: when the user taps the button Guardian is in the foreground,
    // so Android permits the clipboard read that background listeners are denied.
    // Clipboard reads are blocked unless the calling window has focus, and a startup-time
    // read often fails on Android 10+. Reporting that failure as "nothing dangerous" was a
    // false reassurance to the user of a security app: unreadable is not clean.
    public static final String CLIP_UNREADABLE = "unreadable";

    // Pure so the three outcomes are testable without a device or a clipboard.
    public static String clipboardVerdict(String kind, boolean fr) {
        if (CLIP_UNREADABLE.equals(kind)) {
            return fr ? "Presse-papiers : lecture impossible — ouvrez le Gardien puis réessayez"
                    : "الحافظة: تعذّرت قراءتها — افتح تطبيق الحارس ثم أعد المحاولة";
        }
        if (kind == null) {
            return fr ? "Presse-papiers : aucun schéma dangereux détecté"
                    : "الحافظة الحالية: لا نمط خطير ظاهر";
        }
        return fr ? "Alerte : schéma sensible dans le presse-papiers"
                : "تنبيه: نمط حساس في الحافظة الحالية — راجع التنبيه";
    }

    public static String checkClipboardNow(Context ctx) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) { Log.i("GuardianClip", "ondemand no-primary-clip"); return null; }
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return null;
            CharSequence cs = clip.getItemAt(0).coerceToText(ctx);
            // An item we cannot convert to text is NOT an empty clipboard. Returning null here
            // told the user "no dangerous pattern" about content the app never read - the same
            // false reassurance the CLIP_UNREADABLE branch exists to prevent.
            if (cs == null) { Log.i("GuardianClip", "ondemand item not readable as text"); return CLIP_UNREADABLE; }
            String kind = clipboardRiskKind(cs.toString());
            Log.i("GuardianClip", "ondemand kind=" + kind);
            if (kind != null) alertClipboardRisk(ctx, kind);
            return kind;
        } catch (Exception e) {
            Log.i("GuardianClip", "ondemand blocked: " + e.getClass().getSimpleName());
            return CLIP_UNREADABLE;
        }
    }

    public static boolean isBank(String pkg) {
        return PKG_BARIDIMOB.equals(pkg) || PKG_ECCP.equals(pkg);
    }

    // Ordinary users know an app by its on-screen name/icon, not its package id.
    // Alerts show "Label (package.id)": label for recognition, id in brackets only to disambiguate
    // (a clone can fake the label, never the signing certificate).
    public static String displayNameForAlert(String label, String pkg) {
        if (pkg == null) return label == null ? "" : label.trim();
        if (label == null || label.trim().isEmpty() || label.trim().equals(pkg)) return pkg;
        return label.trim() + " (" + pkg + ")";
    }

    public static String appLabel(Context ctx, String pkg) {
        if (ctx == null || pkg == null) return pkg == null ? "" : pkg;
        try {
            PackageManager pm = ctx.getPackageManager();
            CharSequence l = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            return l == null ? pkg : l.toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    public static String displayName(Context ctx, String pkg) {
        return displayNameForAlert(appLabel(ctx, pkg), pkg);
    }

    public static final String FIND_APP_HINT = " كيف تجد هذا التطبيق في هاتفك؟ الاسم الأول هو اسم التطبيق كما تراه على الشاشة. ابحث عنه في: الإعدادات ← التطبيقات ← ابحث بالاسم، أو اضغط مطولاً على أيقونته في درج التطبيقات ثم اختر «معلومات التطبيق» أو «إلغاء التثبيت».";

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

    // The audit is the page a worried user actually reads, so it speaks their language.
    // Every line used to be hard-coded Arabic while the rest of the app was AR/FR: on a
    // French phone the whole report came back in Arabic, and the French branches that had
    // been written into MainActivity.isDangerLine to file those lines under "points
    // d'attention" could never match a single line. Both halves are produced here now.
    private static String a(boolean fr, String ar, String fr_, String... fmt) {
        String s = fr ? fr_ : ar;
        return fmt.length == 0 ? s : String.format(s, (Object[]) fmt);
    }

    public static List<String> auditPackages(Context ctx) {
        return auditPackages(ctx, L.isFr(ctx));
    }

    public static List<String> auditPackages(Context ctx, boolean fr) {
        List<String> out = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        out.add(a(fr, "فحص توقيع البنكين الرسميين:", "Signatures des deux banques officielles :"));
        out.add(checkPin(pm, PKG_BARIDIMOB, PIN_BARIDIMOB, fr));
        out.add(checkPin(pm, PKG_ECCP, PIN_ECCP, fr));
        out.add("");
        List<String> risks = new ArrayList<>();
        try {
            try {
                String holder = android.provider.Telephony.Sms.getDefaultSmsPackage(ctx);
                String who = holder == null
                        ? a(fr, "(لا شيء)", "(aucune)")
                        : displayName(ctx, holder) + (ctx.getPackageName().equals(holder)
                        ? "" : a(fr, " (ليس الحارس)", " (pas le Gardien)"));
                out.add(a(fr, "تطبيق الرسائل الافتراضي: ", "Application SMS par défaut : ") + who);
            } catch (Throwable t) {
                out.add(a(fr, "تعذر قراءة حامل SMS الافتراضي على هذا الإصدار",
                        "Impossible de lire le détenteur SMS par défaut sur cette version"));
            }
            String ime = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            out.add(a(fr, "لوحة المفاتيح الافتراضية: ", "Clavier par défaut : ")
                    + (ime == null ? a(fr, "(لا شيء)", "(aucun)") : displayName(ctx, currentImePackage(ctx))));
            DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            List<ComponentName> admins = dpm.getActiveAdmins();
            List<String> adminNames = new ArrayList<>();
            if (admins != null) {
                for (ComponentName cn : admins) adminNames.add(displayName(ctx, cn.getPackageName()));
            }
            out.add(a(fr, "تطبيقات مسؤول الجهاز: ", "Administrateurs de l'appareil : ")
                    + (adminNames.isEmpty() ? a(fr, "(لا شيء)", "(aucun)") : adminNames.toString()));
        } catch (Exception e) {
            out.add(a(fr, "تعذر جزء من الفحص: ", "Partie du contrôle illisible : ") + e.getClass().getSimpleName());
        }
        try {
            String a11y = Settings.Secure.getString(ctx.getContentResolver(), "enabled_accessibility_services");
            out.add(a(fr, "خدمات وصول مفعّلة في النظام: ", "Services d'accessibilité actifs : ")
                    + (a11y == null ? a(fr, "(لا شيء)", "(aucun)") : a11y));
            if (a11y != null && !serviceListed(a11y, ctx.getPackageName())) {
                risks.add(a(fr, "الحارس نفسه غير مدرج في خدمات الوصول المفعّلة",
                        "Le Gardien lui-même n'est pas dans les services d'accessibilité actifs"));
            }
            if (a11y != null) {
                List<String> unknown = new ArrayList<>();
                for (String ent : a11y.split(":")) {
                    String pkg = ent.contains("/") ? ent.substring(0, ent.indexOf('/')) : ent;
                    pkg = pkg.trim();
                    if (pkg.isEmpty() || pkg.equals(ctx.getPackageName())) continue;
                    if (isTrustedKnownPackage(ctx, pkg)) continue;
                    unknown.add(displayName(ctx, pkg));
                }
                out.add(a(fr, "خدمات وصول لأطراف أخرى (راجعها): ", "Services d'accessibilité tiers (à revoir) : ")
                        + (unknown.isEmpty() ? a(fr, "لا شيء غريب", "rien d'inhabituel") : unknown.toString()));
            }
        } catch (Exception ignored) {
        }
        try {
            String nls = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
            if (nls != null) {
                List<String> unkN = new ArrayList<>();
                for (String ent : nls.split(":")) {
                    String pkg = ent.contains("/") ? ent.substring(0, ent.indexOf('/')) : ent;
                    pkg = pkg.trim();
                    if (pkg.isEmpty() || pkg.equals(ctx.getPackageName())) continue;
                    if (isTrustedKnownPackage(ctx, pkg)) continue;
                    unkN.add(displayName(ctx, pkg));
                }
                out.add(a(fr, "تطبيقات تقرأ الإشعارات لأطراف أخرى (راجعها — قد تقرأ رموزاً): ",
                        "Applications qui lisent les notifications (à revoir — elles peuvent lire vos codes) : ")
                        + (unkN.isEmpty() ? a(fr, "لا شيء غريب", "rien d'inhabituel") : unkN.toString()));
            }
        } catch (Exception ignored) {
        }
        try {
            String autofillPkg = autofillServicePackage(ctx);
            if (autofillPkg == null) {
                out.add(a(fr, "خدمة الملء التلقائي الافتراضية: (غير مضبوطة)",
                        "Service de remplissage automatique : (non défini)"));
            } else if (isKnownAutofillPackage(ctx, autofillPkg)) {
                out.add(a(fr, "خدمة الملء التلقائي الافتراضية: ", "Service de remplissage automatique : ")
                        + displayName(ctx, autofillPkg) + a(fr, " (معروفة/نظام)", " (connu / système)"));
            } else {
                out.add(a(fr, "خدمة الملء التلقائي الافتراضية: ", "Service de remplissage automatique : ")
                        + displayName(ctx, autofillPkg)
                        + a(fr, " — راجعها: خدمة ملء غريبة قد تقرأ حقول البنك والبطاقات",
                        " — à revoir : un service inconnu peut lire les champs bancaires et de carte"));
                risks.add(a(fr, "خدمة ملء تلقائي غير معروفة: ", "Service de remplissage inconnu : ")
                        + displayName(ctx, autofillPkg)
                        + a(fr, " — بدّلها من إعدادات الملء التلقائي إلى خدمة النظام إن لم تعرفها",
                        " — remplacez-le par le service système dans les réglages si vous ne le connaissez pas"));
            }
        } catch (Exception ignored) {
        }
        try {
            String proxy = globalProxyHostPort(ctx);
            if (proxy.isEmpty()) {
                out.add(a(fr, "بروكسي النظام العام: غير مضبوط ظاهراً",
                        "Proxy système global : rien de visible"));
            } else {
                out.add(a(fr, "بروكسي النظام العام: مفعّل (", "Proxy système global : actif (") + proxy
                        + a(fr, ") — بروكسي غريب قد يمرّر أو يفكّ حركة البنك، راجعه ولا تنفّذ تحويلة حتى يزول",
                        ") — un proxy inconnu peut intercepter votre banque : vérifiez-le et n'envoyez pas d'argent tant qu'il est là"));
                risks.add(a(fr, "بروكسي نظام عام مفعّل (", "Proxy système global actif (") + proxy
                        + a(fr, ") — إن لم تضبطه أنت فاعتبر الجهاز مخترقاً وراجعه فوراً",
                        ") — si ce n'est pas vous, considérez l'appareil comme compromis et vérifiez-le immédiatement"));
            }
        } catch (Exception ignored) {
        }
        try {
            List<String> rats = new ArrayList<>();
            for (String rat : RAT_PACKAGES) {
                try {
                    pm.getPackageInfo(rat, 0);
                    rats.add(displayName(ctx, rat));
                } catch (Exception ignored) {
                }
            }
            out.add(a(fr, "تطبيقات تحكم عن بعد/مشاركة شاشة مثبتة (راجعها — إن لم تثبّتها بنفسك احذفها): ",
                    "Applications de contrôle à distance / partage d'écran (à revoir — supprimez celles que vous n'avez pas installées) : ")
                    + (rats.isEmpty() ? a(fr, "لا شيء", "aucune") : rats.toString()));
            if (!rats.isEmpty()) risks.add(a(fr, "تطبيق تحكم عن بعد مثبت: ", "Application de contrôle à distance installée : ") + rats.toString());
            List<String> caps = new ArrayList<>();
            for (String cpkg : accessibilityServicePackages(ctx)) {
                if (cpkg.equals(ctx.getPackageName()) || isSystemApp(ctx, cpkg) || isTrustedKnownPackage(ctx, cpkg)) continue;
                try {
                    PackageInfo pi5 = pm.getPackageInfo(cpkg, PackageManager.GET_PERMISSIONS);
                    if (isScreenCapableProfile(true, pi5 == null ? null : pi5.requestedPermissions) && caps.size() < 6) {
                        caps.add(displayName(ctx, cpkg));
                    }
                } catch (Exception ignored) {
                }
            }
            out.add(a(fr, "تطبيقات قادرة على رؤية الشاشة والتحكم بها (خدمة وصول + بقاء حيّ — راجعها، بعضها شرعي كمديري كلمات المرور): ",
                    "Applications capables de voir et piloter l'écran (accessibilité + processus vivant — à revoir, certaines sont légitimes comme les gestionnaires de mots de passe) : ")
                    + (caps.isEmpty() ? a(fr, "لا شيء ظاهر", "rien de visible") : caps.toString()));
        } catch (Exception ignored) {
        }
        try {
            List<String> sus = streamSuspects(ctx);
            out.add(a(fr, "تطبيقات بث جانبية مشتبهة (من غير Play — وردت في تحذيرات منشورة، راجع واحذف): ",
                    "Applications de streaming suspectes (hors Play — signalées publiquement, à vérifier et supprimer) : ")
                    + (sus.isEmpty() ? a(fr, "لا شيء ظاهر", "rien de visible") : sus.toString()));
        } catch (Exception e) {
            out.add(a(fr, "تعذر فحص تطبيقات البث الجانبية على هذا الإصدار",
                    "Impossible de contrôler les applications de streaming sur cette version"));
        }
        try {
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            int overlayCount = 0;
            for (ApplicationInfo ai : apps) {
                try {
                    if (ai.packageName.equals(ctx.getPackageName())) continue;
                    PackageInfo poi = pm.getPackageInfo(ai.packageName, PackageManager.GET_PERMISSIONS);
                    if (declaresOverlayPermission(poi == null ? null : poi.requestedPermissions)) {
                        overlayCount++;
                    }
                } catch (Exception ignored) {
                }
            }
            out.add(a(fr, "تطبيقات أخرى تطلب إذن الظهور فوق التطبيقات (مُعلن): %d — راجعها في فحص الإعدادات اليدوي",
                    "Autres applications déclarant l'affichage par-dessus les autres : %d — à revoir dans le contrôle manuel des réglages",
                    String.valueOf(overlayCount)));
        } catch (Exception e) {
            out.add(a(fr, "تعذر عدّ صلاحيات التراكب المعلنة",
                    "Impossible de compter les permissions de superposition déclarées"));
        }
        try {
            List<String> bootUnknown = new ArrayList<>();
            List<String> rebootReq = new ArrayList<>();
            List<String> mimics = new ArrayList<>();
            List<String> iconMimics = new ArrayList<>();
            List<String> owners = new ArrayList<>();
            int bootCount = 0;
            for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                boolean isSys = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                        || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                try {
                    PackageInfo pi3 = pm.getPackageInfo(ai.packageName, PackageManager.GET_PERMISSIONS);
                    String[] rp = pi3.requestedPermissions;
                    boolean boot = false;
                    if (rp != null) {
                        for (String p : rp) {
                            if ("android.permission.RECEIVE_BOOT_COMPLETED".equals(p)) { boot = true; break; }
                        }
                    }
                    if (boot) {
                        bootCount++;
                        if (!isSys && !ai.packageName.equals(ctx.getPackageName())
                                && !isTrustedKnownPackage(ctx, ai.packageName) && bootUnknown.size() < 6) {
                            bootUnknown.add(displayName(ctx, ai.packageName));
                        }
                    }
                    if (!isSys && requestsRebootPermission(rp)) rebootReq.add(displayName(ctx, ai.packageName));
                    if (!isSys && mimics.size() < 6
                            && pi3.firstInstallTime > System.currentTimeMillis() - 90L * 24 * 3600 * 1000) {
                        try {
                            String lab = String.valueOf(pm.getApplicationLabel(ai));
                            if (isBankLabelMimic(lab, ai.packageName)) mimics.add(displayName(ctx, ai.packageName));
                        } catch (Exception ignored) {
                        }
                        try {
                            if (iconMimics.size() < 6 && iconMatchesOfficialBank(ctx, ai.packageName)) {
                                iconMimics.add(displayName(ctx, ai.packageName));
                            }
                        } catch (Exception ignored) {
                        }
                    }
                    if (!isSys && owners.size() < 6) {
                        try {
                            DevicePolicyManager dpm3 = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
                            if (dpm3 != null && (dpm3.isDeviceOwnerApp(ai.packageName) || dpm3.isProfileOwnerApp(ai.packageName))) {
                                owners.add(displayName(ctx, ai.packageName));
                            }
                        } catch (Exception ignored) {
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            out.add(a(fr, "تطبيقات تبدأ تلقائياً عند تشغيل الهاتف: %d تطبيقاً أعلن ذلك (كثير منها طبيعي) — غير المعروف منها راجعه: ",
                    "Applications qui démarrent avec le téléphone : %d le déclarent (beaucoup sont normales) — vérifiez celles que vous ne connaissez pas : ",
                    String.valueOf(bootCount))
                    + (bootUnknown.isEmpty() ? a(fr, "لا شيء غريب ظاهر", "rien d'inhabituel") : bootUnknown.toString()));
            if (!mimics.isEmpty()) {
                out.add(a(fr, "تطبيقات تحمل اسم بنك لكنها ليست البنك الرسمي (احذفها): ",
                        "Applications portant un nom de banque sans être la banque officielle (supprimez-les) : ") + mimics.toString());
                risks.add(a(fr, "تطبيق يقلّد اسم البنك: ", "Application imitant le nom de la banque : ") + mimics.toString());
            }
            if (!iconMimics.isEmpty()) {
                out.add(a(fr, "تطبيقات أيقونتها مطابقة تقريباً لأيقونة البنك الرسمي لكنها ليست هو (احذفها): ",
                        "Applications dont l'icône copie presque celle de la banque (supprimez-les) : ") + iconMimics.toString());
                risks.add(a(fr, "تطبيق بأيقونة بنك رسمي مقلدة: ", "Application avec une icône de banque imitée : ") + iconMimics.toString());
            }
            if (!owners.isEmpty()) {
                out.add(a(fr, "تطبيقات بصلاحية مالك الجهاز/الملف (تحكم كامل بالهاتف — راجعها): ",
                        "Applications propriétaires de l'appareil / du profil (contrôle total — à revoir) : ") + owners.toString());
                risks.add(a(fr, "تطبيق مالك جهاز/ملف: ", "Application propriétaire de l'appareil : ") + owners.toString());
            }
            if (!rebootReq.isEmpty()) {
                risks.add(a(fr, "تطبيقات تطلب إذن إعادة تشغيل الهاتف (REBOOT): ",
                        "Applications demandant la permission REBOOT : ") + rebootReq.toString()
                        + a(fr, " — تطبيق عادي لا يستطيع استعماله، فوجوده علامة مشبوهة تستحق الحذف إن لم تعرفه",
                        " — une application ordinaire ne peut pas l'utiliser : c'est un signe suspect, supprimez-la si vous ne la connaissez pas"));
            }
        } catch (Exception ignored) {
        }
        out.addAll(risks);
        return out;
    }

    // "Does this audit line describe something the user must act on?" Pure and shared so
    // the page that builds the lines and the page that groups them cannot drift apart: the
    // French phrases below only ever matched because the audit itself now speaks French.
    // A line that reports nothing found must never land in the attention section.
    public static boolean auditLineIsDanger(String line) {
        if (line == null) return false;
        if (line.contains("لا شيء")) return false;
        if (line.contains("rien d'inhabituel") || line.contains("rien de visible")
                || line.contains("(aucun") || line.contains("(aucune")) return false;
        return line.contains("تحذير") || line.contains("يقلّد") || line.contains("غير معروفة")
                || line.contains("غير معروف") || line.contains("احذفها") || line.contains("REBOOT")
                || line.contains("مشبوه") || line.contains("راجعها") || line.contains("احذفه")
                || line.contains("مخترق") || line.contains("بروكسي نظام عام مفعّل")
                || line.contains("à revoir") || line.contains("à examiner")
                || line.contains("supprimez") || line.contains("supprimer")
                || line.contains("suspect") || line.contains("imité") || line.contains("imitée")
                || line.contains("imitant") || line.contains("compromis")
                || line.contains("Proxy système global actif")
                || line.contains("inconnu") || line.contains("inconnue")
                || line.contains("Vérifiez") || line.contains("ATTENTION")
                || line.contains("danger");
    }

    private static String checkPin(PackageManager pm, String pkg, String pin) {
        return checkPin(pm, pkg, pin, false);
    }

    private static String checkPin(PackageManager pm, String pkg, String pin, boolean fr) {
        String dn = pkg;
        try {
            dn = displayNameForAlert(String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))), pkg);
        } catch (Exception ignored) {
        }
        try {
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
            if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null) {
                Signature[] cur = pi.signingInfo.getApkContentsSigners();
                if (cur != null && cur.length > 0) {
                    String first = sha256Hex(cur[0]);
                    for (Signature s : cur) {
                        if (pin.equalsIgnoreCase(sha256Hex(s))) {
                            return dn + a(fr, ": التوقيع يطابق الرسمي", " : signature officielle");
                        }
                    }
                    return dn + a(fr, ": تحذير — ليس التطبيق الرسمي (توقيعه مختلف: ",
                            " : ATTENTION — ce n'est pas l'application officielle (signature différente : ")
                            + first + ")";
                }
            }
            return dn + a(fr, ": تعذر قراءة التوقيع على هذا الإصدار",
                    " : signature illisible sur cette version");
        } catch (Exception e) {
            return pkg + a(fr, ": غير مثبت أو خطأ قراءة (", " : non installé ou erreur de lecture (")
                    + e.getClass().getSimpleName() + ")";
        }
    }

    // "Does this health line describe a protection that is switched off and needs the user?"
    // Pure so the filter is testable without a device. Optional extras (the call-context
    // permission) are reported in the card but must never raise the "a protection is off"
    // alarm: doing so produced a recurring 6-hour alert about a feature the user simply did
    // not opt into, which teaches people to dismiss the alerts that do matter.
    public static boolean healthNeedsAttention(String line) {
        if (line == null) return false;
        if (line.contains("اختياري")) return false;
        return line.contains("غير مفعّل") || line.contains("غير ممنوح")
                || line.contains("غير مستثنى") || line.contains("معطلة");
    }

    // Post-boot nudge, decided purely. The receiver used to alert after EVERY boot with
    // "make sure monitoring is still on", whether or not anything had been switched off.
    // An alert that fires on a healthy device teaches people to swipe the ones that matter
    // away unread, so the message is now sent only when a core service really is off.
    public static boolean shouldNudgeAfterBoot(boolean a11yOn, boolean nlsOn) {
        return !a11yOn || !nlsOn;
    }

    // Pure: is our package listed in one of the settings' component lists? Both
    // enabled_accessibility_services and enabled_notification_listeners use the same
    // colon-separated "pkg/cls" form, and the list is null when the feature was never used.
    // A settings list is "col:name/Service" entries. Looking the package up with contains()
    // made dz.guardian.app.fake, or an entry whose CLASS name merely mentions us, read as
    // "Guardian is enabled" - so the health screen, the wizard and the boot nudge all said
    // protection was on while it was off. Match a real entry, on its package part only.
    public static boolean serviceListed(String settingValue, String pkg) {
        if (settingValue == null || pkg == null || pkg.isEmpty()) return false;
        for (String ent : settingValue.split(":")) {
            String e = ent.trim();
            if (e.isEmpty()) continue;
            int slash = e.indexOf('/');
            String p = slash > 0 ? e.substring(0, slash) : e;
            if (pkg.equals(p.trim())) return true;
        }
        return false;
    }

    // Pure: is one specific service class of ours in a settings list? The wizard marks its
    // two accessibility steps separately, and it used to call String.contains("GuardianA11yEvents")
    // on the whole setting value: a foreign package listing a class whose name merely contains
    // ours (com.other.app/dz.other.GuardianA11yEventsX) made the step read as activated while
    // our service was off. Both halves must match: our package, and that exact class name.
    public static boolean serviceEntryListed(String settingValue, String pkg, String simpleClassName) {
        if (settingValue == null || pkg == null || pkg.isEmpty()
                || simpleClassName == null || simpleClassName.isEmpty()) return false;
        for (String ent : settingValue.split(":")) {
            String e = ent.trim();
            if (e.isEmpty()) continue;
            int slash = e.indexOf('/');
            if (slash <= 0 || slash == e.length() - 1) continue;
            String p = e.substring(0, slash).trim();
            String cls = e.substring(slash + 1).trim();
            if (!pkg.equals(p)) continue;
            if (cls.equals(simpleClassName) || cls.endsWith("." + simpleClassName)) return true;
        }
        return false;
    }

    // Pure: the cooldown key for a newly-appeared install risk, keyed by the risk KIND as
    // well as the package. All six kinds used to share "risknew_" + pkg, so a weaker verdict
    // announced first (for example "capable of seeing your screen") silenced the stronger one
    // for the same package ("imitates the bank's name", "copies the bank's icon") for the
    // whole cooldown window - one announcement per package, whichever it happened to be.
    public static String riskCooldownKey(String id) {
        String s = id == null ? "" : id;
        int c = s.indexOf(':');
        if (c < 0) return "risknew__" + s;
        return "risknew_" + s.substring(0, c) + "_" + s.substring(c + 1);
    }

    public static List<String> healthLines(Context ctx) {
        List<String> lines = new ArrayList<>();
        String a11yList = null;
        try {
            a11yList = Settings.Secure.getString(ctx.getContentResolver(), "enabled_accessibility_services");
        } catch (Exception ignored) {
        }
        boolean a11yOn = serviceListed(a11yList, ctx.getPackageName());
        lines.add("مراقبة فتح البنوك (Accessibility): " + (a11yOn ? "مدرجة مفعّلة في النظام" : "غير مفعّلة — فعّلها من الإعدادات"));
        String nlsList = null;
        try {
            nlsList = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        } catch (Exception ignored) {
        }
        boolean nlsOn = serviceListed(nlsList, ctx.getPackageName());
        lines.add("فحص روابط ورسائل الإشعارات: " + (nlsOn ? "مفعّل" : "غير مفعّل — فعّله من إعدادات الإشعارات"));
        // POST_NOTIFICATIONS only exists from API 33; calling checkSelfPermission with that
        // name on API 26-32 always returns DENIED, so the health card told users on older
        // phones that alerts were blocked when nothing was blocked.
        boolean notif = Build.VERSION.SDK_INT < 33
                || ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        lines.add("إذن عرض التنبيهات: " + (notif ? "ممنوح" : "غير ممنوح — التنبيهات قد لا تظهر"));
        try {
            android.os.PowerManager pm2 = (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            boolean ignoreBatt = pm2.isIgnoringBatteryOptimizations(ctx.getPackageName());
            lines.add("إعفاء البطارية: " + (ignoreBatt ? "مستثنى من التحسين" : "غير مستثنى — قد تُقتل الخدمات في الخلفية على هذا الجهاز"));
        } catch (Exception e) {
            lines.add("حالة البطارية: تعذر قراءتها على هذا الإصدار");
        }
        long lastBoot = prefs(ctx).getLong("last_boot_at", 0);
        lines.add("آخر إعادة تشغيل للهاتف: " + (lastBoot > 0
                ? java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(new java.util.Date(lastBoot))
                : "غير مسجلة بعد — تُسجَّل تلقائياً عند كل إقلاع قادم"));
        lines.add("قفل شاشة الهاتف: " + (isDeviceSecure(ctx) ? "موجود (بصمة/رقم/نمط)" : "ضعيف أو غائب — فعّل قفلاً قوياً من إعدادات الأمان"));
        String netKind = networkKind(ctx);
        lines.add("الشبكة الحالية: " + netKind + ("VPN مفعّل".equals(netKind) ? " — لا تنفّذ عمليات بنكية عبر VPN غريب" : ""));
        String proxy = globalProxyHostPort(ctx);
        lines.add("بروكسي النظام العام: " + (proxy.isEmpty()
                ? "غير مضبوط ظاهراً"
                : "مفعّل (" + proxy + ") — راجعه ولا تنفّذ تحويلة عبر بروكسي غريب"));
        String afPkg = autofillServicePackage(ctx);
        lines.add("خدمة الملء الافتراضية: " + (afPkg == null ? "(غير مضبوطة)"
                : displayName(ctx, afPkg) + (isKnownAutofillPackage(ctx, afPkg) ? " (معروفة)" : " — راجعها، خدمة ملء غريبة قد تقرأ الحقول")));
        lines.add("مراقبة الحافظة: مسجلة ما دامت خدمة الوصول تعمل (أندرويد قد يقيّد قراءة الخلفية) — النص المنسوخ لا يُحفظ، فقط أثر رقمي لمنع التكرار");
        lines.add("حالة المكالمة: هاتفية " + (callActive ? "نشطة الآن" : "غير نشطة")
                + " | إنترنت: " + (withinWindow(lastVoip(ctx), System.currentTimeMillis(), CTX_WINDOW_MS)
                        ? "تطبيق مكالمات (" + displayName(ctx, lastVoipPkg(ctx)) + ") قريب" : "لا شيء قريب")
                + " | صوت مكالمة: " + (isVoipAudioActive(ctx) ? "نشط" : "لا")
                + " | طلب مشاركة شاشة قريب: " + (withinWindow(lastCapturePrompt(ctx), System.currentTimeMillis(), CTX_WINDOW_MS) ? "نعم — تحقق" : "لا")); 
        List<String> devRisks = deviceRiskIndicators(ctx);
        lines.add("مؤشرات متقدمة (Root/USB): " + (devRisks.isEmpty()
                ? "لا شيء ظاهر — كشف Root الكامل مستحيل لتطبيق عادي"
                : devRisks.toString() + " — راجع جهازك ولا تنفّذ عمليات حساسة حتى يزول السبب"));
        lines.add("قوائم الحزم/النطاقات/التواقيع: نسخة محلية " + LIST_VERSION + " (تحديث موقّع عن بُعد في مرحلة لاحقة)");
        lines.add("وضع فحص الروابط: قواعد محلية فقط (بلا مُزوّد قوائم تهديد خارجي) — لا يُقال «آمن» أبداً");
        lines.add("حالة مكالمة (اختياري): " + (ctx.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
                ? "إذن الهاتف ممنوح" : "غير ممنوح — ميزة سياق المكالمة معطلة بهدوء"));
        try {
            String patch = Build.VERSION.SECURITY_PATCH;
            int yr = (patch != null && patch.length() >= 4) ? Integer.parseInt(patch.substring(0, 4)) : 0;
            lines.add(yr > 0 && yr < 2024
                    ? "تصحيحات أندرويد قديمة (" + patch + ") — حدّث النظام"
                    : "تصحيحات أندرويد: " + (patch == null ? "غير مقروءة" : patch));
        } catch (Exception e) {
            lines.add("تصحيحات أندرويد: تعذر قراءتها");
        }
        lines.add("التجربة المجانية: " + trialLine(isStorePremium(ctx), isTrialExpired(ctx), trialDaysLeft(ctx)));
        return lines;
    }

    // Status line for the device health card. This used to read `isTrialExpired() ? "منتهية"
    // : days` with no premium check, so a PAYING subscriber was told their trial had ended —
    // while every other surface (paywall, home, alert gate) correctly reported them as active.
    // Pure so the three states are JVM-testable without a Context or a clock.
    public static String trialLine(boolean premium, boolean expired, long daysLeft) {
        if (premium) {
            return "اشتراك المتجر نشط — الحماية كاملة";
        }
        if (expired) {
            return "منتهية — راجع صفحة الاشتراك";
        }
        return "متبقٍّ أيام: " + daysLeft;
    }
}
