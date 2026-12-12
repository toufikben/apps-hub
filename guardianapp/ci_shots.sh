#!/usr/bin/env bash
# Capture store-listing screenshots from the emulator (non-fatal: || true by caller).
mkdir -p screenshots

tap_text() {
  local pat="$1"
  adb shell uiautomator dump /sdcard/ui_shot.xml >/dev/null 2>&1 || return 1
  adb pull /sdcard/ui_shot.xml ui_shot.xml >/dev/null 2>&1 || return 1
  local B
  B=$(grep -ao "text=\"$pat\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" ui_shot.xml | head -1 | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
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
sleep 3
# Onboarding: two taps (next, then start) if still present.
tap_text "التالي" || true
sleep 2
tap_text "ابدأ التفعيل" || true
sleep 3
shot "01_home"

# Permissions page (2nd bottom-nav button).
tap_frac 37 96
sleep 3
shot "02_permissions"

# Tips activity.
adb shell am start -n dz.guardian.app/.TipsActivity || true
sleep 3
shot "03_tips"
adb shell input keyevent 4 || true
sleep 2

# Senior wizard first step.
adb shell am start -n dz.guardian.app/.SeniorWizardActivity || true
sleep 3
shot "04_wizard"

# Paywall (prices).
adb shell am start -n dz.guardian.app/.PaywallActivity || true
sleep 5
shot "05_paywall"

# Back to main, run audit, capture results.
adb shell am start -n dz.guardian.app/.MainActivity || true
sleep 3
tap_text "فحص الجهاز" || true
sleep 8
shot "06_audit"

echo "SHOTS_DONE"
ls -lh screenshots/ || true
