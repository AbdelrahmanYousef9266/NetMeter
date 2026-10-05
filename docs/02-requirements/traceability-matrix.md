# Requirements Traceability Matrix (RTM)

> **Status:** Living · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04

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
**Status:** *Verified* = every listed test or inspection has passed, or a part is deferred under an accepted waiver (named in the row). *Implemented* = implemented, at least one listed test still open. The Release column is filled with `v0.1.0` when the tag is created.

| Requirement | Source | Design | Implementation | Test (where, result) | Release | Status |
|---|---|---|---|---|---|---|
| FR-DASH-001 | US-001, UC-01 | CMP-FEAT-DASHBOARD, CMP-DOMAIN, CMP-DATA, UI-SCR-001 | `:core:domain` `ProductArea`, `ProductAreaId`, `GetDashboardModulesUseCase`; `:core:data` `StaticProductAreaSource`, `DefaultDashboardRepository`; `:feature:dashboard` `DashboardScreen`, `ProductAreaCard`, `ProductAreaPresentation` | TC-V01-001 (JVM ✓), -002 (JVM ✓), -005 (Device ✓, CI-emu ✓) | | Verified |
| FR-DASH-002 | US-001, UC-01 | UI-SCR-001 | `:core:domain` `Availability`, `ReleaseVersion`; `:core:data` `StaticProductAreaSource`; `:feature:dashboard` `ProductAreaCard` ("Planned for V0.x" label) | TC-V01-002 (JVM ✓), -005 (Device ✓, CI-emu ✓), -006 (Device ✓, CI-emu ✓; manual review M ⏳) | | Implemented |
| FR-DASH-003 | UC-01 | CMP-FEAT-DASHBOARD, UI-SCR-001 | `:feature:dashboard` `DashboardViewModel`, `DashboardUiState`, `DashboardScreen` (loading, error, retry) | TC-V01-003 (JVM ✓), -004 (JVM ✓) | | Verified |
| FR-DASH-004 | US-002, UC-01 | UI-SCR-001, PRIV-CTRL-008 | `:feature:dashboard` `PrivacyBanner`, `res/values/strings.xml` | TC-V01-007 (Device ✓, CI-emu ✓) | | Verified |
| FR-APP-001 | UC-02 | CMP-APP, CMP-FEAT-SETTINGS, UI-SCR-002 | `:app` `MainActivity`, `navigation/NetMeterNavHost`; `:feature:dashboard` `DashboardDestination`; `:feature:settings` `SettingsNavigation`, `SettingsScreen`; `:core:designsystem` `NetMeterTopAppBar` | TC-V01-008 (Device ✓, CI-emu ✓) | | Verified |
| FR-APP-002 | — | CMP-DESIGNSYSTEM | `:core:designsystem` `theme/Theme.kt` (`NetMeterTheme`, dynamic color on 12+), `theme/Color.kt` (fallback palettes); `:app` `res/values/themes.xml` | TC-V01-023 (M: API 36 ⏳; API 29 and 33 deferred to V0.95, W-002) | | Implemented |
| FR-APP-003 | US-002, US-003, UC-02 | UI-SCR-003 | `:feature:settings` `AboutPrivacyScreen`, `license/OpenSourceLicense.kt`, `res/values/licenses.xml`, `licenses_text.xml`; version from `:app` `BuildConfig` via `SettingsNavigation` | TC-V01-009 (Device ✓, CI-emu ✓), TC-V01-016 license list (M ✓ 2026-10-04; strengthened `licenseListCoversEveryBundledComponent`: Device ✓, CI-emu ⏳) | | Verified |
| NFR-PRIVACY-001 | — | PRIV-CTRL-001, -002, -006 | No INTERNET (`:app` `AndroidManifest.xml`), no storage or network code in V0.1, dependency denylist | TC-V01-010 (CI ✓), -013 (Device ✓, CI-emu ✓), -015 (CI ✓) | | Verified |
| NFR-PRIVACY-002 | — | PRIV-CTRL-002, SEC-CTRL-005 | `config/dependencies/denylist.txt`; `build-logic` `DependencyDenylist.kt`, `verifyReleaseDependencyDenylist` | TC-V01-015 (CI ✓), -016 (M ✓ 2026-10-04) | | Verified |
| NFR-PRIVACY-003 | — | PRIV-CTRL-001, SEC-CTRL-001 | `:app` `AndroidManifest.xml` (no `<uses-permission>`); `build-logic` `ManifestVerification.kt` (INTERNET hard-coded as forbidden); `config/manifest/forbidden-permissions.txt` | TC-V01-010 (CI ✓ including INTERNET fixture tests; negative INTERNET pull request ⏳), -013 (Device ✓, CI-emu ✓), -014 (M ⏳) | | Implemented |
| NFR-PRIVACY-004 | — | PRIV-CTRL-003 | `:app` `AndroidManifest.xml` (`allowBackup="false"`), `res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml`; manifest check | TC-V01-011 (CI ✓) | | Verified |
| NFR-PRIVACY-005 | — | PRIV-CTRL-006 | — (no feature transmits data in V0.1) | I ✓ 2026-10-04: no INTERNET permission, no network code | | Verified |
| NFR-PRIVACY-006 | — | PRIV-CTRL-007 | No service, job, alarm, or receiver of NetMeter's own (`AndroidManifest.xml`) | TC-V01-032 (M ⏳) | | Implemented |
| NFR-PRIVACY-007 | — | PRIV-CTRL-004 | — (V0.1 collects and stores nothing) | I ✓ 2026-10-04: no Room, DataStore, files, or preferences in the code | | Verified |
| NFR-PRIVACY-009 | US-002 | PRIV-CTRL-008 | `:feature:dashboard` `PrivacyBanner`; `:feature:settings` `AboutPrivacyScreen` strings | TC-V01-007 (Device ✓, CI-emu ✓), -009 (Device ✓, CI-emu ✓); I ✓ 2026-10-04: banner and About statements match V0.1 behaviour (no network access, nothing collected, backup off). No Play listing or privacy policy exists yet. | | Verified |
| NFR-SECURITY-001 | — | SEC-CTRL-003 | `:app` `AndroidManifest.xml` (`usesCleartextTraffic="false"`), `res/xml/network_security_config.xml` | TC-V01-011 (CI ✓) | | Verified |
| NFR-SECURITY-002 | — | SEC-CTRL-002, -008, V0.1 manifest allowlists | `config/manifest/exported-allowlist.txt` (+ `-debug.txt`); `ManifestVerification.kt` | TC-V01-012 (CI ✓), -033 (M ✓, re-verified 2026-10-04) | | Verified |
| NFR-SECURITY-003 | — | SEC-CTRL-004 | `:app` `build.gradle.kts` (R8: `isMinifyEnabled`, `isShrinkResources`), `proguard-rules.pro` | TC-V01-019 (M: API 36 ✓; API 29 and 33 deferred to V0.95, waiver W-002 accepted) | | Verified |
| NFR-SECURITY-004 | — | SEC-CTRL-001, V0.1 manifest allowlists | `config/manifest/permission-allowlist.txt`; `verifyReleaseMergedManifest` | TC-V01-010 (CI ✓), -033 (M ✓) | | Verified |
| NFR-SECURITY-007 | — | SEC-CTRL-006 | `gradle/libs.versions.toml`; `gradle-wrapper.properties` (`distributionSha256Sum`); `.github/workflows/ci.yml` (`validate-wrappers: true`, actions pinned by SHA) | TC-V01-027 (CI ✓ wrapper validation), I ✓ | | Verified |
| NFR-SECURITY-008 | — | SEC-CTRL-007 | — | I ✓ 2026-10-04: no `DexClassLoader`, `PathClassLoader`, `System.load`, or `WebView` in the code | | Verified |
| NFR-SECURITY-009 | — | SEC-CTRL-004 | `:app` `proguard-rules.pro` (strips `Log.v`, `Log.d`, `Log.i`, `isLoggable`) | I ✓ 2026-10-04: no `Log` or `println` calls in main sources | | Verified |
| NFR-SECURITY-010 | — | SEC-CTRL-009 | — (release signing not configured, OD-016) | I ✓ 2026-10-04: no keystore, key, or APK file is tracked by Git | | Verified |
| NFR-PERM-001 | — | [Permissions Strategy](../04-security-privacy/permissions-strategy.md) | — (V0.1 requests no permission) | I ✓ | | Verified |
| NFR-PERM-002 | — | SEC-CTRL-001, V0.1 manifest allowlists | `AndroidManifest.xml`; `permission-allowlist.txt`; `forbidden-permissions.txt`; `ManifestVerification.kt` | TC-V01-010 (CI ✓), -033 (M ✓) | | Verified |
| NFR-PERF-006 | — | SEC-CTRL-015 | `:app` `NetMeterApplication` (StrictMode in debug); `:core:data` `DefaultDashboardRepository` on the injected I/O dispatcher | TC-V01-031 (M ⏳) | | Implemented |
| NFR-BATTERY-001 | — | System architecture §2 (Concurrency) | No background component; no WorkManager | TC-V01-032 (M ⏳) | | Implemented |
| NFR-COMPAT-001 | — | [ADR-0004](../08-decisions/0004-minsdk-29-targetsdk-36.md) | `gradle/libs.versions.toml` (SDK levels); `build-logic` `AndroidConfiguration.kt` | TC-V01-022 (API 36: CI-emu ✓, Device ✓; API 29 ⏳, API 33 ⏳) | | Implemented |
| NFR-COMPAT-002 | — | UI/UX spec §1 | `:app` `MainActivity` (`enableEdgeToEdge`); Scaffold insets in each screen; predictive back from targetSdk 36 | TC-V01-020 (M ⏳), -021 (M ⏳) on API 36; API 29 and 33 deferred to V0.95 (W-002) | | Implemented |
| NFR-COMPAT-003 | — | Testing strategy §4 | `.github/workflows/ci.yml` instrumented matrix (36 on every PR and push; 29 and 33 weekly and manual) | TC-V01-022 (as above) | | Implemented |
| NFR-COMPAT-005 | — | CMP-APP, CMP-FEAT-* | `rememberSaveable` state; Navigation back stack saved state | TC-V01-030 (Device ✓, CI-emu ✓; manual "Don't keep activities" M ✓ API 36) | | Verified |
| NFR-A11Y-001 | US-004 | UI-SCR-001..003 | `ProductArea.accessibilityDescription`, `ProductAreaCard` semantics (one TalkBack item), content descriptions | TC-V01-024 (M ⏳). Supporting: `cardIsReadAsOneItemByTalkBack` (Device ✓, CI-emu ✓), `ProductAreaAccessibilityDescriptionTest` (JVM ✓) | | Implemented |
| NFR-A11Y-002 | US-004 | UI-SCR-001..003 | Scrollable lazy layouts; no fixed text heights | TC-V01-024 (M ⏳) | | Implemented |
| NFR-A11Y-003 | US-004 | CMP-DESIGNSYSTEM | `:core:designsystem` `Color.kt` | TC-V01-025 contrast (M ⏳). Fallback palette computed 2026-10-04: every text pair ≥ 6.1:1 (light) and ≥ 7.2:1 (dark); outline 4.3:1 / 5.8:1 | | Implemented |
| NFR-A11Y-004 | US-004 | CMP-DESIGNSYSTEM | Material 3 components (minimum interactive size) | TC-V01-025 touch targets: `DashboardTouchTargetTest`, `SettingsTouchTargetTest` (measurement corrected after a scroll-dependent test bug on CI; re-run ⏳ on Device and CI-emu) | | Implemented |
| NFR-A11Y-005 | US-004 | UI-SCR-001 | `ProductAreaCard` status as a text label, not color | TC-V01-005 asserts the label text (Device ✓, CI-emu ✓); TC-V01-025 (M ⏳) | | Implemented |
| NFR-MAINT-001 | — | CMP-CI | `build-logic` `QualityConfiguration.kt` (Lint `warningsAsErrors`, detekt `failOnSeverity = Info`), `config/detekt/detekt.yml` | TC-V01-018 (CI ✓) | | Verified |
| NFR-MAINT-002 | — | CMP-CI | `QualityConfiguration.kt` (`jacocoTestCoverageVerification`, `verifyViewModelCoverage`) | CI ✓: `:core:domain` 100% lines (24 of 24); `verifyViewModelCoverage` (≥ 80%) passes | | Verified |
| NFR-MAINT-003 | — | Component architecture: dependency rules | `build-logic` `ModuleGraph.kt` (`verifyModuleGraph`), `JvmLibraryConventionPlugin` | TC-V01-017 (CI ✓) | | Verified |
| NFR-MAINT-004 | — | System architecture §2 | `DashboardViewModel` (one `StateFlow`); `:core:domain` `DispatcherQualifiers`; `:core:data` `DispatchersModule` | TC-V01-003 (JVM ✓), I ✓ | | Verified |
| NFR-MAINT-005 | — | [ADR-0003](../08-decisions/0003-hilt-dependency-injection.md) | `NetMeterApplication` (`@HiltAndroidApp`), `DataModule`, `DispatchersModule`, `@HiltViewModel DashboardViewModel` | TC-V01-028 (Device ✓, CI-emu ✓) | | Verified |
| NFR-MAINT-006 | — | [ADR-0002](../08-decisions/0002-module-and-architecture-strategy.md) | — | I ✓: every module and interface has a stated purpose in the V0.1 Implementation Plan §2 | | Verified |
| NFR-BUILD-001 | — | CMP-BUILDLOGIC | Gradle wrapper, `build-logic` convention plugins, `README.md` | TC-V01-026 (M ⏳) | | Implemented |
| NFR-BUILD-002 | — | CMP-CI | `.github/workflows/ci.yml` | TC-V01-027 (CI: first green run on `main` ✓; negative INTERNET pull request ⏳; merge blocking by process only, see [Release Strategy](../07-release/release-strategy.md#merge-protection-on-main-recorded-2026-10-04); waiver W-001 accepted) | | Implemented |
| NFR-L10N-001 | — | [ADR-0010](../08-decisions/0010-english-only-through-v1.md) | `res/values/strings.xml` in each module | TC-V01-029 (CI Lint ✓; self-review scan 2026-10-04: string literals only in `@Preview` functions ✓) | | Verified |
| NFR-TRUST-001 | — | Design principles: language rules | Strings in `:feature:dashboard` and `:feature:settings` | TC-V01-006 (Device ✓, CI-emu ✓; manual review M ⏳), I | | Implemented |
| NFR-TRUST-003 | US-001 | UI-SCR-001 | `DashboardScreen` shows only the Planned state; no sample data in `StaticProductAreaSource` | TC-V01-006 (Device ✓, CI-emu ✓; manual review M ⏳) | | Implemented |
| NFR-COMPLY-003 | — | Dependency register | [Dependency register](../04-security-privacy/third-party-dependencies.md) | TC-V01-016 (M ✓ 2026-10-04; two register rows corrected) | | Verified |

### V0.1 traceability gaps (2026-10-04)

**Requirements without a passing test yet** (all are Must; updated after the waiver decisions): FR-DASH-002 and NFR-TRUST-001/-003 (TC-V01-006 manual review), FR-APP-002 (TC-V01-023 on API 36), NFR-PRIVACY-003 (TC-V01-014), NFR-PRIVACY-006 and NFR-BATTERY-001 (TC-V01-032), NFR-PERF-006 (TC-V01-031), NFR-COMPAT-001/-003 (TC-V01-022 on API 29 and 33 in CI), NFR-COMPAT-002 (TC-V01-020, -021 on API 36), NFR-A11Y-001/-002 (TC-V01-024), NFR-A11Y-003/-004/-005 (TC-V01-025: new touch-target tests to run, contrast check), NFR-BUILD-001 (TC-V01-026), NFR-BUILD-002 (TC-V01-027 negative INTERNET pull request).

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

## V0.2 – V1.0

Design references are initial. Tests are defined in each version's test plan.

| Requirement | Source | Design | Implementation | Test | Release | Status |
|---|---|---|---|---|---|---|
| FR-DASH-005 | US-005 | UI-SCR-001 | TBD | TBD (V0.2) | | Draft |
| FR-APP-004 | — | CMP-DATA (DataStore) | TBD | TBD (V0.2) | | Draft |
| FR-APP-005 | UC-09, US-010 | UI-SCR-023, PRIV-CTRL-005 | TBD | TBD (V0.4) | | Draft |
| FR-APP-006 | UC-03, US-006 | UI-SCR-011, PRIV-CTRL-010 | TBD | TBD (V0.2) | | Draft |
| FR-NET-001..004, -006 | US-005 | CMP-FEAT-NETWORK, CMP-DATA, UI-SCR-010 | TBD | TBD (V0.2) | | Draft |
| FR-NET-005 | US-006, UC-03 | UI-SCR-010, UI-SCR-011 | TBD | TBD (V0.2) | | Draft |
| FR-TRAFFIC-001, -002 | US-007 | CMP-FEAT-TRAFFIC, UI-SCR-020 | TBD | TBD (V0.3) | | Draft |
| FR-TRAFFIC-003..005 | US-008, UC-04 | CMP-FEAT-TRAFFIC, UI-SCR-021 | TBD | TBD (V0.3) | | Draft |
| FR-TRAFFIC-006, -007 | US-009, US-010 | CMP-DATABASE, UI-SCR-022, UI-SCR-023 | TBD | TBD (V0.4) | | Draft |
| FR-TRAFFIC-008 | US-009, UC-10 | UI-SCR-022, SEC-CTRL-012 | TBD | TBD (V0.4) | | Draft |
| FR-APPSEC-001..005 | US-011, US-013, UC-05 | CMP-FEAT-APPSECURITY, UI-SCR-030 | TBD | TBD (V0.5) | | Draft |
| FR-PRIVACY-001, -002 | US-011 | CMP-FEAT-PRIVACY, UI-SCR-040 | TBD | TBD (V0.5) | | Draft |
| FR-PRIVACY-007, -008 | US-012 | Finding model, UI-SCR-031, design principles | TBD | TBD (V0.5) | | Draft |
| FR-PRIVACY-003, -004 | US-017 | CMP-DETECTION | TBD | TBD (V0.7) | | Draft |
| FR-PRIVACY-005 | US-018 | CMP-VPN, CMP-DETECTION | TBD | TBD (V0.8) | | Draft |
| FR-PRIVACY-006 | US-017 | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| FR-NETSEC-001..004 | US-014, US-015, UC-06 | CMP-FEAT-NETSECURITY, UI-SCR-050, SEC-CTRL-014 | TBD | TBD (V0.6) | | Draft |
| FR-DETECT-001..003, -008 | US-012 | Finding model | TBD | TBD (V0.5) | | Draft |
| FR-DETECT-004..007 | US-016 | CMP-DETECTION | TBD | TBD (V0.7) | | Draft |
| FR-ALERT-001..003 | US-016, UC-07 | CMP-FEAT-ALERTS, UI-SCR-060 | TBD | TBD (V0.7) | | Draft |
| FR-ALERT-004, -005 | US-019 | UI-SCR-080 | TBD | TBD (V0.9) | | Draft |
| FR-VPN-001..006 | US-018, UC-08 | CMP-VPN, UI-SCR-070, SEC-CTRL-013, PRIV-CTRL-007, -009 | TBD | TBD (V0.8) | | Draft |
| FR-BASELINE-001..004 | US-017 | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| NFR-PRIVACY-008 | US-010 | PRIV-CTRL-004, -005 | TBD | TBD (V0.4) | | Draft |
| NFR-SECURITY-005, -006 | — | SEC-CTRL-010, -011 | TBD | TBD (V0.4) | | Draft |
| NFR-PERM-003 | US-006 | UI-SCR-011 | TBD | TBD (V0.2) | | Draft |
| NFR-PERF-001, -002 | — | — | TBD | TBD (V0.95) | | Draft |
| NFR-PERF-003 | — | CMP-FEAT-TRAFFIC | TBD | TBD (V0.3) | | Draft |
| NFR-PERF-004 | — | CMP-DATABASE | TBD | TBD (V0.4) | | Draft |
| NFR-PERF-005, NFR-BATTERY-004 | — | CMP-VPN | TBD | TBD (V0.8) | | Draft |
| NFR-BATTERY-002 | — | WorkManager | TBD | TBD (V0.4) | | Draft |
| NFR-BATTERY-003 | — | — | TBD | TBD (V0.9) | | Draft |
| NFR-COMPAT-004 | — | Unavailable-state pattern | TBD | TBD (V0.2) | | Draft |
| NFR-TRUST-002 | — | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| NFR-COMPLY-001 | — | Release strategy | — | I (V0.95) | | Draft |
| NFR-COMPLY-002 | — | OD-007 | — | I (V1.0) | | Draft |
