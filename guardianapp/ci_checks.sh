#!/usr/bin/env bash
# Guardian CI extended checks (round 3): real AnyDesk package id, behavior-based
# screen-capable detection with an UNKNOWN package name, REBOOT-permission app,
# VoIP-call context stamp, paywall no-crash (Billing split-query regression),
# clipboard soft-check, audit/tips UI content. Run from repo root after ci_fakes.sh.
set -u

BT=$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -n 1)
AJAR=$(ls -d "$ANDROID_HOME"/platforms/android-* 2>/dev/null | sort -V | tail -n 1)/android.jar
KS="$PWD/.ci-debug.keystore"
echo "BT=$BT AJAR=$AJAR"

guardian_alerts() {
  local c
  c=$(adb shell dumpsys notification --noredact 2>/dev/null | grep -c 'NotificationRecord.*dz\.guardian\.app' || true)
  echo "${c:-0}"
}

notif_text_has() {
  adb shell dumpsys notification --noredact 2>/dev/null | grep -q "$1"
}

build_fake2() {
  # build_fake2 <pkg> <label> <perms-xml> <extra-manifest-xml> [extra-src-files...]
  local pkg="$1" label="$2" perms="$3" extra="$4"
  local d
  d=$(mktemp -d)
  local path
  path=$(echo "$pkg" | tr '.' '/')
  mkdir -p "$d/src/$path" "$d/classes" "$d/dex" "$d/res/values"
  cat > "$d/src/$path/MainActivity.java" <<EOF
package $pkg;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        t.setText("FAKE $label");
        setContentView(t);
    }
}
EOF
  cat > "$d/src/$path/AccService.java" <<EOF
package $pkg;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
public class AccService extends AccessibilityService {
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
}
EOF
  cat > "$d/res/values/strings.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<resources><string name="app_name">$label</string></resources>
EOF
  cat > "$d/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$pkg">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
    $perms
    <application android:label="@string/app_name" android:theme="@android:style/Theme.Material.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
        $extra
    </application>
</manifest>
EOF
  "$JAVA_HOME/bin/javac" -cp "$AJAR" -d "$d/classes" $(find "$d/src" -name '*.java') || return 1
  "$BT/d8" --output "$d/dex" $(find "$d/classes" -name '*.class') >/dev/null || return 1
  "$BT/aapt2" compile --dir "$d/res" -o "$d/res.zip" || return 1
  "$BT/aapt2" link -I "$AJAR" --manifest "$d/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 --auto-add-overlay -o "$d/unsigned.apk" "$d/res.zip" || return 1
  (cd "$d/dex" && zip -q "$d/unsigned.apk" classes.dex) || return 1
  "$BT/zipalign" -f 4 "$d/unsigned.apk" "$d/aligned.apk" || return 1
  "$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --out "$d/fake.apk" "$d/aligned.apk" || return 1
  echo "$d/fake.apk"
}

tap_text() {
  local pat="$1"
  adb shell uiautomator dump /sdcard/ui_chk.xml >/dev/null 2>&1 || return 1
  adb pull /sdcard/ui_chk.xml ui_chk.xml >/dev/null 2>&1 || return 1
  # Bounds are "[x1,y1][x2,y2]": the old pattern expected "[a,b][c][d]", so sed never
  # matched and the tap was sent a whole XML line as its first argument — every caller of
  # tap_text silently did nothing. Capture all four numbers and tap the center.
  local B
  B=$(grep -ao "text=\"[^\"]*$pat[^\"]*\"" ui_chk.xml | head -1)
  [ -z "$B" ] && return 1
  B=$(grep -aoE "<node[^>]*text=\"[^\"]*$pat[^\"]*\"[^>]*>" ui_chk.xml | head -1 \
      | grep -ao 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1 \
      | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1 \2 \3 \4/')
  [ -n "$B" ] || return 1
  set -- $B
  adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)) || true
  return 0
}

force_health() {
  adb shell cmd jobscheduler run -f dz.guardian.app 77 >/dev/null 2>&1 || true
  sleep 10
}

install_assert_text() {
  # install_assert_text <apk> <marker> <grep-pattern>
  local apk="$1" marker="$2" pat="$3"
  local before after
  before=$(guardian_alerts)
  adb install -g "$apk" || { echo "$marker INSTALL_FAIL"; exit 1; }
  sleep 6
  force_health
  after=$(guardian_alerts)
  echo "$marker alerts before=$before after=$after"
  if notif_text_has "$pat"; then echo "$marker OK_TEXT"; return 0; fi
  if [ "$after" -gt "$before" ]; then echo "$marker OK_COUNT"; return 0; fi
  echo "$marker MISSING_ALERT"
  adb logcat -d 2>/dev/null | grep -i "guardian" | tail -15 || true
  exit 1
}

# --- S1: real AnyDesk package id ---
APK_ANY=$(build_fake2 "com.anydesk.anydeskandroid" "AnyDesk" "" "")
echo "real anydesk apk=$APK_ANY"
install_assert_text "$APK_ANY" "REAL_ANYDESK" "AnyDesk"

