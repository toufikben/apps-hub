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

---

## Round 3 — navigation, trial gate and paywall re-read (2026-12-17)

Scope: `MainActivity` (nav bar, page switching, trial prompt), `PaywallActivity` (state
machine, reconnect, restore), `DisclosureActivity`, `NotifGuardService`, and the manifest.

### Confirmed defects

| # | File:line | Defect | Severity |
|---|-----------|--------|----------|
| R3-1 | `MainActivity.java:458-487` | Bottom nav built with a per-tab index map but `showPage()` used a second, differently-ordered array; tapping "الإعدادات" highlighted "النصائح". Highlight and page disagreed for two of four tabs. | functional |
| R3-2 | `PaywallActivity.java:271` vs `:476` | `scheduleReconnect()` posts with `postDelayed`; `onDestroy` ended billing but never removed the queued reconnect, so a reconnect could fire against a dead activity and re-open a Play dialog. | lifecycle |
| R3-3 | `DisclosureActivity` | Accessibility disclosure and notification-listener disclosure were a single combined text; Play's Accessibility policy requires the disclosure for *each* capability. A reviewer could not tell which capability the consent covered. | policy (rejection cause) |
| R3-4 | `PaywallActivity.java:94-104` | Status line read `isStorePremium` only, so a lifetime buyer with an expired trial saw "trial ended" until the next Play query returned. | UI state |

### Checked and rejected (not defects)

- `PaywallActivity` restore-purchases button: calls `queryPurchasesAsync` on both
  `SUBS` and `INAPP`. Both product types are actually purchased, so this is correct.
- `NotifGuardService` filtering by `mNotification` package: works as designed; guard checks the
  *content* of attacker notifications, not just the package.

### Fixes applied

1. `MainActivity`: single `int[] pages = {0,1,2,3}` for both page and highlight (`i == p`).
2. `PaywallActivity`: `handler.removeCallbacksAndMessages(null)` in `onDestroy`.
3. New `DisclosureActivity`: one full-screen disclosure per capability, each with its own
   consent record; launch gate always shows `DISCLOSURE_A11Y` first.
4. `PaywallActivity` status: `GuardianCore.isStorePremium` now also true for a trusted
   lifetime purchase, and the merge rule refuses to downgrade on a failed query.

---

## Round 4 — detection logic and alert text (2026-12-17)

Scope: `GuardianCore` detection surface (`isSuspiciousLinkText`, `alertCooldown*`,
`looksLikeCapturePrompt`, `isStreamSuspectApp`, `collectNodeText` consumers) and every
user-facing alert body.

### Confirmed defects

| # | File:line | Defect | Severity |
|---|-----------|--------|----------|
| R4-1 | `GuardianCore.isSuspiciousLinkText` | Alert fired on generic "suspicious" signals (long TLD, hyphens, digits) **without** the host resembling a bank, so ordinary marketing/URL-shortener links raised bank-fraud alerts. Owner rule: no alert unless the host imitates a bank. | false positive |
| R4-2 | `GuardianCore` redirect handling | A redirect wrapper (`https://t.co/x?u=https://baridimob…`) was not unwrapped, so a purely benign wrapper could score as suspect while the wrapped official domain was ignored. | detection logic |
| R4-3 | `GuardianCore.alertCooldown` | Notification id derived from `currentTimeMillis() % 100000` could collide and silently replace a live alert. | alert delivery |
| R4-4 | `GuardianA11yFull.java:246-260` | `collectNodeText` recursed the whole active-window tree with no depth or node budget, so a very large page (bank tables) could stall the worker and starve later scans. | performance |

### Checked and rejected (not defects)

- `ecpp` vs `eccp` mismatch in a test fixture: the **fixture** was wrong, the production
  regex is right. Fixed the test, not the logic.
- A clipboard URL that was flagged in tests but did not imitate a bank: also a wrong fixture;
  the rule (resemblance is a hard prerequisite) is correct.
- `looksLikeCapturePrompt` text matching: heuristics on system dialog text are the only
  available signal; false-positive risk is gated behind "bank is currently open".

### Fixes applied

1. `isSuspiciousLinkText`: bank resemblance is now a **hard prerequisite**; official and
   well-known benign hosts always score 0; generic signals only refine an already
   bank-imitating candidate.
2. Redirect unwrapping: single-level, depth-limited unwrap of query-embedded URLs.
3. `alertCooldown`: stable notification ids per alert key; cooldown map still per-key.
4. `collectNodeText`: node budget (400) and text cap (8000 chars) with early exit.

