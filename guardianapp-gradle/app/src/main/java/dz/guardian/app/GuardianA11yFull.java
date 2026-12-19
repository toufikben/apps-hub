package dz.guardian.app;

import android.accessibilityservice.AccessibilityService;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GuardianA11yFull extends AccessibilityService {
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private static volatile long lastBankSeenMs = 0;
    private static volatile String lastBankPkg = null;
    private static volatile long lastScreenScanMs = 0;
    private volatile boolean scanPending = false;
    private volatile String pendingText = null;
    private final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private static volatile int lastSimState = -1;
    private static android.content.Context appCtx = null;
    private android.telephony.TelephonyManager tmRef = null;
    private CallCb cbRef = null;

    // After onDestroy the executor is shut down; any delayed main-thread task or a
    // late framework callback would make execute() throw RejectedExecutionException on
    // the main thread (process crash). Every submission goes through here.
    private void submit(Runnable r) {
        try {
            exec.execute(r);
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // service already stopped
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        int type = e.getEventType();
        boolean bank = GuardianCore.isBank(pkg);
        if (GuardianCore.RAT_PACKAGES.contains(pkg)) {
            GuardianCore.stampRat(this, pkg, "ratcontrol");
        } else if (GuardianCore.isScreenCapableCached(this, pkg)) {
            GuardianCore.stampRat(this, pkg, "screencap");
        } else if (GuardianCore.isRecentInstallCached(this, pkg)) {
            GuardianCore.stampRat(this, pkg, "recentinstall");
        }
        if (GuardianCore.isVoipPackage(pkg)) {
            GuardianCore.stampVoip(this, pkg);
        }
        if (pkg.startsWith("com.android.systemui")
                && (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    || type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)) {
            String et = eventText(e);
            if (GuardianCore.looksLikeCapturePrompt(et)) {
                GuardianCore.stampCapturePrompt(this);
                if (lastBankPkg != null && System.currentTimeMillis() - lastBankSeenMs < GuardianCore.CTX_WINDOW_MS) {
                    GuardianCore.alertCooldown(this, "captureprompt", "تنبيه: طلب مشاركة/بث شاشة من النظام",
                            "ظهر طلب بثّ أو مشاركة شاشة من النظام أثناء فتح البنك (كشف تجريبي من نص الحوار). إن لم تطلبه بنفسك فألغِه فوراً ولا تشارك الشاشة مع أي «دعم» — مشاركة الشاشة تعني رؤية أرقامك ورموزك.",
                            GuardianCore.ALERT_COOLDOWN_MS);
                }
            }
        }
        if (bank) {
            lastBankSeenMs = System.currentTimeMillis();
            lastBankPkg = pkg;
        } else if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED
                && lastBankPkg != null
                && System.currentTimeMillis() - lastBankSeenMs < 60 * 1000) {
            // Overlay appeared AFTER the bank was already open: re-check windows now.
            final String bp = lastBankPkg;
            submit(() -> checkOverlay(bp));
            return;
        }
        if (!bank && !pkg.equals(getPackageName()) && !pkg.startsWith("com.android.systemui")
                && (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    || type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                    || type == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED)) {
            long nowScan = System.currentTimeMillis();
            if (nowScan - lastScreenScanMs > 1500) {
                lastScreenScanMs = nowScan;
                if (type == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
                    // Typed/pasted text (search boxes, address bars): the event text itself
                    // carries the full value, even when the active-window root is a dropdown.
                    final String et = eventText(e);
                    submit(() -> scanTextForLink(et));
                } else {
                    submit(this::scanScreenLinks);
                }
            } else {
                // Trailing edge: typing bursts end with the COMPLETE text, which the throttle
                // would otherwise drop (no further events follow). Always remember the LATEST
                // throttled text event; re-scan once after the throttle window with it.
                if (type == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
                    pendingText = eventText(e);
                }
                if (!scanPending) {
                    scanPending = true;
                    mainHandler.postDelayed(() -> {
                        scanPending = false;
                        lastScreenScanMs = System.currentTimeMillis();
                        String etTrail = pendingText;
                        pendingText = null;
                        if (etTrail != null) {
                            submit(() -> scanTextForLink(etTrail));
                        }
                        // Always also scan the live tree: some OEM event texts carry only the
                        // inserted delta, while the field node holds the full typed text.
                        submit(this::scanScreenLinks);
                    }, 1600);
                }
            }
        }
        if (!bank) return;
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            String imePkg = GuardianCore.currentImePackage(this);
            if (GuardianCore.shouldAlertUnknownIme(imePkg, GuardianCore.isKnownImePackage(this, imePkg))) {
                GuardianCore.alertCooldown(this, "ime_unknown", "تنبيه: لوحة مفاتيح غير معروفة",
                        "لوحة المفاتيح الافتراضية الحالية: " + GuardianCore.displayName(this, imePkg) + "، ليست من اللوحات المعروفة. لوحة خبيثة قد تسجّل ما تكتبه — غيّرها من إعدادات النظام إلى لوحة معروفة قبل إدخال أي سرّ.",
                        10 * 60 * 1000);
            }
            try {
                String holder = android.provider.Telephony.Sms.getDefaultSmsPackage(this);
                android.content.SharedPreferences sp2 = getSharedPreferences("guardian", MODE_PRIVATE);
                String prevHolder = sp2.getString("sms_holder_pkg", null);
                if (prevHolder == null) {
                    // One baseline policy only: app open, boot and service connection all pin it
                    // through the same helper, so this branch must not invent its own.
                    GuardianCore.baselineSmsHolder(this);
                } else if (holder != null && !prevHolder.equals(holder)
                        && !GuardianCore.isKnownSmsHolder(this, holder)) {
                    sp2.edit().putString("sms_holder_pkg", holder).apply();
                    GuardianCore.alertCooldown(this, "smsholder", "تنبيه: تغيّر تطبيق الرسائل الافتراضي",
                            "تغيّر تطبيق الرسائل الافتراضي إلى: " + GuardianCore.displayName(this, holder) + "، أثناء فتح البنك. إن لم تفعل ذلك بنفسك فهذا خطر — راجع إعدادات التطبيقات الافتراضية فوراً.",
                            10 * 60 * 1000);
                }
            } catch (Exception ignored) {
            }
            try {
                android.app.admin.DevicePolicyManager dpm2 = (android.app.admin.DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
                java.util.List<android.content.ComponentName> admins2 = dpm2.getActiveAdmins();
                if (admins2 != null) {
                    for (android.content.ComponentName cn : admins2) {
                        String apkg = cn.getPackageName();
                        if (!apkg.equals(getPackageName()) && !GuardianCore.isKnownAdminPackage(this, apkg)) {
                            GuardianCore.alertCooldownApp(this, "admin_" + apkg, "تنبيه: تطبيق بصلاحية مسؤول جهاز غريب",
                                    "التطبيق " + GuardianCore.displayName(this, apkg) + " يملك صلاحية مسؤول الجهاز أثناء فتح البنك. راجعه في إعدادات الأمان — تطبيقات المسؤول قد تمنع إزالتها وتتجسس." + GuardianCore.FIND_APP_HINT,
                                    10 * 60 * 1000, apkg);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            long rat = GuardianCore.lastRat(this);
            if (rat > 0 && System.currentTimeMillis() - rat < 5 * 60 * 1000) {
                // The sentence must name the event that raised the stamp. This used to be a
                // fixed "sees and controls your screen" claim, but stampRat is also written
                // for a plain recent install, so the alert asserted a screen-control
                // capability that had never been observed. Delegate to the same wording the
                // events service uses.
                GuardianCore.alertCooldown(this, "rat2", "تنبيه حماية من الحارس",
                        GuardianCore.ratReasonWording(GuardianCore.lastRatReason(this),
                                GuardianCore.displayName(this, GuardianCore.lastRatPkg(this)))
                                + ". أغلق المكالمة وافصل الجلسة ولا تشارك أي رمز.",
                        10 * 60 * 1000);
            }
            if (GuardianCore.callActive) {
                GuardianCore.alertCooldown(this, "call2", "تنبيه حماية من الحارس",
                        "أنت في مكالمة والتطبيق المالي مفتوح. بريد الجزائر لا يطلب أبداً رمز OTP أو PIN هاتفياً.",
                        10 * 60 * 1000);
            }
            if (GuardianCore.isVpnActive(this)) {
                GuardianCore.alertCooldown(this, "vpn_bank", "تنبيه حماية من الحارس",
                        "شبكة VPN مفعّلة أثناء فتح التطبيق المالي. إن لم تكن أنت من فعّلها فقد تمرّ عملياتك عبر خادم غريب — عطّل VPN أو بدّل إلى بيانات الهاتف قبل أي تحويلة.",
                        10 * 60 * 1000);
            }
            String proxyNow = GuardianCore.globalProxyHostPort(this);
            if (!proxyNow.isEmpty()) {
                GuardianCore.alertCooldown(this, "proxy_bank", "تنبيه حماية من الحارس",
                        "بروكسي نظام عام مفعّل (" + proxyNow + ") أثناء فتح التطبيق المالي. بروكسي غريب قد يمرّر أو يفكّ حركة البنك — ألغِ البروكسي من إعدادات الشبكة أو بدّل إلى بيانات الهاتف قبل أي تحويلة.",
                        10 * 60 * 1000);
            }
            String afNow = GuardianCore.autofillServicePackage(this);
            if (afNow != null && !GuardianCore.isKnownAutofillPackage(this, afNow)) {
                GuardianCore.alertCooldown(this, "autofill_svc", "تنبيه: خدمة ملء تلقائي غريبة",
                        "خدمة الملء التلقائي الافتراضية الحالية: " + GuardianCore.displayName(this, afNow) + "، ليست من خدمات النظام المعروفة. خدمة ملء خبيثة قد تقرأ كل الحقول بما فيها البطاقة والرمز — بدّلها من إعدادات النظام إلى خدمة النظام قبل إدخال أي سرّ.",
                        10 * 60 * 1000);
            }
            long voipT = GuardianCore.lastVoip(this);
            boolean voipRecent = GuardianCore.withinWindow(voipT, System.currentTimeMillis(), GuardianCore.CTX_WINDOW_MS);
            boolean audioVoip = GuardianCore.isVoipAudioActive(this);
            if (voipRecent || audioVoip) {
                String detail = audioVoip
                        ? "صوت مكالمة إنترنت نشط الآن على الجهاز"
                        : "تطبيق مكالمات إنترنت (" + GuardianCore.displayName(this, GuardianCore.lastVoipPkg(this)) + ") كان مفتوحاً قبل قليل";
                GuardianCore.alertCooldown(this, "voip2", "تنبيه حماية من الحارس",
                        detail + " أثناء فتح التطبيق المالي. المحتالون يستعملون مكالمات واتساب/تليغرام للضغط عليك لتنفيذ تحويلة — بريد الجزائر لا يطلب أبداً رمز OTP أو PIN هاتفياً. أغلق المكالمة إن طلب منك أحدهم سرّاً، ولا تنفّذ شيئاً تحت الضغط.",
                        10 * 60 * 1000);
            }
            if (GuardianCore.withinWindow(GuardianCore.lastCapturePrompt(this), System.currentTimeMillis(), GuardianCore.CTX_WINDOW_MS)) {
                GuardianCore.alertCooldown(this, "capturebank", "تنبيه: طلب مشاركة شاشة قريب",
                        "ظهر طلب مشاركة/بث شاشة من النظام قبل فتح البنك مباشرة (كشف تجريبي). إن لم تطلبه بنفسك فلا تشارك الشاشة أبداً مع «دعم» — شارك الشاشة تُسرق أرقامك ورموزك أمام عينيك.",
                        10 * 60 * 1000);
            }
            // Enumeration ALWAYS off the callback thread (measured: ~5s stalls on secure bank windows).
            submit(() -> checkOverlay(pkg));
        }
    }

    // On-screen link scan: catches a fake link when it APPEARS (browser page, chat bubble,
    // address bar) without the user opening Guardian first. Runs on the worker thread;
    // node enumeration on the callback thread measured ~5s stalls on secure windows.
    private void scanTextForLink(String text) {
        try {
            if (text == null || text.isEmpty()) return;
            java.util.List<String> urls = GuardianCore.extractUrls(text);
            android.util.Log.i("GuardianScreen", "scanText len=" + text.length() + " urls=" + urls.size());
            if (GuardianCore.looksLikeNfcRelayPrompt(text)) GuardianCore.alertScreenNfcRisk(this);
            for (String u : urls) {
                if (GuardianCore.isSuspiciousLinkText(u)) {
                    android.util.Log.i("GuardianScreen", "screenlink alert " + u);
                    GuardianCore.alertScreenLinkRisk(this, u);
                    break;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void scanScreenLinks() {
        try {
            android.view.accessibility.AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return;
            String rpkg = root.getPackageName() != null ? root.getPackageName().toString() : "";
            if (rpkg.isEmpty() || rpkg.equals(getPackageName()) || GuardianCore.isBank(rpkg)
                    || GuardianCore.isSystemDialogPackage(rpkg)) return;
            StringBuilder sb = new StringBuilder();
            collectNodeText(root, sb, new int[]{0});
            if (sb.length() == 0) return;
            String screenText = sb.toString();
            if (GuardianCore.looksLikeNfcRelayPrompt(screenText)) GuardianCore.alertScreenNfcRisk(this);
            for (String u : GuardianCore.extractUrls(screenText)) {
                if (GuardianCore.isSuspiciousLinkText(u)) {
                    GuardianCore.alertScreenLinkRisk(this, u);
                    break;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void collectNodeText(android.view.accessibility.AccessibilityNodeInfo node,
                                        StringBuilder sb, int[] budget) {
        if (node == null || budget[0]++ > 400 || sb.length() > 8000) return;
        try {
            CharSequence t = node.getText();
            if (t != null && t.length() > 0) sb.append(t).append('\n');
            CharSequence d = node.getContentDescription();
            if (d != null && d.length() > 0) sb.append(d).append('\n');
        } catch (Exception ignored) {
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectNodeText(node.getChild(i), sb, budget);
            if (sb.length() > 8000 || budget[0] > 400) break;
        }
    }

    private void checkOverlay(String bankPkg) {
        try {
            List<AccessibilityWindowInfo> wins = getWindows();
            if (wins == null) return;
            boolean sawAutofill = false;
            java.util.Set<String> homePkgs = GuardianCore.homePackages(this);
            for (AccessibilityWindowInfo wi : wins) {
                String rootPkg = null;
                try {
                    if (wi.getRoot() != null && wi.getRoot().getPackageName() != null) {
                        rootPkg = wi.getRoot().getPackageName().toString();
                    }
                } catch (Exception ignored) {
                }
                if (rootPkg == null) continue;
                if (rootPkg.equals(bankPkg)) continue;
                if (rootPkg.equals(getPackageName())) continue;
                // System dialogs are part of the phone, not an app over the bank: the
                // permissions prompt, the installer and the share sheet used to be reported
                // as "a strange window is over your bank" - accusing the system itself.
                if (GuardianCore.isSystemDialogPackage(rootPkg)) continue;
                if (GuardianCore.isHomePackageIn(homePkgs, rootPkg)) continue;
                if (GuardianCore.isAutofillWindowPackage(rootPkg)) { sawAutofill = true; continue; }
                String imePkgNow = GuardianCore.currentImePackage(this);
                if (imePkgNow != null && imePkgNow.equals(rootPkg)) continue;
                if ((wi.getType() == AccessibilityWindowInfo.TYPE_APPLICATION
                        || wi.getType() == AccessibilityWindowInfo.TYPE_SYSTEM)
                        && wi.getLayer() > 0) {
                    GuardianCore.alertCooldownApp(this, "overlay_" + rootPkg, "تنبيه: نافذة غريبة فوق البنك",
                            "تطبيق " + GuardianCore.displayName(this, rootPkg) + " يعرض نافذة فوق التطبيق المالي. النوافذ فوق البنوك وسيلة احتيال شائعة — لا تدخل أي بيانات، أغلق البنك وراجع إعدادات «الظهور فوق التطبيقات» لذلك التطبيق." + GuardianCore.FIND_APP_HINT,
                            10 * 60 * 1000, rootPkg);
                }
            }
            if (sawAutofill) {
                long ratT = GuardianCore.lastRat(this);
                long nowMs = System.currentTimeMillis();
                boolean riskyCtx = GuardianCore.callActive
                        || GuardianCore.isVoipAudioActive(this)
                        || GuardianCore.withinWindow(GuardianCore.lastVoip(this), nowMs, GuardianCore.CTX_WINDOW_MS)
                        || GuardianCore.withinWindow(GuardianCore.lastCapturePrompt(this), nowMs, GuardianCore.CTX_WINDOW_MS)
                        || (ratT > 0 && nowMs - ratT < 5 * 60 * 1000);
                if (riskyCtx) {
                    GuardianCore.alertCooldown(this, "autofill_ctx", "تنبيه: لا تملأ الحقول الآن",
                            "تظهر بطاقة ملء تلقائي من النظام لكن وضعك الحالي خطير (مكالمة أو تطبيق تحكم عن بعد قريب). لا تدخل كلمة سر ولا رمز OTP الآن — أغلق المكالمة/الجلسة أولاً.",
                            10 * 60 * 1000);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static String eventText(AccessibilityEvent e) {
        StringBuilder sb = new StringBuilder();
        try {
            if (e.getText() != null) {
                for (CharSequence cs : e.getText()) {
                    if (cs != null) sb.append(cs).append(' ');
                }
            }
            if (e.getContentDescription() != null) sb.append(e.getContentDescription());
        } catch (Exception ignored) {
        }
        return sb.toString();
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        appCtx = getApplicationContext();
        GuardianCore.registerClipboardWatch(this, "a11y_full");
        // The service can be enabled without the app ever being opened, so the SMS baseline
        // has to be pinnable from here too - otherwise the first bank open is still the
        // earliest point and an app holding the seat before that is accepted silently.
        GuardianCore.baselineSmsHolder(this);
        try {
            if (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    && android.os.Build.VERSION.SDK_INT >= 31) {
                TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
                cbRef = new CallCb();
                tmRef = tm;
                tm.registerTelephonyCallback(exec, cbRef);
            }
        } catch (Exception ignored) {
        }
    }

    private static class CallCb extends TelephonyCallback implements TelephonyCallback.CallStateListener, TelephonyCallback.ActiveDataSubscriptionIdListener {
        @Override
        public void onCallStateChanged(int state) {
            GuardianCore.callActive = state != TelephonyManager.CALL_STATE_IDLE;
        }

        @Override
        public void onActiveDataSubscriptionIdChanged(int subId) {
            onSimChanged(subId);
        }
    }

    // The callback is ActiveDataSubscriptionIdListener, so the value is a SUBSCRIPTION ID, not a
    // SIM state. This used to compare it against TelephonyManager.SIM_STATE_UNKNOWN and store it
    // in a field named lastSimState: a genuine subscription id of 0 was silently ignored, and any
    // other id change - including a harmless data-SIM preference switch - raised the SIM-swap
    // alert. Name the domain correctly and treat only real transitions as a change.
    static void onSimChanged(int subId) {
        int prev = lastSimState;
        lastSimState = subId;
        if ((GuardianCore.isSubscriptionChange(prev, subId) || GuardianCore.isSubscriptionLost(prev, subId))
                && lastBankPkg != null && System.currentTimeMillis() - lastBankSeenMs < 5 * 60 * 1000) {
            if (appCtx != null) GuardianCore.alertCooldown(appCtx, "simchange", "تنبيه: تغيّرت حالة الشريحة",
                    "تغيّرت حالة شريحة الهاتف أثناء فتح التطبيق المالي. إن لم تبدّل أنت الشريحة مؤخراً، تحقق فوراً من مشغّلك وحسابك — تبديل الشريحة الاحتيالي يستولي على رسائل التحقق.",
                    10 * 60 * 1000);
        }
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        GuardianCore.unregisterClipboardWatch(this, "a11y_full");
        mainHandler.removeCallbacksAndMessages(null);
        scanPending = false;
        pendingText = null;
        // A framework-registered callback survives service teardown and keeps a reference
        // to this instance; leaving it registered leaked the service on every restart.
        try {
            if (tmRef != null && cbRef != null) tmRef.unregisterTelephonyCallback(cbRef);
        } catch (Exception ignored) {
        }
        tmRef = null;
        cbRef = null;
        exec.shutdown();
        super.onDestroy();
    }
}
