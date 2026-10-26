# Development Roadmap

> **Status:** Baseline · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-26
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).* Earlier versions' sections keep the name they had.

Each version lists its objective, features (by requirement group), dependencies, risks (from the [Risk Register](risk-register.md)), testing requirements, and exit criteria. Every version must also meet the [Definition of Done](definition-of-done.md). Platform limits behind these plans are in [Android Platform Constraints](../03-architecture/android-platform-constraints.md).

| Version | Theme | New permissions |
|---|---|---|
| V0.1 | Android foundation and dashboard skeleton | None requested by NetMeter. Only the documented library allowlist. |
| V0.2 | Network information | `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` (no location: ADR-0012) |
| V0.3 | Live device traffic and Android-permitted usage statistics | Usage Access (special) |
| V0.4 | Traffic history and persistence | None |
| V0.5 | App security scanner, shared Finding model, Privacy Monitor capability view | None. Targeted `<queries>` intents instead of `QUERY_ALL_PACKAGES` (OD-041, ADR-0015) |
| V0.6 | Network security (passive) | None. `INTERNET` not added (OD-056, ADR-0016); LAN discovery deferred |
| V0.7 | Detection engine, alert center, Privacy Monitor correlation | None |
| V0.8 | Spike: VpnService monitoring (closed 2026-10-14, verdict D: not in V1.0) | None (probe test APK only, never merged) |
| V0.9 | Behavioral baseline (notifications after V1.0, not committed: OD-089) | None |
| V0.95 | Release candidate and production hardening | None |
| V0.96 | Brand and polish (0.96.0, released 2026-10-26) | None |
| V1.0 | Google Play production release | None |

## Privacy Monitor placement

The Privacy Monitor is delivered in stages because each stage depends on data that earlier versions produce:

| Stage | Version | What it adds | Why here |
|---|---|---|---|
| Capability view | V0.5 | Which apps hold microphone, camera, accessibility, overlay, notification access, device admin, VPN, or Usage Access (FR-PRIVACY-001, -002, -007, -008). Evidence level 1 only. | Needs the app inventory and special-access detection built by the App Security scanner in the same version, and the shared Finding model. |
| Correlation | V0.7 | Correlates capabilities with observed behaviour from usage statistics and stored history (V0.3/V0.4), and unattributed microphone or camera in-use signals while NetMeter runs (FR-PRIVACY-003, -004). Evidence level 3 at most. | Needs the Detection Engine for rules, deduplication, and explanations. |
| Destinations | After V1.0 (not committed) | Unusual destinations and outbound volume per app when VPN monitoring is on (FR-PRIVACY-005). | Destinations are only observable through VpnService; the V0.8 spike's verdict is D, so not in V1.0. |
| Baseline | V0.9 | "Unusual" measured against the app's own history (FR-PRIVACY-006). | Needs the behavioral baseline. |

The dashboard card shows "Planned for V0.5", the version in which the Privacy Monitor first becomes usable.

---

### V0.1 — Android foundation and dashboard skeleton

