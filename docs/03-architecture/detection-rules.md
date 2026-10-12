# Detection Rules Catalogue

> **Status:** Registered rules checked by `RuleCatalogueTest` (V0.7 step 7) · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-12

Every rule NetMeter evaluates, with its version, rationale, and known false positives (FR-DETECT-004; [V0.7 Plan](../07-release/v0.7-plan.md) §2.1, OD-067). A JVM test in `:core:detection` (`RuleCatalogueTest`, TC-V07-003) reads this file and fails if a registered rule (`RuleRegistry`) has no section here, if a section here has no registered rule, if a version differs from the code, if the rationale or known-false-positives entry is empty, or if the registry repeats an id. A registered rule's section heading is `### <ID> <title>`; rules not yet registered are under "Planned rules" with the heading `### Planned: <ID> <title>`, which the test does not treat as registered. The model's ceilings and invariants are in the [Finding model](component-architecture.md#finding-model); the wording rules in [Design Principles](../05-design/design-principles.md#language-rules).

**Rules of this catalogue.**
- A rule's **version** changes only when its logic changes (trigger, threshold, classification, evidence); the change is recorded under "History". The version is part of each finding's evidence fingerprint, so a new version re-shows earlier marks for that rule.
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
| C-01 | Apps (correlation) | 1 (planned) | 3 Suspicious correlation | Escalates R-02 to Suspicious | High Risk (V0.7 cap: Suspicious) | V0.7 |
| C-02 | Apps (correlation) | 1 (planned) | 3 Suspicious correlation | Informational | High Risk (V0.7 cap: Suspicious) | V0.7 |

"Version": since V0.7 step 7 every rule declares its own version (`DetectionRule.version`); all are 1, the value the rule-set constants had (OD-066: no finding id or fingerprint changed).

## App rules (V0.5, [V0.5 Plan](../07-release/v0.5-plan.md) §4.2)

Shared exclusions: R-01, R-02, R-05..R-08 skip pre-installed apps; R-02, R-04, R-05 skip apps that R-01 already reports (the same access is not reported twice). Explanation keys: `appsec_<rule>_summary`, `appsec_why_capability` (R-02..R-09) or `appsec_why_capability_combination` (R-01), `appsec_does_not_prove`.

### R-01 Accessibility combined with notification access or device admin, installed from a file

- **Version:** 1. **Evidence level:** 1. **Classification:** Suspicious. **Ceiling:** Suspicious (level 1 needs at least two items, which it has).
- **Trigger:** not pre-installed; installed from a file or by another app; accessibility turned on; and notification access or device admin turned on.
- **Evidence:** the special accesses that are on, and the install source.
- **Rationale:** this combination lets an app see the screen, act for the user, and read notifications or resist removal; it is the access monitoring apps rely on, and an app store did not review it.
- **Known false positives:** legitimate automation, accessibility, or enterprise tools installed from a file; apps from an app store NetMeter does not recognise (classified as "installed from a file").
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
- **Trigger:** not pre-installed; "install unknown apps" allowed (not evaluated when NetMeter cannot read it).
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

## Planned rules: correlation (V0.7 step 8; [V0.7 Plan](../07-release/v0.7-plan.md) §3, OD-069)

Not registered yet: `RuleCatalogueTest` ignores `### Planned:` headings. Step 8 registers them and renames the headings to `### C-01 …` / `### C-02 …`.

Apply only to apps that are not pre-installed and not from an app store, with Usage Access and at least 7 complete days of history; matched to history by exact package name; **apps with a shared user ID are excluded**. Without Usage Access or history they emit nothing and the screen states why. Thresholds are **fixed constants, part of each rule's version**, never adaptive (OD-077, decided 2026-10-12 from probe P25): **T = 5 MB** (5,000,000 bytes; 1 MB = 1,000,000 bytes) of background data **sent** (upload, Wi-Fi and mobile together) per stored day, on **at least N = 3 of the last 7 stored days**. A day without a history row counts as 0 bytes. Explanation keys: proposed `corr_<rule>_summary`, `corr_why_correlation`, `corr_<rule>_does_not_prove`, `corr_c01_what_changed`.

### Planned: C-01 Accessibility with background upload

- **Version:** 1 (planned). **Evidence level:** 3. **Classification:** escalates R-02 from Informational to Suspicious, only through `Finding.escalate` with `whatChanged`. **Ceiling:** High Risk (model); V0.7 cap Suspicious.
- **Trigger:** R-02's trigger and background bytes sent ≥ 5,000,000 on ≥ 3 of the last 7 stored days (T = 5 MB, N = 3; OD-077).
- **Evidence (added):** background data (level 2, from the usage history), capability-behaviour correlation (level 3).
- **Rationale:** an app no app store reviewed can see the screen and also sent data in the background on several days.
- **Known false positives:** accessibility utilities with cloud backup or sync; automation apps that report to a companion service.
- **Reference phone (P25, 2026-10-12):** 0 apps (no app has accessibility on); covered by unit tests only.
- **History:** planned for V0.7 (version 1: T = 5 MB, N = 3).

### Planned: C-02 Microphone or camera with background upload

- **Version:** 1 (planned). **Evidence level:** 3. **Classification:** Informational. **Ceiling:** High Risk (model); V0.7 cap Suspicious.
- **Trigger:** not pre-installed, not from an app store, no shared user ID; microphone or camera permission granted; background bytes sent ≥ 5,000,000 on ≥ 3 of the last 7 stored days (T = 5 MB, N = 3; OD-077).
- **Evidence:** the permission (level 1), background data (level 2), capability-behaviour correlation (level 3).
- **Rationale:** both happened on the same days; the user can review whether the app needs both.
- **Known false positives:** messaging and video-call apps installed from a file; camera apps with cloud backup.
- **Wording constraint (RISK-058):** no text says or implies listening, recording, or spying; proven by golden tests (TC-V07-007).
- **Reference phone (P25, 2026-10-12):** 2 apps (the same 2 at T = 1 MB and 5 MB for N = 2, 3, 5; 0 at 20 MB).
- **History:** planned for V0.7 (version 1: T = 5 MB, N = 3).
