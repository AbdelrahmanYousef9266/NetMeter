# Detection Rules Catalogue

> **Status:** All 16 rules registered and checked by `RuleCatalogueTest` (B-01 since V0.9 step 7) · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

Every rule NetLucid evaluates, with its version, rationale, and known false positives (FR-DETECT-004; [V0.7 Plan](../07-release/v0.7-plan.md) §2.1, OD-067). A JVM test in `:core:detection` (`RuleCatalogueTest`, TC-V07-003) reads this file and fails if a registered rule (`RuleRegistry`) has no section here, if a section here has no registered rule, if a version differs from the code, if the rationale or known-false-positives entry is empty, or if the registry repeats an id. A registered rule's section heading is `### <ID> <title>`; a rule not yet registered would be headed `### Planned: <ID> <title>`, which the test does not treat as registered (B-01 from V0.9 step 5 until step 7; none since). The model's ceilings and invariants are in the [Finding model](component-architecture.md#finding-model); the wording rules in [Design Principles](../05-design/design-principles.md#language-rules).

**Rules of this catalogue.**
- A rule's **version** changes only when its logic changes (trigger, threshold, classification, evidence); the change is recorded under "History". The version is part of each finding's evidence fingerprint, so a new version re-shows earlier marks for that rule.
- **Marks (V0.7 step 11c, FR-ALERT-003):** a mark is keyed by the finding id (rule id and app) and checked against the app's signer and the evidence fingerprint. It is **removed** only by the user (Undo, "Reset reviewed findings", Delete all), when the app's signer changes, or when the app is no longer in Android's package list: the scan computes the id of every finding a listed app could have (each rule id of `AppFindingRules.ruleIds`, `CorrelationRules.ruleIds`, and, since V0.9 step 7, `BaselineRules.ruleIds`: R-01..R-09, C-02, and B-01, with each listed package) and removes a mark whose id is not among them, and only when the package list was read and is not empty. A finding **absent** from a scan (the rule no longer fires, an access Android didn't report, an app it had no package information for at that moment) keeps its mark stored and not applied; it applies again when the finding returns with the marked evidence. Before step 11c (since V0.5) such a gap deleted the mark.
- **Evidence level** is the finding's level (the highest of its items). **Ceiling** is the model's ceiling for that level; **V0.7 cap** is OD-068 (nothing above Suspicious in V0.7).
- Classification labels in the app: Informational = "For your information", Suspicious = "Review recommended".
- No package name, network name, address, or host appears in this file or in any rule's evidence beyond the subject's own package name.

## Summary

| ID | Area | Version | Evidence level | Classification | Ceiling (model) | Since |
|---|---|---|---|---|---|---|
| R-01 | Apps | 1 | 1 Capability | Suspicious | Suspicious | V0.5 |
| R-02 | Apps | 1 | 1 Capability | Informational (Suspicious when escalated by C-01) | Suspicious | V0.5 |
| R-03 | Apps | 1 | 1 Capability | Informational | Suspicious | V0.5 |
| R-04 | Apps | 1 | 1 Capability | Informational | Suspicious | V0.5 |
| R-05 | Apps | 1 | 1 Capability | Informational | Suspicious | V0.5 |
| R-06 | Apps | 1 | 1 Capability | Informational | Suspicious | V0.5 |
| R-07 | Apps | 1 | 1 Capability | Informational | Suspicious | V0.5 |
| R-08 | Apps | 1 | 1 Capability | Informational | Suspicious | V0.5 |
| R-09 | Apps | 1 | 1 Capability | Informational | Suspicious | V0.5 |
| NS-01 | Network | 1 | 1 Capability | Informational | Suspicious | V0.6 |
| NS-02 | Network | 1 | 1 Capability | Informational | Suspicious | V0.6 |
| NS-03 | Network | 1 | 1 Capability | Informational | Suspicious | V0.6 |
| NS-04 | Network | 1 | 1 Capability | Informational | Suspicious | V0.6 |
| C-01 | Apps (correlation) | 1 | 3 Suspicious correlation | Escalates R-02 to Suspicious | High Risk (V0.7 cap: Suspicious) | V0.7 |
| C-02 | Apps (correlation) | 1 | 3 Suspicious correlation | Informational | High Risk (V0.7 cap: Suspicious) | V0.7 |
| B-01 | Apps (baseline) | 1 | 2 Observed behaviour | Informational | Suspicious (V0.9: Informational, never escalates) | V0.9 |

