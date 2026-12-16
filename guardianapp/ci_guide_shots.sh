#!/usr/bin/env bash
# Clean guide captures in the emulator (non-fatal: || true by caller).
# Per danger: a BEFORE shot (danger on screen) and an AFTER shot (Guardian alert in shade).
# Also records one continuous guide.mp4 tour for later video editing.
mkdir -p screenshots

tap_text() {
  local pat="$1"
  adb shell uiautomator dump /sdcard/ui_guide.xml >/dev/null 2>&1 || return 1
  adb pull /sdcard/ui_guide.xml ui_guide.xml >/dev/null 2>&1 || return 1
  local B
  B=$(grep -ao "text=\"[^\"]*$pat[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" ui_guide.xml | head -1 | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
  if [ -n "$B" ]; then
    set -- $B
    adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)) || true
    return 0
  fi
  return 1
}

tap_frac() {
  local fx="$1" fy="$2"
  local size w h
  size=$(adb shell wm size | tail -1)
  w=$(echo "$size" | sed -E 's/.*: ([0-9]+)x[0-9]+/\1/')
  h=$(echo "$size" | sed -E 's/.*x([0-9]+)/\1/')
  adb shell input tap $((w * fx / 100)) $((h * fy / 100)) || true
}

shot() {
  local name="$1"
  sleep 2
  adb shell screencap -p "/sdcard/$name.png" || true
  adb pull "/sdcard/$name.png" "screenshots/$name.png" || true
  ls -lh "screenshots/$name.png" || true
}

shot_shade() {
  local name="$1"
  adb shell cmd statusbar expand-notifications || true
  sleep 2
  shot "$name"
  adb shell cmd statusbar collapse || true
  sleep 1
}

dismiss_all() {
  adb shell cmd notification dismiss-all 2>&1 | head -2 || true
  adb shell cmd notification cancel-all 2>&1 | head -2 || true
  sleep 1
  adb shell cmd statusbar expand-notifications || true
  sleep 2
  tap_text "Clear all" || true
  sleep 1
  adb shell cmd statusbar collapse || true
  sleep 1
}

open_settings_search_typed() {
  adb shell am start -a android.settings.SETTINGS || true
  sleep 3
  tap_text "Search settings" || tap_frac 50 11 || true
  sleep 2
  adb shell input keycombination 113 29 || true
  sleep 1
  adb shell input keyevent 67 || true
  sleep 1
  adb shell input text "$1" || true
  sleep 3
  adb shell uiautomator dump /sdcard/ui_guide.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui_guide.xml ui_guide.xml >/dev/null 2>&1 || true
  if [ -n "$2" ] && ! grep -aq "$2" ui_guide.xml; then
    echo "TYPED_INCOMPLETE_RETRY"
    adb shell input keycombination 113 29 || true
    sleep 1
    adb shell input keyevent 67 || true
    sleep 1
    adb shell input text "$1" || true
    sleep 3
    adb shell uiautomator dump /sdcard/ui_guide.xml >/dev/null 2>&1 || true
    adb pull /sdcard/ui_guide.xml ui_guide.xml >/dev/null 2>&1 || true
  fi
  grep -aq "${2:-poste-dz-secure}" ui_guide.xml && echo "DANGER_TYPED_OK" || echo "DANGER_TYPED_CHECK"
}

adb shell pm grant dz.guardian.app android.permission.POST_NOTIFICATIONS || true
# Fresh app data so cooldowns/baselines from ci_checks do not pollute guide captures.
adb shell pm clear dz.guardian.app || true
adb shell settings put secure enabled_accessibility_services dz.guardian.app/dz.guardian.app.GuardianA11yFull:dz.guardian.app/dz.guardian.app.GuardianA11yEvents || true
adb shell settings put secure enabled_notification_listeners dz.guardian.app/dz.guardian.app.NotifGuardService || true
# Force accessibility rebind after pm clear (service binding is racy in emulators).
adb shell settings put secure accessibility_enabled 0 || true
sleep 2
adb shell settings put secure accessibility_enabled 1 || true
sleep 4
for i in 1 2 3 4 5 6; do
  if adb shell dumpsys accessibility 2>/dev/null | grep -aA3 "Bound services:" | grep -aqE "GuardianA11yFull|كشف النوافذ"; then
    echo "A11Y_BOUND_OK try$i"
    break
  fi
  echo "A11Y_BOUND_RETRY $i"
  adb shell settings put secure accessibility_enabled 0 || true
  sleep 2
  adb shell settings put secure accessibility_enabled 1 || true
  sleep 5
done
adb shell dumpsys accessibility 2>/dev/null | grep -aA3 "Bound services:" | head -6 || true
dismiss_all
adb shell am start -n dz.guardian.app/.MainActivity || true
sleep 3
# --- Prominent-disclosure demo video (fresh install: cold-start gate -> decline ->
# re-gate at permissions -> accept -> system grant). Recorded for the Play declaration.
adb shell screenrecord --time-limit 170 /sdcard/disclosure_new.mp4 >/dev/null 2>&1 &
sleep 2
shot "guide_15_disclosure_coldstart"
adb shell input swipe 540 1500 540 900 1400 || true
sleep 3
adb shell input swipe 540 1500 540 900 1400 || true
sleep 3
tap_text "I do not agree" || tap_text "لا أوافق" || true
sleep 3
shot "guide_16_disclosure_declined"
tap_frac 37 96 || true
sleep 2
tap_text "افتح الإعدادات" || true
sleep 3
shot "guide_17_disclosure_again"
adb shell input swipe 540 1500 540 900 1400 || true
sleep 2
tap_text "I agree and continue" || tap_text "أوافق وأكمل" || true
sleep 3
shot "guide_18_disclosure_accepted"
tap_text "الحارس" || true
sleep 3
shot "guide_19_a11y_system"
adb shell input keyevent 4 || true
sleep 1
adb shell input keyevent 4 || true
sleep 2
adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
sleep 3
adb pull /sdcard/disclosure_new.mp4 screenshots/disclosure_new.mp4 >/dev/null 2>&1 || true
ls -lh screenshots/disclosure_new.mp4 || true
# Skip onboarding if present.
tap_text "تخطي الشرح" || true
sleep 2
for i in 1 2 3 4; do tap_text "التالي" || break; sleep 2; done
shot "guide_00_home"

