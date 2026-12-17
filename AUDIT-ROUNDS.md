# GuardPay DZ — rounds of full-code audit

Owner mandate: full audit of logic, features, functions, contradictions — round after round,
fix everything found and re-run the round; only after a round with **zero findings** may
improvements be added. Then exhaustive emulator scenario testing, then one final device test,
then submission on explicit overall approval.

---

## Round 1 — full read of all 18 source files (2026-12-17)

Scope: every file under `guardianapp-gradle/app/src/main/java/dz/guardian/app/`
plus `AndroidManifest.xml` and `build.gradle.kts`.

### Confirmed defects

| # | File:line | Defect | Severity |
|---|-----------|--------|----------|
| R1-1 | `BootReceiver.java:13-14` | Alert body tells the user "أعد تشغيل الهاتف" (restart the phone) *after* the phone has already rebooted. Contradicts itself; the intent was "the phone was restarted, so verify the protections survived". | functional / text contradiction |
| R1-2 | `SeniorWizardActivity.java:212` | `step == STEPS - 1 ? pick("التالي ←",…, "Suivant →") : pick("التالي ←",…, "Suivant →")` — both branches identical, dead conditional, and the final step should read "Finish/عرض الحالة" rather than "Next" because step++ lands on the summary screen. | dead code / UX |
| R1-3 | `AndroidManifest.xml:41-42`, `MainActivity.java:593-597`, `VictimActivity.java`, `OverlayService.java` | Synthetic "victim" test activity and the red `OVERLAY-TEST` overlay service are `exported="true"` and shipped in the release APK, reachable from the home page simulation card. Any third-party app can launch them; a Play reviewer sees a debug artefact. | release hygiene / review risk |
| R1-4 | `FeaturesActivity.java:19-126` | Features page omits the `InstallWatchReceiver` instant package-install alert (a real detection path in `GuardianCore.onPackageInstalled`). The QR line in `TipsActivity` is *advice*, not a detection capability, so it belongs on the tips page only — recorded here, not duplicated as a feature row. | documentation / owner rule |
| R1-5 | `PaywallActivity.java:271-274` vs `476-479` | `scheduleReconnect()` posts `connectBilling` with `handler.postDelayed(...)`; `onDestroy()` only ends the billing connection and never `removeCallbacks(...)`. After finishing the paywall a queued reconnect can fire on a dead activity. | lifecycle / leak |

### Checked and rejected (not defects)

- `SeniorWizardActivity` steps 0 and 1 both open `Settings.ACTION_ACCESSIBILITY_SETTINGS`:
  Android exposes no per-service deep link into the enabled-services list, and the step text
  tells the user which of the two Guardian services to enable. Intended behaviour, not a bug.
- `GuardianCore.maybeAlertBankMismatch` prefix heuristic (`prefix >= 12`): deliberate compromise
  for a truncated stored pin, documented inline, and only ever *suppresses* an alert for the
  official package. No false-positive risk against a clone.
- `GuardianCore.trialFirstSeen` writes the timestamp on first read: intentional, the trial clock
  must start at first launch, not at install.
- `isStreamSuspectApp` label heuristics: unchanged from the reviewed 1.12.19 logic, all cases
  covered by LogicTest.

### Fix plan (this round)

1. `BootReceiver`: reword to "the phone was restarted — verify the protections are still on".
2. `SeniorWizardActivity`: replace the dead ternary with a real last-step label ("عرض الحالة" / "Voir l'état").
3. Remove `VictimActivity` + `OverlayService` and their manifest entries and the home-page
   simulation card + `startVictim`; they exist only to fake a bank for manual testing.
4. `FeaturesActivity`: add the QR-payment row and the instant install-alert row.
5. `PaywallActivity`: `handler.removeCallbacksAndMessages(null)` in `onDestroy`.

Each fix mirrored to `guardianapp/src/`, LogicTest extended, version bumped, CI green.

---

## Round 2 — second full read (2026-12-17)

Scope: all remaining source files after the Round-1 deletions (16 files), plus
`AndroidManifest.xml`, `build.gradle.kts`, and the CI harness (`ci_sim.sh`, `ci_fakes.sh`,
`ci_checks.sh`) because the harness is what "verifies" every later round.

### Confirmed defects

| # | File:line | Defect | Severity |
|---|-----------|--------|----------|
| R2-1 | `InstallWatchReceiver.java:12` | `PACKAGE_ADDED` also fires for **updates** (`EXTRA_REPLACING`). Every Play update of a remote-access app would re-trigger the "this app can watch your screen" alert, training the user to ignore the real one. Post-update capability changes are already covered by `checkCapabilityChangesAlert`. | alert fatigue / logic |
| R2-2 | `BootReceiver.java:14` | Body promised "the app opens the permissions page in one tap", but `alertInternal` attaches the plain launcher intent — notification opens the dashboard, not the permissions tab. Instructions must match what the tap actually does. | text vs behaviour contradiction |
| R2-3 | `GuardianA11yFull.java:369` vs `:75-112` | `onDestroy()` calls `exec.shutdown()`, but a delayed `mainHandler.postDelayed(...)` task (and any late framework callback) still calls `exec.execute(...)` → `RejectedExecutionException` thrown on the main thread = process crash on service teardown/restart. | crash |
| R2-4 | `GuardianA11yFull.java:333` | `tm.registerTelephonyCallback(exec, new CallCb())` was never unregistered, so the framework kept a reference to the destroyed service on every restart. | lifecycle leak |
| R2-5 | `ci_sim.sh:52` (harness) | `ui_page` ran `am start -n .Activity` without `NEW_TASK|CLEAR_TASK`; with a live task this only brings the *existing* task forward, so the dump re-read the previous page. Three of four page gates reported `PAGE_WARN` for that reason alone — the gate could not distinguish "page broken" from "page never opened". | test validity |

### Checked and rejected (not defects)

- `GuardianA11yFull:107` `isKnownImePackage(imePkg)` looked like it used the name-list-only
  overload; the `Context` overload is selected at compile time, and it also trusts system apps
  and clean Play-Store keyboards. Correct as written.
- `GuardianCore` notification id derived from `currentTimeMillis() % 100000` producing duplicates:
  the affected path is real, but cooldown already gates repetition and every alert is
  `setAutoCancel(true)`; changing ids risks the opposite bug (an alert silently replacing an
  unrelated live alert). Left as is, recorded here.
- `QUERY_ALL_PACKAGES` removal (the earlier checkpoint note claimed it was declared): the
  manifest has **no** such permission — it was removed in 1.12.12 and never came back. The
  checkpoint entry was stale, the code is correct.

### Fixes applied

1. `InstallWatchReceiver`: early return when `EXTRA_REPLACING` is set.
2. `BootReceiver`: reworded to describe the real flow (tap the notification, then the
   «الصلاحيات» tab).
3. `GuardianA11yFull`: every `exec.execute` goes through a `submit()` wrapper that swallows
   `RejectedExecutionException`; `onDestroy` clears the handler queue and unregisters the
   telephony callback.
4. `ci_sim.sh`: page gate starts activities with `NEW_TASK|CLEAR_TASK` and prints the first
   on-screen strings, so a WARN is diagnosable instead of ambiguous.

CI: API 35 green (`RESULT pass=170 fail=0`, all pages `PAGE_OK`/diagnosable). API 34 job failed
with `Error on ZipFile unknown archive` while downloading the Google APIs x86_64 system image —
a runner/SDK download failure, not a code or test failure; re-run required.


