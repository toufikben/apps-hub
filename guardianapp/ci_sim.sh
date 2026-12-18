#!/usr/bin/env bash
# Guardian emulator simulation (run from repo root). Lines are kept in a file
# because the emulator-runner executes each `script:` line separately.
# NOTE: this script runs with `set -e` OFF by design (a failed tap must not kill the run),
# so every assertion below exits non-zero explicitly instead of relying on errexit.
adb wait-for-device
# Pin the locale: every label this script taps is Arabic or French, and the app falls back
# to the device language. A leftover EN locale (or the emulator's default) would make all
# Arabic text lookups miss. Set before install so the first launch already renders AR.
adb shell settings put system system_locales ar-DZ || true
adb shell setprop persist.sys.locale ar-DZ || true
sleep 10
adb shell input keyevent 82 || true
adb shell settings put global window_animation_scale 0 || true
adb install -g guardianapp-gradle/app/build/outputs/apk/release/app-release.apk
adb shell settings put secure enabled_accessibility_services dz.guardian.app/dz.guardian.app.GuardianA11yFull:dz.guardian.app/dz.guardian.app.GuardianA11yEvents
adb shell settings put secure enabled_notification_listeners dz.guardian.app/dz.guardian.app.NotifGuardService
adb shell settings put secure accessibility_enabled 1
adb shell monkey -p dz.guardian.app -c android.intent.category.LAUNCHER 1 || true

# Extract "<x1> <y1> <x2> <y2>" of the first node whose text matches $1.
bounds_of_label() {
  local f="$1" pat="$2"
  grep -aoE "text=\"($pat)\"[^>]*bounds=\"\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]\"" "$f" \
    | head -1 \
    | grep -ao 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' \
    | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1 \2 \3 \4/'
}

# True when a system "isn't responding" dialog is present. The dump carries the apostrophe
# literally, so the old HTML-escaped `isn&#39;t` pattern never matched and a covered screen
# was judged as the page (API 35 PAGE_FAIL PERMS showed only the dialog's own labels).
anr_present() {
  grep -aqE "isn.t responding|isn&#39;t responding|ne r(é|e)pond pas" "$1" 2>/dev/null \
    || grep -aq "لا يستجيب" "$1" 2>/dev/null
}

dismiss_anr() {
  local f="$1"
  local B="" lbl
  # The dialog's buttons depend on the emulator's language and on whether it is a launcher
  # ANR or an app ANR: "Wait" / "Close app" / "Fermer l'application" / "Attendre". Only "Wait"
  # was matched, so an English "Close app" variant left the dialog in place and the page gate
  # judged the dialog instead of the page.
  #
  # Waiting is the safe choice for OUR dialog (it keeps the app alive) but useless for the
  # launcher's: "Pixel Launcher isn't responding" stayed on screen through three Wait taps and
  # covered the app behind it for the whole gate (run 50284044096, both API levels). Closing a
  # launcher is harmless - the system restarts it - so pick the label by the dialog's owner.
  local prefs="Wait|Attendre"
  if grep -aqE 'nexuslauncher|launcher3|com\.android\.launcher|Pixel Launcher' "$f" 2>/dev/null; then
    prefs="Close app|Fermer l.application|Fermer l’application|OK|Wait|Attendre"
  fi
  local IFS_SAVE="$IFS"
  IFS='|'
  for lbl in $prefs; do
    B=$(bounds_of_label "$f" "$lbl")
    [ -n "$B" ] && break
  done
  IFS="$IFS_SAVE"
  if [ -n "$B" ]; then
    set -- $B
    X=$((($1+$3)/2)); Y=$((($2+$4)/2))
    echo "Dismissing ANR dialog tap $X $Y"
    adb shell input tap $X $Y || true
  fi
}

for i in 1 2 3 4 5; do
  sleep 3
  adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml ui.xml || true
  if grep -aq "Accessibility" ui.xml; then echo "DASHBOARD_OK"; break; fi
  dismiss_anr ui.xml
  adb shell monkey -p dz.guardian.app -c android.intent.category.LAUNCHER 1 || true
done
grep -a "Accessibility" ui.xml && echo "DASHBOARD_OK_FINAL" || echo "DASHBOARD_TEXT_DIFFERS"

