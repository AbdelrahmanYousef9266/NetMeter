# Requirements Traceability Matrix (RTM)

> **Status:** Living · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-11

Chain: **Requirement → Design → Implementation → Test → Release.** ID formats are defined in the [SRS](system-requirements-specification.md#3-requirement-identifiers).

- **Design** cites components (CMP), screens (UI-SCR), and controls (SEC-CTRL, PRIV-CTRL).
- **Implementation** is filled with module and class when code exists. It is `TBD` until then.
- **Test** cites test cases, or `I` (inspection) when no executable test applies. Later versions show `TBD` until their test plan exists.
- **Release** is the version tag in which the requirement was first verified. It is empty until release.
- **Status:** Draft → Approved → Implemented → Verified.

How the V0.1 implementation and tests will be produced is described in the [V0.1 Implementation Plan](../07-release/v0.1-implementation-plan.md).

## V0.1

Filled in at build-order step 15 (2026-10-04). Paths are module plus class or file; all Kotlin is under `com.teckflame.netmeter`.

**Where each test runs:** **JVM** = unit test in `./gradlew build` (locally and in the CI Checks job). **CI** = Gradle verification task in `./gradlew build` (CI Checks job). **Device** = instrumented test on the Galaxy S22 Ultra, API 36. **CI-emu** = instrumented test on the CI API 36 emulator (`aosp_atd`). **M** = manual procedure. **I** = inspection.
**Result marks:** ✓ passed, ⏳ not yet executed, ✗ not implemented.
**Status:** *Verified* = every listed test or inspection has passed. Rows marked W-002 passed on API 36 and in the automated suite on API 29 and 33; their manual checks on API 29 and 33 are deferred to V0.95 under the accepted waiver W-002. **Release:** `v0.1.0` for every V0.1 requirement (final evidence recorded 2026-10-05).

| Requirement | Source | Design | Implementation | Test (where, result) | Release | Status |
|---|---|---|---|---|---|---|
| FR-DASH-001 | US-001, UC-01 | CMP-FEAT-DASHBOARD, CMP-DOMAIN, CMP-DATA, UI-SCR-001 | `:core:domain` `ProductArea`, `ProductAreaId`, `GetDashboardModulesUseCase`; `:core:data` `StaticProductAreaSource`, `DefaultDashboardRepository`; `:feature:dashboard` `DashboardScreen`, `ProductAreaCard`, `ProductAreaPresentation` | TC-V01-001 (JVM ✓), -002 (JVM ✓), -005 (Device ✓, CI-emu ✓) | v0.1.0 | Verified |
| FR-DASH-002 | US-001, UC-01 | UI-SCR-001 | `:core:domain` `Availability`, `ReleaseVersion`; `:core:data` `StaticProductAreaSource`; `:feature:dashboard` `ProductAreaCard` ("Planned for V0.x" label) | TC-V01-002 (JVM ✓), -005 (Device ✓, CI-emu ✓), -006 (Device ✓, CI-emu ✓; manual review M ✓) | v0.1.0 | Verified |
| FR-DASH-003 | UC-01 | CMP-FEAT-DASHBOARD, UI-SCR-001 | `:feature:dashboard` `DashboardViewModel`, `DashboardUiState`, `DashboardScreen` (loading, error, retry) | TC-V01-003 (JVM ✓), -004 (JVM ✓) | v0.1.0 | Verified |
| FR-DASH-004 | US-002, UC-01 | UI-SCR-001, PRIV-CTRL-008 | `:feature:dashboard` `PrivacyBanner`, `res/values/strings.xml` | TC-V01-007 (Device ✓, CI-emu ✓) | v0.1.0 | Verified |
| FR-APP-001 | UC-02 | CMP-APP, CMP-FEAT-SETTINGS, UI-SCR-002 | `:app` `MainActivity`, `navigation/NetMeterNavHost`; `:feature:dashboard` `DashboardDestination`; `:feature:settings` `SettingsNavigation`, `SettingsScreen`; `:core:designsystem` `NetMeterTopAppBar` | TC-V01-008 (Device ✓, CI-emu ✓) | v0.1.0 | Verified |
| FR-APP-002 | — | CMP-DESIGNSYSTEM | `:core:designsystem` `theme/Theme.kt` (`NetMeterTheme`, dynamic color on 12+), `theme/Color.kt` (fallback palettes); `:app` `res/values/themes.xml` | TC-V01-023 (M: API 36 ✓; API 29 and 33 deferred to V0.95, W-002) | v0.1.0 | Verified (API 29 and 33 manual part deferred to V0.95, W-002) |
| FR-APP-003 | US-002, US-003, UC-02 | UI-SCR-003 | `:feature:settings` `AboutPrivacyScreen`, `license/OpenSourceLicense.kt`, `res/values/licenses.xml`, `licenses_text.xml`; version from `:app` `BuildConfig` via `SettingsNavigation` | TC-V01-009 (Device ✓, CI-emu ✓), TC-V01-016 license list (M ✓ 2026-10-04; strengthened `licenseListCoversEveryBundledComponent`: Device ✓, CI-emu ✓); V0.4 step 11 (2026-10-08): license check of the 26 added modules found `datastore-preferences-external-protobuf` under BSD-3-Clause, added as "Protocol Buffers" with the BSD 3-Clause License (11 entries; Device ✓ `:feature:settings` 15/15 and by hand, 2026-10-08) | v0.1.0 | Verified |
| NFR-PRIVACY-001 | — | PRIV-CTRL-001, -002, -006 | No INTERNET (`:app` `AndroidManifest.xml`), no storage or network code in V0.1, dependency denylist | TC-V01-010 (CI ✓), -013 (Device ✓, CI-emu ✓), -015 (CI ✓) | v0.1.0 | Verified |
| NFR-PRIVACY-002 | — | PRIV-CTRL-002, SEC-CTRL-005 | `config/dependencies/denylist.txt`; `build-logic` `DependencyDenylist.kt`, `verifyReleaseDependencyDenylist` | TC-V01-015 (CI ✓), -016 (M ✓ 2026-10-04) | v0.1.0 | Verified |
| NFR-PRIVACY-003 | — | PRIV-CTRL-001, SEC-CTRL-001 | `:app` `AndroidManifest.xml` (no `<uses-permission>`); `build-logic` `ManifestVerification.kt` (INTERNET hard-coded as forbidden); `config/manifest/forbidden-permissions.txt` | TC-V01-010 (CI ✓ including INTERNET fixture tests; negative INTERNET [pull request #2](https://github.com/AbdelrahmanYousef9266/NetMeter/pull/2) failed Checks as expected ✓), -013 (Device ✓, CI-emu ✓), -014 (M ✓) | v0.1.0 | Verified |
| NFR-PRIVACY-004 | — | PRIV-CTRL-003 | `:app` `AndroidManifest.xml` (`allowBackup="false"`), `res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml`; manifest check; from V0.4 `verifyReleaseBackupRules` (rule contents) | TC-V01-011 (CI ✓), TC-V04-017 (build ✓ `BackupRulesVerificationTest` 5, APK inspected; Device ✓ no `ALLOW_BACKUP`, `bmgr backupnow` "Backup is not allowed") | v0.1.0 | Verified |
| NFR-PRIVACY-005 | — | PRIV-CTRL-006 | — (no feature transmits data in V0.1) | I ✓ 2026-10-04: no INTERNET permission, no network code | v0.1.0 | Verified |
| NFR-PRIVACY-006 | — | PRIV-CTRL-007 | No service, job, alarm, or receiver of NetMeter's own (`AndroidManifest.xml`) | TC-V01-032 (M ✓) | v0.1.0 | Verified |
| NFR-PRIVACY-007 | — | PRIV-CTRL-004 | — (V0.1 collects and stores nothing) | I ✓ 2026-10-04: no Room, DataStore, files, or preferences in the code | v0.1.0 | Verified |
| NFR-PRIVACY-009 | US-002 | PRIV-CTRL-008 | `:feature:dashboard` `PrivacyBanner`; `:feature:settings` `AboutPrivacyScreen` strings | TC-V01-007 (Device ✓, CI-emu ✓), -009 (Device ✓, CI-emu ✓); I ✓ 2026-10-04: banner and About statements match V0.1 behaviour (no network access, nothing collected, backup off). No Play listing or privacy policy exists yet. | v0.1.0 | Verified |
| NFR-SECURITY-001 | — | SEC-CTRL-003 | `:app` `AndroidManifest.xml` (`usesCleartextTraffic="false"`), `res/xml/network_security_config.xml` | TC-V01-011 (CI ✓) | v0.1.0 | Verified |
| NFR-SECURITY-002 | — | SEC-CTRL-002, -008, V0.1 manifest allowlists | `config/manifest/exported-allowlist.txt` (+ `-debug.txt`); `ManifestVerification.kt` | TC-V01-012 (CI ✓), -033 (M ✓, re-verified 2026-10-04) | v0.1.0 | Verified |
| NFR-SECURITY-003 | — | SEC-CTRL-004 | `:app` `build.gradle.kts` (R8: `isMinifyEnabled`, `isShrinkResources`), `proguard-rules.pro` | TC-V01-019 (M: API 36 ✓; API 29 and 33 deferred to V0.95, waiver W-002 accepted) | v0.1.0 | Verified (API 29 and 33 manual part deferred to V0.95, W-002) |
| NFR-SECURITY-004 | — | SEC-CTRL-001, V0.1 manifest allowlists | `config/manifest/permission-allowlist.txt`; `verifyReleaseMergedManifest` | TC-V01-010 (CI ✓), -033 (M ✓) | v0.1.0 | Verified |
| NFR-SECURITY-007 | — | SEC-CTRL-006 | `gradle/libs.versions.toml`; `gradle-wrapper.properties` (`distributionSha256Sum`); `.github/workflows/ci.yml` (`validate-wrappers: true`, actions pinned by SHA) | TC-V01-027 (CI ✓ wrapper validation), I ✓ | v0.1.0 | Verified |
| NFR-SECURITY-008 | — | SEC-CTRL-007 | — | I ✓ 2026-10-04: no `DexClassLoader`, `PathClassLoader`, `System.load`, or `WebView` in the code | v0.1.0 | Verified |
| NFR-SECURITY-009 | — | SEC-CTRL-004 | `:app` `proguard-rules.pro` (strips `Log.v`, `Log.d`, `Log.i`, `isLoggable`) | I ✓ 2026-10-04: no `Log` or `println` calls in main sources | v0.1.0 | Verified |
| NFR-SECURITY-010 | — | SEC-CTRL-009 | — (release signing not configured, OD-016) | I ✓ 2026-10-04: no keystore, key, or APK file is tracked by Git | v0.1.0 | Verified |
| NFR-PERM-001 | — | [Permissions Strategy](../04-security-privacy/permissions-strategy.md) | — (V0.1 requests no permission) | I ✓ | v0.1.0 | Verified |
| NFR-PERM-002 | — | SEC-CTRL-001, V0.1 manifest allowlists | `AndroidManifest.xml`; `permission-allowlist.txt`; `forbidden-permissions.txt`; `ManifestVerification.kt` | TC-V01-010 (CI ✓), -033 (M ✓) | v0.1.0 | Verified |
| NFR-PERF-006 | — | SEC-CTRL-015 | `:app` `NetMeterApplication` (StrictMode in debug); `:core:data` `DefaultDashboardRepository` on the injected I/O dispatcher | TC-V01-031 (M ✓) | v0.1.0 | Verified |
| NFR-BATTERY-001 | — | System architecture §2 (Concurrency) | No background component; no WorkManager | TC-V01-032 (M ✓) | v0.1.0 | Verified |
| NFR-COMPAT-001 | — | [ADR-0004](../08-decisions/0004-minsdk-29-targetsdk-36.md) | `gradle/libs.versions.toml` (SDK levels); `build-logic` `AndroidConfiguration.kt`; `:app:verifyReleaseJvmModuleApiLevel` (Java API level of pure-JVM modules, RISK-041) | TC-V01-022 (API 36: CI-emu ✓, Device ✓; API 29: CI-emu ✓; API 33: CI-emu ✓ on `google_apis`), TC-V04-023 (build ✓) | v0.1.0 | Verified |
| NFR-COMPAT-002 | — | UI/UX spec §1 | `:app` `MainActivity` (`enableEdgeToEdge`); Scaffold insets in each screen; predictive back from targetSdk 36 | TC-V01-020 (M ✓), -021 (M ✓, gesture and 3-button) on API 36; API 29 and 33 deferred to V0.95 (W-002) | v0.1.0 | Verified (API 29 and 33 manual part deferred to V0.95, W-002) |
| NFR-COMPAT-003 | — | Testing strategy §4 | `.github/workflows/ci.yml` instrumented matrix (36 on every PR and push; 29 and 33 weekly and manual) | TC-V01-022 (as above) | v0.1.0 | Verified (API 29 and 33 manual part deferred to V0.95, W-002) |
| NFR-COMPAT-005 | — | CMP-APP, CMP-FEAT-* | `rememberSaveable` state; Navigation back stack saved state | TC-V01-030 (Device ✓, CI-emu ✓; manual "Don't keep activities" M ✓ API 36) | v0.1.0 | Verified |
| NFR-A11Y-001 | US-004 | UI-SCR-001..003 | `ProductArea.accessibilityDescription`, `ProductAreaCard` semantics (one TalkBack item), content descriptions | TC-V01-024 (M ✓). Supporting: `cardIsReadAsOneItemByTalkBack` (Device ✓, CI-emu ✓), `ProductAreaAccessibilityDescriptionTest` (JVM ✓) | v0.1.0 | Verified |
| NFR-A11Y-002 | US-004 | UI-SCR-001..003 | Scrollable lazy layouts; no fixed text heights | TC-V01-024 (M ✓, TalkBack and 200% font) | v0.1.0 | Verified |
| NFR-A11Y-003 | US-004 | CMP-DESIGNSYSTEM | `:core:designsystem` `Color.kt` | TC-V01-025 contrast (M ✓ by eye, dynamic color, light and dark). Fallback palette computed 2026-10-04: every text pair ≥ 6.1:1 (light) and ≥ 7.2:1 (dark); outline 4.3:1 / 5.8:1 | v0.1.0 | Verified |
| NFR-A11Y-004 | US-004 | CMP-DESIGNSYSTEM | Material 3 components (minimum interactive size) | TC-V01-025 touch targets: `DashboardTouchTargetTest` 3/3, `SettingsTouchTargetTest` 6/6 with the settings package (laid-out size; Device ✓, CI-emu ✓) | v0.1.0 | Verified |
| NFR-A11Y-005 | US-004 | UI-SCR-001 | `ProductAreaCard` status as a text label, not color | TC-V01-005 asserts the label text (Device ✓, CI-emu ✓); TC-V01-025 (M ✓) | v0.1.0 | Verified |
| NFR-MAINT-001 | — | CMP-CI | `build-logic` `QualityConfiguration.kt` (Lint `warningsAsErrors`, detekt `failOnSeverity = Info`), `config/detekt/detekt.yml` | TC-V01-018 (CI ✓) | v0.1.0 | Verified |
| NFR-MAINT-002 | — | CMP-CI | `QualityConfiguration.kt` (`jacocoTestCoverageVerification`, `verifyViewModelCoverage`) | CI ✓: `:core:domain` 100% lines (24 of 24); `verifyViewModelCoverage` (≥ 80%) passes | v0.1.0 | Verified |
| NFR-MAINT-003 | — | Component architecture: dependency rules | `build-logic` `ModuleGraph.kt` (`verifyModuleGraph`), `JvmLibraryConventionPlugin` | TC-V01-017 (CI ✓) | v0.1.0 | Verified |
| NFR-MAINT-004 | — | System architecture §2 | `DashboardViewModel` (one `StateFlow`); `:core:domain` `DispatcherQualifiers`; `:core:data` `DispatchersModule` | TC-V01-003 (JVM ✓), I ✓ | v0.1.0 | Verified |
| NFR-MAINT-005 | — | [ADR-0003](../08-decisions/0003-hilt-dependency-injection.md) | `NetMeterApplication` (`@HiltAndroidApp`), `DataModule`, `DispatchersModule`, `@HiltViewModel DashboardViewModel` | TC-V01-028 (Device ✓, CI-emu ✓) | v0.1.0 | Verified |
| NFR-MAINT-006 | — | [ADR-0002](../08-decisions/0002-module-and-architecture-strategy.md) | — | I ✓: every module and interface has a stated purpose in the V0.1 Implementation Plan §2 | v0.1.0 | Verified |
| NFR-BUILD-001 | — | CMP-BUILDLOGIC | Gradle wrapper, `build-logic` convention plugins, `README.md` | TC-V01-026 (M ✓: clean clone, `./gradlew build` BUILD SUCCESSFUL in 2 min 8 s) | v0.1.0 | Verified |
| NFR-BUILD-002 | — | CMP-CI | `.github/workflows/ci.yml` | TC-V01-027 (CI: first green run on `main` ✓; negative INTERNET [pull request #2](https://github.com/AbdelrahmanYousef9266/NetMeter/pull/2): Checks failed, instrumented job skipped, closed unmerged ✓; merge blocking by process only, see [Release Strategy](../07-release/release-strategy.md#merge-protection-on-main-recorded-2026-10-04); waiver W-001 accepted) | v0.1.0 | Verified |
| NFR-L10N-001 | — | [ADR-0010](../08-decisions/0010-english-only-through-v1.md) | `res/values/strings.xml` in each module | TC-V01-029 (CI Lint ✓; self-review scan 2026-10-04: string literals only in `@Preview` functions ✓) | v0.1.0 | Verified |
| NFR-TRUST-001 | — | Design principles: language rules | Strings in `:feature:dashboard` and `:feature:settings` | TC-V01-006 (Device ✓, CI-emu ✓; manual review M ✓), I ✓ | v0.1.0 | Verified |
| NFR-TRUST-003 | US-001 | UI-SCR-001 | `DashboardScreen` shows only the Planned state; no sample data in `StaticProductAreaSource` | TC-V01-006 (Device ✓, CI-emu ✓; manual review M ✓) | v0.1.0 | Verified |
| NFR-COMPLY-003 | — | Dependency register | [Dependency register](../04-security-privacy/third-party-dependencies.md) | TC-V01-016 (M ✓ 2026-10-04; two register rows corrected) | v0.1.0 | Verified |

### V0.1 traceability gaps (2026-10-04)

**Requirements without a passing test:** none (final results 2026-10-05).

**Deferred under waiver W-002 (accepted, V0.1 only):** the manual checks on API 29 and 33 for FR-APP-002 (TC-V01-023), NFR-SECURITY-003 (TC-V01-019), NFR-COMPAT-002 (TC-V01-020, -021), and NFR-COMPAT-003. They are V0.95 exit criteria in the [Roadmap](../07-release/roadmap.md).

**Test cases without an implementation:** none. TC-V01-025's automated touch-target test was written on 2026-10-04 (waiver W-003 rejected).

**Tests without a TC-ID** (each traces to a requirement, none is orphaned):

| Test | Runs | Traces to |
|---|---|---|
| `:core:domain` `ReleaseVersionTest` (3 tests) | JVM | FR-DASH-002 (target-version formatting and order) |
| `:feature:dashboard` `ProductAreaPresentationTest` (2 tests) | JVM | FR-DASH-001, UI-SCR-001 (distinct names, descriptions, icons) |
| `:feature:dashboard` `ProductAreaAccessibilityDescriptionTest` (3 tests) | JVM | NFR-A11Y-001 (TalkBack copy; documented as supporting TC-V01-005) |
| `DashboardViewModelTest.initialValueIsLoadingBeforeAnyCollector` | JVM | FR-DASH-003, NFR-MAINT-004 |
| `DashboardScreenTest.showsLoadingIndicator`, `errorStateRetries` | Device, CI-emu | FR-DASH-003 |
| `SettingsScreenTest.aboutPrivacyEntryInvokesCallback` | Device, CI-emu | FR-APP-001, UI-SCR-002 |
| `HiltGraphTest.repositoryBindingIsTheDataLayerImplementation` | Device, CI-emu | NFR-MAINT-005 (part of TC-V01-028) |
| `build-logic` fixture tests: `ManifestVerificationTest` (10), `DependencyDenylistTest` (3), `ModuleGraphTest` (5) | JVM (root `check`) | TC-V01-010..012, -015, -017 negative cases |

## V0.2

Filled in at the end of the V0.2 build order (2026-10-05); final evidence recorded 2026-10-06. Test IDs and procedures: [V0.2 Test Plan](../06-testing/v0.2-test-plan.md). Marks as in the V0.1 section; **P** = platform probe on the phone. **Release:** `v0.2.0` for every V0.2 requirement.

| Requirement | Source | Design | Implementation | Test (where, result) | Release | Status |
|---|---|---|---|---|---|---|
| FR-NET-001 | US-005 | CMP-FEAT-NETWORK, CMP-DOMAIN, CMP-DATA, UI-SCR-010 | `:core:domain` `ObserveNetworkStatusUseCase`, `NetworkStatus`; `:core:data` `AndroidConnectivityDataSource`, `AndroidDeviceStateDataSource`, `NetworkMapper`, `DefaultNetworkRepository`; `:feature:network` `NetworkPresentation`, `NetworkScreen` | TC-V02-001 (JVM ✓), -002 (JVM ✓), -003 (P ✓: Wi-Fi, mobile, airplane), -004 (JVM ✓), -006 (Device ✓), -014 (M ✓) | v0.2.0 | Verified |
| FR-NET-002 | US-005 | UI-SCR-010 | `NetworkMapper` (metered, temporarily unmetered, validated, roaming); `NetworkPresentation` | TC-V02-002 (JVM ✓), -003 (P ✓), -004 (JVM ✓), -006 (Device ✓) | v0.2.0 | Verified |
| FR-NET-003 | US-005 | UI-SCR-010 | `NetworkMapper` (addresses, DNS, Private DNS strict/automatic/not in use, interface, MTU, proxy); `NetworkPresentation` | TC-V02-002 (JVM ✓), -003 (P ✓: Private DNS off/automatic/hostname), -004 (JVM ✓), -006 (Device ✓), -014 (M ✓ vs Android's Wi-Fi details) | v0.2.0 | Verified |
| FR-NET-004 | US-005 | UI-SCR-010 | `AndroidWifiDataSource` (API 31+ transport info, API 29–30 `getConnectionInfo`), `WifiInfoMapper`; `NetworkPresentation` | TC-V02-002 (JVM ✓), -003 (P ✓: 5 GHz, Wi-Fi 6, WPA/WPA2-Personal, signal), -004 (JVM ✓), -006 (Device ✓), -014 (M ✓) | v0.2.0 | Verified |
| FR-NET-005 | US-006 | UI-SCR-010, ADR-0012 | No SSID/BSSID in the model or data sources; `NetworkScreen` network-name explanation and "Open Wi-Fi settings" (`NetworkRoute`) | TC-V02-004 (JVM ✓), -006 (Device ✓: text and button), TC-V02-012 (CI ✓: no location permission) | v0.2.0 | Verified |
| FR-NET-006 | US-005 | CMP-FEAT-NETWORK | `callbackFlow` data sources; repository shared while collected; `NetworkViewModel` `WhileSubscribed(5_000)`, `collectAsStateWithLifecycle` | TC-V02-001 (JVM ✓: transitions), -005 (JVM ✓), -014 (M ✓: Wi-Fi off/on, airplane, rotation), -013 (CI ✓: API 29 and 33, 2026-10-06) | v0.2.0 | Verified |
| FR-NET-007 | US-005 | UI-SCR-010 | Use case (VPN as connection, underlying Wi-Fi), Wi-Fi-transport callback; `NetworkPresentation` VPN note and "not available while a VPN is active" | TC-V02-001 (JVM ✓), -004 (JVM ✓), -006 (Device ✓, simulated VPN state). **Real VPN not tested** (RISK-022, known limitation of 0.2.0) | v0.2.0 | Verified with a simulated VPN; real VPN untested (RISK-022, known limitation) |
| FR-DASH-005 | US-005 | UI-SCR-001 (V0.2) | `StaticProductAreaSource` (Network Available); `:feature:dashboard` `NetworkCardSummary`, `DashboardViewModel`, `ProductAreaCard` (clickable, summary, TalkBack) | TC-V02-008 (JVM ✓, Device ✓), -009 (Device ✓) | v0.2.0 | Verified |
| NFR-COMPAT-004 | — | `Fact` model, UI-SCR-010 | `Fact`/`UnavailableReason`; mappers; `NetworkValueText` ("Not available on Android 10", "Not provided by this device") | TC-V02-002 (JVM ✓), -004 (JVM ✓), -006 (Device ✓); instrumented suite on API 29 and 33 (CI ✓, 2026-10-06) | v0.2.0 | Verified |
| NFR-BATTERY-001 (V0.2 part) | — | System architecture §2 | Callbacks only while collected; one shared registration (`DefaultNetworkRepository` `shareIn`, `WhileSubscribed(0)`) under the ViewModels' 5 s window | `NetworkViewModelLifecycleTest`, `DefaultNetworkRepositoryTest`, `NetworkSharingLifecycleTest` (JVM ✓: one registration for two screens, released 5 s after the last); TC-V02-011 (Device ✓ 2026-10-06 after the sharing change: one shared pair, 2 active requests, 0 after Home) | v0.2.0 | Verified |
| NFR-PERM-002 (V0.2) | — | ADR-0012 | `:core:data` manifest; `permission-allowlist.txt` | TC-V02-012 (CI ✓: exactly the allowlist; location, `NEARBY_WIFI_DEVICES`, INTERNET fixtures fail; negative INTERNET PR [#6](https://github.com/AbdelrahmanYousef9266/NetMeter/pull/6) rejected) | v0.2.0 | Verified |
| NFR-PRIVACY-009 (V0.2) | US-002 | PRIV-CTRL-008 | Banner and About & Privacy strings | TC-V02-010 (Device ✓) | v0.2.0 | Verified |

**Deferred under waiver W-V02-001 (accepted, V0.2 only):** the manual visual checks of the Network screen on API 29 and 33 (TC-V02-014, visual part of TC-V02-006). The automated suite, including TC-V02-013, passed on API 29 and 33 in CI. They are V0.95 exit criteria in the [Roadmap](../07-release/roadmap.md). **Known limitation:** FR-NET-007 on a real VPN (RISK-022).

## V0.3

Filled in at the end of the V0.3 build order (2026-10-06); final evidence recorded 2026-10-07. Test IDs and procedures: [V0.3 Test Plan](../06-testing/v0.3-test-plan.md) (results summary in section 8). Marks as in the V0.2 section; **P** = platform probe on the phone; **M** = manual on the phone (Galaxy S22 Ultra, Android 16); **CI 29/33** = manual workflow run on `main` at `b9deed4`. **Release:** `v0.3.0` for every V0.3 requirement. Manual visual checks on API 29 and 33: waiver W-V03-001.

| Requirement | Source | Design | Implementation | Test (where, result) | Release | Status |
|---|---|---|---|---|---|---|
| FR-TRAFFIC-001, -002 | US-007 | CMP-FEAT-TRAFFIC, UI-SCR-020 | `:core:domain` `ObserveLiveTrafficUseCase`, `TrafficSession`; `:core:data` `AndroidTrafficStatsDataSource`, `DefaultTrafficRepository` (shared 2 s sampler); `:feature:traffic` `TrafficViewModel`, `TrafficScreen`; `:core:designsystem` `DataFormat` | TC-V03-001 (JVM ✓), -005 (JVM ✓), -006 (JVM ✓), -007 (JVM ✓), -008 (Device ✓, CI 36/29/33 ✓), -014 P3/P4 (P ✓), -015 (M ✓: rates moved during a download), -016 (M ✓) | `v0.3.0` | Verified |
| FR-TRAFFIC-003..005 | US-008, UC-04 | CMP-FEAT-TRAFFIC, UI-SCR-011, UI-SCR-021, ADR-0013 | `GetAppUsageUseCase`, `ObserveUsageAccessUseCase`, `CheckUsageAccessUseCase`; `AndroidNetworkStatsDataSource`, `AndroidUsageAccessDataSource`, `DefaultAppUsageRepository`; `AppUsageViewModel`, `AppUsageScreen`, `UsageAccessRationaleViewModel`, `UsageAccessRationaleScreen` | TC-V03-002..004 (JVM ✓), -006 (JVM ✓), -008 (Device ✓, CI ✓), -013 (CI 29/33 ✓), -014 P0–P5 (P ✓), -015 (M ✓ steps 1–10) | `v0.3.0` | Verified |
| FR-TRAFFIC-009 | US-008 | UI-SCR-021, ADR-0013 | `UsageMappers.categoryOf`/`appIdentity`, `AndroidAppIdentityDataSource`, launcher `<queries>`; `AppUsageRowUi` labels | TC-V03-003 (JVM ✓), -007 (JVM ✓), -008 (Device ✓), -012 (CI ✓), -014 P2 (P ✓: 69 of 71 rows named), -015 (M ✓: names and icons) | `v0.3.0` | Verified |
| FR-DASH-006 | US-007 | UI-SCR-001 (V0.3) | `StaticProductAreaSource` (Traffic Available); `TrafficCardSummary`, `DashboardViewModel`, `ProductAreaCard` (spoken summary) | TC-V03-008 (JVM ✓, Device ✓), -010 (Device ✓, CI ✓), -015 (M ✓) | `v0.3.0` | Verified |
| FR-APP-006 | UC-03, US-006 | UI-SCR-011, PRIV-CTRL-010, ADR-0013 | `UsageAccessRationaleScreen` (full screen, equal Continue / Not now, restricted-settings help only after a failed attempt), `UsageAccessSettings` intents | TC-V03-006 (JVM ✓: help states), -008 (Device ✓), -009 (Device ✓), -015 (M ✓ steps 1–10, including the help: hidden by default, shown after a failed attempt, Open App info, hidden on a new visit) | `v0.3.0` | Verified |
| NFR-PERM-003 | US-006 | UI-SCR-011, ADR-0013 | Rationale before Settings; "Not now" and revoke leave live rates working | TC-V03-006 (JVM ✓), -013 (CI 29/33 ✓), -015 (M ✓ steps 1–10) | `v0.3.0` | Verified |
| NFR-PERF-003 | — | CMP-FEAT-TRAFFIC | `ObserveLiveTrafficUseCase` (rate from measured elapsed time; session from counters) | TC-V03-001 method (a) (JVM ✓); TC-V03-016 method (b) (M ✓: 110 MB counted for a 110 MB download) | `v0.3.0` | Verified |
| NFR-BATTERY-001 (V0.3 part) | — | System architecture §2 | Sampler shared with `sharedWhileCollected`, `WhileSubscribed(0)` under the ViewModels' 5 s window; no alarm, job, service, or usage callback | `DefaultTrafficRepositoryTest`, `TrafficViewModelLifecycleTest` (JVM ✓: one sampler, stopped 5 s after the last screen); TC-V03-011 (M ✓: no alarms, jobs, services, or network requests after Home; CPU time flat, 0:13.16 → 0:13.18 over 6 min) | `v0.3.0` | Verified |
| NFR-PERM-002 (V0.3) | — | ADR-0013 | `PACKAGE_USAGE_STATS` (allowlisted, `tools:ignore="ProtectedPermissions"`); launcher `<queries>`; `queries-allowlist.txt` | TC-V03-012 (CI ✓: allowlist, `QUERY_ALL_PACKAGES`, INTERNET, location, `NEARBY_WIFI_DEVICES`, queries fixtures; negative pull requests #10 INTERNET and #11 `QUERY_ALL_PACKAGES` failed Checks as intended) | `v0.3.0` | Verified |
| NFR-PRIVACY-009 (V0.3), PRIV-CTRL-012 | US-002 | PRIV-CTRL-008, PRIV-CTRL-012 | Banner and About & Privacy strings; `verifyNoUsageEventsApi` | TC-V03-017 (Device ✓), TC-V03-018 (CI ✓ fixtures and end-to-end) | `v0.3.0` | Verified |
| FR-NET-006 (fix in V0.3, RISK-032) | US-005 | CMP-DATA | `SilentSourceGuard` in `AndroidConnectivityDataSource` and `AndroidWifiDataSource`: after registration, up to 3 checks 1 s apart; "none" if the source is still silent and no matching network exists | `SilentSourceGuardTest` (JVM ✓ 6), `ObserveNetworkStatusUseCaseTest.noStatusUntilEverySourceHasReported` (JVM ✓), TC-V02-013 (CI 29/33 ✓ on `b9deed4`), M ✓ (Wi-Fi off, on, off: never stuck on Loading) | `v0.3.0` | Verified (v0.2.0 has the race: CHANGELOG known issue) |

## V0.4

Planned in build step 0 (2026-10-07). Test IDs and procedures: [V0.4 Test Plan](../06-testing/v0.4-test-plan.md); design: [V0.4 Plan](../07-release/v0.4-plan.md), [ADR-0014](../08-decisions/0014-v0.4-persistence.md). Implementation and results are filled in as the build order proceeds. Marks as in the V0.3 section.

| Requirement | Source | Design | Implementation | Test (where, result) | Release | Status |
|---|---|---|---|---|---|---|
| FR-TRAFFIC-006 | US-009 | CMP-DATABASE, CMP-DATA, CMP-FEAT-TRAFFIC, UI-SCR-022, ADR-0014, OD-033, OD-038 | `:core:database` (Room 3), `SyncUsageHistoryUseCase`, `GetUsageHistoryUseCase`, `DefaultUsageHistoryRepository`, `HistorySyncOnOpen`, `HistoryWriteLock`; `UsageHistoryScreen` / `UsageHistoryViewModel` (step 7) | TC-V04-001 (Device ✓), -002, -003, -006 (JVM ✓), -007 (Device ✓ baseline), -018 (P ✓), -012 (Device ✓ `UsageHistoryScreenTest` 13, manual ✓); -013 (Device ✓, 90-day medians ≤ 91 ms), -015 (JVM ✓, Device ✓ rotation and process death, manual pass 2026-10-08), -020 (inspection ✓, release dex ✓, Device ✓ logcat by process) | `v0.4.0` | Verified |
| FR-TRAFFIC-007 | US-010 | UI-SCR-023, OD-014, OD-034 | `PurgeExpiredHistoryUseCase`, `SetRetentionUseCase`, `ObserveRetentionUseCase`; `DataManagementScreen` / `DataManagementViewModel` (shorter period confirmed first) | TC-V04-004 (JVM ✓, `DataManagementViewModelTest`; manual ✓ shorter period cancelled and confirmed), -005 (JVM ✓), -012 (Device ✓ `DataManagementScreenTest` 8, `SettingsTouchTargetTest`) | `v0.4.0` | Verified |
| FR-TRAFFIC-008 | US-009, UC-10 | UI-SCR-022, SEC-CTRL-012, OD-035 | `ExportUsageHistoryUseCase`, `HistoryExportViewModel` (warning, `ACTION_CREATE_DOCUMENT`, writes only to the picked document), `AndroidUsageHistoryFileWriter`, `AndroidHistoryExportNames` | TC-V04-010 (JVM ✓), -011 (JVM ✓ `HistoryExportViewModelTest` 6; Device ✓ `UsageHistoryScreenTest`; manual ✓ saved to Downloads and opened, cancelled picker writes nothing) | `v0.4.0` | Verified |
| FR-TRAFFIC-010 | US-009 | UI-SCR-022, OD-039 | `ObserveHistoryCopyStatusUseCase`, the copying-stopped note on `UsageHistoryScreen` | TC-V04-002 (JVM ✓), `ObserveHistoryCopyStatusUseCaseTest` (JVM ✓ 3), TC-V04-012 (Device ✓ `UsageHistoryScreenTest`) | `v0.4.0` | Verified |
| FR-APP-004 | — | CMP-DATA (DataStore), OD-020 | `DefaultHistorySettingsRepository`, `createHistorySettingsDataStore` (Okio storage, corruption → defaults), `HistoryDataModule` | TC-V04-005 (JVM ✓ 6, real DataStore file read by a new instance, as after a restart; corrupt file → fail-safe defaults) | `v0.4.0` | Verified |
| FR-APP-005 | UC-09, US-010 | UI-SCR-023, PRIV-CTRL-005, OD-037 | `DeleteAllDataUseCase` (cutoff first, then history; waits for a running copy, `HistoryWriteLock`), purge enforces the cutoff, fail-safe settings (`copyFloor`), `HistoryDao.deleteAll`; Delete all data on `DataManagementScreen` with its dialog | TC-V04-009 (JVM ✓ domain, crash, corrupt file, `HistoryWriteLockTest`, `DataManagementViewModelTest`; Device ✓ DAO with extreme day values; Device ✓ `DataManagementScreenTest`; Device ✓ `DeleteAllErasesDataTest`: marker absent from `netmeter.db` and `-wal`, WAL 0 bytes; manual ✓ delete all, reopen shows "No history yet", WAL 0 B, database 32,768 B); `NetMeterDatabase.eraseDeletedData()` (VACUUM, WAL truncated) | `v0.4.0` | Verified |
| NFR-PRIVACY-008 | US-010 | PRIV-CTRL-004, -005 | `PurgeExpiredHistoryUseCase`, `SetRetentionUseCase`, `DeleteAllDataUseCase`, `NetMeterDatabase.eraseDeletedData()`, `truncateWal()` after a purge, `secure_delete` on (step 10a); Data management (UI-SCR-023) | TC-V04-004 (JVM ✓, manual ✓), -009 (JVM ✓, Device ✓ `DeleteAllErasesDataTest`, manual ✓); purge erase (Device ✓ `DeleteAllErasesDataTest.purgeLeavesNoPurgedDataInTheFiles`, `secureDeleteIsOn`; purge 365 → 30 leaves WAL 0 B on the phone) | `v0.4.0` | Verified |
| NFR-PRIVACY-009 (V0.4) | US-002 | PRIV-CTRL-008 | Banner, About & Privacy, and Usage Access rationale "What is stored" strings (UI/UX spec §3c); data inventory (Privacy Architecture); README | TC-V04-014 (Device ✓ `DashboardScreenTest.showsPrivacyBanner`, `AboutPrivacyScreenTest`, `TrafficScreensTest` rationale; manual ✓ the three texts on the phone, 2026-10-08) | `v0.4.0` | Verified |
| NFR-SECURITY-005, -006 | — | SEC-CTRL-010 (not triggered in V0.4), SEC-CTRL-011 (file-based encryption only, OD-002) | Database in credential-encrypted app storage (file-based encryption, OD-002); backup and device transfer excluded (`verifyReleaseBackupRules`); no key or secret created in V0.4, so NFR-SECURITY-005 applies from the first secret | Inspection ✓ 2026-10-08 (no Keystore use or secret in the code; database path `/data/user/0/com.teckflame.netmeter/databases/`); TC-V04-017 (Device ✓ "Backup is not allowed", CI gate) | `v0.4.0` | Verified |
| NFR-PERF-004 | — | CMP-DATABASE | Daily tables with primary key (day, …) in `:core:database`; `GetUsageHistoryUseCase`; `HistoryPerformanceTest` (opt-in) | TC-V04-013 (Device ✓ 2026-10-08: 90 days, load medians 42 / 21 / 30 ms, read of all 90 days 75 ms; with `secure_delete` (step 10a) 58 / 44 / 58 ms and 91 ms; limit 500 ms) | `v0.4.0` | Verified |
| NFR-PERM-002 (V0.4) | — | OD-034, OD-035, OD-036, SEC-CTRL-001, -017, -018 | Merged-manifest checks, component allowlist, `tools:node="remove"` for Room's invalidation service; `verify<Variant>MergedManifest` component allowlist (`config/manifest/component-allowlist*.txt`), `FORBIDDEN_COMPONENTS`, `verifyNoMultiInstanceInvalidation` (step 2a); service removal in step 5 | TC-V04-016 (build ✓ 2026-10-08: merged release manifest of 0.4.0 against one built from `v0.3.0`: only `versionCode` 300 → 400 and `versionName` 0.3.0 → 0.4.0 differ; INTERNET negative check fails both manifest checks), TC-V04-021, -022 (CI ✓); negative pull requests #15 (INTERNET) and #16 (`QUERY_ALL_PACKAGES`) failed Checks as intended (2026-10-08) | `v0.4.0` | Verified |
| NFR-BATTERY-001 (V0.4 part) | — | OD-034 | `HistorySyncOnOpen` from `MainActivity.onStart`/`onStop`: once per foreground, one at a time, application scope on I/O; no WorkManager, alarm, service, or `ProcessLifecycleOwner` | `HistorySyncOnOpenTest` (JVM ✓ 5); TC-V04-019 (M ✓ 2026-10-07: nothing after Home, CPU +0.12 s; StrictMode clean of NetMeter/Room/SQLite/DataStore frames); TC-V04-019 re-checked in the manual pass 2026-10-08 (no job, no alarm) | `v0.4.0` | Verified |
| PRIV-CTRL-013 | — | Privacy Architecture | `verifyNoDestructiveMigration` (prefix `fallbackToDestructiveMigration`) | TC-V04-008 (CI ✓, fixtures; green on PR #14 and on `main`) | `v0.4.0` | Verified |

## V0.5

Planned in build step 0 (2026-10-08). Test IDs and procedures: [V0.5 Test Plan](../06-testing/v0.5-test-plan.md); design: [V0.5 Plan](../07-release/v0.5-plan.md), [ADR-0015](../08-decisions/0015-v0.5-app-scanning-and-package-visibility.md). Filled in during the build order; final evidence recorded 2026-10-10. Marks as in the V0.3 section. **Release:** `v0.5.0` for every V0.5 requirement. Manual visual checks on API 29 and 33: waiver W-V05-001.

| Requirement | Source | Design | Implementation | Test (where, result) | Release | Status |
|---|---|---|---|---|---|---|
| FR-APPSEC-001 | US-013, UC-05 | CMP-DATA, ADR-0015, OD-041, OD-042, OD-053 | Domain (step 5): `InstalledApp`, `InstallSourceClassifier`, `InstalledAppsRepository` port; data (step 8): `AndroidPackageInventorySource`, `DefaultInstalledAppsRepository`, `AppSecurityMappers`, `AppSecurityDataModule`; `<queries>` launcher + four targeted intents | TC-V05-007 (JVM ✓, replay ✓), -008 (JVM ✓; CI ✓ API 29/33/36; phone ✓ steps 8, 9, 13b), -020 (P ✓ P11–P13); coverage text on both screens (phone ✓) | `v0.5.0` | Verified |
| FR-APPSEC-002 | US-011 | CMP-DATA, OD-042 | `AndroidSpecialAccessSource` (accessibility via `Settings.Secure`, notification listeners, device admins, VPN services, effective app-op modes, battery exemption; refusals → NOT_AVAILABLE) (step 8) | TC-V05-008 (JVM ✓; CI ✓; phone ✓: accessibility, notification access, device admin, battery exact; app-ops 0 mismatches), -020 (P ✓ P12); OD-054 (phone ✓ 5 of 5) | `v0.5.0` | Verified |
| FR-APPSEC-003 | US-013 | `:core:domain` rules R-01..R-09, OD-044, OD-053 | `AppSecurityRules`, `Rules.kt` (R-01..R-09), `ScanAppsUseCase` (step 5) | TC-V05-003 (JVM ✓, OD-055), -004 (JVM ✓), -019 (phone ✓ 0 wrong facts; 9 findings in the app after OD-055) | `v0.5.0` | Verified |
| FR-APPSEC-004 | — | OD-046, PRIV-CTRL-014 | Marks logic (step 5); storage (step 9): `finding_acknowledgement` (schema 2), `FindingMarkDao`, `DefaultFindingMarkRepository`, Hilt binding; UI (step 10): mark, dismiss, undo, reset; `AppScanSession` keeps the scan in memory only | TC-V05-009 (JVM ✓ logic, repository, UI; instrumented ✓ CI), -017; inspection | `v0.5.0` | Verified |
| FR-APPSEC-005 | US-013 | UI-SCR-030, UI-SCR-031 | `:feature:appsecurity` (step 10): app detail "Open app info" and finding actions; `SettingsLink` (Accessibility, Notification access, Install unknown apps, each falling back to App info) | TC-V05-014 (JVM ✓ links; phone ✓ P16 and step 11 E, G), -012 (phone ✓) | `v0.5.0` | Verified |
| FR-DETECT-001..003, -008 | US-012 | Finding model (Component Architecture), OD-043 | `:core:domain` `model/finding/`: `Finding.create` / `escalate`, `FindingViolation`, `AdmissibleSources` (empty) (step 4) | TC-V05-001 (JVM ✓ 18), -002 (JVM ✓ 3), -004, -005 (JVM ✓; no finding above Informational on the phone) | `v0.5.0` | Verified |
| FR-PRIVACY-001, -002 | US-011 | CMP-FEAT-PRIVACY, UI-SCR-040, OD-048 | `GetCapabilityViewUseCase` (step 5); `:feature:privacy` (step 11): `PrivacyScreen` (header, groups, counts, "not available" rows), `CapabilityAppsScreen` (apps, pre-installed section, Android's settings page); the same `AppScanSession` scan as App Security | TC-V05-013 (JVM ✓; phone ✓ step 11 F–H), -012 (phone ✓) | `v0.5.0` | Verified |
| FR-PRIVACY-007, -008 | US-012 | UI-SCR-031, Design Principles, OD-044, OD-045 | Gate 14 (step 6); UI-SCR-031 finding detail in `:feature:appsecurity` (step 10): evidence items with source and time, what this doesn't show, label as text, safety note for R-01 and R-09 | TC-V05-005 (JVM ✓), -012 (phone ✓), -006 (gate ✓; manual language review ✓ 2026-10-10, three wording changes made) | `v0.5.0` | Verified |
| FR-DASH-005 (V0.5) | US-013, US-011 | UI-SCR-001 (V0.5) | `StaticProductAreaSource` (App Security and Privacy Monitor Available); `AppSecurityCardSummary` from `AppScanSession.latest` (no scan by the dashboard, OD-047); Privacy Monitor card line (step 11) | TC-V05-013 (JVM ✓; phone ✓ step 11 A, C, E; Delete all resets the card, JVM ✓) | `v0.5.0` | Verified |
| NFR-TRUST-001 (V0.5) | — | Language rules, banned-word gate (gate 14) | Planned (step 6) | TC-V05-006 (gate 14 ✓ on every build; docs by hand ✓; manual review of the 201 V0.5 strings ✓ 2026-10-10), -019 (phone ✓) | `v0.5.0` | Verified |
| NFR-PERF-007 | — | OD-047 | `AppScanPerformanceTest` (opt-in) (step 8) | TC-V05-018 (Device ✓ 2026-10-10 after step 13b: cold 597–645 ms over 5 runs, 761 ms right after install; warm median 268 ms) | `v0.5.0` | Verified |
| NFR-BATTERY-001 (V0.5 part) | — | OD-047 | Scans only on demand (step 8); App Security scans at resume and cancels at pause, `AppScanSession` (step 10); no worker, alarm, or receiver | TC-V05-016 (JVM ✓; phone ✓ steps 8, 11 J, 13 Part 5) | `v0.5.0` | Verified |
| NFR-PRIVACY-008 (V0.5) | — | OD-046, PRIV-CTRL-005, RISK-049 | `DeleteAllDataUseCase` removes every mark (cutoff → marks → history, then VACUUM and WAL truncation); migration 1 → 2 (step 9) | TC-V05-009, -011, -023 (JVM ✓; instrumented ✓ CI API 29/33/36), -010 (CI ✓; phone ✓ 2026-10-09) | `v0.5.0` | Verified |
| NFR-PRIVACY-009 (V0.5) | US-002 | PRIV-CTRL-008 | Banner, About & Privacy (three new statements), Data management Delete all texts (step 12); README; data inventory; Play declarations and Data safety draft (V0.5 Test Plan Appendix A) | TC-V05-022 (phone ✓ step 13 Part 5; docs by hand ✓) | `v0.5.0` | Verified |
| NFR-PERM-002 (V0.5) | — | ADR-0015, SEC-CTRL-016 | `<queries>` in `:core:data` manifest; `queries-allowlist.txt` four lines (step 8) | TC-V05-015 (build ✓ diff against `v0.4.0`; negative pull requests #22, #23, #24 red as intended) | `v0.5.0` | Verified |

## V0.6

Planned in build steps 0–1 (2026-10-11, OD-056..063). Test IDs and procedures: [V0.6 Test Plan](../06-testing/v0.6-test-plan.md); design: [V0.6 Plan](../07-release/v0.6-plan.md), [ADR-0016](../08-decisions/0016-v0.6-network-security-and-internet.md). No new permission; `INTERNET` stays forbidden. Implementation and results are filled in as the build order proceeds. Marks as in the V0.3 section.

| Requirement | Source | Design | Implementation | Test (where, result) | Release | Status |
|---|---|---|---|---|---|---|
| FR-NETSEC-001 | US-014 | UI-SCR-050, CMP-FEAT-NETSECURITY, OD-057, OD-058, ADR-0016 | `:core:domain`: `model/networksecurity/NetworkSecurity.kt` (`NetworkSecuritySnapshot`, `NetworkSecurityTransport`, `PrivateDnsStatus` with the OD-065 mapping, `NetworkSecurityCheck`), `networksecurity/NetworkSecurityRules.kt` (NS-01..NS-04, subject `Subject.Network("wifi:current")`), port `NetworkSecuritySource`, `ObserveNetworkSecurityUseCase` (step 5): rules NS-01, NS-02; security type as `Fact<WifiSecurity>` (API 29–30 not available); planned: Wi-Fi-transport callback in `:core:data` (step 6); `:feature:networksecurity` (step 7). API 29–30: "Not available on this device". | TC-V06-001 (domain ✓ 2026-10-11), -002 (JVM ✓ 2026-10-11), -005, -006, -009 (P ✓ P18 2026-10-11), -014 | | Approved |
| FR-NETSEC-002 | US-014 | UI-SCR-050, OD-058 | Rule NS-03 and `PrivateDnsStatus` (OD-065 mapping) in `:core:domain` (step 5); planned: captive / validated state and Private DNS signals from the Wi-Fi-transport callback (step 6) | TC-V06-003 (JVM ✓ 2026-10-11), -005, -006, -009 (P ✓ P20 2026-10-11), -014 | | Approved |
| FR-NETSEC-004 | US-014 | Finding model (V0.5), OD-058, OD-059 | Rules NS-01..NS-04 through `Finding.create`, `Subject.Network("wifi:current")`, evidence level 1, "For your information"; computed only, not stored; `ObserveNetworkSecurityUseCase` (step 5) | TC-V06-002 (JVM ✓ 2026-10-11), -004 (JVM ✓ domain, gate 14 ✓ 2026-10-11), -006 | | Approved |

## V0.7 – V1.0

Design references are initial. Tests are defined in each version's test plan.

| Requirement | Source | Design | Implementation | Test | Release | Status |
|---|---|---|---|---|---|---|
| FR-PRIVACY-003, -004 | US-017 | CMP-DETECTION | TBD | TBD (V0.7) | | Draft |
| FR-PRIVACY-005 | US-018 | CMP-VPN, CMP-DETECTION | TBD | TBD (V0.8) | | Draft |
| FR-PRIVACY-006 | US-017 | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| FR-NETSEC-003 | US-015, UC-06 | SEC-CTRL-014; design kept in the V0.6 Plan, Appendix A | TBD | TBD (deferred from V0.6 by OD-056: V0.8 if VPN monitoring stays in scope, otherwise re-decided at V0.95) | | Draft |
| FR-DETECT-004..007 | US-016 | CMP-DETECTION | TBD | TBD (V0.7) | | Draft |
| FR-ALERT-001..003 | US-016, UC-07 | CMP-FEAT-ALERTS, UI-SCR-060 | TBD | TBD (V0.7) | | Draft |
| FR-ALERT-004, -005 | US-019 | UI-SCR-080 | TBD | TBD (V0.9) | | Draft |
| FR-VPN-001..006 | US-018, UC-08 | CMP-VPN, UI-SCR-070, SEC-CTRL-013, PRIV-CTRL-007, -009 | TBD | TBD (V0.8) | | Draft |
| FR-BASELINE-001..004 | US-017 | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| NFR-PERF-001, -002 | — | — | TBD | TBD (V0.95) | | Draft |
| NFR-PERF-005, NFR-BATTERY-004 | — | CMP-VPN | TBD | TBD (V0.8) | | Draft |
| NFR-BATTERY-002 | — | WorkManager | TBD | TBD (V0.9; moved from V0.4, OD-034) | | Draft |
| NFR-BATTERY-003 | — | — | TBD | TBD (V0.9) | | Draft |
| NFR-TRUST-002 | — | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| NFR-COMPLY-001 | — | Release strategy | — | I (V0.95) | | Draft |
| NFR-COMPLY-002 | — | OD-007 | — | I (V1.0) | | Draft |
