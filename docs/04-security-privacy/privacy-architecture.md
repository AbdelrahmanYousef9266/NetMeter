# Privacy Architecture

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14

NetMeter is local-first ([ADR-0009](../08-decisions/0009-local-first-privacy-architecture.md)). This document defines how data is classified, where it may go, and the controls that enforce this. The requirements are NFR-PRIVACY-001..009 in [Non-Functional Requirements](../02-requirements/non-functional-requirements.md#nfr-privacy).

## Data classification

| Class | Name | Definition | Handling |
|---|---|---|---|
| DC-1 | Non-personal | App metadata, product-area metadata, build information. | No restrictions. |
| DC-2 | Device configuration | Current network type, IP addresses, DNS servers, Wi-Fi signal. | Displayed, not stored unless a requirement needs it. Never leaves the device by default. |
| DC-3 | Personal activity | Installed-app inventory, per-app usage and history, findings, alerts, baselines. | Stored only on the device with a retention limit and deletion. Encrypted at rest per OD-002. Never leaves the device by default. Never logged. |
| DC-4 | Sensitive personal | Location-equivalent data (SSID, BSSID, LAN device names) and browsing-equivalent data (DNS query names, destinations from VPN monitoring). | As DC-3, plus the shortest retention, an explicit opt-in feature, and exclusion from export unless the user selects it. |

## Data inventory

| Data | Class | Source | First version | Stored? | Retention | Leaves device? |
|---|---|---|---|---|---|---|
| Product-area status | DC-1 | Static, in app | V0.1 | No | — | No |
| Network state, IP, DNS, Wi-Fi signal and link details | DC-2 | ConnectivityManager, WifiInfo | V0.2 | No (read only while the screen is visible; never logged) | — | No |
| Network Security facts of the connected Wi-Fi network: security type, Android-verified internet access, sign-in (captive portal) state, Private DNS status (in use or not; no host name), proxy set or not (no host). Enums and booleans only | DC-2 | `ConnectivityManager` default-network and Wi-Fi-transport callbacks (`NetworkCapabilities`, `WifiInfo.getCurrentSecurityType()` on API 31+, `LinkProperties`), `getDefaultProxy()` (set or not) | V0.6 | **No:** read only while Network Security is visible (callbacks removed 5 s after it stops); the last check of this process is kept **in memory only** (`NetworkSecuritySession`) for the dashboard card and is gone when the process ends; never written to files, never logged (TC-V06-013). Nothing for Delete all to remove | — | No |
| Network findings (NS-01..NS-04) | DC-2 | Rules in `:core:domain` (V0.6); in `:core:detection` since V0.7 (step 6, behaviour unchanged) | V0.6 | **No:** computed while Network Security is visible (OD-059); no marks, no network identity (subject `wifi:current`) | — | No |
| SSID, BSSID | DC-4 | Wi-Fi APIs, location permission | Not read in V0.2 (OD-019); **not read in V0.6** either (OD-057: no location permission; Android redacts them without it, probe P18) | No | — | No |
| Settings (retention period, copied range) | DC-1 | User, app | V0.4 (moved from V0.2, OD-020) | Yes: DataStore file `netmeter_settings.preferences_pb` in the app's private `files/datastore/` directory, `/data/user/0/com.teckflame.netmeter/files/datastore/` (one instance; excluded from backup; a corrupt file is replaced fail-safe by defaults plus a copy-only floor of now, so deleted days can never be copied back and stored history is kept, OD-037) | Until delete all | No |
| History start time ("history starts" cutoff, set by delete all) | DC-1 | App | V0.4 (OD-037) | Yes (same DataStore file) | Survives delete all by design: it only records when the user last deleted everything, so deleted days are never copied back | No |
| Live device rates and session totals | DC-2 | TrafficStats | V0.3 | No (in memory while a screen shows them; never logged) | — | No |
| Per-app usage (live view: today, last 24 hours) | DC-3 | NetworkStatsManager (Usage Access) | V0.3 | No (shown only) | — | No |
| Per-app daily usage history: day, package name or category, network, foreground and background received and sent bytes | DC-3 | Copied from NetworkStatsManager when NetMeter is opened (OD-033, OD-038) | V0.4 | Yes: Room database file `netmeter.db` (with SQLite's `netmeter.db-wal` and `netmeter.db-shm`) in the app's private `databases/` directory, `/data/user/0/com.teckflame.netmeter/databases/` (`:core:database`; credential-encrypted storage, excluded from backup and device transfer; OD-002) | 30 days, 90 days (default), or 1 year (OD-014); removed when NetMeter is next opened (with `secure_delete` on, the rows are overwritten with zeros, and the WAL is truncated to 0 bytes after the purge); delete all (the rows are deleted, then `VACUUM` and a WAL checkpoint that truncates `netmeter.db-wal` to 0 bytes leave no deleted data in the files; the files remain) | Only by user export (CSV through Android's file picker, OD-035) |
| Whole-device daily usage history: day, network, received and sent bytes | DC-3 | As above | V0.4 | Yes (as above) | As above | Only by user export (as above) |
| Exported usage history (CSV file the user saves) | DC-3 | `ExportUsageHistoryUseCase`, only after the export warning (OD-035) | V0.4 | Not by NetMeter: written once, only to the document the user picks in Android's file picker; NetMeter keeps no copy and cannot delete it | Up to the user (outside NetMeter's control, as the warning says) | Only where the user saves it (for example a cloud folder) |
| Database helper files `netmeter.db-journal` and `netmeter.db.lck` (same `databases/` directory) | — (no user data) | SQLite and AndroidX SQLite (Room 3) | V0.4 | Yes: `-journal` is SQLite's rollback journal (empty while the database runs in write-ahead-log mode); `.lck` is an empty lock file AndroidX SQLite uses to coordinate access to the database. Both 0 bytes on the phone (2026-10-07). | Not removed: they hold no user data (delete all leaves `netmeter.db` and its helper files in place, without deleted data) | No |
| App names and icons for per-app rows | DC-3 | PackageManager, launcher apps only (ADR-0013) | V0.3 | No (shown only; never logged) | — | No |
| App-use history (which apps were opened, when) | DC-3 | UsageStatsManager | **Not read** (banned by PRIV-CTRL-012) | No | — | No |
| App inventory and capabilities: package name, label, icon, and version name (display only), requested and granted permissions, special access (accessibility, notification access, device admin, VPN service, Usage Access, overlay, install unknown apps, unrestricted battery use), install source, signing-certificate SHA-256, target SDK, debuggable, pre-installed, install and update times, `isMonitoringTool` | DC-3 | PackageManager, AppOpsManager, AccessibilityManager, DevicePolicyManager, PowerManager, `Settings.Secure` (V0.5 Plan §2); only apps visible through `<queries>` (OD-041, ADR-0015) | V0.5 | **No:** read at each scan while App Security or Privacy Monitor is visible, held in memory for the process only and forgotten by delete all (step 12); never logged or written to files (PRIV-CTRL-014). No exported components are read (OD-042). | — | No |
| Findings | DC-3 | Rules R-01..R-09 in `:core:domain` (V0.5); with the correlation rules C-01 and C-02 in `:core:detection` (V0.7) | V0.5 | **No:** computed at each scan (OD-046); V0.7's correlation findings likewise (OD-071) | — | No |
| Correlation inputs (V0.7): each app's background bytes **sent** per day over the last 7 complete stored days, compared with what the app is allowed to do (accessibility, microphone, camera) | DC-3 | The stored per-app daily usage history (rows above), one read per scan (RISK-060); the scan's app inventory | V0.7 | **No new data:** read from the history NetMeter already stores, compared in memory during the scan; the result (status, number of stored days, the findings) is kept in memory with the scan only (`AppScan.correlation`) | — | No |
| Security Alerts list (V0.7, UI-SCR-060) | DC-3 | Built from the last app scan and network check of the process (`AlertSession`) | V0.7 | **No:** in memory for the process only, never written, logged, or sent; no notifications (OD-071, OD-072) | — | No |
| Scan diagnostics (V0.7 steps 11c–11g): how many apps couldn't be fully read, how many times the scan ran, and how long its parts took (milliseconds) | DC-1 | The scan | V0.7 | **No:** in memory with the scan only; never logged; read only by the instrumented phone checks, which write counts and times to the app's own files during a manual check | — | No |
| Finding marks ("reviewed" / "dismissed"): finding id, status, signer digest, evidence fingerprint (SHA-256 of the rule version, classification, and evidence), local day marked; **since V0.7 (schema 3, OD-071) also the classification marked (`INFORMATIONAL` or `SUSPICIOUS`) and the kinds of the finding's evidence (kind names such as `SPECIAL_ACCESS_ENABLED`, never their values)**, both null for marks set before V0.7. No label or free text. finding id = SHA-256 of the rule id and the app's **package name** (`Finding.stableId`, `<rule id>|app:<package name>`). This is **pseudonymous, not anonymous**: package names can be listed (any installed app's name is visible on the phone), so anyone who can read the database can recompute the id for each package and tell which app every mark belongs to. The signer digest is the SHA-256 of the app's signing certificate, which identifies the app's publisher. The table is therefore treated as DC-3 like the rest of the database (step 9b) | DC-3 | User action on a finding | V0.5 | Yes: table `finding_acknowledgement` in `netmeter.db` (schema 2, migration 1 → 2, built in V0.5 step 9; schema 3 adds the two columns, migration 2 → 3, V0.7 step 9; same protection as the history: credential-encrypted storage, no backup, `secure_delete`) | **Since V0.7 (steps 9, 11c, 11e):** until Undo, "Reset reviewed findings", delete all, the app is no longer in Android's package list (read successfully and not empty), or the app is signed by a different known certificate. A mark whose finding is absent from a scan or whose evidence changed is **kept but doesn't apply**, and applies again when the marked evidence returns (V0.5 removed such marks at the next scan) | No |
| LAN discovery results | DC-4 | NSD and sockets | **Not in V0.6** (OD-056: needs `INTERNET`; deferred with FR-NETSEC-003) | — | — | No |
| VPN connection metadata | DC-4 | VpnService | After V1.0 (not committed) (V0.8 spike verdict D, 2026-10-14) | Yes | Not stored before V1.0: no VPN monitoring. The spike stored nothing | No |
| Behavioral baselines | DC-3 | Derived | V0.9 | Yes | Rolling window | No |

## Privacy controls

| ID | Control | Requirements | Verified by |
|---|---|---|---|
| PRIV-CTRL-001 | No INTERNET permission until an ADR introduces it. *Re-decided at V0.6 (2026-10-11, OD-056, ADR-0016): not added; next with the first version that needs it (V0.8 if VPN monitoring stays in scope), at the latest V0.95.* *V0.8 (2026-10-14, OD-079, [ADR-0018](../08-decisions/0018-v0.8-vpn-spike-default-defer.md)): not added; V0.8 is a spike, and `INTERNET` exists only in its probe test APK. Added to an app build only if the verdict is C and the owner approves an experimental flavor (then a new ADR); LAN discovery stays deferred to V0.95 (OD-086).* *2026-10-14: the verdict is D: no `INTERNET` for VPN monitoring before V1.0; the next decision is LAN discovery at V0.95 (OD-086).* | NFR-PRIVACY-003 | CI manifest check (SEC-CTRL-001). Instrumented socket test. |
| PRIV-CTRL-002 | No analytics, ads, telemetry, attribution, remote config, or crash SDKs. | NFR-PRIVACY-002 | Dependency denylist in CI. [Dependency register](third-party-dependencies.md) review. |
| PRIV-CTRL-003 | Backup and device transfer disabled: `allowBackup=false`, `dataExtractionRules` excluding all domains for cloud backup and device transfer (API 31+), `fullBackupContent` excluding all for API 29–30. | NFR-PRIVACY-004 | Merged-manifest inspection. From V0.4, CI gate `verifyReleaseBackupRules` checks the rule files' contents (every domain holding NetMeter data excluded, no `<include>`). `adb` backup test (TC-V04-017). |
| PRIV-CTRL-004 | Data classification and retention applied to every stored data type. V0.4: daily history only, with the fields listed in the inventory; retention purge when NetMeter is opened (OD-014, OD-034). | NFR-PRIVACY-007/008 | Privacy review in DoD. Retention tests (TC-V04-004). |
| PRIV-CTRL-005 | Delete all data: the settings are replaced by defaults plus a history start time of now, then the history is deleted, so deleted days are never copied back, also after an interrupted delete all (OD-037). The deleted rows are then erased from the files: `VACUUM`, then `PRAGMA wal_checkpoint(TRUNCATE)` (the WAL is 0 bytes afterwards); the database files remain but contain no deleted data (decision 2026-10-07). Delete all runs inside the history write lock, so a running copy cannot store old days afterwards. The retention purge erases too (step 10a, 2026-10-08): the database runs with `PRAGMA secure_delete = ON` (deleted rows and freed pages are overwritten with zeros), and after a purge that deleted rows the WAL is truncated to 0 bytes (`wal_checkpoint(TRUNCATE)`, inside the write lock); a truncation blocked by a reader never undoes the purge and is retried at the next purge and once at every process start. Measured on the phone (TC-V04-013, 365 days × 300 rows): before this change the purge 365 → 30 days left a 9.7 MB WAL; with it the WAL is 0 B after the purge (median 337 ms instead of 249 ms), and `DeleteAllErasesDataTest` finds no purged marker in either file (2026-10-08). If the settings file is later found corrupt, it is replaced by defaults plus a copy-only floor of now, so a lost cutoff cannot bring deleted days back either. *From V0.5 (OD-046, step 9):* delete all also deletes every finding mark, in the same write lock: cutoff, then marks, then history, then `VACUUM` and WAL truncation, which erase both from the shared database file (TC-V05-023, RISK-049). *V0.5 step 12:* last, the process's in-memory app scan is forgotten (no result, no marks on screen; the screens scan anew when opened). | FR-APP-005 | Test (TC-V04-009: `DeleteAllErasesDataTest` delete all and purge marker tests, `secureDeleteIsOn`). |
| PRIV-CTRL-006 | External transmission gate (below). | NFR-PRIVACY-005 | ADR review. |
| PRIV-CTRL-007 | Visible monitoring: any monitoring outside a visible screen runs in a foreground service with a persistent notification and a stop action. | NFR-PRIVACY-006 | Demonstration (V0.8). |
| PRIV-CTRL-008 | Privacy statement review: About screen, dashboard banner, Data Safety, and privacy policy are checked against this inventory every release. | NFR-PRIVACY-009 | Release checklist. |
| PRIV-CTRL-009 | VPN monitoring records metadata only and never stores payloads. | FR-VPN-002 | Code inspection. Test (after V1.0, not committed: V0.8 spike verdict D). |
| PRIV-CTRL-010 | Permission rationale before every runtime or special permission. | FR-APP-006 | UI tests (V0.3+, UI-SCR-011). |
| PRIV-CTRL-011 | No library may trigger a network fetch on NetMeter's behalf. The AndroidX EmojiCompat startup initializer is removed from the merged manifest (see below). | NFR-PRIVACY-001, NFR-PRIVACY-003 | Merged-manifest check (SEC-CTRL-001 task). |
| PRIV-CTRL-012 | **No app-use history.** Usage Access is used for network data usage only. Production code must not reference `UsageStatsManager`, `UsageEvents`, `UsageStats`, `queryUsageStats`, `queryEvents`, `queryEventStats`, `queryAndAggregateUsageStats`, or `USAGE_STATS_SERVICE`; `NetworkStatsManager` is allowed. The Usage Access explanation screen says so. | FR-TRAFFIC-005, NFR-PRIVACY-001 | `verifyNoUsageEventsApi` in `./gradlew build` with fixture tests ([ADR-0013](../08-decisions/0013-v0.3-usage-access-and-launcher-visibility.md)). |
| PRIV-CTRL-013 | **No silent destructive migration.** Production code must not call Room's `fallbackToDestructiveMigration*`; a destructive schema change needs an ADR, a user-visible notice, and re-copying from Android's records. Package names and usage values are never logged (OD-038). | NFR-PRIVACY-008 | CI source check with fixtures (TC-V04-008); inspection and logcat check (TC-V04-020). |
| PRIV-CTRL-014 | **No app inventory in logs or files** (V0.5, OD-042): package names, app labels, permission lists, special-access states, and findings are never logged (debug or release) or written to files by the app; the only stored app data are the finding marks (OD-046). | NFR-PRIVACY-001, NFR-PRIVACY-007 | Inspection; logcat check during the manual pass (TC-V05-017). |

### Library initializers (PRIV-CTRL-011)

AndroidX registers some components to start automatically through `androidx.startup.InitializationProvider`. **EmojiCompat** (`androidx.emoji2`, pulled in by Compose) is one of them. Its default configuration may ask the Google Play services font provider to download an emoji font. NetMeter has no INTERNET permission, so it cannot download anything itself. The request would be made by Play services in its own process, but it would still start because NetMeter was launched.

**Decision (2026-10-04):** `androidx.emoji2.text.EmojiCompatInitializer` is removed from the merged manifest with `tools:node="remove"`. Emoji are rendered with the system font. NetMeter V0.1 shows no user-generated text, so nothing is lost. The merged-manifest check fails if this initializer reappears, for example after a library upgrade. The other startup initializers (`ProcessLifecycleInitializer`, `ProfileInstallerInitializer`) do no network access and are kept.

### Android backup

V0.4 (ADR-0014): the history database and the DataStore file are covered by the same exclusions; TC-V04-017 checks it.


`android:allowBackup="false"` alone does not stop device-to-device transfer for apps targeting API 31+. PRIV-CTRL-003 therefore requires both the backup flag and data-extraction rules that exclude everything from cloud backup and from device transfer.

## External transmission gate

Any feature that would send data off the device, including to a server operated by NetMeter, needs all of the following before implementation:

1. A documented technical reason that on-device processing cannot meet.
2. A privacy review by Abdelrahman (sole developer), recorded in the ADR.
3. A data classification of every field transmitted, using the table above.
4. In-app disclosure, and consent where required by law or Google Play policy. Consent is required for DC-3 and DC-4 data.
5. An ADR recording the decision, the endpoint, the retention on the receiving side, and the update to the Data Safety declaration.

User-initiated sharing (for example the CSV export through Android's file picker, FR-TRAFFIC-008, OD-035) does not pass through this gate, because the user chooses the destination. It still requires an explicit confirmation that the data is leaving NetMeter (the export warning on UI-SCR-022).

## Network egress controls from V0.6

*V0.6 (2026-10-11, OD-056, ADR-0016): not triggered, because `INTERNET` is not added. These controls apply when a later version introduces it; the detailed design is kept in the [V0.6 Plan, Appendix A](../07-release/v0.6-plan.md#appendix-a-deferred-lan-discovery-with-internet-option-a).* *V0.8 (2026-10-14): still not triggered (spike, [ADR-0018](../08-decisions/0018-v0.8-vpn-spike-default-defer.md)). The bullets below were written for LAN discovery; if the V0.8 verdict is C, the forwarding `INTERNET` brings has its own controls ([V0.8 Plan](../07-release/v0.8-plan.md) §2.3: flag-off manifest baseline, dex gate, sockets only in `:core:vpn`'s forwarder, which forwards only to the underlying network's DNS servers).*

When the INTERNET permission is introduced for LAN features, these controls apply:

- No HTTP client library (OkHttp, Retrofit, Ktor client) is added without an ADR. The dependency denylist enforces this.
- Network code is confined to `:core:data` sources reviewed for destination. LAN discovery only addresses private or link-local ranges on the current network.
- A test or lint rule checks that no source code contains public internet hostnames or URLs, except a documented allowlist (for example a privacy policy link opened in the user's browser).

## Google Play Data Safety

Data processed only on the device is not "collected" under Google Play's definition. As long as nothing passes the external transmission gate, the Data Safety declaration states that no data is collected or shared. This must be re-confirmed against current Play guidance at V0.95 (RISK-010). *V0.5 (step 12):* draft answers and reasoning, including the installed-apps data type and the user-initiated CSV export, and the declarations 0.5.0 does and does not need, are in [V0.5 Test Plan, Appendix A](../06-testing/v0.5-test-plan.md). *V0.6 (step 8):* still "no data collected or shared": Network Security reads Wi-Fi facts on the device only and stores nothing; no new declaration ([V0.6 Test Plan, Appendix A](../06-testing/v0.6-test-plan.md)). *V0.7 (step 12, draft):* still "no data collected or shared": the detection engine, the correlation, and Security Alerts run on the device; the only new stored data are two columns of the existing marks (kinds and a classification, no values), kept on the phone; no new permission, no `INTERNET`, no notifications ([V0.7 Test Plan, Appendix A](../06-testing/v0.7-test-plan.md)).

## Privacy impact review checklist

Used by the [Definition of Done](../07-release/definition-of-done.md) for any change that adds data, a permission, a dependency, or a component:

- Which data classes are read, stored, displayed, or exported?
- Is the data inventory above updated?
- Is retention defined and deletion covered?
- Does anything leave the device? If yes, has it passed the external transmission gate?
- Do the About screen, dashboard banner, and Data Safety draft still tell the truth?
- Is any monitoring possible while the app is not visible? If yes, is it visible and stoppable?