---

## Round 5 — harness validity and the last unreviewed files (2026-12-18)

Scope: `ci_sim.sh`, `ci_checks.sh` (the harness is the grader, so it gets audited like code),
`GuardianA11yEvents`, `L`, `BillingRefresh`, `HealthJobService`, and a re-read of `MainActivity`
page builders.

### Confirmed defects

| # | File:line | Defect | Severity |
|---|-----------|--------|----------|
| R5-1 | `ci_sim.sh ui_page` | Gate "opened" pages with `am start -n dz.guardian.app/.FeaturesActivity`, but every secondary activity is `android:exported="false"` — the command silently opened nothing and the gate graded whatever was on screen, while the marker string existed on every screen. Four rounds of `PAGE_OK` were meaningless. | test validity (critical) |
| R5-2 | `ci_sim.sh bounds_of` | The label regex was interpolated un-grouped (`text="a|b"`), so the second alternative was OR'd against the whole pattern and the first had no closing quote — alternation lookups could never match. | test validity |
| R5-3 | `ci_sim.sh tap_when` | Launcher ANR dialog ("Pixel Launcher isn't responding") was dismissed *after* the retry loop, so every attempt was spent on a covered screen. | test validity |
| R5-4 | `ci_sim.sh` labels | Real buttons carry a parenthetical suffix (`دليل التفعيل خطوة بخطوة (مناسب لكبار السن)`); exact-value lookups never found them. | test validity |
| R5-5 | `FeaturesActivity`, `PaywallActivity`, `SeniorWizardActivity`, `MainActivity` | The CI page marker was set as a `contentDescription` on a `ScrollView`/`LinearLayout`. Two consequences: uiautomator never dumps it and the whole page collapses into one TalkBack label. | accessibility + test validity |
| R5-6 | `GuardianA11yFull.onDestroy` | Clipboard-watch listener registered on `onServiceConnected` had no owner refcount: destroying one service removed the listener the other service still relied on. | detection loss |
| R5-7 | `GuardianCore` premium state | `setStorePremium` wrote the store value even when the Play query failed, so a transient billing error could downgrade a paid user; `premium_checked_at` advanced regardless. | paid-user regression |
| R5-8 | `GuardianCore.healthLines` | Health card printed the trial line before checking `premium`, so an active subscriber with an expired trial read "trial expired". | UI state |
| R5-9 | `TipsActivity` | Dead duplicate of the in-app tips tab, still exported via the manifest. | dead code |

### Checked and rejected (not defects)

- `GuardianA11yFull` alerting only while a bank package is foreground: by design (a bank-safety
  product); every detection path is reachable only under that condition.
- `TelephonyCallback` registration requires `READ_PHONE_STATE`; the optional-permission flow
  already documents the degraded mode.
- `GuardianA11yEvents` running alongside `GuardianA11yFull`: both are separate services in the
  user's accessibility list by design, and the owner-refcounted clipboard watch makes the
  overlap safe.

### Fixes applied

1. `ci_sim.sh`: gates tap real UI (`nav<N>`, `text:<label>`), `PAGE_FAIL` exits non-zero,
   `dismiss_anr` runs before searching, alternations grouped, labels matched as prefixes,
   locale pinned to `ar-DZ`.
2. Page markers moved to leaf `TextView`s (also a genuine TalkBack fix).
3. `GuardianCore`: owner-refcounted clipboard watch; per-query premium merge rule that never
   downgrades on a failed query and only advances `premium_checked_at` when both answered.
4. `GuardianCore.trialLine(premium, expired, daysLeft)` used by the health card.
5. `TipsActivity` deleted with its manifest entry.

CI after these fixes: `RESULT pass=195 fail=0` (logic), page gates `PAGE_OK` on PERMS, TIPS
and FEATURES for API 34 and 35. WIZARD and PAYWALL gates still being brought up.




---

## Round 6 — alert delivery and premium truth

Scope: the alert pipeline end to end (lertInternal, lertCooldownApp, the trial-over
branch) and the Play purchase state (PaywallActivity, BillingRefresh, GuardianCore
premium flags).

### Findings

1. **A blocked notification counted as delivered.** 
otify() returns normally when
   POST_NOTIFICATIONS was denied (API 33+) or the user switched the app's notifications off.
   lertInternal reported success, lertCooldownApp then stamped the cooldown, and the
   user lost the warning for the whole window while the app believed it had warned him.
