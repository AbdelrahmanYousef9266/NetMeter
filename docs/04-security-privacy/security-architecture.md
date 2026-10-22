# Security Architecture

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

This document lists NetLucid's security controls and the version that introduces each. The threats they address are in the [Threat Model](threat-model.md). Privacy-specific controls are in the [Privacy Architecture](privacy-architecture.md#privacy-controls).

## Security controls

| ID | Control | Version | Requirements | Threats |
|---|---|---|---|---|
| SEC-CTRL-001 | **Merged-manifest permission check.** CI extracts `<uses-permission>` entries from the release merged manifest and fails when any is not in the [permission allowlist](#v01-manifest-allowlists) for the current version. INTERNET and all dangerous, special-access, and other sensitive permissions are forbidden in V0.1 even if someone adds them to the allowlist. | V0.1 | NFR-SECURITY-004, NFR-PRIVACY-003 | TM-005 |
| SEC-CTRL-002 | **Exported-component allowlist.** CI fails if an exported activity, service, receiver, or provider is not in the allowlist. Each entry records its reason and protecting permission. V0.1 allows only the launcher activity and the allowlisted, permission-protected library components in the [exported-component allowlist](#v01-manifest-allowlists). | V0.1 | NFR-SECURITY-002 | TM-002 |
| SEC-CTRL-003 | **Cleartext disabled.** `android:usesCleartextTraffic="false"` and a network security config with `cleartextTrafficPermitted="false"` and no user-added CAs trusted. | V0.1 | NFR-SECURITY-001 | TM-006 |
| SEC-CTRL-004 | **Release hardening.** Release builds are non-debuggable, use R8 shrinking and obfuscation, and strip verbose and debug logging. | V0.1 | NFR-SECURITY-003, NFR-SECURITY-009 | TM-003 |
| SEC-CTRL-005 | **Dependency denylist and register.** CI resolves the release runtime classpath and fails on denylisted groups (Firebase, Google Play services, analytics, ads, attribution, crash reporting, HTTP clients). Every dependency is listed in the [register](third-party-dependencies.md). | V0.1 | NFR-PRIVACY-002, NFR-COMPLY-003 | TM-007 |
| SEC-CTRL-006 | **Build integrity.** Versions pinned in the version catalog. Gradle wrapper validated in CI. Third-party GitHub Actions pinned to a commit SHA. CI uses least-privilege tokens and needs no secrets in V0.1. | V0.1 | NFR-SECURITY-007 | TM-007 |
| SEC-CTRL-007 | **No dynamic code and no WebView.** No `DexClassLoader`, no runtime-downloaded code, no WebView. | V0.1 | NFR-SECURITY-008 | TM-008 |
| SEC-CTRL-008 | **Intent hygiene.** Only explicit intents internally. Intents to system settings use documented actions. Incoming data on exported entry points is validated. | V0.1 | NFR-SECURITY-002 | TM-002 |
| SEC-CTRL-009 | **Signing key custody.** Google Play App Signing. The upload key is stored outside the repository with a backup. Custody is OD-016. | V0.95 | NFR-SECURITY-010 | TM-009 |
| SEC-CTRL-010 | **Android Keystore.** Any key or secret NetLucid creates is generated in the Keystore and is non-exportable. A Keystore wrapper is introduced only when the first secret exists. *V0.4 creates no key or secret (OD-002), so this is not yet triggered.* | V0.4 | NFR-SECURITY-005 | TM-004 |
| SEC-CTRL-011 | **Database protection.** *Decided 2026-10-07 (OD-002, ADR-0014):* Android file-based encryption only. The history database lives in credential-encrypted app storage, is excluded from backup and device transfer (PRIV-CTRL-003), holds DC-3 data only, and is limited by retention and delete all. No SQLCipher; revisit when DC-4 data is stored (V0.8). | V0.4 | NFR-SECURITY-006 | TM-004 |
| SEC-CTRL-012 | **Export through Android's file picker.** *Changed 2026-10-07 (OD-035, ADR-0014):* CSV export uses `ACTION_CREATE_DOCUMENT`; NetLucid writes only to the URI the user picks and keeps no copy. No `FileProvider` or other provider is added. A warning comes first; cells that could start a spreadsheet formula are neutralised. | V0.4 | FR-TRAFFIC-008 | TM-002, TM-016 |
| SEC-CTRL-013 | **VPN service protection.** The VpnService is protected by `BIND_VPN_SERVICE`, is not otherwise exported, and parses packets defensively with bounds checks and fuzz tests. | After V1.0 (not committed) (V0.8 spike verdict D) | FR-VPN | TM-010 |
| SEC-CTRL-014 | **LAN scan limits.** User-initiated only, ownership confirmation, rate limiting, private address ranges only. | Deferred (OD-056, 2026-10-11: V0.6 has no LAN discovery; with FR-NETSEC-003) | FR-NETSEC-003 | TM-011 |
| SEC-CTRL-015 | **StrictMode in debug builds** to detect main-thread I/O and leaked resources. | V0.1 | NFR-PERF-006 | — |
| SEC-CTRL-016 | **Package-visibility check.** CI fails if the merged manifest contains a `<queries>` entry that is not on `config/manifest/queries-allowlist.txt`, such as a `<package>` or `<provider>` query or another intent. V0.3: the launcher intent (`android.intent.action.MAIN` + `android.intent.category.LAUNCHER`) only. *From V0.5 (OD-041, ADR-0015; added in build step 8, 2026-10-09):* also the four intents of the app scanner (below); fixture tests: the V0.5 set passes, one more intent fails. `QUERY_ALL_PACKAGES` stays forbidden. | V0.3 | FR-TRAFFIC-009, NFR-PERM-001 | TM-005 |
| SEC-CTRL-017 | **Component allowlist.** CI fails if any activity, activity-alias, service, receiver, or provider in the merged manifest, **exported or not**, is missing from `config/manifest/component-allowlist.txt` (release and debug) or `component-allowlist-debug.txt` (debug only). The message names the component and, where the merged-manifest blame report has it, the library or manifest it came from. Catches libraries that add hidden components (RISK-040). | V0.4 | NFR-PERM-002 | TM-002, TM-005 |
| SEC-CTRL-018 | **Room multi-instance invalidation banned.** CI fails if `androidx.room3.MultiInstanceInvalidationService` is in the merged manifest or `enableMultiInstanceInvalidation` appears in NetLucid's sources. NetLucid is single-process; the service is removed with `tools:node="remove"` in `:core:database` (OD-036). | V0.4 | NFR-PERM-002 | TM-002 |

## Manifest baseline for V0.1

The V0.1 manifest must satisfy the following, checked by TC-V01-010..012 and TC-V01-033:

| Item | Required value |
|---|---|
| `<uses-permission>` | No permissions except an explicit, documented CI allowlist. INTERNET and all dangerous, special-access, and other sensitive permissions are forbidden. |
| `android:allowBackup` | `false` |
| `android:dataExtractionRules` | Present; excludes all domains for `cloud-backup` and `device-transfer`. |
| `android:fullBackupContent` | Present; excludes all (for API 29–30). |
| `android:usesCleartextTraffic` | `false` |
| `android:networkSecurityConfig` | Present; cleartext not permitted. |
| `android:debuggable` (release) | Absent or `false`. |
| Exported components | Only the launcher activity and allowlisted, permission-protected library components. |

## V0.1 manifest allowlists

Decided under OD-009. These lists are the single source of truth for the CI checks SEC-CTRL-001 and SEC-CTRL-002. The entries are **provisional**: they must be verified against the real merged release manifest during V0.1 (TC-V01-033). An entry that does not appear in the real manifest is removed. Anything in the merged manifest that is not listed here fails CI. Changing either list requires review by Abdelrahman (sole developer) and an update to this section in the same pull request.

### Permission allowlist

| Entry | Added by | Protection level | Why it is allowed |
|---|---|---|---|
| `com.teckflame.netlucid.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (until 0.95.0: `com.teckflame.netmeter.…`, ADR-0021) | AndroidX Core | signature | NetLucid's own permission. AndroidX uses it to keep dynamically registered receivers private on older API levels. It gives NetLucid no access to device data and cannot be held by other apps. |
| `android.permission.ACCESS_NETWORK_STATE` | NetLucid (`:core:data`, V0.2) | normal | Default-network callback, capabilities, and link properties (FR-NET-001..003, -007). [ADR-0012](../08-decisions/0012-v0.2-network-permissions.md). |
| `android.permission.ACCESS_WIFI_STATE` | NetLucid (`:core:data`, V0.2) | normal | `WifiManager.getConnectionInfo()` on API 29–30 (FR-NET-004). [ADR-0012](../08-decisions/0012-v0.2-network-permissions.md). |
| `android.permission.PACKAGE_USAGE_STATS` | NetLucid (`:core:data`, V0.3) | special access (appop; the user grants it in Settings) | `NetworkStatsManager` per-app and device usage (FR-TRAFFIC-003..005). Declared with `tools:ignore="ProtectedPermissions"`. Network data usage only (PRIV-CTRL-012). [ADR-0013](../08-decisions/0013-v0.3-usage-access-and-launcher-visibility.md). |

**Always forbidden through V0.3, regardless of this list:** `INTERNET`, every dangerous (runtime) permission (including fine, coarse, and background location and `NEARBY_WIFI_DEVICES`, OD-019), `QUERY_ALL_PACKAGES` (ADR-0013), every special-access permission except Usage Access (ADR-0013), and any other sensitive permission.

### Package-visibility allowlist (V0.3, SEC-CTRL-016)

`config/manifest/queries-allowlist.txt` lists the only `<queries>` intents allowed in the merged manifest. V0.3: `android.intent.action.MAIN | android.intent.category.LAUNCHER` (ADR-0013). `<package>` and `<provider>` queries are never allowed.

**V0.5 (OD-041, ADR-0015; added in build step 8, 2026-10-09):** one action each, no category, no data:

| Intent action | Makes visible | Why |
|---|---|---|
| `android.accessibilityservice.AccessibilityService` | Apps offering an accessibility service | FR-APPSEC-002: accessibility is the access monitoring apps rely on most. |
| `android.service.notification.NotificationListenerService` | Apps offering notification access | FR-APPSEC-002 |
| `android.app.action.DEVICE_ADMIN_ENABLED` | Apps with a device-admin receiver | FR-APPSEC-002 |
| `android.net.VpnService` | Apps offering a VPN service | FR-APPSEC-002, FR-PRIVACY-001 |

What stays invisible, and is said on the screens: apps in Secure Folder, work profiles, or other users; apps without a launcher icon and none of these services. Probe P11 measures the gap against `pm list packages -3 --user 0`.

### Exported-component allowlist

| Component | Added by | Protecting permission | Why it is allowed |
|---|---|---|---|
| `MainActivity` (launcher) | NetLucid | none (launcher entry point) | Required to start the app. |
| `androidx.profileinstaller.ProfileInstallReceiver` | AndroidX ProfileInstaller (via Compose) | `android.permission.DUMP` | Only the system and shell can hold `DUMP`, so normal apps cannot invoke it. It installs baseline performance profiles. |

### Debug-only exported components

Debug builds also contain development tooling that is never shipped. The debug merged manifest is checked against `config/manifest/exported-allowlist.txt` **plus** `config/manifest/exported-allowlist-debug.txt`. The release manifest is checked against the first file only.

| Component | Added by | Why it is allowed in debug only |
|---|---|---|
| `androidx.compose.ui.tooling.PreviewActivity` | `debugImplementation` ui-tooling | Renders Compose previews from Android Studio. |
| `androidx.activity.ComponentActivity` | `debugImplementation` ui-test-manifest | Host activity for Compose UI tests (`createComposeRule`). |

### Component allowlist (V0.4, SEC-CTRL-017)

Every component in the merged manifest, exported or not, must be listed. `config/manifest/component-allowlist.txt` applies to release and debug; `config/manifest/component-allowlist-debug.txt` adds debug-only tooling and is never used for the release check. The release list is exactly the components of 0.3.0: `com.teckflame.netmeter.MainActivity`, `androidx.startup.InitializationProvider`, `androidx.profileinstaller.ProfileInstallReceiver`. Adding an entry needs a security review (below) and a reason in the file.

### Removed library components (V0.4)

| Component | Added by | Why removed |
|---|---|---|
| `androidx.room3.MultiInstanceInvalidationService` (`exported="false"`, `directBootAware`) | `androidx.room3:room3-runtime` | Used only with `enableMultiInstanceInvalidation()`, which a single-process app never needs. Removed with `tools:node="remove"` in `:core:database`; SEC-CTRL-018 fails if it returns. |

### Expected non-exported library components (verified 2026-10-04)

| Component | Contents | Notes |
|---|---|---|
| `androidx.startup.InitializationProvider` (`exported="false"`) | `ProcessLifecycleInitializer`, `ProfileInstallerInitializer` | `EmojiCompatInitializer` is removed (PRIV-CTRL-011). The manifest check fails if it reappears. |

## Security review triggers

A security review by Abdelrahman (sole developer), recorded in the pull request description, is required for any pull request that:

- changes the manifest, the permission allowlist, or the exported-component allowlist;
- adds or upgrades a dependency or Gradle plugin;
- adds a component (service, receiver, provider);
- touches storage, cryptography, VPN, or socket code.
