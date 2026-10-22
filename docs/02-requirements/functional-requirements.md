# Functional Requirements

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-22
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

Conventions (ID format, priority, verification codes) are defined in the [SRS](system-requirements-specification.md#4-requirement-attributes). Priority: M/S/C/W. Verification: T/I/A/D.

## FR-DASH — Dashboard

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-DASH-001 | The dashboard shall show one card for each product area (Network, Traffic, App Security, Network Security, Privacy Monitor, Security Alerts) with icon, name, one-line description, availability status, and target version. | Communicates the product's direction and current state honestly. | V0.1 | M | T |
| FR-DASH-002 | A product area that is not yet available shall be shown as "Planned" with its target version, and the dashboard shall not display any monitoring result, score, count, or alert for it. | Prevents fake security results. | V0.1 | M | T, I |
| FR-DASH-003 | The dashboard shall present distinct loading, content, and error states, and the error state shall offer a retry action. | Proves the UI state pattern used by all later screens. | V0.1 | M | T |
| FR-DASH-004 | The dashboard shall display a privacy statement whose wording matches the data handling of the installed version. | Makes the local-first promise visible and keeps it accurate as features are added. | V0.1 | M | I |
| FR-DASH-005 | When a product area becomes available, its card shall show a summary derived only from real data for that area and shall open the area's screen. V0.2 Network card: the connection type and one fact, for example "Wi-Fi · Internet access verified", "Mobile data · Metered", "No connection", or "Airplane mode". No score, status colour, or "safe"/"protected" wording. *(Refined 2026-10-05.)* | Dashboard evolves without placeholders. | V0.2 | M | T |
| FR-DASH-006 | V0.3: the Traffic card shall be available, open the Traffic screen, and show the live device-wide download and upload rate as its summary, sampled only while the dashboard is visible and sharing one sampler with the Traffic screen (OD-026). *Added 2026-10-06.* | The dashboard shows real data for available areas only. | V0.3 | M | T |

## FR-APP — App shell

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-APP-001 | The app shall provide navigation from the Dashboard to Settings and from Settings to About & Privacy, and system back shall return to the previous screen. | Proves navigation architecture. | V0.1 | M | T |
| FR-APP-002 | The app theme shall follow the system light/dark setting and use dynamic color on Android 12+ with a defined fallback palette below Android 12. *2026-10-22 (V0.96, proposed): to be amended by [ADR-0022](../08-decisions/0022-v0.96-brand-color-scheme.md) (Proposed until V0.96 step 2 is merged) to "follow the system light/dark setting and use the NetLucid color scheme (Material 3, seed `#0B6E79`) on every supported Android version"; dynamic color removed ([V0.96 Plan](../07-release/v0.96-plan.md) decision 1).* | Material 3 foundation. | V0.1 | M | D |
| FR-APP-003 | The About & Privacy screen shall show the app version, a local-first statement, a data-handling statement accurate for the installed version, and a list of open-source licenses for bundled libraries. | Transparency and license compliance without a Play services dependency. | V0.1 | M | T, I |
| FR-APP-004 | Settings shall be persisted locally and survive app restart. | First persisted preferences arrive with the first real user setting. *Moved from V0.2 to V0.4 on 2026-10-05 (OD-020): V0.2 has no user setting, so DataStore is deferred.* | V0.4 | M | T |
| FR-APP-005 | The user shall be able to delete all NetLucid data stored on the device from Settings, with confirmation. Delete all removes every stored history row and every setting, then records a "history starts" time, so that NetLucid never copies the deleted days back from Android's records. The confirmation says that Android keeps its own usage records, which NetLucid can't delete. *Refined 2026-10-07 (V0.4 Plan, ADR-0014).* | User control over local data. | V0.4 | M | T |
| FR-APP-006 | The app shall show a reusable permission-rationale screen before requesting any runtime or special permission, and shall work in a reduced mode when the permission is denied. | Consistent, honest permission requests. *Moved from V0.2 to V0.3 on 2026-10-05: V0.2 requests no runtime permission (OD-019, ADR-0012); the first consumer is Usage Access in V0.3.* | V0.3 | M | T |

## FR-NET — Network information

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-NET-001 | The app shall display the default network's transport type (Wi-Fi, mobile data, Ethernet, VPN, other) or that there is no connection, and shall say when airplane mode is on. *(Refined 2026-10-05.)* | Core network information. | V0.2 | M | T |
| FR-NET-002 | The app shall display whether the default network is metered (and temporarily unmetered on Android 11+), whether Android has verified internet access on it (shown as "Internet access: verified by Android / not verified"), whether a VPN is active, and on mobile data whether it is roaming. Captive-portal state is V0.6 (FR-NETSEC-002). *(Refined 2026-10-05.)* | Explains data cost and connectivity issues. | V0.2 | M | T |
| FR-NET-003 | The app shall display the default network's IP addresses (IPv4 and IPv6 with prefix length), DNS servers, Private DNS state (in use with a hostname, in use automatically, or not in use), interface name, MTU (Android 10+), and HTTP proxy. Routes, search domains, DHCP server, and NAT64 prefix are deferred. *(Refined 2026-10-05.)* | Diagnostics. | V0.2 | M | T |
| FR-NET-004 | On Wi-Fi the app shall display signal strength (level and dBm), frequency and band, link speed (and transmit/receive link speed on Android 10+), the Wi-Fi standard on Android 11+, and the security type on Android 12+ as a fact without assessment. Where an item needs a newer Android version, the app shall say so (NFR-COMPAT-004). *(Refined 2026-10-05.)* | Wi-Fi quality and security context. | V0.2 | S | T |
| FR-NET-005 | The app shall not display the Wi-Fi network name (SSID) or access-point ID (BSSID) in V0.2. The Wi-Fi section shall state plainly that showing the network name would require location access, which NetLucid does not request, and shall offer a button that opens Android's Wi-Fi settings. *(Changed 2026-10-05, OD-019 option A, ADR-0012. Revisit at V0.6, where BSSID helps spot look-alike access points.) *Revisited 2026-10-11 (OD-057): unchanged; no location permission in V0.6.* | SSID/BSSID are location-equivalent data. | V0.2 | S | T |
| FR-NET-006 | Network information shall update when the network changes while the screen is visible, without background monitoring. | Accuracy without battery cost. | V0.2 | M | T |
| FR-NET-007 | When a VPN is the default network, the app shall show that a VPN is active, label the addresses as the VPN connection's, and show the Wi-Fi details of the underlying Wi-Fi network where Android provides them, or say they are not available. *(Added 2026-10-05.)* | VPNs are common; the facts must not be misread. | V0.2 | M | T |

## FR-TRAFFIC — Traffic statistics and history

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-TRAFFIC-001 | The app shall show live device-wide download and upload rates while a screen that shows them is visible, including the mobile-data share. Rates are sampled every 2 seconds (OD-024) and shown in kB/s or MB/s (OD-025). *Refined 2026-10-06 (V0.3 Plan).* | Live view using the only live counters Android allows (device-wide only). | V0.3 | M | T, A |
| FR-TRAFFIC-002 | The app shall show device-wide totals (downloaded, uploaded) since the Traffic screen opened (viewing session), in MB or GB. *Refined 2026-10-06.* | Simple usage context. | V0.3 | S | T |
| FR-TRAFFIC-003 | With Usage Access granted, the app shall show per-app data usage for today and the last 24 hours, split by Wi-Fi and mobile data, for the current Android user, from Android's 2-hour records (interpolated for partial periods). Loaded when the screen opens and on manual Refresh (OD-027). *Refined 2026-10-06.* | Per-app usage is only available from bucketed system statistics. | V0.3 | M | T |
| FR-TRAFFIC-004 | Per-app usage shall distinguish foreground and background usage as Android reports it (`STATE_FOREGROUND` = Foreground, `STATE_DEFAULT` = Background). *Refined 2026-10-06.* | Background traffic is an input to the Privacy Monitor. | V0.3 | S | T |
| FR-TRAFFIC-005 | The app shall explain Usage Access on a full-screen rationale (UI-SCR-011, OD-030) before sending the user to the system setting, shall state that NetLucid reads only network data usage and not which apps are opened or when, and shall degrade to device-wide data when it is not granted or is revoked. *Refined 2026-10-06 (ADR-0013).* | Special access needs informed consent. | V0.3 | M | T |
| FR-TRAFFIC-009 | Per-app rows shall show the app's name and icon when Android lets NetLucid see the app (launcher apps, ADR-0013), and otherwise an honest label: "System component" (system UIDs and UIDs shared by several packages), "Removed app", "Hotspot / tethering", or "Other app (not visible to NetLucid)". Raw UIDs are never shown. *Added 2026-10-06 (OD-023, OD-028).* | Users must be able to tell which app used data, without broad app visibility. | V0.3 | M | T |
| FR-TRAFFIC-006 | The app shall store daily per-app and whole-device usage, copied from Android's usage records (Usage Access) when NetLucid is opened, and show it by day, week, and month. Only completed local days are stored; the earliest day Android still has is never stored, because it may be incomplete; the first run backfills up to Android's window. Stored fields: day, package name or category, network, foreground and background received and sent bytes, and whole-device daily totals (OD-033, OD-038). *Refined 2026-10-07 (V0.4 Plan, ADR-0014).* | History is required for trends and baselines. | V0.4 | M | T |
| FR-TRAFFIC-007 | The user shall be able to set a history retention period (30 days, 90 days, or 1 year; default 90 days), and data older than it shall be deleted automatically when NetLucid is next opened. Shortening the period deletes older days at once (OD-014, OD-034). *Refined 2026-10-07 (V0.4 Plan, ADR-0014).* | Data minimisation. | V0.4 | M | T |
| FR-TRAFFIC-008 | The user shall be able to export usage history as a CSV file that the user saves through Android's file picker (`ACTION_CREATE_DOCUMENT`). Export shall happen only on explicit user action, after a warning that the file lists the apps the user uses and leaves NetLucid's control. NetLucid keeps no copy (OD-035). *Refined 2026-10-07 (V0.4 Plan, ADR-0014).* |
| FR-TRAFFIC-010 | When Usage Access is turned off, the history shall keep showing the stored days with a note that copying has stopped, and offer to set up Usage Access again. *Added 2026-10-07 (OD-039).* | Stored days were collected with the user's consent; deleting them silently would surprise the user. | V0.4 | S | T | User ownership of data. | V0.4 | C | T |

## FR-APPSEC — App security scanner

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-APPSEC-001 | The app shall build an on-device inventory of installed apps with their requested and granted permissions, installer source, debuggable flag, and target SDK, for the apps Android makes visible to it (launcher apps and apps offering an accessibility service, notification listener, device admin, or VPN service; OD-041, ADR-0015). The screens shall state which apps are not checked. The installer source is shown as a category: app store, pre-installed or phone maker/carrier, restored from another phone (original source unknown), web app, installed from a file or by another app, or unknown (OD-053). *(Refined 2026-10-08 and 2026-10-09.)* | Basis for app security and privacy findings. | V0.5 | M | T |
| FR-APPSEC-002 | The app shall identify apps holding special access: accessibility service, device admin, notification access, VPN service, Usage Access, and overlay, to the extent Android exposes it. | These capabilities are commonly abused by stalkerware and banking malware. | V0.5 | M | T |
| FR-APPSEC-003 | The app shall evaluate the inventory with versioned detection rules (for example: sideloaded app with accessibility access, debuggable app, very old target SDK) and report results as findings. Only the SIDELOADED install-source category counts as "not from an app store"; restored and unknown sources never do (OD-053). *(Refined 2026-10-09.)* | Actionable output, not raw lists. | V0.5 | M | T |
| FR-APPSEC-004 | Inventory and findings shall be computed on the device only, at each scan. Only the user's "reviewed" / "dismissed" marks are stored, on the device, each tied to the app's signing certificate and the evidence it covered (OD-046). *(Refined 2026-10-08.)* | Installed-app inventory is DC-3 data. | V0.5 | M | I |
| FR-APPSEC-005 | Each app finding shall link to the app's system settings page so the user can review or revoke access. | The user, not NetLucid, takes action. | V0.5 | S | T |

## FR-PRIVACY — Privacy Monitor

Placement rationale is in the [Roadmap](../07-release/roadmap.md#privacy-monitor-placement). Observable signals are limited by the [Privacy Monitor observability matrix](../03-architecture/android-platform-constraints.md#privacy-monitor-observability-matrix).

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-PRIVACY-001 | The Privacy Monitor shall list, for each sensitive capability (microphone, camera, accessibility, overlay, notification access, device admin, VPN, Usage Access), the apps that hold it, using the FR-APPSEC-001/002 inventory. From V0.5 it also lists granted runtime-permission groups (location, contacts, SMS, call logs, phone, calendar, and others) and unrestricted battery use (OD-048). *(Refined 2026-10-08.)* | Capability view. | V0.5 | M | T |
| FR-PRIVACY-002 | The capability view shall state that holding a capability does not mean the app is using it. | Prevents the "permission = spying" misconception. | V0.5 | M | I, T |
| FR-PRIVACY-003 | While NetLucid is running, the app may record device-level indicators that the microphone or a camera is in use, unattributed to any app unless Android provides attribution to NetLucid. | Only unattributed signals are available to third-party apps. *Deferred 2026-10-11 (OD-070): re-evaluated in V0.8 or later; not committed.* *2026-10-14 (OD-087): stays deferred until after V1.0.* | After V1.0 (not committed) | C | T |
| FR-PRIVACY-004 | The Detection Engine shall correlate capability data with observed behaviour (for example background data use from usage statistics) and shall classify such correlations at evidence level 3 at most. | Correlation is not proof. | V0.7 | S | T |
| FR-PRIVACY-005 | When VPN monitoring is enabled, privacy correlation rules may use per-app destination metadata (unusual destinations, unusual outbound volume). | Destinations are only observable through VpnService. | After V1.0 (not committed) | C | T |
| FR-PRIVACY-006 | Privacy correlation rules shall use the behavioral baseline to detect unusual background activity relative to the app's own history. | Reduces false positives. | V0.9 | S | T |
| FR-PRIVACY-007 | Every privacy finding shall show its evidence level, list its evidence items, and state what the evidence does not prove. | Evidence transparency. | V0.5 | M | T |
| FR-PRIVACY-008 | Privacy and security text shall follow the [language rules](../05-design/design-principles.md#language-rules) and shall never state that someone is listening, watching, or spying unless the finding is a Confirmed Threat whose evidence shows it. | No fear-based messaging. | V0.5 | M | I |

## FR-NETSEC — Network security

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-NETSEC-001 | The app shall assess the connected Wi-Fi network's security type and report weak or open security as a finding. *Refined 2026-10-11 (OD-057, OD-058):* on Android 12 and later (`WifiInfo` security type, no location permission); on Android 10–11 the security type is shown as "Not available on this device". Open network (NS-01) and WEP (NS-02) are findings. *Refined 2026-10-11 (OD-064, probe P18):* WPA and WPA2 are one Android type and are shown as "WPA/WPA2-Personal", never "WPA2"; no finding for them. | Common real-world risk. | V0.6 | M | T |
| FR-NETSEC-002 | The app shall report captive-portal state and Private DNS status. *Refined 2026-10-11 (OD-058):* a network that asks the user to sign in is a finding (NS-03); Private DNS is shown as status, not as a finding. *Refined 2026-10-11 (OD-065, probe P20):* from public API signals only ("in use, provider set", "in use, automatic", "not in use on this network"); the chosen setting is never claimed, because Off and Automatic on a network without DNS over TLS look the same. | Network trust context. | V0.6 | S | T |
| FR-NETSEC-003 | The app shall offer LAN device discovery only when the user starts it, after the user confirms they control the network, with rate limiting. *Deferred 2026-10-11 (OD-056, ADR-0016):* discovery needs `INTERNET` (`NsdManager` and sockets), which V0.6 does not add, so the platform-enforced "no internet access" guarantee stays; planned with the first version that needs `INTERNET` (V0.8 if VPN monitoring stays in scope), otherwise re-decided at V0.95 with targetSdk 37. Design kept in the V0.6 Plan, Appendix A. | Avoids scanning networks without authorisation. | After V1.0, not committed (OD-102, 2026-10-16; was V0.95, deferred from V0.6, OD-086) | S | T, I |
| FR-NETSEC-004 | Network security results shall be expressed as findings. *Refined 2026-10-11 (OD-058, OD-059):* rules NS-01 open network, NS-02 WEP, NS-03 sign-in needed, NS-04 proxy set, all "For your information" (evidence level 1) through the V0.5 Finding model; computed while the screen is visible, not stored. | One finding model. | V0.6 | M | T |

## FR-DETECT — Detection engine and Finding model

The classification ceilings and model invariants are defined once in the [Finding model](../03-architecture/component-architecture.md#finding-model). **Confirmed Threat is intentionally unreachable** until a real, admissible evidence source exists (FR-DETECT-008).

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-DETECT-001 | Every finding shall carry a classification, an evidence level, at least one evidence item, and an explanation giving the reason for the classification. | Explainability. | V0.5 | M | T |
| FR-DETECT-002 | A finding's classification shall not exceed the ceiling for its evidence level. A finding based only on capability (permission) evidence or only on anomaly shall never be Confirmed Threat. | Prevents overstated findings. | V0.5 | M | T |
| FR-DETECT-003 | Confirmed Threat shall require at least one evidence item at level 4 from a source on the documented admissible-source list. | Confirmed means confirmed. | V0.5 | M | T, I |
| FR-DETECT-008 | The admissible-source list shall be empty until a real, admissible evidence source is approved (OD-004 for the source, OD-008 for what qualifies). Until then the engine shall never produce a Confirmed Threat finding, and no UI, notification, or store text shall imply that NetLucid confirms threats. | Confirmed Threat is intentionally unreachable without real evidence. | V0.5 | M | T, I |
| FR-DETECT-004 | Detection rules shall be deterministic, versioned, and identified by a rule ID, and each rule shall document its rationale and known false-positive cases. | Reproducibility and review. | V0.7 | M | I, T |
| FR-DETECT-005 | The engine shall deduplicate findings about the same subject from the same rule. | Avoids alert spam. | V0.7 | M | T |
| FR-DETECT-006 | A finding's classification shall only escalate when new evidence is added, and the explanation shall record what changed. | Escalation must be explained. | V0.7 | M | T |
| FR-DETECT-007 | Explanation text shall be generated from the finding's evidence items and rule, not written ad hoc in UI code. | Consistency and testability. | V0.7 | M | T |

## FR-ALERT — Security alerts

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-ALERT-001 | The alert center shall list every active finding, Suspicious or higher first, filterable by classification and by area (apps, network). | Central place to review findings. *Amended 2026-10-11 (OD-073): was "findings classified Suspicious or higher"; with V0.5/V0.6 rules almost every finding is Informational, so a Suspicious-only list would be empty (US-016).* | V0.7 | M | T |
| FR-ALERT-002 | The alert detail shall show classification, evidence level, evidence items, explanation, what it does not prove, and recommended actions. | Evidence transparency. | V0.7 | M | T |
| FR-ALERT-003 | The user shall be able to mark an alert as reviewed or dismissed. A reviewed or dismissed alert shall reappear when its evidence changes, and always when new evidence escalates it, showing what changed. | User control and less fatigue. *Amended 2026-10-11 (OD-071): was "reappear only if new evidence escalates it"; V0.5 marks already re-show on any evidence change (OD-046), which keeps a new access visible.* *Note 2026-10-13 (V0.7 step 11c, owner decision): a mark is removed only by the user (Undo, "Reset reviewed findings", Delete all), when the app's signer changes, or when the app is no longer in Android's package list (read successfully and not empty). A finding missing from one scan keeps its mark (stored, not applied) and the mark applies again when the finding returns with the marked evidence; before step 11c such a gap deleted the mark (V0.7 Plan §18, row 11c).* | V0.7 | M | T |
| FR-ALERT-004 | The app may post notifications for findings classified High Risk or higher, only after the user grants notification permission, with rate limiting and user-configurable quiet hours. *Moved 2026-10-14 (OD-089, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)): High Risk is unreachable under the Suspicious ceiling (OD-068) and FR-BASELINE-003, and a useful notification needs background work and `POST_NOTIFICATIONS`; after V1.0, not committed.* | Timely, non-intrusive alerts. | After V1.0 (not committed) | S | T |
| FR-ALERT-005 | The app shall not post notifications for Normal or Informational findings. *Moved 2026-10-14 (OD-089): with FR-ALERT-004; NetMeter posts no notifications through V1.0.* | Alert fatigue. | After V1.0 (not committed) | M | T |

## FR-VPN — Optional VPN-based monitoring

This feature is experimental and opt-in. It must not block V1.0 (OD-003). *2026-10-14: the V0.8 spike's verdict is D ([ADR-0018](../08-decisions/0018-v0.8-vpn-spike-default-defer.md)): VPN monitoring is not part of V1.0 (OD-003 closed); these requirements move to after V1.0, not committed. Texts unchanged.*

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-VPN-001 | VPN monitoring shall be off by default and shall start and stop only on explicit user action, after an explanation of what is recorded. | No hidden monitoring. | After V1.0 (not committed) | M | T |
| FR-VPN-002 | VPN monitoring shall record only connection metadata (time, app UID, destination IP, port, protocol, DNS query name, byte counts) and shall never store packet payloads. | Data minimisation. | After V1.0 (not committed) | M | T, I |
| FR-VPN-003 | While VPN monitoring runs, a persistent notification shall show that monitoring is active and offer a stop action. | Visibility. | After V1.0 (not committed) | M | D |
| FR-VPN-004 | The app shall detect when another VPN is active or takes over, explain the conflict, and stop monitoring cleanly. | Only one VPN can be active. | After V1.0 (not committed) | M | T |
| FR-VPN-005 | VPN monitoring shall forward traffic without blocking, modifying, or redirecting it. | Observation only. | After V1.0 (not committed) | M | T |
| FR-VPN-006 | VPN monitoring shall be controlled by a build-time feature flag so it can be excluded from a release that does not meet its exit criteria. | Must not block V1.0. | After V1.0 (not committed) | M | I |

## FR-BASELINE — Behavioral baseline

| ID | Requirement | Rationale | Ver. | Pri. | Verif. |
|---|---|---|---|---|---|
| FR-BASELINE-001 | The app shall learn a per-app baseline of data volume and time-of-day activity from local history, and destinations when VPN data exists. *Amended scope 2026-10-14 (OD-090, OD-091, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)): no destinations (no VPN monitoring in V1.0, OD-003); daily volume from the stored history.* *Amended 2026-10-14 (OD-091, step 3): in V0.9 **daily background volume only**; time of day is deferred past V0.9 (OD-091, 2026-10-14) although P33 found Android's records usable: it needs a new stored data kind (2-hour per-app data, more sensitive) and table, the scan is already over budget (P35), daily volume alone gave 0 false positives (P34), and it was the plan's first scope cut. Recorded for a later version: P33 (API 36, 2026-10-14): 16,027 per-app buckets, all 2 hours long; the oldest 29 days back; 94 of 94 apps with buckets on 7+ days had every bucket inside one local 2-hour slot (zone offset −4 h); verdict `timeOfDay=usable`.* | Detects deviation from an app's own normal. | V0.9 | S | T |
| FR-BASELINE-002 | No deviation finding shall be produced for an app until its baseline has a minimum learning period. | Prevents early false positives. | V0.9 | M | T |
| FR-BASELINE-003 | Deviation alone shall produce findings at evidence level 2 and classification Suspicious at most. | Anomaly is not a threat. | V0.9 | M | T |
| FR-BASELINE-004 | The user shall be able to reset an app's baseline. | Recovers from legitimate behaviour changes. | V0.9 | C | T |
