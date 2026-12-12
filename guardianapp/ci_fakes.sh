#!/usr/bin/env bash
# Guardian CI simulations round 2: fake-bank clone, streaming/RAT fakes,
# install-watch alerts, and notification link scenarios.
# Run from repo root inside the emulator (called by ci_sim.sh). Fatal on missing alerts.

BT=$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -n 1)
AJAR=$(ls -d "$ANDROID_HOME"/platforms/android-* 2>/dev/null | sort -V | tail -n 1)/android.jar
KS="$PWD/.ci-debug.keystore"
echo "BT=$BT AJAR=$AJAR"

if [ ! -s "$KS" ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KS" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=CI Debug,O=CI,C=US"
fi

build_fake() {
  local pkg="$1" label="$2" perm="$3"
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
  cat > "$d/res/values/strings.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<resources><string name="app_name">$label</string></resources>
EOF
  local permxml=""
  if [ -n "$perm" ]; then permxml="<uses-permission android:name=\"$perm\"/>"; fi
  cat > "$d/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$pkg">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
    $permxml
    <application android:label="@string/app_name" android:theme="@android:style/Theme.Material.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
EOF
  "$JAVA_HOME/bin/javac" -cp "$AJAR" -d "$d/classes" "$d/src/$path/MainActivity.java" || return 1
  "$BT/d8" --output "$d/dex" $(find "$d/classes" -name '*.class') >/dev/null || return 1
  "$BT/aapt2" compile --dir "$d/res" -o "$d/res.zip" || return 1
  "$BT/aapt2" link -I "$AJAR" --manifest "$d/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 --auto-add-overlay -o "$d/unsigned.apk" "$d/res.zip" || return 1
  (cd "$d/dex" && zip -q "$d/unsigned.apk" classes.dex) || return 1
  "$BT/zipalign" -f 4 "$d/unsigned.apk" "$d/aligned.apk" || return 1
  "$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --out "$d/fake.apk" "$d/aligned.apk" || return 1
  echo "$d/fake.apk"
}

guardian_alerts() {
  local c
  c=$(adb shell dumpsys notification --noredact 2>/dev/null | grep -c 'NotificationRecord.*dz\.guardian\.app' || true)
  echo "${c:-0}"
}

install_and_assert() {
  local apk="$1" marker="$2"
  local before after
  before=$(guardian_alerts)
  adb install -g "$apk" || { echo "$marker INSTALL_FAIL"; exit 1; }
  sleep 6
  after=$(guardian_alerts)
  echo "$marker alerts before=$before after=$after"
  if [ "$after" -gt "$before" ]; then echo "$marker OK"; return 0; fi
  echo "$marker broadcast missed; forcing health job (periodic checks)"
  adb shell cmd jobscheduler run -f dz.guardian.app 77 || true
  sleep 10
  after=$(guardian_alerts)
  echo "$marker after-job alerts after=$after"
  if [ "$after" -gt "$before" ]; then echo "$marker OK_VIA_HEALTHJOB"; return 0; fi
  echo "$marker MISSING_ALERT"
  adb logcat -d 2>/dev/null | grep -i "GuardianInstall" | tail -10 || true
  exit 1
}

post_and_assert() {
  local marker="$1" text="$2" expect="$3"
  local before after
  adb shell pm clear dz.guardian.app >/dev/null 2>&1 || true
  adb shell pm grant dz.guardian.app android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
  adb shell settings put secure enabled_notification_listeners dz.guardian.app/dz.guardian.app.NotifGuardService || true
  adb shell monkey -p dz.guardian.app -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
  adb logcat -c >/dev/null 2>&1 || true
  local tries=0
  while [ $tries -lt 12 ]; do
    adb shell cmd notification post -t probe "guardian_probe_$marker" "https://example.com/probe" >/dev/null 2>&1 || true
    sleep 3
    if adb logcat -d 2>/dev/null | grep -q "GuardianNls"; then break; fi
    tries=$((tries+1))
  done
  echo "$marker nls-wait tries=$tries"
  before=$(guardian_alerts)
  adb shell cmd notification post -t "$marker" "guardian_$marker" "$text" || true
  sleep 4
  after=$(guardian_alerts)
  echo "$marker alerts before=$before after=$after expect=$expect"
  if [ "$expect" = "alert" ] && [ "$after" -gt "$before" ]; then echo "$marker OK";
  elif [ "$expect" = "none" ] && [ "$after" -eq "$before" ]; then echo "$marker OK";
  else echo "$marker SCENARIO_FAIL"; adb logcat -d 2>/dev/null | grep "GuardianNls" | tail -10; exit 1; fi
}

adb shell pm grant dz.guardian.app android.permission.POST_NOTIFICATIONS || true
adb shell pm grant dz.guardian.app android.permission.READ_PHONE_STATE || true

APK1=$(build_fake "ru.bpc.mobilebank.bpc" "BaridiMob" "")
echo "bankclone apk=$APK1"
install_and_assert "$APK1" "CLONE_BANK"

APK2=$(build_fake "com.example.nexotv" "Nexo TV" "android.permission.READ_SMS")
echo "streaming apk=$APK2"
install_and_assert "$APK2" "STREAM_FAKE"

APK3=$(build_fake "com.anydesk.anydesk" "AnyDesk" "")
echo "rat apk=$APK3"
install_and_assert "$APK3" "RAT_FAKE"

post_and_assert "SC_BENIGN" "اجتماع غداً https://example.com/cat" none
post_and_assert "SC_TYPOSQUAT" "https://p0ste-secure.test/x" alert
post_and_assert "SC_IPHOST" "https://192.168.1.1/login" alert
post_and_assert "SC_COMBINED" "envoyez le code OTP https://poste-dz-secure.test/x" alert

echo "FAKES_DONE"
