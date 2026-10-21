# Android Platform Constraints

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

This document records what a normal third-party app (not system, not privileged, not root, installed from Google Play) can and cannot observe on API 29–36. Requirements are designed around it. Policy constraints from Google Play are in the [Risk Register](../07-release/risk-register.md) and [Permissions Strategy](../04-security-privacy/permissions-strategy.md).

**Confidence column.** *Confirmed* means documented platform behaviour. *Verify* means the behaviour is believed correct but must be confirmed by a spike on real devices (API 29, 33, 36 and at least one OEM build) before the dependent version is planned in detail. Verification spikes are tracked as RISK-012.

## 1. Platform behaviour by API level

| API | Android | Changes that affect NetLucid |
|---|---|---|
| 29 | 10 | `/proc/net` (tcp, udp, arp) no longer readable by apps. Hardware MAC addresses unavailable. IMSI and other device identifiers restricted, so mobile `NetworkStatsManager` queries use a null subscriber ID. `ConnectivityManager.getConnectionOwnerUid` added, callable only by the active VPN app. Background apps cannot start activities. Recording-configuration client info is anonymised for non-privileged apps. |
| 30 | 11 | Package visibility filtering: other apps are hidden without `<queries>` or `QUERY_ALL_PACKAGES`. Foreground services accessing microphone or camera must declare the matching type, and while-in-use access is required. |
| 31 | 12 | Microphone and camera privacy indicators and toggles in system UI. Approximate location option. `WifiManager.getConnectionInfo` deprecated in favour of `NetworkCapabilities.getTransportInfo`. Wi-Fi security type available. |
| 33 | 13 | `POST_NOTIFICATIONS` runtime permission. `NEARBY_WIFI_DEVICES` permission for some Wi-Fi APIs. "Restricted settings" block enabling accessibility and notification access for sideloaded apps until the user explicitly allows it. |
| 34 | 14 | Foreground service types required, and Play requires FGS-type declarations. Further limits on implicit intents and dynamic receivers. |
| 35 | 15 | Edge-to-edge enforced when targeting API 35. Additional foreground-service limits. |
| 36 | 16 | Edge-to-edge opt-out removed. Predictive back enabled by default. Local network protection available as an opt-in test (`am compat enable RESTRICT_LOCAL_NETWORK`). **Confirmed (V0.6 Plan [L1], 2026-10-11):** enforced for apps targeting API 37 (`ACCESS_LOCAL_NETWORK`, runtime, Nearby devices group); apps targeting 36 or lower get it implicitly with `INTERNET`. |
| 37 | 17 | Local network protection enforced for apps targeting 37 (`ACCESS_LOCAL_NETWORK`, runtime; not needed without `INTERNET`). NetLucid targets 37 since V0.95 step 3 (OD-100). **Checked 2026-10-17:** checked 2026-10-17 against Android 17's two behaviour-change pages ("apps targeting Android 17" and "all apps") and NetLucid's main sources: **no change needed.** Target 37 only: the widget memory limit (no widgets), the lock-free `MessageQueue` and unmodifiable `static final` fields (no reflection or JNI in NetLucid's code), IME accessibility events (no text input), ECH and Certificate Transparency (no network), local network protection (no `INTERNET`, no NSD or sockets), hidden passwords and SMS OTP protection, background activity launches through `IntentSender` (no `IntentSender` or `PendingIntent`), read-only native libraries for `System.load` (none in NetLucid's code), the contacts provider restrictions, `setContentCaptureEnabled`, background audio, the large-screen orientation and resizability opt-out (no `screenOrientation`, `resizeableActivity`, or opt-out property), Bluetooth RFCOMM: none touches NetLucid. All apps: memory limits, the planned `usesCleartextTraffic` deprecation (already compliant: a network security configuration and `usesCleartextTraffic="false"`), implicit URI grants (Android 18; no `ACTION_SEND`), keystore limits, cross-profile loopback, IME visibility after rotation, touchpad pointer capture, Bluetooth re-pairing: no impact. **Not on either page:** `NetworkStatsManager`, Usage Access, package visibility, the install-source and signing APIs, `Settings.Secure`, app-ops, edge-to-edge (`enableEdgeToEdge`), predictive back (no custom back handling), text scaling: no listed change; confirmed at run time by the API 37 CI job and V0.95 step 7's API 37 emulator session. Lint at target 37: 0 issues in all 13 modules. The pages list "some of the more important changes"; the full release notes were not read. Seen only on an emulator (no API 37 device, RISK-074). |

## 2. Network and traffic visibility