"Version": since V0.7 step 7 every rule declares its own version (`DetectionRule.version`); all are 1, the value the rule-set constants had (OD-066: no finding id or fingerprint changed).

## App rules (V0.5, [V0.5 Plan](../07-release/v0.5-plan.md) §4.2)

Shared exclusions: R-01, R-02, R-05..R-08 skip pre-installed apps; R-02, R-04, R-05 skip apps that R-01 already reports (the same access is not reported twice). Explanation keys: `appsec_<rule>_summary`, `appsec_why_capability` (R-02..R-09) or `appsec_why_capability_combination` (R-01), `appsec_does_not_prove`.

### R-01 Accessibility combined with notification access or device admin, installed from a file

- **Version:** 1. **Evidence level:** 1. **Classification:** Suspicious. **Ceiling:** Suspicious (level 1 needs at least two items, which it has).
- **Trigger:** not pre-installed; installed from a file or by another app; accessibility turned on; and notification access or device admin turned on.
- **Evidence:** the special accesses that are on, and the install source.
- **Rationale:** this combination lets an app see the screen, act for the user, and read notifications or resist removal; it is the access monitoring apps rely on, and an app store did not review it.
- **Known false positives:** legitimate automation, accessibility, or enterprise tools installed from a file; apps from an app store NetLucid does not recognise (classified as "installed from a file").
- **History:** V0.5 (version 1).

### R-02 Accessibility, installed from a file

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational; escalated to Suspicious by C-01 (V0.7). **Ceiling:** Suspicious.
- **Trigger:** not pre-installed; installed from a file or by another app; accessibility turned on; not the R-01 combination.
- **Evidence:** accessibility, install source.
- **Rationale:** screen access by an app no app store reviewed is worth knowing about.
- **Known false positives:** accessibility utilities and automation apps installed from a file; apps from an unrecognised store.
- **History:** V0.5 (version 1).

### R-03 Accessibility, other install sources

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** accessibility turned on; any install source other than "from a file or by another app".
- **Evidence:** accessibility, install source (named in the summary).
- **Rationale:** accessibility is powerful whatever the source; the user should know which apps hold it.
- **Known false positives:** password managers, screen readers, launchers, automation apps (legitimate and common).
- **History:** V0.5 (version 1).

### R-04 Notification access

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** notification access turned on; not the R-01 combination.
- **Evidence:** notification access.
- **Rationale:** the app can read every notification, including message previews and codes.
- **Known false positives:** watch and wearable companions, notification managers, launchers.
- **History:** V0.5 (version 1).

### R-05 Device admin

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** not pre-installed; device admin turned on; not the R-01 combination.
- **Evidence:** device admin.
- **Rationale:** a device admin can lock the phone or make removal harder.
- **Known false positives:** find-my-phone apps, work and school management apps, parental controls the user set up.
- **History:** V0.5 (version 1).

### R-06 Built for an old Android version

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** not pre-installed; target SDK below 23 (Android 6), OD-055.
- **Evidence:** target SDK.
- **Rationale:** below Android 6 an app gets every permission it asks for at install, without runtime prompts.
- **Known false positives:** old apps that still work and ask for little.
- **History:** V0.5 (version 1; threshold 23 decided before the 0.5.0 release, OD-055).

### R-07 Allowed to install other apps

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** not pre-installed; "install unknown apps" allowed (not evaluated when NetLucid cannot read it).
- **Evidence:** install unknown apps.
- **Rationale:** the app can install other apps without an app store.
- **Known false positives:** browsers, file managers, alternative app stores.
- **History:** V0.5 (version 1).