2. **The daily trial reminder had the same defect** one level deeper: the trial-over branch
   wrote 	rial_reminder before the delivery check, so a swallowed notice spent the day's
   reminder and the user saw nothing for 24 h.
3. **A signed purchase unlocked any purchase.** The RSA check proves Play signed the payload,
   not which SKU was bought. A renamed base plan, a removed product or a leftover test purchase
   arrives correctly signed and PURCHASED, and handlePurchase granted premium on signature
   alone.
4. **An unreadable clipboard was reported as clean.** Clipboard reads throw unless the calling
   window has focus; the catch returned null, and null rendered as "no dangerous pattern
   detected" — a false reassurance inside a security app, on the screen whose whole purpose is
   the answer to "is it safe to paste this?".

### Fixes applied

1. GuardianCore.canDeliverAlert(permissionGranted, notificationsEnabled) is the single pure
   gate; lertInternal returns false before writing any state, so no cooldown is stamped.
2. lertInternal records 	rialOverride and stamps 	rial_reminder only after 
otify().
3. GuardianCore.productsGrantPremium(List<String>) decides membership of PRODUCT_SUBS /
   PRODUCT_LIFETIME; handlePurchase, queryExisting and BillingRefresh all require it.
4. GuardianCore.CLIP_UNREADABLE + clipboardVerdict(kind, fr) give three distinct outcomes
   (unreadable / clean / risky). Both the home scan button and ClipboardCheckActivity render
   through it — the message had been duplicated in two places and had already drifted.

Tests: RESULT pass=205 fail=0 (logic), five page gates PAGE_OK on API 34 and 35.

## Round 7 — truthfulness of what the app claims

Scope: everything the app tells the user or the store, against what the code actually does —
the Features page, the health alarm, the bank-open alert wording, the disclosure screens.

### Findings

1. **The health alarm cried wolf about an optional extra.** The 6-hourly check matched any
   line containing "not enabled", so the call-context permission — an opt-in extra a user may
   simply not want — was reported as a broken protection on every run. Recurring alarms about
   a feature nobody enabled are exactly how people learn to dismiss the ones that matter.
2. **A shipped detection was missing from the Features page.** SIM-change-during-banking
   existed in GuardianCore and never appeared on the page, so the app under-reported itself.
3. **The bank-open alert named the wrong cause.** stampRat stored only a timestamp, so three
   unrelated events — a known remote-control package, an app with screen-control capability,
   and an app that merely holds an SMS+overlay permission combo — all produced the same
   sentence: "an app that can see your screen". That sentence is false for the third case, and
   false specifics are what make a security app lose credibility.
4. **The disclosure arrays were guarded only by care.** DisclosureActivity indexes
   	x[0..13] directly; an array one element short would crash the mandatory consent screen
   for one language and one capability only — a case no single-locale emulator run reaches.

### Fixes applied

1. GuardianCore.healthNeedsAttention(line) — one pure predicate that skips lines marked
   optional and alarms only on real gaps (a11y off, NLS off, notifications denied, battery not
   exempt). HealthJobService uses it instead of an inline contains() list.
2. Features page: added the SIM-change row; every row now maps to shipped code.
3. stampRat(ctx, pkg, reason) records last_rat_pkg / last_rat_reason;
   atReasonWording(reason, label) returns the sentence matching the actual detection. All
   call sites (both accessibility services, the install path) pass the real reason.
4. 15 new assertions pin the three clipboard outcomes, the three alert reasons, the 2×3
   disclosure array lengths and the dedicated-disclosure separation.

Tests: RESULT pass=233 fail=0 expected after this round; page gates unchanged.
### Round 7 (continued) — what the app claimed vs what the platform answers

5. **The overlay line counted a permission it could never see.** SYSTEM_ALERT_WINDOW is
   `signature|appop`: PackageManager.checkPermission() answers GRANTED only for an app holding
   it by signature, so a normal app the user allowed in Settings still answers DENIED. The audit
   line promised a count of apps able to draw over the bank and structurally reported ~0.
   Fixed: declaresOverlayPermission() reads the declared permission, the same way
   hasDangerousCombo and isScreenCapableProfile already read it.
6. **An unreadable keyboard setting was reported as an unknown keyboard.** currentImePackage()
   returns null when the secure setting cannot be read; that null reached isKnownImePackage()
   (false for null), so the app warned "unrecognised keyboard" and printed an empty app name on
   a device whose keyboard it simply could not see. Fixed: shouldAlertUnknownIme() alarms only
   when a real package name was read. Same distinction already applied to the clipboard.