adb shell am start -n dz.guardian.app/.MainActivity >/dev/null 2>&1 || true
UI_OK=0
for i in 1 2 3 4 5; do
  sleep 2
  adb shell uiautomator dump /sdcard/ui2.xml && adb pull /sdcard/ui2.xml ui2.xml || true
  # The simulation/victim screen was removed from the release build (round-1 audit):
  # a synthetic "victim" activity and overlay service must never ship, so this gate now
  # asserts the home dashboard renders its real cards instead.
  if grep -aq "حالة حمايتك الآن" ui2.xml && ! grep -aq "للتجربة فقط" ui2.xml; then echo "NO_SIM_CARD_OK"; UI_OK=1; break; fi
  dismiss_anr ui2.xml
  adb shell monkey -p dz.guardian.app -c android.intent.category.LAUNCHER 1 || true
done
test "$UI_OK" = "1"

# The accept label of the dedicated disclosure screen, in every language the app can
# render it in. Matched as a pattern so one definition serves every caller.
DISCLOSURE_ACCEPT='text="(I agree and continue|J&#39;accepte et je continue|أوافق وأكمل)"'
DISCLOSURE_OTHER='(I agree and continue|J&#39;accepte|أوافق)'

ui_dump() {
  adb shell uiautomator dump "/sdcard/$1" >/dev/null 2>&1 || true
  adb pull "/sdcard/$1" "$1" >/dev/null 2>&1 || true
}

# Center point of the first node matching a regex fragment, or non-zero if absent.
# The fragment is used as a grep PATTERN, so an alternation must come in grouped by the
# caller: `text="(a|b)"`, not `text="a|b"` — ungrouped, the second branch is OR'd against
# the whole line pattern and the first branch has no closing quote, so nothing ever matched.
bounds_of() {
  local b
  b=$(grep -aoE "<node[^>]*($2)[^>]*>" "$1" | sed -n "${3:-1}p" \
      | grep -ao 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1 \
      | sed -E 's/.*\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\].*/\1 \2 \3 \4/')
  [ -z "$b" ] && return 1
  set -- $b
  echo "$((($1+$3)/2)) $((($2+$4)/2))"
}

# Tap the first node matching a fragment, scrolling down between attempts. A scroll is
# needed because these entry points sit below the fold on the dashboard.
tap_when() {
  local pat="$1" tries="${2:-1}" occ="${3:-1}" i xy gates anrs
  i=0; gates=0; anrs=0
  # Clearing a gate must NOT spend a retry. On a fresh install the disclosure and the
  # onboarding carousel both open after launch and both swallow taps; they used to consume
  # two of the three attempts, so the tap itself never happened (run 50285628062: consent
  # accepted, carousel still standing, TAP_MISS GuardPayNav1, page FAIL). Counters are
  # separate and bounded so a gate that keeps reappearing cannot spin forever.
  while [ "$i" -lt "$tries" ]; do
    ui_dump nav.xml
    # A launcher/system ANR dialog covers the app and makes every tap miss. Clear it
    # FIRST, before deciding the target is absent — dismissing it after the loop (the
    # earlier order) meant all attempts were spent on a covered screen.
    if anr_present nav.xml; then
      echo "ANR_COVERED tap"
      dismiss_anr nav.xml
      sleep 3
      anrs=$((anrs+1))
      [ "$anrs" -ge 6 ] && i=$((i+1))
      continue
    fi
    # The consent gate opens before anything else and swallows every tap, including the
    # bottom-nav tag this function is looking for. Accepting it here means the gate is
    # cleared whenever it actually appears, not only in the one attempt consent() makes
    # three seconds after launch. The carousel that follows it is handled by the same
    # helper, so the two gates cost nothing.
    if clear_gates nav.xml; then
      gates=$((gates+1))
      [ "$gates" -ge 8 ] && i=$((i+1))
      sleep 2
      continue
    fi
    if xy=$(bounds_of nav.xml "$pat" "$occ"); then
      echo "TAP_$pat $xy"
      set -- $xy
      adb shell input tap "$1" "$2" || true
      sleep 2
      return 0
    fi
    adb shell input swipe 540 1750 540 650 250 || true
    sleep 1
    i=$((i+1))
  done
  echo "TAP_MISS $pat"
  return 1
}

# Accept the real disclosure (and skip onboarding) the way the reviewer will, so the pages
# behind it are reachable. Matches the accept label only: the earlier version also matched
# the word "Accessibility", which is printed on the dashboard, so it kept tapping whatever
# button was first on an ordinary page.
consent() {
  local i xy
  for i in 1 2 3 4; do
    ui_dump disc.xml
    if xy=$(bounds_of disc.xml "$DISCLOSURE_ACCEPT"); then
      echo "CONSENT_TAP $xy"
      set -- $xy
      adb shell input tap "$1" "$2" || true
      sleep 2
      continue
    fi
    if xy=$(bounds_of disc.xml 'text="(تخطي الشرح|Passer|Skip)"'); then
      echo "ONBOARD_SKIP $xy"
      set -- $xy
      adb shell input tap "$1" "$2" || true
      sleep 2
      continue
    fi
    return 0
  done
}

