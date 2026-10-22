# Permissions Strategy

> **Status:** Living · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

## Policy

1. A permission is added only for a requirement that cannot be met without it (NFR-PERM-001).
2. Each permission is introduced by an ADR and added to this register and to the CI permission allowlist (SEC-CTRL-001) in the same pull request. Entries added by libraries through manifest merging are allowed only if they are listed, with their reason, in the documented [CI allowlist](security-architecture.md#v01-manifest-allowlists).
3. Runtime and special permissions are requested in context, after a rationale screen, and denial leaves the rest of the app working (NFR-PERM-003, FR-APP-006).
4. NetLucid never uses an Android capability to *perform* the behaviour it warns about. It does not use an AccessibilityService, notification listener, device admin, or overlay.
5. Play-restricted permissions are used only when a Play declaration is realistic. Each has a fallback if the declaration is rejected.

## Permission register

Platform behaviour is described in [Android Platform Constraints](../03-architecture/android-platform-constraints.md). "Play" means a Google Play declaration or review is needed.

| Permission / access | Type | Version | Requirement | Play | Fallback if denied or rejected | Status |
|---|---|---|---|---|---|---|
| No app-requested permissions. Only library-added entries on the documented [CI allowlist](security-architecture.md#v01-manifest-allowlists), currently `com.teckflame.netlucid.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (since 0.95.1, ADR-0021) (signature, AndroidX Core). INTERNET and all dangerous, special-access, and other sensitive permissions are forbidden. | Signature (allowlisted entry only) | V0.1 | NFR-PERM-002 | — | — | **Approved** ([ADR-0006](../08-decisions/0006-no-internet-permission-in-v0.1.md), OD-009). Allowlist entry provisional until verified (TC-V01-033). |
| `ACCESS_NETWORK_STATE` | Normal | V0.2 | FR-NET-001..003, -007 | No | — | **Approved** ([ADR-0012](../08-decisions/0012-v0.2-network-permissions.md)) |
| `ACCESS_WIFI_STATE` | Normal | V0.2 | FR-NET-004 (API 29–30 `getConnectionInfo`) | No | Wi-Fi details shown as not available | **Approved** ([ADR-0012](../08-decisions/0012-v0.2-network-permissions.md)), no `maxSdkVersion` |
| `ACCESS_FINE_LOCATION` (+ `ACCESS_COARSE_LOCATION`, requested together on API 31+) | Runtime (dangerous) | — | Would be needed for SSID/BSSID | Foreground use only | — | **Not requested in V0.2** (OD-019 option A, ADR-0012). Stays forbidden. Revisit at V0.6. |
| `NEARBY_WIFI_DEVICES` (API 33+) | Runtime | — | — | — | — | **Not needed.** Verified 2026-10-05: it covers hotspot, Wi-Fi Aware, P2P, and RTT APIs only and does not unlock SSID/BSSID. Stays forbidden. |
| `PACKAGE_USAGE_STATS` (Usage Access) | Special access (user grants it in Settings) | V0.3 | FR-TRAFFIC-003..005 | No declaration form found (re-check at Play testing, RISK-002) | Live device-wide data only; per-app section shows "Set up" | **Approved** ([ADR-0013](../08-decisions/0013-v0.3-usage-access-and-launcher-visibility.md)). `tools:ignore="ProtectedPermissions"` with a documented reason. Used for `NetworkStatsManager` only: `UsageStatsManager` and usage events are banned by a CI check (PRIV-CTRL-012). Restricted setting for sideloaded installs on Android 15+ (RISK-026). |
| `<queries>`: launcher apps (`MAIN` + `LAUNCHER` intent) | Package visibility declaration (no permission) | V0.3 | FR-TRAFFIC-009 | No | Unnamed rows get honest labels | **Approved** ([ADR-0013](../08-decisions/0013-v0.3-usage-access-and-launcher-visibility.md), OD-023 option A). Any other `<queries>` entry fails CI (SEC-CTRL-016). |
| `<queries>`: apps offering an accessibility service, notification listener, device-admin receiver, or VPN service (four intent actions) | Package visibility declaration (no permission) | V0.5 | FR-APPSEC-001, -002, FR-PRIVACY-001 | No | — | **Approved** ([ADR-0015](../08-decisions/0015-v0.5-app-scanning-and-package-visibility.md), OD-041 option b); in the manifest since build step 8 (2026-10-09). The screens state which apps are not checked. |
| `QUERY_ALL_PACKAGES` | Normal, Play-restricted | — | FR-APPSEC-001 | **Declaration required** | Targeted `<queries>` (above) | **Not requested in V0.5** (OD-041): the targeted intents are the narrower method Play prefers. Stays on the forbidden list. Declaration draft kept (V0.5 Plan §10.3); revisit if probe P11 finds user-installed apps outside the targeted set, or at V0.95 with a Play account (OD-006). |
| `INTERNET` | Normal | — (deferred) | FR-NETSEC-003 | No | LAN discovery unavailable | **Not requested in V0.6** (OD-056 option B, [ADR-0016](../08-decisions/0016-v0.6-network-security-and-internet.md), 2026-10-11). Stays forbidden (hard-coded in the CI manifest check). Re-decided with the first version that needs it: V0.95 for LAN discovery (OD-086; V0.8 closed as a spike with verdict D, no `INTERNET`); needs an ADR and the egress controls of the V0.6 Plan, Appendix A. *2026-10-16 (OD-102, [ADR-0020](../08-decisions/0020-v0.95-target-37-play-signing-no-internet.md)): FR-NETSEC-003 after V1.0, not committed; no `INTERNET` in V1.0.* |
| `ACCESS_LOCAL_NETWORK` (local network access; API 37, Nearby devices group) | Runtime (at targetSdk 37) | — (deferred) | FR-NETSEC-003 | No | LAN discovery unavailable | **Not needed in V0.6** (no LAN traffic). Facts (V0.6 Plan [L1]): enforced for apps targeting 37; apps targeting 36 or lower get it implicitly with `INTERNET` and must not declare or request it; Android 16 opt-in test `am compat enable RESTRICT_LOCAL_NETWORK`; the NSD picker (API 37) and port-53 DNS are exempt. |
| `CHANGE_NETWORK_STATE` | Normal | — | — | — | — | Not planned |
| VpnService consent (`BIND_VPN_SERVICE` on the service) | System consent dialog | After V1.0 (not committed) | FR-VPN | **VpnService declaration required** | Feature unavailable | **Not in V1.0:** V0.8 spike verdict D (2026-10-14, [ADR-0018](../08-decisions/0018-v0.8-vpn-spike-default-defer.md)); OD-003 closed. Used only in the never-merged probe test APK |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SYSTEM_EXEMPTED` | Normal | After V1.0 (not committed) | FR-VPN-003 | **FGS type declaration** | Feature unavailable | Not in V1.0 (verdict D). Spike fact: `systemExempted` was accepted once on API 36 (P26 attempt 3); P28 not run |
| `POST_NOTIFICATIONS` (API 33+) | Runtime | — (after V1.0, not committed) | FR-ALERT-004 (after V1.0, not committed; FR-VPN-003: after V1.0, not committed) | No | In-app alerts only. Denied, a foreground-service notice shows **only in the Task Manager, not in the drawer**, which doesn't meet FR-VPN-003's persistent notification with a stop action (OD-082 closed: not applicable, verdict D) | **Stays forbidden through V1.0** (CI manifest check; OD-088, OD-089, 2026-10-14, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)); after V1.0 only with option C (an opt-in scheduled check), not committed |
| `RECEIVE_BOOT_COMPLETED` | Normal | — | — | — | — | Not planned. Monitoring never auto-starts after reboot without user action. *V0.4 (OD-034):* not added; WorkManager, which would bring it with `WAKE_LOCK` and `FOREGROUND_SERVICE`, is not used. |
| V0.4 storage and export (Room, DataStore, CSV export) | — | V0.4 | FR-TRAFFIC-006..008, FR-APP-004, -005 | No | — | **No new permission or component** ([ADR-0014](../08-decisions/0014-v0.4-persistence.md)): app-private storage needs none; export uses Android's file picker (`ACTION_CREATE_DOCUMENT`), which needs no storage permission. The merged release manifest stays identical to 0.3.0 (SEC-CTRL-017). |

## Capabilities NetLucid will never request

| Capability | Reason |
|---|---|
| AccessibilityService | Play restricts it to accessibility tools. It would let NetLucid do what it warns about. |
| Notification listener | Not needed. Would expose message content. |
| Device admin | Not needed. Would make the app hard to uninstall. |
| `SYSTEM_ALERT_WINDOW` (overlay) | Not needed. |
| `READ_PHONE_STATE`, call log, SMS, contacts | Not needed. |
| `RECORD_AUDIO`, `CAMERA` | Not needed. Detecting in-use state does not require them. |
| Background location | Not needed. SSID is shown only while the app is visible. |