### R-08 Test (debuggable) build

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** not pre-installed; debuggable.
- **Evidence:** debuggable.
- **Rationale:** a test build was not meant for everyday use and has fewer of Android's protections.
- **Known false positives:** developer and beta builds the user installed on purpose.
- **History:** V0.5 (version 1).

### R-09 Declares itself a monitoring app

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** the app declares `isMonitoringTool` (any non-blank value).
- **Evidence:** the declared value (parental control, employee management, or other).
- **Rationale:** such apps are required to declare themselves; the user should know one is installed.
- **Known false positives:** parental-control or work-management apps the user installed deliberately.
- **History:** V0.5 (version 1).

## Network rules (V0.6, [V0.6 Plan](../07-release/v0.6-plan.md) §4, OD-058)

Subject `Network("wifi:current")` (no network identity); evaluated only on Wi-Fi; not stored and not markable (OD-059). Explanation keys: `netsec_<rule>_summary`, `netsec_why_network_setting`, `netsec_<rule>_does_not_prove`.

### NS-01 Open network

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** Android reports the security type Open.
- **Evidence:** Wi-Fi security type.
- **Rationale:** traffic over the Wi-Fi link is not encrypted by the network.
- **Known false positives:** public networks the user chose to use; the user's own open guest network.
- **History:** V0.6 (version 1).

### NS-02 WEP

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** Android reports WEP.
- **Evidence:** Wi-Fi security type.
- **Rationale:** WEP can be broken quickly.
- **Known false positives:** none known when Android reports WEP correctly.
- **History:** V0.6 (version 1).

### NS-03 Sign-in needed

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** the Wi-Fi network has the captive-portal capability.
- **Evidence:** captive portal.
- **Rationale:** sign-in pages are run by whoever runs the network.
- **Known false positives:** hotel, café, and guest networks the user expects to sign in to; the state can stay set briefly after sign-in.
- **History:** V0.6 (version 1).

### NS-04 Proxy set

- **Version:** 1. **Evidence level:** 1. **Classification:** Informational. **Ceiling:** Suspicious.
- **Trigger:** a proxy is set for the Wi-Fi network (link properties, or the default proxy when Wi-Fi is the default network); the host is never read into the finding.
- **Evidence:** proxy set.
- **Rationale:** web traffic may go through a server the user did not choose.
- **Known false positives:** workplace and school proxies; proxies set by an app the user installed for that purpose.
- **History:** V0.6 (version 1).

## Correlation rules (V0.7, [V0.7 Plan](../07-release/v0.7-plan.md) §3, OD-069, OD-077)

Registered since V0.7 step 8 (`CorrelationRuleSet` in `:core:detection`). Shared definitions, all **fixed constants of each rule's version 1**, never adaptive (OD-077, decided 2026-10-12 from probe P25):