# True when the dump is the consent screen rather than the app behind it. The disclosure is
# drawn on top of the dashboard and swallows every tap, so a gate that never clears it grades
# the disclosure screen and reports PAGE_FAIL for a page it never opened (API 34 run 50280298095:
# CONSENT_TAP never printed, the nav tap read only the disclosure labels).
on_disclosure() {
  grep -aqE "$DISCLOSURE_OTHER" "$1" 2>/dev/null
}

# True when the dump is the onboarding carousel, which opens right after the disclosure is
# accepted. It covers the dashboard the same way the disclosure did: run 50284044096 accepted
# the consent, then tapped nothing because the carousel's "تخطي الشرح" sat over the nav bar.
on_onboarding() {
  grep -aqE 'text="(تخطي الشرح|Passer|Skip)"' "$1" 2>/dev/null
}

# Tap the disclosure's accept button from an already-dumped screen. Kept separate from
# consent() because the gate can appear later than the initial consent attempt - after a
# force-stop, or when the accessibility disclosure is requested a second time.
accept_disclosure() {
  local xy
  if xy=$(bounds_of "$1" "$DISCLOSURE_ACCEPT"); then
    echo "CONSENT_TAP $xy (late)"
    set -- $xy
    adb shell input tap "$1" "$2" || true
    sleep 2
    return 0
  fi
  return 1
}

# One place that answers "is a gate covering the app, and if so, clear it". Both the disclosure
# and the onboarding carousel swallow taps, and they appear in that order right after launch;
# every caller that only knew about the disclosure stalled on the carousel.
clear_gates() {
  local f="$1"
  if on_disclosure "$f"; then
    accept_disclosure "$f" || return 1
    return 0
  fi
  if on_onboarding "$f"; then
    local xy
    xy=$(bounds_of "$f" 'text="(تخطي الشرح|Passer|Skip)"') || return 1
    echo "ONBOARD_SKIP $xy (late)"
    set -- $xy
    adb shell input tap "$1" "$2" || true
    sleep 2
    return 0
  fi
  return 1
}

