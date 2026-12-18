#!/usr/bin/env bash
# Capture store-listing screenshots by navigating the real UI (non-fatal: || true by caller).
mkdir -p screenshots

tap_text() {
  local pat="$1"
  adb shell uiautomator dump /sdcard/ui_shot.xml >/dev/null 2>&1 || return 1
  adb pull /sdcard/ui_shot.xml ui_shot.xml >/dev/null 2>&1 || return 1
  local B
  B=$(grep -ao "text=\"[^\"]*$pat[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" ui_shot.xml | head -1 | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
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

adb shell am start -n dz.guardian.app/.MainActivity || true
# Record the whole UI tour as the Play prominent-disclosure video (accessibility declaration).
adb shell screenrecord --time-limit 170 /sdcard/disclosure.mp4 >/dev/null 2>&1 &
sleep 3
# Skip onboarding if present.
tap_text "تخطي الشرح" || true
sleep 3
shot "01_home"

# Audit results from home.
tap_text "فحص الجهاز" || true
sleep 8
shot "06_audit"

# Permissions page (2nd bottom-nav button).
tap_frac 37 96
sleep 3
shot "02_permissions"
# Slow scroll so the prominent-disclosure text is readable in the recording.
adb shell input swipe 540 1700 540 700 900 || true
sleep 3
adb shell input swipe 540 1700 540 700 900 || true
sleep 3
adb shell input swipe 540 700 540 1700 700 || true
sleep 2

# Senior wizard via its button on the permissions page.
tap_text "دليل التفعيل" || true
sleep 3
shot "04_wizard"
adb shell input keyevent 4 || true
sleep 2

# Tips via the bottom nav (last tab switches to the in-app tips page; the standalone
# TipsActivity was deleted in round 5e because nothing could reach it any more).
tap_frac 62 96
sleep 3
shot "03_tips"
adb shell input keyevent 4 || true
sleep 2

# Paywall via the subscription button on home (scroll up first).
tap_frac 12 96
sleep 2
adb shell input swipe 540 1500 540 700 300 || true
sleep 2
tap_text "الاشتراك" || true
sleep 5
shot "05_paywall"

adb shell pkill -INT screenrecord >/dev/null 2>&1 || adb shell killall -INT screenrecord >/dev/null 2>&1 || true
sleep 3
adb pull /sdcard/disclosure.mp4 screenshots/disclosure.mp4 >/dev/null 2>&1 || true
ls -lh screenshots/disclosure.mp4 || true

echo "SHOTS_DONE"
ls -lh screenshots/ || true