- **Data:** background bytes **sent** (upload, Wi-Fi and mobile together) per app and day, from NetLucid's stored usage history (V0.4), read in **one** query for all apps per scan (RISK-060).
- **Window, "the last 7 complete stored days":** the 7 local calendar days immediately before today (today − 7 … today − 1) in the phone's time zone at the time of the scan. Today is never included (not complete). The window never reaches further back: a day of the window with no stored row at all is a **gap** and cannot count; a stored day without a row for the app counts as 0 bytes for it. Just after midnight the window moves by one day.
- **Threshold T = 5,000,000 bytes** (5 MB; 1 MB = 1,000,000 bytes): a day **counts** when the app sent **at least** T that day (`>=`, the comparison probe P25 used; exactly 5,000,000 counts, 4,999,999 does not).
- **N = 3:** the condition holds when at least 3 days of the window count.
- **Scope:** apps neither pre-installed nor from an app store: the probe's groups "installed from a file" (`SIDELOADED`) and "other source" (every other install-source category of an app that is not pre-installed: restored, web app, unknown, installed by a pre-installed installer). Matched to history rows only by the exact package name; category rows (system component, removed app, tethering, not visible) never match. **Apps with a shared user ID** (`PackageInfo.sharedUserId` set; inventory field `sharedUid`) are excluded, never guessed: no outcome, counted as "shared-UID exclusions" (in-scope apps with the rule's capability).
- **When the rules cannot run** they emit nothing and return a status the screens state (never "nothing found"): `NO_USAGE_ACCESS` (Usage Access not granted), `HISTORY_UNREADABLE` (the stored history could not be read), `NO_HISTORY` (no stored day in the window), `NOT_ENOUGH_HISTORY` (1 or 2 stored days in the window: fewer than N, so no app could meet the condition). Otherwise `CHECKED`.
- **Explanation arguments:** `thresholdBytes` (T), `minDays` (N), and `days` (the app's counting days) only; never a byte value per day. Evidence details hold the same values plus the window length; never a byte value.
- **Evidence added by both rules:** `BACKGROUND_DATA` (level 2, source `NETWORK_STATS_HISTORY`, observed over the window; detail `condition` = `met`) and `CAPABILITY_BEHAVIOUR_CORRELATION` (level 3, same source and window; detail `rule`, `ruleVersion`, `capability`, `behaviour`, `condition` = `met`). The window's dates are in the items' observation window, which the fingerprint leaves out.
- **Stable fingerprint (step 8b, FR-ALERT-003):** the correlation part of a finding's evidence fingerprint holds only the rule id, the rule version, the capability (`accessibility` for C-01; `microphone`, `camera`, or `both` for C-02), and the fact that the condition is met. **Not** the number of counting days, T, N, or any date: the day count is only the explanation argument `days`, for the text. So the fingerprint changes only when the capability changes (for example microphone only → both), when a rule version changes, or when the app itself changes evidence the R rules read (C-02 also carries its permission items and the install source; C-01 escalates R-02, whose fingerprint includes R-02's own items). A mark is therefore not reopened by a count moving between 3 and 7.
- **When the condition lapses and returns (step 8b):** *lapses* = a scan finds fewer than N counting days in the window (or the rules cannot run). Then C-02's finding **disappears** and C-01's escalation is not applied (R-02 is back to its own Informational finding). *Returns* = a later scan meets the condition again. It is then the **same finding id** (rule id and app) with the **same fingerprint**, so a mark set before the lapse applies again. (`CorrelationRulesTest.aLapsedConditionReturnsAsTheSameFindingAndAnEarlierMarkStillApplies`.) The mark is kept stored during the lapse (V0.7 step 11c: `applyMarks` keeps the mark of every absent finding while the app is in the package list; step 9's `CorrelationOutcome.candidates` were replaced by this rule; a drop of C-01's escalation keeps R-02's mark applying).
- **Screens:** since step 10 the keys have words (`:core:findingui`, draft text for the step 12 review: T as "5 MB or more", the counting days, "what this doesn't show") and the app scan shows the findings (`CorrelationDisplay.IN_SCREENS` true; false in steps 8 and 9). Privacy Monitor states every status except `CHECKED`, never "nothing found".

### C-01 Accessibility with background upload

- **Version:** 1. **Evidence level:** 3. **Classification:** escalates R-02 from Informational to Suspicious ("Review recommended"), only through `Finding.escalate` with `whatChanged` (invariant 8); never a second finding. **Ceiling:** High Risk (model); V0.7 cap Suspicious.
- **Trigger:** R-02's finding exists for the app (R-02's trigger: not pre-installed, installed from a file or by another app, accessibility on, not the R-01 combination), no shared user ID, and the condition (≥ 5,000,000 bytes sent in the background on ≥ 3 days of the window). R-01 is not escalated (already Suspicious).
- **Evidence (added):** background data (level 2), capability-behaviour correlation (level 3, capability `accessibility`).
- **Explanation keys** (replace R-02's): `corr_c01_summary` (`thresholdBytes`, `minDays`, `days`), `corr_c01_why`, `corr_c01_does_not_prove`, `corr_c01_what_changed` (`thresholdBytes`, `minDays`, `days`). Actions: accessibility settings, app info.
- **Rationale:** an app no app store reviewed can see the screen and also sent data in the background on several days.
- **Known false positives:** accessibility utilities with cloud backup or sync; automation apps that report to a companion service.
- **Reference phone (P25, 2026-10-12):** 0 apps (no app has accessibility on); covered by unit tests only.
- **History:** V0.7 (version 1: T = 5 MB, N = 3, window 7 days).

### C-02 Microphone or camera with background upload

- **Version:** 1. **Evidence level:** 3. **Classification:** Informational ("For your information"). **Ceiling:** High Risk (model); V0.7 cap Suspicious.
- **Trigger:** not pre-installed, not from an app store, no shared user ID; microphone or camera permission granted; the condition (≥ 5,000,000 bytes sent in the background on ≥ 3 days of the window).
- **Evidence:** each granted permission group (level 1, `MICROPHONE`, `CAMERA`), the install source (level 1), background data (level 2), capability-behaviour correlation (level 3, capability `microphone`, `camera`, or `both`).
- **Explanation keys:** `corr_c02_summary_microphone`, `corr_c02_summary_camera`, or `corr_c02_summary_both` (each with `thresholdBytes`, `minDays`, `days`), `corr_c02_why`, `corr_c02_does_not_prove` (no arguments). No "what changed" (never escalated). Action: app info.
- **Rationale:** both happened on the same days; the user can review whether the app needs both.
- **Known false positives:** messaging and video-call apps installed from a file; camera apps with cloud backup.
- **Wording constraint (RISK-058):** no text says or implies listening, recording, or spying; proven by golden tests (TC-V07-007, step 10) over the five C-02 keys above.
- **Reference phone (P25, 2026-10-12):** 2 apps (the same 2 at T = 1 MB and 5 MB for N = 2, 3, 5; 0 at 20 MB).
- **History:** V0.7 (version 1: T = 5 MB, N = 3, window 7 days).

## Baseline rules (V0.9, [V0.9 Plan](../07-release/v0.9-plan.md) §2, §3, OD-090, OD-092)

Written in V0.9 step 5 (`BaselineRuleSet` in `:core:detection`, pure JVM); **registered in V0.9 step 7** (`RuleRegistry`, `DetectionRules.baseline`, the app scan). In the scan its statistic runs concurrently with the inventory and the other rules; scope, suppression, and the findings come after the correlation (RISK-070). Shared definitions, all **fixed constants of B-01's version 1**, never adaptive (OD-090, final 2026-10-14 from probe P34):

- **Data:** background bytes **sent** per app and local day, **summed over Wi-Fi and mobile**, from NetLucid's stored usage history (V0.4), read in **one** grouped SQL query for all apps over the read range (RISK-070), with each app's first stored day. Category rows (system component, removed app, tethering, not visible) never match an app. Time of day is not used (OD-091, deferred).
- **Days:** the **evaluation day** is yesterday (the last complete day); today is never read or evaluated. The read range is the 28-day learning window plus the 3 days of the persistence rule: today − 31 … today − 1.
- **Covered, zero, and missing days (V0.9 Plan §2, fix 1):** a day is **covered** when it lies inside the history copy's examined range (the history settings' copied range) and on or after the first stored day. On a covered day an app without a row sent **0** bytes. Any other day is **missing** and never counts, never as 0.
- **Anchor:** the app's first stored day; a later reset or signer-change day (stored from V0.9 step 6) replaces it. Days before the anchor are missing.
- **Learning window *S*:** the valid days (covered, on or after the anchor) among the 28 days before the evaluated day.
- **Statistic:** *m* = median of *S*; MAD = median of |*x* − *m*| over *S*; σ = 1.4826 × MAD; floor *F* = max(0.25 × *m*, 1,000,000 bytes). A day is **unusual** when it is valid, its own learning window has ≥ 14 days, and *x* ≥ 5,000,000 bytes **and** *x* ≥ *m* + 6 × max(σ, *F*).
- **Learning (FR-BASELINE-002):** fewer than 14 valid days in the evaluated day's learning window: no B-01, and the app is counted as learning.
- **Persistence:** the condition holds when at least **2 of the last 3 valid days** on or before the evaluated day (looking back at most 28 days) are unusual.
- **Scope (OD-092):** apps not pre-installed, with no shared user ID, matched to history by the exact package name. NetLucid itself is left out by the caller, as for the C rules.
- **No double counting (OD-092):** an app with an active C-01 (an escalated R-02) or C-02 finding in the same scan gets no B-01; the suppression is counted.
- **When B-01 cannot run** it emits nothing and returns a status: `NO_USAGE_ACCESS` or `HISTORY_UNREADABLE`; otherwise `CHECKED`, with the counts of apps evaluated, learning, and suppressed.
- **Read range, cut windows (owner decision A, 2026-10-14):** only the 31 days before today are read. When valid days lie before them, a day whose 28-day window would reach before the read range **never counts as unusual** (`BaselineScratch.windowCut`), so the read range can only remove a finding the full history would give, never add one. The days evaluated for persistence are the last three valid days; their windows are whole when the copy covers the evaluated day (yesterday). When the copy is behind (the last valid day is the day before yesterday or earlier), the third (and then the second) last valid day has a cut window and cannot count, so B-01 then needs the remaining valid days to be unusual, and with the copy 2 or more days behind it cannot flag. Measured on 1,500 generated series against the probe's full-history statistic: 13 probe flags, 9 removed (2 of 3 with the copy 1 day behind, 5 of 5 at 2 days, 2 of 3 at 3 or more), none at 0 days, none added (`BaselinePropertyTest.theReadRangeCanOnlyRemoveAFlag`; pinned case in `BaselineRuleSetTest.aDayWhoseWindowIsCutByTheReadRangeIsNeverUnusual`).
- **Stable fingerprint:** the evidence details hold only the rule id, its version, the comparison (`ownBaseline`), and `condition` = `met`; never a byte value, a day count, or a date (the dates are in the item's observation window, which the fingerprint leaves out). A mark applies again when the condition returns.

### B-01 Unusual background data for this app

- **Version:** 1. **Evidence level:** 2 (Observed behaviour, from the stored history). **Classification:** Informational ("For your information"); never escalates (no `Finding.escalate`, invariant 8 untouched). **Ceiling:** Suspicious (model, level 2); V0.9 keeps it at Informational (FR-BASELINE-003).
- **Trigger:** in scope, not learning, and 2 of the last 3 valid days unusual against the app's own 28-day baseline (shared definitions above).
- **Evidence:** background data (`BACKGROUND_DATA`, level 2, source `NETWORK_STATS_HISTORY`, observed over the read range; detail `rule`, `ruleVersion`, `comparison` = `ownBaseline`, `condition` = `met`).
- **Explanation keys:** `base_b01_summary`, `base_b01_why`, `base_b01_does_not_prove` (no arguments). No "what changed". Actions: app info and "Reset what NetLucid learned" (`RESET_BASELINE`, V0.9 step 8, owner decision; not part of the fingerprint, so ids and marks are unchanged). Words: the V0.9 Plan §7 drafts since step 8 (language review in step 9).
- **Rationale:** the app sent much more data in the background than it usually does, on more than one recent day; measured only against its own history, so heavy but steady apps stay quiet.
- **Known false positives:** an app update that adds a sync or backup feature; a new or changed account; a first cloud backup or a large upload the user started; an app returning to its usual use after weeks of silence at 6 MB a day or more; a strong weekly rhythm (two weekend days at or above the larger of weekday + 6 MB and 2.5 × weekday, and at least 5 MB).
- **Reference phone (P34, 2026-10-14):** 0 apps flagged over 60 days at the final values (74 apps not pre-installed, 71 eligible).
- **History:** V0.9 (version 1: k = 6, minimum day 5 MB, floor max(0.25 m, 1 MB), 2 of the last 3 covered days, 14 covered days, 28-day window).