# A page gate opens the page the way a user does — the secondary activities are all
# android:exported="false", so `am start -n dz.guardian.app/.FeaturesActivity` never opened
# anything: rounds 1-5 were grading whatever screen happened to be showing and still
# printing PAGE_OK because the marker was a string every screen contains. Steps are tapped
# from the dashboard: nav<N> is a bottom-nav tab, text<label> is a button scrolled into view.
ui_page() {
  local marker="$1" steps="$2" pat="$3"
  local step
  adb shell am force-stop dz.guardian.app >/dev/null 2>&1 || true
  adb shell am start -n dz.guardian.app/.MainActivity -f 0x10008000 >/dev/null 2>&1 || true
  sleep 4
  consent
  IFS=';' read -r -a _list <<< "$steps"
  for step in "${_list[@]}"; do
    case "$step" in
      # Nav taps get retries too: with a single attempt, a launcher ANR dialog that appears
      # between the force-stop and the tap covered the nav bar and the gate failed before it
      # ever looked again (API 34 died exactly there while API 35 passed).
      nav*) tap_when "content-desc=\"GuardPayNav${step#nav}\"" 3 || true ;;
      # The label is matched as a PREFIX, not an exact value: real button text carries a
      # parenthetical suffix ("دليل التفعيل خطوة بخطوة (مناسب لكبار السن)"), and requiring the
      # closing quote immediately after the label made that button unfindable.
      text:*) tap_when "text=\"(${step#text:})[^\"]*\"" 8 || true ;;
      text2:*) tap_when "text=\"(${step#text2:})[^\"]*\"" 8 2 || true ;;
    esac
  done
  sleep 2
  # The launcher's own "isn't responding" dialog is a SYSTEM window that covers the app and
  # hijacks the dump: API 34 failed PAGE_FAIL PERMS while the dashboard was on screen behind
  # it. Dismiss it and re-dump once before judging the page. Loop, because more than one
  # such dialog can queue up (launcher and the app itself).
  ui_dump ui_"$marker".xml
  local _k
  for _k in 1 2 3; do
    anr_present ui_"$marker".xml || break
    echo "ANR_COVERED $marker"
    dismiss_anr ui_"$marker".xml
    sleep 3
    ui_dump ui_"$marker".xml
  done
  # The permissions page asks for the notification-listener capability as soon as it opens,
  # which raises the dedicated disclosure ON TOP of the page being graded. Accept it and
  # re-dump before judging: otherwise the gate reads the disclosure's own labels and reports
  # the page as dead.
  for _k in 1 2 3; do
    clear_gates ui_"$marker".xml || break
    ui_dump ui_"$marker".xml
  done
  if anr_present ui_"$marker".xml; then
    echo "PAGE_ANR $marker (a system dialog stayed on screen; the page behind it was never judged)"
    echo "PAGE_TEXT $marker: $(grep -ao 'text="[^"]\{3,40\}"' ui_"$marker".xml 2>/dev/null | head -6 | tr '\n' ' ')"
    # Not an app defect, so retry once from a clean launch before failing the job.
    adb shell am force-stop dz.guardian.app >/dev/null 2>&1 || true
    adb shell am start -n dz.guardian.app/.MainActivity -f 0x10008000 >/dev/null 2>&1 || true
    sleep 5
    ui_dump ui_"$marker".xml
    if grep -aq "$pat" ui_"$marker".xml; then
      echo "PAGE_OK_RETRY $marker"
      adb shell input keyevent 4 || true
      return 0
    fi
    echo "PAGE_FAIL $marker (still not on screen after dismissing the dialog and relaunching)"
    echo "PAGE_TEXT $marker: $(grep -ao 'text="[^"]\{3,40\}"' ui_"$marker".xml 2>/dev/null | head -6 | tr '\n' ' ')"
    exit 1
  fi
  if adb logcat -d 2>/dev/null | grep -q "FATAL EXCEPTION"; then
    echo "PAGE_CRASH $marker"; adb logcat -d 2>/dev/null | grep -A8 "FATAL EXCEPTION" | head -24; exit 1
  fi
  # Top-of-screen evidence so a failure is diagnosable from the log alone.
  echo "PAGE_TEXT $marker: $(grep -ao 'text="[^"]\{3,40\}"' ui_"$marker".xml 2>/dev/null | head -4 | tr '\n' ' ')"
  # A page gate must be able to FAIL the job. `PAGE_WARN` only warned, which is how dead
  # pages survived four rounds. Strong, locale-independent markers + a hard exit.
  if grep -aEq "$pat" ui_"$marker".xml; then
    echo "PAGE_OK $marker"
  else
    echo "PAGE_FAIL $marker (marker: $pat)"
    exit 1
  fi
  adb shell input keyevent 4 || true
  sleep 1
}
ui_page PERMS   "nav1"                                            "GuardPayPermsPage"
# Tips marker is the page's first section heading, not "نصائح ذهبية" (that section is
# further down and off-screen, so it never appears in the dump until you scroll).
ui_page TIPS    "nav3"                                "كيف يسرقون|Comment volent"
# Each entry point is tapped from the page it actually lives on: the features and
# subscription cards sit on the SETTINGS tab (nav2), not the dashboard, so leaving out the
# nav step always missed them. Alternations are grouped by ui_page so the quote closes.
ui_page FEATURES "nav2;text:عرض كل الميزات|Voir toutes les fonctionnalit"  "GuardPayFeatures"
ui_page WIZARD  "nav1;text:دليل التفعيل|Guide pas à pas"           "GuardPayWizard"
# The subscription card's title and its button carry the SAME label, so the header is the
# first match and the tappable button is the second (text2).
ui_page PAYWALL "nav2;text2:الاشتراك والتجربة المجانية|Abonnement et essai" "GuardPayPaywall"

adb shell cmd notification post -t "Test" guardian_sim "envoyez le code OTP maintenant https://poste-dz-secure.test/x" || true
sleep 3
adb shell dumpsys notification | grep -i "dz.guardian.app" && echo "NLS_PATH_SEEN" || echo "NLS_ALERT_MAYBE_MISSING"
adb shell cmd notification post -t "Test2" guardian_sim2 "https://baridimob-update.test/login" || true
sleep 3
adb shell dumpsys notification | grep -i "dz.guardian" | tail -5
bash guardianapp/ci_fakes.sh || exit 1
bash guardianapp/ci_checks.sh || exit 1
bash guardianapp/ci_shots.sh || true
bash guardianapp/ci_guide_shots.sh || true
echo "SMOKE_DONE"