| Need | What is possible | Mechanism | Permission | Confidence |
|---|---|---|---|---|
| Connection type, metered, validated, VPN active | Yes | `ConnectivityManager` + `NetworkCallback` | `ACCESS_NETWORK_STATE` (normal) | Confirmed |
| IP addresses, DNS servers, Private DNS | Yes, for the active network. Private DNS: only whether it is in use and, in the hostname mode, the server name (`isPrivateDnsActive`, `getPrivateDnsServerName`). **The setting itself (Off / Automatic / hostname) is not readable through a public API:** Off and Automatic on a network without DNS over TLS give the same signals (inactive, no name). NetLucid never reads the hidden `Settings.Global` keys (OD-065). | `LinkProperties` | `ACCESS_NETWORK_STATE` | Confirmed (Android 16 / One UI 8, probe P18/P20/P21, 2026-10-11) |
| Wi-Fi RSSI, frequency, link speed | Yes | `WifiInfo` from `NetworkCapabilities.getTransportInfo` | `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Confirmed |
| Wi-Fi security type | API 31+ only, **without location** (not location-redacted). `SECURITY_TYPE_PSK` covers both WPA (TKIP) and WPA2-Personal, which cannot be told apart without location; a WPA2/WPA3 transition network reports the type the phone connected with (OD-064). API 29–30: not available without location. | `WifiInfo.getCurrentSecurityType` (from `getTransportInfo()`, a Wi-Fi callback, or `getConnectionInfo()`: the same value) | `ACCESS_NETWORK_STATE` | Confirmed (Android 16 / One UI 8, probe P18/P20/P21, 2026-10-11: `PSK`, Settings "WPA/WPA2-Personal") |
| SSID, BSSID | Only with fine location granted and location services on. Otherwise redacted (`<unknown ssid>`, `02:00:00:00:00:00`). | `NetworkCallback` with `FLAG_INCLUDE_LOCATION_INFO` (API 31+) | `ACCESS_FINE_LOCATION` (+ coarse, requested together on 31+). `NEARBY_WIFI_DEVICES` does **not** unlock them. | Confirmed (docs; Android 16 / One UI 8, probe P18/P20/P21, 2026-10-11: redacted on all four paths, including the flag, without location) |
| Device-wide live byte counters | Yes | `TrafficStats.getTotalRxBytes/TxBytes` | none | Confirmed |
| Other apps' live byte counters | **No.** Per-UID `TrafficStats` returns only NetLucid's own UID. | — | — | Confirmed |
| Per-app usage (historical) | Yes, in time buckets (commonly 2 h; exact granularity to verify), split by state (foreground/default) and metered/roaming | `NetworkStatsManager` | Usage Access (`PACKAGE_USAGE_STATS`, special access) | Confirmed; **granularity and reach verified by probe P33** (API 36, 2026-10-14): every bucket 2 hours long, the oldest 29 days back, 94 of 94 apps with buckets on 7+ days inside one local 2-hour slot at zone offset −4 h (an odd-hour offset would straddle local slots, RISK-039). Time of day nevertheless deferred past V0.9 (OD-091) |
| Other apps' connections and destinations | **No**, except through NetLucid's own active VpnService | VpnService + `getConnectionOwnerUid` | VPN consent | Confirmed |
| DNS query names | Only via VpnService, and only for plaintext DNS. Not visible with Private DNS (DoT), DNS-over-HTTPS, or encrypted ClientHello. | VpnService | VPN consent | Confirmed |
| LAN peers' MAC addresses | **No** (ARP table unreadable since API 29) | — | — | Confirmed |
| LAN discovery | NSD/mDNS and active probing with sockets | `NsdManager`, sockets | `INTERNET` (without it `NsdManager` throws `SecurityException` at `getSystemService`, and sockets fail with EPERM). At targetSdk 37 also `ACCESS_LOCAL_NETWORK`; the NSD system picker (API 37) is exempt. Not in V0.6 (OD-056). | Confirmed (Android 16 / One UI 8, probe P18/P20/P21, 2026-10-11; V0.6 Plan [L1], [S3]) |
| Captive portal (sign-in needed) | Yes, per network | `NET_CAPABILITY_CAPTIVE_PORTAL` with `NET_CAPABILITY_VALIDATED`, from a callback for the Wi-Fi transport (a network that asks for sign-in is usually not the default network) | `ACCESS_NETWORK_STATE` | Confirmed readable (Android 16 / One UI 8, probe P18/P20/P21, 2026-10-11: `false` on a validated home network); a real sign-in network not yet observed |
| HTTP proxy | Set / not set per network, and the default proxy. A **global proxy** (set by a device administrator or `settings put global http_proxy`) is not in any network's `LinkProperties`; only `getDefaultProxy()` returns it (AOSP `ConnectivityService.getProxyForNetwork`, read 2026-10-11). NetLucid reads only whether a proxy is set, never the host. | `LinkProperties.getHttpProxy()`, `ConnectivityManager.getDefaultProxy()` | `ACCESS_NETWORK_STATE` | Confirmed (Android 16 / One UI 8, probe P18/P20/P21, 2026-10-11: not set) |

## Privacy Monitor observability matrix

This matrix drives FR-PRIVACY. The column **Attribution** states whether NetLucid can tell *which app* the indicator belongs to.

| Indicator | Observable? | Attribution | Mechanism | Evidence level it can support | Confidence |
|---|---|---|---|---|---|
| App *requests* microphone / camera permission | Yes | Per app | `PackageManager` (needs package visibility) | 1 Capability | Confirmed |
| App *holds* (granted) microphone / camera permission | Yes | Per app | `PackageInfo.requestedPermissionsFlags` | 1 Capability | Confirmed |
| Microphone currently in use by some app | Partly: active recording configurations are visible, with client app identity anonymised | **None** | `AudioManager.getActiveRecordingConfigurations` / `AudioRecordingCallback` | 2 Observed Behavior (device-level, unattributed) | No attribution for third-party apps; deferred (OD-070) |
| Camera currently in use by some app | Partly: a camera becoming unavailable is visible | **None** | `CameraManager.AvailabilityCallback` | 2 Observed Behavior (device-level, unattributed) | No attribution for third-party apps; deferred (OD-070) |
| Which app used the microphone or camera, now or historically | **No.** System privacy indicators, the Privacy Dashboard, and app-op history are system-only. | — | System UI only | — | Confirmed |
| Accessibility service enabled (turned on) | Yes | Per service/app | `Settings.Secure` `enabled_accessibility_services` (readable by the app). *Not* `AccessibilityManager.getEnabledAccessibilityServiceList`: it lists only services whose app is running and was empty for a stopped app (P12, 2026-10-09). | 1 Capability | Confirmed (Android 16 / One UI 8, P12) |
| Overlay permission granted to another app | Yes: effective app-op mode for another package, no permission needed (0 errors in 573 packages); Android's own system packages report "allowed" | Per app | `PackageManager`; `AppOpsManager.unsafeCheckOpNoThrow` / `checkOpNoThrow` | 1 Capability | Confirmed (Android 16 / One UI 8, P12); API 29/33 in CI (V0.5 step 8) |
| Notification access (listener) enabled | Yes: `Settings.Secure` `enabled_notification_listeners` readable by an app targeting API 36, equal to adb (P12) | Per app | `PackageManager` query for listener services; secure-settings read | 1 Capability | Confirmed (Android 16 / One UI 8, P12); API 29/33 in CI (V0.5 step 8) |
| Device administrator active | Yes | Per app | `DevicePolicyManager.getActiveAdmins` | 1 Capability | Confirmed |
| App declares a VPN service | Yes | Per app | `PackageManager` query for `BIND_VPN_SERVICE` services | 1 Capability | Confirmed |
| Another VPN is currently active | Yes | Owner not attributable | `NetworkCapabilities.TRANSPORT_VPN` | 2 Observed Behavior (device-level) | Confirmed |
| App holds Usage Access | Yes: effective app-op mode for another package (0 errors in 573 packages; matches `appops get` except Android's own system packages, reported "allowed") | Per app | `PackageManager`; `AppOpsManager` | 1 Capability | Confirmed (Android 16 / One UI 8, P12); API 29/33 in CI (V0.5 step 8) |
| Unusual background activity (app running in background) | Yes, with Usage Access | Per app | `UsageStatsManager.queryEvents` | 2 Observed Behavior | Confirmed |
| Unusual background network activity | Yes, with Usage Access, bucketed | Per app | `NetworkStatsManager` background-state buckets | 2 Observed Behavior | Confirmed |
| Unusual outbound volume | Bucketed: yes with Usage Access. Live per connection: only with VpnService. | Per app | `NetworkStatsManager`; VpnService | 2 Observed Behavior | Confirmed |
| Unusual destinations | Only with VpnService | Per app (via `getConnectionOwnerUid`) | VpnService | 2 Observed Behavior | Confirmed |
| Detection Engine findings | Yes (NetLucid's own output) | Per subject | Internal | As recorded in the finding | — |

### Consequences for the Privacy Monitor

1. **NetLucid cannot determine which app is using the microphone or camera.** A finding may say "the microphone was in use at 02:14 while App X was transferring data in the background" only as a correlation (evidence level 3), never as attribution. Users are directed to Android's own Privacy Dashboard (Android 12+) for attributed history.
2. Microphone and camera in-use signals exist only while NetLucid's process is alive and listening. NetLucid will not keep a background service alive just to listen (NFR-PRIVACY-006, NFR-BATTERY). These signals are therefore collected only while the app is visible (VPN monitoring, which would have kept a foreground service running, is not in V1.0: V0.8 spike verdict D). This makes FR-PRIVACY-003 a "Could", deferred until after V1.0 (OD-087).
3. Android itself limits background microphone and camera capture: since Android 9 idle background apps cannot capture, and since Android 11 background capture requires a foreground service of the matching type with a visible notification. Android 12+ also shows a system indicator. The Privacy Monitor explains this to users, because it is often more reassuring and accurate than any heuristic.
4. Capabilities marked Verify must be confirmed in the V0.5 spike. Any that fail are shown as "not available on this device" (NFR-COMPAT-004), never guessed. *The V0.5 spike is probe P11–P17 ([V0.5 Plan §9](../07-release/v0.5-plan.md)); it also covers install source, `isMonitoringTool`, battery exemption, and install unknown apps (no public app-op constant for the last one). Results (2026-10-09, §9.1): all four V0.5 "Verify" rows confirmed on Android 16 / One UI 8; install source, `isMonitoringTool` (in `<application>` only), battery exemption, and install unknown apps (internal op name accepted) readable. The microphone and camera rows stay Verify until V0.7.*

## 4. Package visibility

- A full app inventory (FR-APPSEC-001) requires `QUERY_ALL_PACKAGES` on API 30+. Google Play restricts it to approved use cases, which include device security apps. A Play declaration is required. See RISK-001.
- A narrower `<queries>` declaration (by intent filter) cannot enumerate all apps. It is a fallback if the declaration is rejected, with reduced App Security coverage.
- *Decided for V0.5 (OD-041, ADR-0015):* launcher apps plus apps offering an accessibility service, notification listener, device-admin receiver, or VPN service; no `QUERY_ALL_PACKAGES`. An app matching any `<queries>` intent is visible as a whole.
- Package visibility is per user. Apps in Secure Folder (user 150 on the reference phone), a work profile, or another user are not visible to NetLucid in user 0 with any option; reading them would need `INTERACT_ACROSS_USERS` (signature/privileged).

## 5. Background execution and foreground services

- NetLucid performs no background work through V0.3 (NFR-BATTERY-001).
- No deferred background work through V0.9: V0.4's copy and purge run when NetLucid opens (OD-034), and V0.9's baseline is computed in visible scans (OD-088, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)). WorkManager isn't used or planned.
- VpnService monitoring is **not in V1.0** (V0.8 spike verdict D, 2026-10-14, [ADR-0018](../08-decisions/0018-v0.8-vpn-spike-default-defer.md)). Facts from the spike, kept for any later attempt: it would run as a foreground service with a persistent notification. On the phone (API 36), pre-consent with `appops … ACTIVATE_VPN` made `VpnService.prepare` answer "granted" but `establish()` still failed with a `SecurityException` (likely: the system never recorded the package as the prepared VPN app; not proven). *2026-10-14:* Android's documentation lists VPN apps ("configured using Settings > Network & Internet > VPN") among those allowed the `systemExempted` foreground-service type (`FOREGROUND_SERVICE_SYSTEM_EXEMPTED`); `specialUse` is the fallback, with a Play review. Acceptance on API 36 is probe P28 (Verify); the Play VpnService declaration is RISK-003. Without `POST_NOTIFICATIONS` (API 33+), a foreground-service notice shows only in the Task Manager, not in the notification drawer.
- Only one VPN can be active at a time. Enabling NetLucid's VPN disconnects the user's existing VPN, and an always-on VPN set by the user or an administrator prevents it.

## 6. Manifest effects of libraries

- AndroidX Core (1.9+) may add a signature-level permission named `com.teckflame.netlucid.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (`<applicationId>.…`; `com.teckflame.netmeter.…` until 0.95.0, ADR-0021) and a matching `<uses-permission>` to the merged manifest. It is NetLucid's own permission, grants no capability, and is invisible to users. **Verify** at project initialisation.
- AndroidX ProfileInstaller (pulled in by Compose) may add an exported receiver protected by the system-only `DUMP` permission. **Verify** at project initialisation.
- Both entries are handled through the documented [CI allowlists](../04-security-privacy/security-architecture.md#v01-manifest-allowlists) (OD-009, decided).

## 7. Edge-to-edge and back navigation

- Targeting API 36, the app draws edge-to-edge on Android 15+ with no opt-out. On API 29–34 the app enables edge-to-edge explicitly so behaviour is consistent.
- Predictive back is on by default when targeting API 36. Back handling must use the AndroidX back APIs, not `onBackPressed`.

## 8. Google Play target API timeline

- Google Play required new apps and updates to target API 36 from 31 August 2026. A requirement to target API 37 is expected around August 2027. If V1.0 ships after that date, targetSdk must be raised first (OD-007, RISK-008).