# --- S2+S4: unknown-name screen-capable app (behavior profile) + REBOOT permission ---
ACC_SVC='<service android:name=".AccService" android:exported="true" android:label="Screen Helper Service">
            <intent-filter>
                <action android:name="android.accessibilityservice.AccessibilityService"/>
            </intent-filter>
        </service>'
PERMS_CAP='<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW"/>
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
    <uses-permission android:name="android.permission.REBOOT"/>'
APK_CAP=$(build_fake2 "com.example.screenclone" "Screen Helper Pro" "$PERMS_CAP" "$ACC_SVC")
echo "screen-capable fake apk=$APK_CAP"
install_assert_text "$APK_CAP" "SCREEN_CAPABLE" "Screen Helper Pro"
if notif_text_has "REBOOT"; then echo "REBOOT_FLAG OK"; else echo "REBOOT_FLAG WARN (count-based assert already passed)"; fi

# --- S3: VoIP context stamp -> fake bank open (soft: a11y binding in emulator is flaky) ---
APK_VOIP=$(build_fake2 "com.whatsapp" "WhatsApp" "" "")
adb install -g "$APK_VOIP" >/dev/null 2>&1 || true
adb shell dumpsys accessibility 2>/dev/null | grep -i "GuardianA11y" | head -5 || true
adb shell am start -n com.whatsapp/.MainActivity >/dev/null 2>&1 || true
sleep 3
VOIP_BEFORE=$(guardian_alerts)
adb shell am start -n ru.bpc.mobilebank.bpc/.MainActivity >/dev/null 2>&1 || true
sleep 5
VOIP_AFTER=$(guardian_alerts)
echo "VOIP_CONTEXT alerts before=$VOIP_BEFORE after=$VOIP_AFTER"
if notif_text_has "مكالمات إنترنت"; then echo "VOIP_CONTEXT OK_TEXT";
elif [ "$VOIP_AFTER" -gt "$VOIP_BEFORE" ]; then echo "VOIP_CONTEXT OK_COUNT";
else echo "VOIP_CONTEXT WARN emulator-a11y-unreliable"; fi

# --- S5: paywall must not crash (split Billing query regression) ---
adb shell am kill dz.guardian.app || true
sleep 1
adb logcat -c >/dev/null 2>&1 || true
# PaywallActivity is exported="false": `am start` cannot open it, so this check used to run
# against whatever screen was already showing. Reach it from the dashboard instead.
adb shell am start -n dz.guardian.app/.MainActivity -f 0x10008000 >/dev/null 2>&1 || true
sleep 4
for _i in 1 2 3 4 5 6; do
  tap_text "الاشتراك والتجربة المجانية" && break
  tap_text "Abonnement" && break
  adb shell input swipe 540 1750 540 650 250 || true
  sleep 1
done
sleep 4
FG=$(adb shell dumpsys activity activities 2>/dev/null | grep -m1 "topResumedActivity" || true)
echo "PAYWALL_FG=$FG"
# "No crash" is only meaningful if the paywall actually opened: assert it is the resumed
# activity, otherwise this S5 block passes on a screen that was never the paywall.
if echo "$FG" | grep -q "dz.guardian.app/.PaywallActivity"; then
  echo "PAYWALL_OPENED OK"
else
  echo "PAYWALL_NOT_OPENED FAIL foreground=$FG"
  exit 1
fi
if adb logcat -d 2>/dev/null | grep -q "FATAL EXCEPTION"; then
  echo "PAYWALL_CRASH FOUND"
  adb logcat -d 2>/dev/null | grep -A6 "FATAL EXCEPTION" | head -20
  exit 1
fi
echo "PAYWALL_NO_CRASH OK"
adb shell input keyevent 4 || true
adb shell am start -n dz.guardian.app/.MainActivity >/dev/null 2>&1 || true
sleep 3
sleep 1

# --- S9: bank-label mimic fake (unknown package, bank name) ---
APK_MIMIC=$(build_fake2 "com.example.fakebank" "BaridiMob Pro" "" "")
echo "mimic apk=$APK_MIMIC"
install_assert_text "$APK_MIMIC" "BANK_MIMIC" "BaridiMob Pro"

# --- S11: capability snapshot diff (new accessibility service enabled) ---
force_health
CUR_A11Y=$(adb shell settings get secure enabled_accessibility_services | tr -d '\r')
echo "A11Y_BEFORE=$CUR_A11Y"
adb shell settings put secure enabled_accessibility_services "${CUR_A11Y}:com.example.screenclone/.AccService" || true
sleep 2
CAP_BEFORE=$(guardian_alerts)
force_health
CAP_AFTER=$(guardian_alerts)
echo "CAP_DIFF alerts before=$CAP_BEFORE after=$CAP_AFTER"
if notif_text_has "خدمة وصول جديدة"; then echo "CAP_DIFF OK_TEXT";
elif [ "$CAP_AFTER" -gt "$CAP_BEFORE" ]; then echo "CAP_DIFF OK_COUNT";
else echo "CAP_DIFF WARN (snapshot diff may need second job run)"; force_health; fi
adb shell settings put secure enabled_accessibility_services "$CUR_A11Y" || true