# Continuous guide video for later editing.
adb shell screenrecord --time-limit 170 /sdcard/guide.mp4 >/dev/null 2>&1 &
sleep 2

# --- Audit BEFORE (baseline seed + bank signatures) ---
tap_text "افحص توقيع" || true
sleep 10
shot "guide_01_audit_before"

# --- Features page via Settings ---
tap_frac 87 96 || true
sleep 2
adb shell input swipe 540 1700 540 800 700 || true
sleep 2
tap_text "عرض كل الميزات" || true
sleep 3
shot "guide_02_features_top"
adb shell input swipe 540 1700 540 700 800 || true
sleep 1
shot "guide_03_features_mid"
adb shell input swipe 540 1700 540 700 800 || true
sleep 1
shot "guide_04_features_mid2"
adb shell input keyevent 4 || true
sleep 2

# --- Danger 1: fake link typed in a search field (screen-scan text path) ---
dismiss_all
open_settings_search_typed "https://poste-dz-secure.test/x" "secure.test"
shot "guide_05_link_danger"
shot "guide_05b_link_alertmoment"
sleep 6
shot_shade "guide_06_link_alert"

# --- Clipboard: select-all + Copy from the same field, then QS tile + focus check ---
dismiss_all
adb shell input keycombination 113 29 || true
sleep 1
adb shell uiautomator dump /sdcard/ui_guide.xml >/dev/null 2>&1 || true
adb pull /sdcard/ui_guide.xml ui_guide.xml >/dev/null 2>&1 || true
grep -aq "Copy" ui_guide.xml && echo "CLIP_TOOLBAR_SEEN" || echo "CLIP_TOOLBAR_MISSING"
tap_text "Copy" || tap_frac 50 7 || true
sleep 1
adb shell input keyevent 279 || true
adb shell input keycombination 113 31 || true
echo "CLIP_KEYEVENT_COPY_SENT"
sleep 2
adb logcat -c || true
adb shell cmd statusbar add-tile dz.guardian.app/.ClipboardTileService || true
sleep 1
adb shell cmd statusbar expand-settings || true
sleep 2
tap_text "فحص الحافظة" || true
sleep 2
shot "guide_07_tile_toast"
adb shell cmd statusbar collapse || true
sleep 1
adb shell am start -n dz.guardian.app/.MainActivity || true
sleep 4
shot_shade "guide_08_clipboard_alert"
adb logcat -d 2>/dev/null | grep -a "GuardianClip" | tail -5 || true

# --- Danger 2: NFC-relay instruction typed (fresh field text) ---
dismiss_all
open_settings_search_typed "hold%syour%scard%snear%syour%sphone" "near"
shot "guide_09_nfc_danger"
shot "guide_09b_nfc_alertmoment"
sleep 6
shot_shade "guide_10_nfc_alert"

# --- Danger 3: wireless debugging ON + ADB 5555 listener, then audit AFTER ---
adb shell settings put global adb_wifi_enabled 1 || true
adb shell settings get global adb_wifi_enabled || true
adb shell "nohup nc -l -p 5555 >/dev/null 2>&1 &" || true
sleep 2
dismiss_all
adb shell am start -n dz.guardian.app/.MainActivity || true
sleep 3
tap_text "افحص توقيع" || true
sleep 12
shot "guide_11_audit_after"
adb shell input swipe 540 1700 540 700 800 || true
sleep 1
shot "guide_12_audit_after2"
shot_shade "guide_13_port_alert"
# Restore: wireless debugging OFF, listener dead.
adb shell settings put global adb_wifi_enabled 0 || true
adb shell "pkill nc" || true
sleep 1
adb shell settings get global adb_wifi_enabled || true

# --- Paywall prices ---
tap_frac 87 96 || true
sleep 2
tap_text "الاشتراك والتجربة المجانية" || tap_text "الاشتراك" || true
sleep 4
shot "guide_14_paywall"

# Compose event -> solution -> result triptychs from the fresh screenshots (GitHub-built visuals).
python3 -m pip install -q --break-system-packages pillow arabic-reshaper python-bidi || true
sudo apt-get update -qq && sudo apt-get install -y -qq fonts-noto-core >/dev/null 2>&1 || true
python3 guardianapp/ci_compose_guide.py || true
ls -lh screenshots/triptych_*.png || true

# Stop guide video and pull it.
adb shell pkill -INT screenrecord >/dev/null 2>&1 || adb shell killall -INT screenrecord >/dev/null 2>&1 || true
sleep 3
adb pull /sdcard/guide.mp4 screenshots/guide.mp4 >/dev/null 2>&1 || true
ls -lh screenshots/guide.mp4 || true
adb shell input keyevent 3 || true
adb logcat -d 2>/dev/null | grep -a "GuardianScreen" | tail -20 || true
echo "GUIDE_SHOTS_DONE"
ls -lh screenshots/guide_*.png || true
