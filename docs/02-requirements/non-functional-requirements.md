# Non-Functional Requirements

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

Conventions are defined in the [SRS](system-requirements-specification.md#4-requirement-attributes). Numeric targets marked **(proposed)** are not yet approved. They are tracked as OD-010 in the [Open Decisions log](../07-release/open-decisions.md).

## NFR-PRIVACY

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-PRIVACY-001 | The following shall not leave the device by default: browsing history, raw network traffic, installed-app inventory, security events and findings, behavioral baselines, network history, app activity history. | Local-first ([ADR-0009](../08-decisions/0009-local-first-privacy-architecture.md)). | V0.1 | M | I, T |
| NFR-PRIVACY-002 | The app shall contain no analytics, advertising, telemetry, attribution, remote-configuration, or crash-reporting SDK. | [ADR-0005](../08-decisions/0005-no-third-party-analytics-or-telemetry.md). | V0.1 | M | I, T |
| NFR-PRIVACY-003 | V0.1 shall not declare the INTERNET permission and shall be unable to transmit application data to an Internet service. | [ADR-0006](../08-decisions/0006-no-internet-permission-in-v0.1.md). | V0.1 | M | T |
| NFR-PRIVACY-004 | Android cloud backup and device-to-device transfer of app data shall be disabled. | Backup would upload local data to the user's cloud account ([ADR-0007](../08-decisions/0007-android-backup-disabled.md)). | V0.1 | M | I, T |
| NFR-PRIVACY-005 | Any feature that transmits data off the device shall first pass the [external transmission gate](../04-security-privacy/privacy-architecture.md#external-transmission-gate): documented technical reason, privacy review, data classification, disclosure and consent where required, and an ADR. | Controlled exceptions only. | V0.1 | M | I |
| NFR-PRIVACY-006 | Monitoring shall never run hidden. Monitoring that continues while the app is not visible shall show a persistent notification and be stoppable by the user. | No hidden monitoring. | V0.1 | M | I, D |
| NFR-PRIVACY-007 | Each feature shall collect only the data its requirements need. VPN monitoring shall never store packet payloads. | Data minimisation. | V0.1 | M | I |
| NFR-PRIVACY-008 | Stored activity data shall have a retention limit and shall be deletable by the user. | Data minimisation and user control. | V0.4 | M | T |
| NFR-PRIVACY-009 | Every in-app and store privacy statement (About screen, dashboard banner, Play Data Safety, privacy policy) shall be accurate for the version it ships with. | Trust and policy compliance. | V0.1 | M | I |

## NFR-SECURITY

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-SECURITY-001 | Cleartext network traffic shall be disabled in the manifest and network security configuration. | Defence in depth before any network use. | V0.1 | M | I, T |
| NFR-SECURITY-002 | Only the launcher activity and allowlisted, permission-protected library components shall be exported. Each exported component shall be listed in the documented [exported-component allowlist](../04-security-privacy/security-architecture.md#v01-manifest-allowlists) with its reason and protecting permission. | Minimal attack surface. Libraries can add exported components. | V0.1 | M | T |
| NFR-SECURITY-003 | Release builds shall be non-debuggable and shrunk and obfuscated with R8. | Hardening and size. | V0.1 | M | T |
| NFR-SECURITY-004 | CI shall fail if the merged release manifest contains a `<uses-permission>` that is not in the documented [permission allowlist](../04-security-privacy/security-architecture.md#v01-manifest-allowlists) for the current version. | Libraries can add permissions silently. | V0.1 | M | T |
| NFR-SECURITY-005 | Secrets and keys created by the app shall be generated and stored in the Android Keystore. *V0.4 creates no secret or key (OD-002: file-based encryption only), so this applies from the first secret.* | Platform-backed key protection. | V0.4 | M | I |
| NFR-SECURITY-006 | Local databases shall be protected according to the encryption decision OD-002. | Protects DC-3/DC-4 data at rest. | V0.4 | M | I, T |
| NFR-SECURITY-007 | All dependency and plugin versions shall be pinned in the version catalog, and the Gradle wrapper shall be validated in CI. | Supply-chain integrity. | V0.1 | M | I |
| NFR-SECURITY-008 | The app shall not load code dynamically and shall not render untrusted web content. | Removes common Android attack classes. | V0.1 | M | I |
| NFR-SECURITY-009 | Logs shall not contain DC-3 or DC-4 data, and verbose/debug logging shall be removed from release builds. | Logs are readable through bug reports. | V0.1 | M | I |
| NFR-SECURITY-010 | Release signing keys shall never be stored in the repository. | Key protection. | V0.1 | M | I |

## NFR-PERM

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-PERM-001 | Every permission and special access shall trace to a requirement, have an entry in the [Permissions Strategy](../04-security-privacy/permissions-strategy.md), and be introduced with an ADR. | Avoid unnecessary permissions. | V0.1 | M | I |
| NFR-PERM-002 | V0.1 shall have no permissions except an explicit, documented CI allowlist. INTERNET and all dangerous, special-access, and other sensitive permissions are forbidden. | Walking skeleton scope. Library-added entries are allowed only when documented. | V0.1 | M | T |
| NFR-PERM-003 | Permissions shall be requested in context, after a rationale, and denial shall leave the rest of the app working. *Moved from V0.2 to V0.3 on 2026-10-05: V0.2 requests no runtime permission.* | User trust and Play policy. | V0.3 | M | T |

## NFR-PERF

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-PERF-001 | Cold start to first dashboard frame shall be at most 1.5 s on the reference mid-range device. *Confirmed (OD-010, V0.95 Plan §15, 2026-10-16). V0.95 step 6 (2026-10-18): `am start -W` `TotalTime` median 242 ms of 5 on the `benchmark` build (release-like). **Limitation:** measured on the Galaxy S22 Ultra, a flagship, not a mid-range device (OD-018 closed: no other device); not a measured pass on a mid-range device.* | Responsiveness. | V0.95 | S | A |
| NFR-PERF-002 | Slow (janky) frames shall be under 5% while scrolling primary screens. *Confirmed (OD-010, V0.95 Plan §15). V0.95 step 6 (2026-10-18, `benchmark` build, S22 Ultra, `dumpsys gfxinfo`): 1.19–1.74 % on Dashboard, App Security, Privacy Monitor, Security Alerts, App usage, and Usage history.* | Smooth UI. | V0.95 | S | A |
| NFR-PERF-003 | Live traffic rates shall be consistent with Android's device counters: (a) the sum of displayed rate × sampling interval equals the session total computed from the counters (JVM test, exact); (b) during a known-size download on the reference device, the session total is at least the file size and at most 5% above it plus the measured idle traffic. *Test method decided 2026-10-06 (OD-029); the 5% value stays proposed under OD-010.* | Accuracy (G-01). | V0.3 | S | T, A |
| NFR-PERF-004 | History screens shall load 90 days of per-app data in at most 500 ms on the reference device **(proposed)**. | Usability at scale. | V0.4 | S | A |
| NFR-PERF-005 | VPN monitoring shall reduce download throughput by at most 10% versus no VPN on the reference device and network **(proposed)**. *V0.8 spike (2026-10-14): measured by probe P32; the spike's own DNS-only limits are K3 (≤ 10 ms median, ≤ 50 ms p95 per lookup, 0 failures, OD-079).* | Must not degrade browsing. | After V1.0 (not committed) (V0.8 spike verdict D) | M | A |
| NFR-PERF-006 | Blocking I/O and computation shall never run on the main thread. | ANR prevention. | V0.1 | M | I, T |
| NFR-PERF-007 | A full app scan (all visible packages, special access, and rules) shall finish within 1 s on the reference device, median of 10. *Confirmed (OD-010, V0.95 Plan §15). V0.95 step 6 (2026-10-18): median 496.5 ms of 10 cold scans on the `benchmark` build (release-like), S22 Ultra, read from the `android.os.Trace` sections of a `perfetto` capture.* | App Security and Privacy Monitor open without a long wait. | V0.5 | S | A |

## NFR-BATTERY

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-BATTERY-001 | Through V0.5 the app shall perform no background work (still true through V0.7; V0.8 was a spike and added none, [ADR-0018](../08-decisions/0018-v0.8-vpn-spike-default-defer.md); *2026-10-14:* V0.9 adds no background work either: the baseline is computed in the scans of visible screens, OD-088, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)). From V0.4, copying usage history and deleting expired history run only while NetLucid is open, never on a schedule (OD-034). From V0.5, app scans run only while App Security or Privacy Monitor is visible, and NetLucid registers no package-change receiver (OD-047). Live sampling and network callbacks shall stop when their screen is not visible: from V0.2, no network callback registered by NetLucid remains 5 seconds after the screen stops being visible (checked with `dumpsys connectivity`). From V0.3, `TrafficStats` sampling stops within 5 seconds after the last screen that shows it stops being visible, and NetLucid schedules no alarm or job and registers no usage callback or app-op listener (checked by lifecycle tests and `dumpsys`). *(Refined 2026-10-05, 2026-10-06, 2026-10-07, and 2026-10-08.)* | Battery and no hidden monitoring. | V0.1 | M | T |
| NFR-BATTERY-002 | Deferred background work, if any is added after V1.0, shall use a platform scheduler with battery-friendly constraints, chosen with its own ADR. *Moved from V0.4 to V0.9 on 2026-10-07 (OD-034): V0.4 has no background work; the retention purge runs when NetMeter is opened.* *Amended 2026-10-14 (OD-088, OD-093, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)): V0.9 has no deferred background work (baselines are computed on demand in visible scans), and WorkManager is not a dependency of NetMeter and isn't planned; if a scheduled check is ever added after V1.0 (option C, not committed), its mechanism is decided then with its own ADR. Was: "Deferred background work (baseline updates, and any later scheduled purge) shall use WorkManager with battery-friendly constraints."* | Platform-sanctioned scheduling. | After V1.0 (not committed) | M | I |
| NFR-BATTERY-003 | With VPN monitoring off, the app shall add no measurable battery drain beyond scheduled jobs. Daily battery attribution shall be at most 1% on the reference device **(proposed)**. *Measurement 2026-10-14 (OD-095): no background work (source gate `verifyNoBackgroundScheduling`, OD-097, and the phone procedure) and 24-hour `batterystats` with NetMeter not opened: estimated drain ≈ 0, ≤ 1 % of capacity.* | Battery budget. | V0.9 | S | A |
| NFR-BATTERY-004 | With VPN monitoring on, additional battery use shall be at most 5% per day of typical use **(proposed)**. *V0.8 spike (2026-10-14): the verdict uses a stricter 3 % per day (K4, `batterystats` over 8 hours, OD-079).* | Feasibility of the VPN feature. | After V1.0 (not committed) (V0.8 spike verdict D) | S | A |

## NFR-COMPAT

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-COMPAT-001 | The app shall support Android 10 (API 29) through Android 16 (API 36), with minSdk 29, targetSdk 36, and compileSdk 37. *Amended 2026-10-04: compileSdk raised from 36 to 37. compileSdk affects only compile-time API visibility. Runtime behaviour and Google Play requirements follow targetSdk.* *Amended 2026-10-16 (OD-100, [ADR-0020](../08-decisions/0020-v0.95-target-37-play-signing-no-internet.md)): from V0.95 (step 3) targetSdk 37, and the supported range through Android 17 (API 37).* | [ADR-0004](../08-decisions/0004-minsdk-29-targetsdk-36.md). | V0.1 | M | T |
| NFR-COMPAT-002 | The app shall display edge-to-edge with correct inset handling and support predictive back. | Enforced by targetSdk 36. | V0.1 | M | D |
| NFR-COMPAT-003 | Each version shall be verified on at least API 29, 33, and 36. | Covers the minimum, a mid-range, and the target level. | V0.1 | M | T |
| NFR-COMPAT-004 | When an API is unavailable or restricted on a device (API level, OEM change), the feature shall show an "unavailable on this device" state instead of failing. | OEM variance. | V0.2 | M | T |
| NFR-COMPAT-005 | The app shall preserve UI state across configuration changes and process death. | Android lifecycle. | V0.1 | M | T |

## NFR-A11Y

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-A11Y-001 | All interactive and informational elements shall have meaningful TalkBack descriptions. | Screen-reader users. | V0.1 | M | T, D |
| NFR-A11Y-002 | Screens shall remain usable at 200% font scale without clipped or overlapping text. | Low-vision users. | V0.1 | M | D |
| NFR-A11Y-003 | Text and essential graphics shall meet WCAG 2.1 AA contrast in light and dark themes. | Readability. | V0.1 | M | I |
| NFR-A11Y-004 | Touch targets shall be at least 48×48 dp. | Motor accessibility. | V0.1 | M | T |
| NFR-A11Y-005 | Status and classification shall never be conveyed by color alone. | Color-blind users. | V0.1 | M | I |

## NFR-MAINT

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-MAINT-001 | Android Lint and detekt shall report no errors, and no new warnings without a recorded suppression reason. | Code quality. | V0.1 | M | T |
| NFR-MAINT-002 | Line coverage shall be at least 80% for domain and ViewModel code and at least 90% for the detection engine. | Confidence in logic. | V0.1 | M | A |
| NFR-MAINT-003 | Domain code shall live in pure Kotlin/JVM modules with no Android dependencies, and module dependencies shall follow the [dependency rules](../03-architecture/component-architecture.md#dependency-rules). | Testability and isolation. | V0.1 | M | T |
| NFR-MAINT-004 | Composables shall contain no business logic. Each ViewModel shall expose a single `StateFlow` UI state, and asynchronous work shall use coroutines with injected dispatchers. | Separation of UI and logic. | V0.1 | M | I |
| NFR-MAINT-005 | Dependencies shall be provided with Hilt; classes shall not construct their own collaborators except simple value objects. | Testability ([ADR-0003](../08-decisions/0003-hilt-dependency-injection.md)). | V0.1 | M | I, T |
| NFR-MAINT-006 | No interface, module, or wrapper shall be added without a current or near-term purpose stated in the pull request description or an ADR. | Practical architecture. | V0.1 | M | I |

## NFR-BUILD

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-BUILD-001 | A clean clone shall build and run unit tests with a single Gradle command using the Gradle wrapper and a documented JDK. | Onboarding and CI. | V0.1 | M | T |
| NFR-BUILD-002 | GitHub Actions CI shall run on every pull request and on main: lint, detekt, unit tests, debug build, R8 release build, merged-manifest permission and export checks, and dependency denylist check. | Enforced quality and privacy gates. | V0.1 | M | T |

## NFR-L10N

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-L10N-001 | The app shall be English only through V1.0, and all user-facing strings shall be in Android string resources. | [ADR-0010](../08-decisions/0010-english-only-through-v1.md). | V0.1 | M | T |

## NFR-TRUST

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-TRUST-001 | User-facing security and privacy text shall be evidence-based and shall follow the [language rules](../05-design/design-principles.md#language-rules). | False alarms damage trust and violate Play deceptive-behaviour policy. | V0.1 | M | I |
| NFR-TRUST-002 | Deviation and correlation findings shall stay within a false-positive budget measured three ways: (a) on synthetic replay series (stable, weekly, growth, spikes, step change, new app, gaps, reinstall, signer change, sporadic traffic), no B finding on a series labelled "should not flag" and a flag within 3 days on every series labelled "should flag"; (b) on the reference phone's installed apps, no finding above Suspicious, at most 15 findings in total and at most 3 B findings, with the owner's verdict per rule; (c) on a replay of the reference phone's stored history, at most 1 B-01 finding per 30 days per 10 apps with a baseline **(proposed)**. *Replaced 2026-10-14 (OD-094, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)); was: "On the reference set of the 100 most-installed Play apps, no finding shall be High Risk or Confirmed Threat and at most 5% of apps shall have a Suspicious finding", which a sole developer can't measure on one phone.* | False-positive budget. | V0.9 | M | A |
| NFR-TRUST-003 | The app shall never display simulated, placeholder, or sample monitoring data as if real. | Honest availability. | V0.1 | M | I |

## NFR-COMPLY

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| NFR-COMPLY-001 | Before production release the app shall have a published privacy policy, an accurate Data Safety declaration, and every Play permission declaration it needs. | Play requirement. | V0.95 | M | I |
| NFR-COMPLY-002 | The released app shall meet Google Play's target API requirement in force on its release date (OD-007). | Play requirement. | V1.0 | M | I |
| NFR-COMPLY-003 | Each third-party dependency shall have an entry in the [dependency register](../04-security-privacy/third-party-dependencies.md) and a compatible license. | Rules on third-party code. | V0.1 | M | I |