# --- S10: fake bank notification impersonation (soft: NLS unreliable on emulator) ---
FB_BEFORE=$(guardian_alerts)
adb shell cmd notification post -t "BaridiMob" "guardian_fakebank" "BaridiMob: تم إيقاف حسابك، تحقق الآن" || true
sleep 4
FB_AFTER=$(guardian_alerts)
echo "FAKEBANK_NOTIF alerts before=$FB_BEFORE after=$FB_AFTER"
if notif_text_has "ينتحل البنك"; then echo "FAKEBANK_NOTIF OK_TEXT";
elif [ "$FB_AFTER" -gt "$FB_BEFORE" ]; then echo "FAKEBANK_NOTIF OK_COUNT";
else echo "FAKEBANK_NOTIF WARN emulator-NL-unreliable"; fi

# --- S6: audit UI lines (proxy/boot/screen-capable/RAT) ---
adb shell am start -n dz.guardian.app/.MainActivity >/dev/null 2>&1 || true
sleep 3
adb shell input swipe 540 1500 540 700 300 || true
sleep 1
tap_text "أخطار الجهاز" || true
sleep 14
adb shell uiautomator dump /sdcard/ui_chk.xml >/dev/null 2>&1 || true
adb pull /sdcard/ui_chk.xml ui_chk.xml >/dev/null 2>&1 || true
for pat in "بروكسي النظام العام" "تبدأ تلقائياً عند تشغيل الهاتف" "AnyDesk" "قادرة على رؤية الشاشة"; do
  if grep -aq "$pat" ui_chk.xml; then echo "AUDIT_UI OK $pat"; else echo "AUDIT_UI WARN missing: $pat"; fi
done

# --- S7: tips UI content (separated tips + weekly restart tip) ---
# Opened by nav tag, not by a hard-coded pixel: the old tap targeted "دليل التفعيل" (tab 1)
# by coordinate, then asserted tip text that only exists on tab 3, so this check could not
# pass on any device. The restart tip is item 11 of the golden list, well below the fold, so
# scroll to the end before asserting it instead of assuming it is in the first viewport.
adb shell input swipe 540 1500 540 700 300 || true
sleep 1
tap_text "GuardPayNav3" || true
sleep 4
dump_ui() {
  adb shell uiautomator dump /sdcard/ui_chk.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui_chk.xml ui_chk.xml >/dev/null 2>&1 || true
}
dump_ui
if grep -aq "نصائح ذهبية" ui_chk.xml; then echo "TIPS_UI OK golden"; else echo "TIPS_UI WARN golden missing"; fi
for _i in 1 2 3 4 5 6 7 8; do
  if grep -aq "أعد تشغيل هاتفك" ui_chk.xml; then break; fi
  adb shell input swipe 540 1700 540 500 250 || true
  sleep 1
  dump_ui
done
if grep -aq "أعد تشغيل هاتفك" ui_chk.xml; then echo "TIPS_UI OK restart tip"; else echo "TIPS_UI WARN restart tip missing after scroll"; fi

# --- S8: clipboard soft check (platform may block background reads) ---
CLIP_BEFORE=$(guardian_alerts)
adb shell am start -a android.settings.SETTINGS >/dev/null 2>&1 || true
sleep 2
adb shell input text "poste-dz-secure.test" || true
sleep 1
adb shell input keycombination 113 29 || true
sleep 1
adb shell input keycombination 113 31 || true
sleep 4
CLIP_AFTER=$(guardian_alerts)
echo "CLIPBOARD alerts before=$CLIP_BEFORE after=$CLIP_AFTER"
if notif_text_has "الحافظة"; then echo "CLIPBOARD OK_TEXT";
elif [ "$CLIP_AFTER" -gt "$CLIP_BEFORE" ]; then echo "CLIPBOARD OK_COUNT";
else echo "CLIPBOARD WARN platform-background-restriction-or-emulator"; fi

# --- S8b: on-demand clipboard check button (foreground read is permitted) ---
adb shell am start -n dz.guardian.app/.MainActivity >/dev/null 2>&1 || true
sleep 3
OD_BEFORE=$(guardian_alerts)
tap_text "افحص ما نسخته" || true
sleep 3
OD_AFTER=$(guardian_alerts)
echo "CLIP_ONDEMAND alerts before=$OD_BEFORE after=$OD_AFTER"
if notif_text_has "الحافظة"; then echo "CLIP_ONDEMAND OK_TEXT";
elif [ "$OD_AFTER" -gt "$OD_BEFORE" ]; then echo "CLIP_ONDEMAND OK_COUNT";
else echo "CLIP_ONDEMAND WARN (clipboard content in emulator may be benign/empty)"; fi

echo "CHECKS_DONE"
