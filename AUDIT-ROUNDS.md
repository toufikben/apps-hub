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