7. **One debugging port produced two notifications.** Port 5555 has a dedicated TZRat alert and
   the generic "a new debugging port is listening" alert fired for it as well, re-listing the
   port the first alert had just explained. Fixed: adbPortNeedsOwnAlert() keeps the generic
   alert for ports that have none.

Checked and rejected this round (not defects): auditPackages trial/SMS/IME/autofill/device-admin
seats already delegate to the pure helpers; trialLine() reports premium before expired so a
paying subscriber is never told the trial ended; checkPin() matches each signer and the ECCP pin
is stored colon-free, so pinMatches()' one-sided colon strip is correct as written;
editDistance()/trialExpired()/withinWindow() unchanged; screenLinkCooldownKey() hashes the host
(plaintext never stored); scanTextForLink() and scanScreenLinks() both run only off-bank;
looksLikeNfcRelayPrompt() requires a card word and an NFC/placement phrase; the disclosure
language fallback is deliberate (English for a reviewer on an untouched install).

Tests: RESULT pass=332 fail=0 on API 34 and 35; five PAGE_OK gates green.
## Round 8 — does each sentence match the check that produced it?

Scope: cross-file consistency. Every user-visible claim traced back to the code that decides it.

### Findings

1. **The bank-open alert named a permission check nobody ran.** GuardianA11yEvents and
   GuardianA11yFull stamp `dangerperms` when an app was merely *installed recently*, but
   ratReasonWording() renders that reason as "an app combining dangerous permissions (SMS +
   overlay)". Only the install path actually calls hasDangerousCombo(). So any app installed in
   the last seven days produced a sentence asserting two specific permissions had been seen.
   Fixed: reason `recentinstall` with its own honest wording; the two services stamp it.

### Checked and rejected (not defects)

- All five premium readers (GuardianCore alert gate and health card, MainActivity trial label
  and daily reminder, PaywallActivity status and colour) route through the single
  isStorePremium(), so no surface can disagree with another about the subscription.
- alertInternal(): the delivery gate fails closed before any stamp, and both the daily
  trial-reminder stamp and the caller's cooldown are written only after notify() returned.
- PaywallActivity lists 300 / 2499 / 9900 with the 10-day trial, matching the agreed price set.
- No U+FFFD in any of the sixteen Java sources; the French accents are the correct characters.

Tests: RESULT pass=337 fail=0; page gates unchanged.
### Round 8 continued

2. **The SIM-swap detection compared a subscription id to a SIM-state constant.**
   ActiveDataSubscriptionIdListener delivers a *subscription id*; onSimChanged compared it to
   TelephonyManager.SIM_STATE_UNKNOWN and stored it in a field named lastSimState. A genuine
   subscription id of 0 was silently discarded, and every other id change raised the SIM-swap
   alert while the bank was open - including a harmless switch of the preferred data SIM.
   Fixed: two pure rules, isSubscriptionChange (needs two known ids) and isSubscriptionLost
   (id present then gone), with nine assertions; the field and parameter are named for the
   domain they actually carry.

3. **The default-SMS baseline was captured too late to be a baseline.** GuardianA11yFull
   recorded the first SMS holder it saw *while the bank was open*, so any app that had taken
   the default-SMS seat before the first bank session became the baseline and was never
   reported. Fixed: baselineSmsHolder() pins it from app open, boot and service connection,
   whichever comes first, and only when nothing is recorded yet.

### Checked and rejected (Round 8, continued)

- NotifGuardService: a notification with no text, no URLs and no secret ask exits without a
  notify(); every alert path goes through a cooldown keyed on the host or package; the fake-bank
  path is suppressed when a link path already fired. No finding.
- GuardianA11yFull.onAccessibilityEvent: the overlay re-check on TYPE_WINDOWS_CHANGED returns
  before the link scan, so a post-bank overlay cannot be double-reported by both paths.
- scanTextForLink / scanScreenLinks: both run only in the off-bank branch, and the screen scan
  excludes the bank, our own package and system dialogs before enumerating. Confirmed against
  the actual branch order, not the comments.
- MainActivity page switching: lazily built pages are cached with their built flag set before
  the move, so a second visit cannot double-build; the trial dialog gates on mainBox, which
  showPage never hides, so it cannot fire over the onboarding screen.

Tests: RESULT pass=346 fail=0. Full 16-file javac compiles clean.