- **Objective:** A walking skeleton that proves the build, architecture, UI foundation, DI, navigation, tests, CI, and privacy restrictions, with one real data path. It provides no monitoring.
- **Features:**
  - Modules per [Component Architecture](../03-architecture/component-architecture.md#1-v01-modules), version catalog, convention plugins.
  - Hilt wired end to end.
  - Material 3 theme (light, dark, dynamic color) with edge-to-edge.
  - Dashboard, Settings, and About & Privacy screens (UI-SCR-001..003).
  - Data path: ViewModel → use case → repository → static product-area source.
  - Manifest hardening: no permissions except an explicit, documented CI allowlist; backup off; cleartext off; only the launcher activity and allowlisted, permission-protected library components exported.
  - README and GitHub Actions CI with all gates.
  - Requirements: FR-DASH-001..004, FR-APP-001..003, and the V0.1 NFRs in the [RTM](../02-requirements/traceability-matrix.md#v01).
- **Dependencies:** Application ID and namespaces from [ADR-0011](../08-decisions/0011-application-id-and-package-namespace.md).
- **Risks:** RISK-014 (library manifest additions), RISK-016.
- **Testing:** [V0.1 Test Plan](../06-testing/v0.1-test-plan.md).
- **Exit criteria:**
  - Builds from a clean clone with one command, and CI is green.
  - Runs on API 29, 33, and 36 emulators without crashes, with correct edge-to-edge and predictive back.
  - Release APK declares no permissions except the documented CI allowlist, contains no INTERNET, dangerous, special-access, or other sensitive permission, and makes no network connections.
  - No business logic in composables. Every ViewModel exposes a `StateFlow` UI state.
  - Every dependency is in the register. The dependency tree has no analytics, ads, or tracking SDKs.
  - Main privacy criterion: **NetMeter V0.1 has no INTERNET permission and cannot transmit application data to an Internet service.**

### V0.2 — Network information

- **Objective:** Show accurate current network information, and establish the unavailable-state pattern.
- **Features:** FR-NET-001..007, FR-DASH-005 (Network card live). `:feature:network`. Plan: [V0.2 Plan](v0.2-plan.md). *Changed 2026-10-05: no SSID/BSSID and no location (OD-019, ADR-0012); DataStore and FR-APP-004 moved to V0.4 (OD-020); FR-APP-006 moved to V0.3.*
- **Dependencies:** V0.1 architecture and design system. Pass-through use-case rule decided (ADR-0002 amendment, OD-021).
- **Risks:** RISK-005, RISK-012, RISK-013 (OEM variance), RISK-020..023 (OEM redaction, VPN, emulator transition tests).
- **Testing:** Fake network sources. Transitions (Wi-Fi ↔ mobile ↔ airplane). Device matrix API 29/33/36 in CI, the Galaxy S22 Ultra as the OEM device, and API 31/34/35 emulators as manual CI runs only (OD-022).
- **Exit criteria:** Correct values on Wi-Fi, mobile data, and airplane mode, and across transitions. No runtime permission requested. Only `ACCESS_NETWORK_STATE` and `ACCESS_WIFI_STATE` are added to the allowlist; INTERNET and location stay forbidden. No network callback remains when the screen is not visible.

### V0.3 — Live device traffic and Android-permitted usage statistics

- **Objective:** Live device-wide rates and per-app usage within Android's limits.
- **Features:** FR-TRAFFIC-001..005, FR-TRAFFIC-009, FR-DASH-006. `Clock` abstraction. `:feature:traffic`. Plan: [V0.3 Plan](v0.3-plan.md) (approved 2026-10-06, OD-023..031). Usage Access and launcher-app visibility: [ADR-0013](../08-decisions/0013-v0.3-usage-access-and-launcher-visibility.md); no `QUERY_ALL_PACKAGES`, no app-use history.
- **Dependencies:** The permission-rationale pattern (FR-APP-006, NFR-PERM-003), built in V0.3 for Usage Access onboarding (moved from V0.2).
- **Risks:** RISK-002 (Usage Access), RISK-006 (battery), bucket granularity.
- **Testing:** Sampling-math unit tests. Lifecycle tests proving no background sampling. Accuracy against system values (NFR-PERF-003). Battery check.
- **Exit criteria:** Live rates meet NFR-PERF-003. Zero background sampling. Clean degradation without Usage Access.
- **Status:** *Done 2026-10-07.* All exit criteria met ([V0.3 Release Readiness](v0.3-release-readiness.md)); tagged as `v0.3.0` (pre-release) after the final documentation is merged. Waiver W-V03-001: manual visual checks on API 29 and 33 deferred to V0.95. Carried to V0.4: DataStore (OD-020), OD-002 and OD-014, RISK-030 (intermittent local Lint crash), RISK-028 (VPN double counting, untested on a real VPN).

### V0.4 — Traffic history and persistence

- **Objective:** Local history with retention and user control over stored data.
- **Features:** FR-TRAFFIC-006..008, FR-APP-004, FR-APP-005. DataStore for settings (moved from V0.2, OD-020). Room in `:core:database` with exported schemas. WorkManager retention purge. CSV export via `FileProvider`. Keystore and database protection per OD-002.
- **Dependencies:** V0.3 data sources. OD-002 and OD-014 decided.
- **Carried from V0.3:** RISK-030 (watch the Lint crash; report it if it reaches CI), RISK-028 (VPN, still untested), and W-V03-001 (manual API 29/33 checks of the V0.3 screens, due at V0.95).
- **Risks:** RISK-018 (encryption decision), schema evolution, WorkManager scheduling limits.
- **Testing:** DAO and migration tests. Retention purge with a fake clock. 90-day dataset performance (NFR-PERF-004). Delete-all test.
- **Exit criteria:** Migrations tested. Retention enforced. Delete-all verified. Data inventory in the Privacy Architecture updated. Threat model revisited.
- **Status:** *Done 2026-10-08.* All exit criteria met ([V0.4 Release Readiness](v0.4-release-readiness.md)); tagged as `v0.4.0` (pre-release) after the final documentation is merged. As built: no WorkManager (purge and copy at app open, OD-034), export through Android's file picker instead of `FileProvider` (OD-035), file-based encryption only (OD-002). Waivers W-V03-001 and W-V04-001: manual visual checks on API 29 and 33 deferred to V0.95. Carried to V0.5: RISK-030 (watch the local Lint crash), RISK-028 (VPN double counting, untested on a real VPN), RISK-039 (midnight split, known limitation), the Gradle 9.8.1 upgrade (a separate change after the tag, SHA-256 from gradle.org's published checksums), the `QUERY_ALL_PACKAGES` revisit (OD-023, RISK-001), and OD-010 for the V0.5 targets.

### V0.5 — App security scanner and shared Finding model

- **Objective:** Explained, evidence-graded findings about installed apps, and the first Privacy Monitor stage.
- **Features:** FR-APPSEC-001..005. Finding model (FR-DETECT-001..003). Privacy Monitor capability view (FR-PRIVACY-001, -002, -007, -008). `:feature:appsecurity`, `:feature:privacy`.
- **Dependencies:** V0.4 persistence for findings. Platform spike confirming the Verify rows of the observability matrix.
- **Risks:** RISK-001 (`QUERY_ALL_PACKAGES`), RISK-007 (false positives), RISK-011 (stalkerware-policy perception), RISK-012.
- **Testing:** Rule unit tests with fixtures. Finding invariant tests. False-positive review on common apps. Language-rule review of every explanation.
- **Exit criteria:** Every finding is explained and classified. No Confirmed Threat without level-4 evidence. Play declaration draft for `QUERY_ALL_PACKAGES` ready.
- **Plan:** [V0.5 Plan](v0.5-plan.md), approved 2026-10-08 (OD-041..052, [ADR-0015](../08-decisions/0015-v0.5-app-scanning-and-package-visibility.md)). Targeted package visibility, level-1 findings only, marks stored (first Room migration), no background work, Gradle 9.8.1 as build step 1.
- **Status:** *Released 2026-10-10:* `v0.5.0` (pre-release), tag on `c84a19d` (the docs-final merge). All exit criteria met ([V0.5 Release Readiness](v0.5-release-readiness.md)). Waiver W-V05-001: manual visual checks on API 29 and 33 deferred to V0.95.

### V0.6 — Network security

- **Objective:** Wi-Fi network security observations, read passively while the user looks at them, with no new permission.
- **Features:** FR-NETSEC-001 (security type assessed on Android 12+), FR-NETSEC-002 (captive portal, Private DNS), FR-NETSEC-004 (findings NS-01..NS-04). `:feature:networksecurity`; the dashboard's Network Security card. *Changed 2026-10-11 (OD-056 option B, ADR-0016):* `INTERNET` is **not** added; FR-NETSEC-003 (LAN discovery) moves to the first version that needs `INTERNET` (V0.8 if VPN monitoring stays in scope), otherwise re-decided at V0.95 with targetSdk 37. No location permission (OD-057).
- **Dependencies:** V0.5 Finding model. V0.2 network sources.
- **Risks:** RISK-005 (local network permission, for the deferred discovery), RISK-053..055.
- **Testing:** [V0.6 Test Plan](../06-testing/v0.6-test-plan.md): rule and mapping unit tests, Wi-Fi data-source tests on API 29/33/36, screen tests, probe P18, P20, P21 on the phone.
- **Exit criteria:** FR-NETSEC-001, -002, -004 met; merged manifest identical to 0.5.0 except the version; `INTERNET` and location still forbidden; reads only while visible; threat model revisited.
- **Plan:** [V0.6 Plan](v0.6-plan.md), approved 2026-10-11 (OD-056..063, [ADR-0016](../08-decisions/0016-v0.6-network-security-and-internet.md)).
- **Status:** *Released 0.6.0 (2026-10-11):* `v0.6.0` (pre-release), tag on `9863613` (the docs-final merge). All exit criteria met ([V0.6 Release Readiness](v0.6-release-readiness.md)). Waiver W-V06-001: manual visual checks on API 29 and 33 deferred to V0.95.

### V0.7 — Detection engine and alert center

- **Objective:** One rule engine for all findings, an in-app alert center, and the Privacy Monitor correlation stage.
- **Features:** `:core:detection` (pure JVM): rules → evidence → classification → explanation, deduplication, escalation (FR-DETECT-004..007). FR-ALERT-001..003. FR-PRIVACY-004. Migrates V0.5/V0.6 rules into the engine (the Finding model stays in `:core:domain`). `:feature:alerts`, `:core:findingui`. **FR-PRIVACY-003 deferred** (OD-070): re-evaluated in V0.8 or later; not committed.
- **Dependencies:** V0.5 Finding model, V0.4 history, V0.6 network findings.
- **Risks:** RISK-007 (classification drift and false positives), explanation quality.
- **Testing:** Table-driven rule tests. Golden explanation tests. Escalation property tests.
- **Exit criteria:** At least 90% unit coverage of the engine. Every alert traceable to evidence.
- **Plan:** [V0.7 Plan](v0.7-plan.md), approved 2026-10-11 (OD-066..076, [ADR-0017](../08-decisions/0017-v0.7-detection-engine-and-alert-center.md)).
- **Status:** *Released 0.7.0 (2026-10-13):* pull request #33 squash-merged as `52cdd8a` "plan: start V0.7 (detection engine and alert center) (#33)" (GitHub pre-filled the title; planned "V0.7: Detection engine and alert center (#33)"); tag `v0.7.0` (pre-release) pending, made only by the tagging guard on the docs-final merge. All exit criteria met ([V0.7 Release Readiness](v0.7-release-readiness.md)). Waiver W-V07-001: manual visual checks on API 29 and 33 deferred to V0.95. Carried to V0.95: NFR-PERF-007 on a release build, OD-078 (V0.7 Release Readiness, section 7).

### V0.8 — Optional, experimental VpnService monitoring

- **Objective:** Opt-in, metadata-only connection monitoring, behind a build flag. Must not block V1.0.
- **Features:** FR-VPN-001..006, FR-PRIVACY-005. `:core:vpn`. *Decided 2026-10-14 (OD-079, [ADR-0018](../08-decisions/0018-v0.8-vpn-spike-default-defer.md)):* **V0.8 is a spike**: probes on the phone and a verdict, no product code. Every VPN shape needs `INTERNET` (forwarding needs sockets). The default verdict is **D** (VPN monitoring deferred past V1.0, OD-003 "excluded from V1.0"); a DNS-only VPN (C) only if every criterion passes and the owner then approves an experimental flavor. FR-NETSEC-003 stays deferred to V0.95 (OD-086); FR-PRIVACY-003 until after V1.0 (OD-087).
- **Dependencies:** V0.7 engine. V0.4 storage. OD-003 governs release inclusion.
- **Risks (high):** RISK-003 (Play VpnService policy), RISK-004 (technical: one VPN at a time, throughput, battery, IPv6, QUIC, DNS-over-HTTPS visibility, FGS type).
- **Testing:** Throughput and battery benchmarks (NFR-PERF-005, NFR-BATTERY-004). Packet-parser fuzzing. Long-run stability. Always-on and lockdown modes. Conflict with another VPN.
- **Exit criteria:** No browsing regression beyond NFR-PERF-005. Privacy review approves metadata-only capture. If not met, the flag stays off for release and OD-003 is closed as "excluded from V1.0". *Spike exit (2026-10-14):* the verdict recorded with its probe numbers ([V0.8 Plan](v0.8-plan.md) §12.1).
- **Plan:** [V0.8 Plan](v0.8-plan.md), approved 2026-10-14 as a spike (OD-079, OD-086, OD-087); closed 2026-10-14 with verdict D (OD-080..085 closed as not applicable).
- **Status:** *Closed as a spike, verdict D (2026-10-14).* P26 (DNS app attribution, tested first) wasn't measurable: the tunnel was not established in the last of three attempts ([V0.8 Plan](v0.8-plan.md) §9.1). **VPN monitoring is not part of V1.0:** OD-003 closed as "excluded from V1.0"; FR-VPN-001..006 and FR-PRIVACY-005 move to after V1.0, not committed. FR-NETSEC-003 stays at V0.95 (OD-086); FR-PRIVACY-003 after V1.0 (OD-087). No version bump.

### V0.9 — Notifications and behavioral baseline

- **Objective:** Detect deviations from each app's own normal behaviour, and notify only about what matters. *Decided 2026-10-14 (OD-088, OD-089, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)): no notifications in V0.9; an in-app "New since your last visit" digest instead.*
- **Features:** FR-BASELINE-001..004 (daily background volume only; time of day deferred past V0.9, OD-091), FR-PRIVACY-006 (rule B-01), the in-app digest (OD-096). FR-ALERT-004, -005 moved to after V1.0, not committed (OD-089). No new permission, no background work.
- **Dependencies:** V0.4 history, V0.7 engine. (No destination data: V0.8 closed with verdict D.)
- **Risks:** RISK-007 (false positives), RISK-006 (battery: no background work in V0.9), RISK-067..070.
- **Testing:** Replay tests on synthetic datasets. False-positive budget (NFR-TRUST-002, as replaced by OD-094). Probes P33..P35. No background work (source gate). [V0.9 Test Plan](../06-testing/v0.9-test-plan.md).
- **Exit criteria:** NFR-TRUST-002 (as replaced) met. Battery budget NFR-BATTERY-003 met (no background work). Scan cold median ≤ 1 s with the baseline. Merged release manifest = 0.7.0 except the version.
- **Plan:** [V0.9 Plan](v0.9-plan.md), approved 2026-10-14 (OD-088..098).
- **Status:** *Released 0.9.0 (2026-10-16):* pull request #43 squash-merged as `51d32ef` "plan: start V0.9 (behavioral baseline) (#43)" (GitHub pre-filled the title, as for #33); tag `v0.9.0` (pre-release) pending, made only by the tagging guard on the docs-final merge. All exit criteria met ([V0.9 Release Readiness](v0.9-release-readiness.md)), with two deviations accepted by the owner: the Secure Folder release upgrade wasn't possible (covered by the real upgrade of user 0, CI, and the release build on migrated data) and the 24-hour `batterystats` run was accepted without the run, on design evidence. Waiver W-V09-001 (approved by the owner, 2026-10-16): manual visual checks on API 29 and 33 deferred to V0.95. Final CI green on the last code commit (step 9), API 29, 33, and 36.

### V0.95 — Release candidate and production hardening

- **Objective:** Production quality and Play compliance.
- **Features:** Accessibility audit. Performance budgets (NFR-PERF-001, -002). Data Safety declaration. Privacy policy. Restricted-permission declarations (no VPN declaration: VPN monitoring is not in V1.0). A Play test track (closed testing with 12+ testers for a personal account; an internal or closed test for an organization account; OD-006, OD-108). Target SDK 37 (OD-100).
- **Dependencies:** All features frozen. OD-006, OD-007, OD-011, OD-016 decided. FR-NETSEC-003 re-decided 2026-10-16: **after V1.0, not committed** (OD-102; no `INTERNET` in V1.0). *Decided 2026-10-16 ([ADR-0020](../08-decisions/0020-v0.95-target-37-play-signing-no-internet.md)):* OD-007, OD-010, OD-011, OD-013, OD-016, OD-017, OD-018; **OD-006 still open** (every Play step waits on it, the code track doesn't).
- **Risks:** RISK-008, RISK-009, RISK-010.
- **Carried from V0.5–V0.9** ([V0.9 Release Readiness](v0.9-release-readiness.md), section 7):
  - the manual visual checks on API 29 and 33 (W-V03-001 … W-V07-001, and W-V09-001, approved by the owner on 2026-10-16);
  - the release-build scan time (NFR-PERF-007);
  - the OD-078 naming review ("Security Alerts", app-row titles, B-01 included);
  - RISK-054 ("no network findings" read as safe);
  - FR-NETSEC-003 (OD-086);
  - a schema migration executed by an R8 release build on a device;
  - the measured 24-hour `batterystats` run (optional, OD-095 note);
  - the release log check split by NetMeter's own tags and framework tags;
  - release signing (OD-016).
- **Testing:** Full regression on the reference phone and the emulators (API 29, 33, 37, and one with Google Play). Release-build smoke tests. Accessibility audit. Performance measurements on a release-like `benchmark` build (no Macrobenchmark, OD-105). [V0.95 Test Plan](../06-testing/v0.95-test-plan.md).
- **Exit criteria:** No open P0/P1 defects. Compliance documents complete (NFR-COMPLY-001). Closed-testing requirements met. The manual visual checks deferred from V0.1 under waiver W-002 have passed on API 29 and API 33: release smoke test (TC-V01-019), edge-to-edge (TC-V01-020), predictive back (TC-V01-021), and theme with the fallback palette on API 29 and dynamic color on API 33 (TC-V01-023), with their V0.95 equivalents. The manual visual checks of the Network screen deferred from V0.2 under waiver W-V02-001 have passed on API 29 and API 33 (TC-V02-014 and the visual part of TC-V02-006, with their V0.95 equivalents). The manual visual checks deferred under W-V03-001, W-V04-001, W-V05-001, W-V06-001, W-V07-001, and W-V09-001 have passed on API 29 and API 33 (TC-V095-009). The Play test track done, conditional on OD-006 (OD-108).
- **Plan:** [V0.95 Plan](v0.95-plan.md), approved 2026-10-16.
- **Status:** *Code track released 0.95.0 (2026-10-20):* pull request #56 squash-merged as `e21b533` "plan: start V0.95 (release candidate and production hardening) (#56)" (title edited as planned); tag `v0.95.0` (pre-release) pending, made only by the tagging guard on the docs-final merge. The code-track exit criteria are met ([V0.95 Release Readiness](v0.95-release-readiness.md)): target SDK 37, the accessibility audit (Switch Access not run), the performance targets on a release-like build (242 ms, 1.19–1.74 %, 496.5 ms), every waiver W-002 … W-V09-001 closed, the log check by tag, the merged manifest and dependencies, and the R8 release upgrade on an emulator; the 24-hour run not run (optional, OD-106). Final CI green on API 29, 33, 37 (manual run) and 36, 37 (#56); API 37 a required check from 0.95.0. **Play track open:** the signed build, the published policy and filed forms, and the Play test track wait on OD-006 (the organization TeckFlame LLC, a D-U-N-S number, the Play account), OD-011, and OD-016; they remain V0.95's last exit criteria after the tag (OD-099).

- **V0.95.1 (0.95.1, released 2026-10-21):** the product renamed **NetLucid** and the application ID `com.teckflame.netlucid` (OD-013: an app named NetMeter exists on Google Play), before the first upload; on the S22 NetLucid replaces the old app with fresh data (the old data not needed) ([V0.95.1 Plan](v0.95.1-plan.md), [ADR-0021](../08-decisions/0021-v0.95.1-netlucid-application-id.md)). The owner's name check (Google Play, USPTO) passed on 2026-10-21 (not a legal clearance; OD-013 closed). Pull request #70 squash-merged as `3ee4d1a` "plan: start V0.95.1 (rename to NetLucid) (#70)"; the docs-final pull request #71 squash-merged as `35608f9`; **tag `v0.95.1`** (annotated, made by the tagging guard on `35608f9`, "NetLucid 0.95.1: Rename to NetLucid", 2026-10-22); the GitHub pre-release "NetLucid 0.95.1" published with no attachments; the branches deleted ([V0.95.1 Release Readiness](v0.95.1-release-readiness.md); owner, 2026-10-22).

### V0.96 — Brand and polish

- **Objective:** Give NetLucid its brand and fix the UI/UX findings of the CI screenshot review before the first Play upload (P4).
- **Features:** The NetLucid color scheme (seed `#0B6E79`) on every Android version, dynamic color removed (FR-APP-002 amended by [ADR-0022](../08-decisions/0022-v0.96-brand-color-scheme.md), Accepted 2026-10-26); the app icon "Graph N" with a themed (monochrome) layer; a launch screen on Android 12+ from platform attributes (no new dependency); the [V0.96 UI Polish Review](../05-design/v0.96-ui-polish-review.md)'s findings UX-01 … UX-23 (number and unit kept together, the dashboard's hierarchy, finding details with a header card, collapsible explanations, one button rule, About in sections, a Settings header); the Play graphics. Version 0.96.0 (9600).
- **Dependencies:** V0.95.1 released. No new permission, component, dependency, or background work.
- **Risks:** RISK-011; RISK-085 … RISK-090 (golden-text churn, accessibility regressions, brand contrast, icon legibility, scope creep delaying P4, remembered UI state and Delete all data).
- **Testing:** TC-V096-001 … -016: CI (the required checks, the manual run on API 29, 33, 37 with screenshots in light, dark, and 200 %), the screenshot review, the phone check on the S22.
- **Exit criteria:** [V0.96 Plan](v0.96-plan.md) §6.
- **Plan:** [V0.96 Plan](v0.96-plan.md), step 1 done (the owner's review 2026-10-22). *Approved (owner, 2026-10-22; decision 5, OD-099):* the first Play upload (P4) carries 0.96.0 or later instead of 0.95.x.
- **V0.96 (0.96.0, released 2026-10-26):** the NetLucid brand (the "Graph N" icon with its themed layer, the launch screen, the Lucid Teal scheme on every Android version) and the UI Polish Review's findings UX-01 … UX-23; CI green on API 29, 33, 37 with the screenshot review passed, the phone check on the S22 passed, the Play graphics approved (2026-10-25). Pull request #72 squash-merged as `c223f0a` "plan: start V0.96 (brand and polish) (#72)"; the docs-final pull request next; **tag `v0.96.0` pending** (made by the tagging guard on the docs-final merge) ([V0.96 Release Readiness](v0.96-release-readiness.md)).

### V1.0 — Google Play production release

- **Objective:** Public release on Google Play.
- **Features:** Play App Signing. Staged rollout. Release notes. Support channel (OD-011).
- **Dependencies:** V0.95 exit. NFR-COMPLY-002 (target API requirement in force).
- **Risks:** Play review rejection (RISK-001, -010, -011; RISK-003 closed: no VPN in V1.0).
- **Testing:** Pre-launch report review. Smoke test of the production build from Play.
- **Exit criteria:** Play review approved. Stability tracked through Play Console vitals only, with no in-app telemetry.
