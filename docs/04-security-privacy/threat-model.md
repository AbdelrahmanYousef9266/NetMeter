# Initial Threat Model

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-11

This is the initial threat model. It is revisited at V0.4 (first stored data), V0.5 (app inventory), V0.6 (first network access), and V0.8 (VpnService). Controls are defined in [Security Architecture](security-architecture.md) and [Privacy Architecture](privacy-architecture.md).

## Assets

| Asset | Class | Present from |
|---|---|---|
| A1 Usage history, findings, baselines, app inventory | DC-3 | V0.4–V0.9 |
| A2 DNS/destination metadata, SSID/BSSID, LAN device data | DC-4 | V0.2 (display), V0.8 (stored) |
| A3 Integrity of NetMeter's code and release | — | V0.1 |
| A4 User trust: correctness and honesty of findings | — | V0.5 |
| A5 The user's network and other users on it | — | V0.6 |

## Threat actors

| Actor | Capability |
|---|---|
| Malicious app on the same device | Normal app permissions. Can send intents to exported components. Can try to read shared storage. |
| Attacker on the local network | Can observe or tamper with unencrypted local traffic and run hostile services. |
| Person with physical access to the unlocked device | Can open NetMeter, change settings, and read what it shows. |
| Supply-chain attacker | Can compromise a dependency, Gradle plugin, or CI action. |
| Repackager | Can publish a modified NetMeter outside Google Play. |
| NetMeter developers (unintentional) | Can introduce data egress, a permission, or misleading wording by mistake. |

## Threats

| ID | Threat (STRIDE) | Asset | Version | Mitigations | Residual risk |
|---|---|---|---|---|---|
| TM-001 | **Information disclosure:** app data uploaded through Android cloud backup or device transfer. | A1, A2 | V0.1 | PRIV-CTRL-003 | Low |
| TM-002 | **Elevation / tampering:** another app invokes an exported component or receives a leaked file URI, or a library adds a hidden component. | A1, A3 | V0.1 | SEC-CTRL-002, -008, -012; from V0.4 SEC-CTRL-017 (every component allowlisted, exported or not) and SEC-CTRL-018 (Room invalidation service removed). No provider or file URI in V0.4 (export through Android's file picker). | Low |
| TM-003 | **Information disclosure:** sensitive data in logs or a debuggable release. | A1, A2 | V0.1 | SEC-CTRL-004, NFR-SECURITY-009 | Low |
| TM-004 | **Information disclosure:** local database read from a rooted, compromised, or forensically imaged device. | A1, A2 | V0.4 | *Reviewed 2026-10-07 (OD-002, ADR-0014):* file-based encryption (credential-encrypted storage: unreadable until the first unlock after boot); DC-3 daily totals only (no UID, names, or finer than a day); retention (90 days by default) and delete all; no backup or device transfer (PRIV-CTRL-003). Android keeps the same per-app data under the same protection. A rooted device is out of scope. SQLCipher revisited when DC-4 is stored (V0.8). *Re-checked against the build, 2026-10-08:* deleted and purged rows do not linger in the files: `PRAGMA secure_delete = ON` overwrites them with zeros, the WAL is truncated to 0 bytes after every purge and delete all, and delete all also runs VACUUM (phone: purge 365 → 30 days leaves WAL 0 B; a marker package name is found in neither `netmeter.db` nor `-wal` after a purge or delete all, `DeleteAllErasesDataTest`); backup and device transfer off, checked on the phone (`bmgr backupnow`: "Backup is not allowed", no `ALLOW_BACKUP` flag) and in CI (`verifyReleaseBackupRules`); no log calls on the history path in release code (the debug-only copy timing logs counts only). What remains: the stored days themselves are readable on a rooted or compromised unlocked device, as Android's own records are. | Low |
| TM-005 | **Information disclosure:** a dependency silently adds INTERNET or another permission and transmits data. | A1, A2 | V0.1 | SEC-CTRL-001, SEC-CTRL-005 | Low |
| TM-006 | **Tampering / disclosure:** cleartext traffic intercepted on the local network (from V0.6). | A2, A5 | V0.6 | SEC-CTRL-003. LAN results treated as untrusted input. *V0.6 (2026-10-11): not triggered: no `INTERNET`, no LAN access (OD-056 B); moves with FR-NETSEC-003.* | Low |
| TM-007 | **Tampering:** compromised dependency, Gradle plugin, or GitHub Action. | A3 | V0.1 | SEC-CTRL-005, -006. Review of every dependency change. | Medium (inherent to the ecosystem) |
| TM-008 | **Elevation:** code injection through dynamic loading or WebView. | A3 | V0.1 | SEC-CTRL-007 | Low |
| TM-009 | **Spoofing:** release key loss or theft enables malicious updates. | A3 | V0.95 | SEC-CTRL-009, Play App Signing | Low |
| TM-010 | **Tampering / DoS:** malformed packets crash or exploit the VPN packet parser. | A2, A3 | V0.8 | SEC-CTRL-013, fuzz tests | Medium |
| TM-011 | **Repudiation / abuse:** NetMeter's LAN scan is used against a network the user does not own, or triggers an intrusion detection system. | A5 | V0.6 | SEC-CTRL-014. *V0.6 (2026-10-11): not triggered: no LAN scan in V0.6 (OD-056 B); moves with FR-NETSEC-003.* | Low |
| TM-012 | **Trust harm:** a false positive frightens a user or leads them to remove a legitimate app. A false negative falsely reassures. | A4 | V0.5 | Finding model invariants. Evidence levels. Language rules. False-positive budget (NFR-TRUST-002). "What this does not prove" text. *V0.5 (planned, 2026-10-08):* level-1 evidence only, so nothing above "Review recommended" (rule R-01 only, which needs four conditions); pre-installed and app-store apps never reach it; banned-word CI gate over every user-facing text (gate 14); the screens say what is not checked and "No findings doesn't mean nothing is wrong. NetMeter can only check what Android lets it see." (RISK-043); phone false-positive review (TC-V05-019). *V0.6 (2026-10-11):* network findings NS-01..NS-04 are "For your information" only (evidence level 1); "What NetMeter checks" ends "No findings doesn't mean nothing is wrong."; no screen says a network is safe or secure (gate 14, language review); the dashboard card says "Last check:" because the network may have changed since. | Medium |
| TM-013 | **Abuse:** a person with physical access uses NetMeter to inspect the owner's app usage and destinations. | A1, A2 | V0.4 | No hidden mode. No remote export. Visible VPN notification. Retention limits. App lock considered for V0.9 (OD-015). *V0.4:* history shows daily totals per app (Android's own Settings shows the same to anyone holding the unlocked phone); delete all; export only through the system file picker after a warning. | Medium |
| TM-014 | **Spoofing:** a repackaged NetMeter with tracking is distributed outside Play. | A3, A4 | V1.0 | Play distribution. Signing-certificate fingerprint published in the README. | Medium (cannot be fully prevented) |
| TM-015 | **Information disclosure:** a developer mistake adds data egress or misleading privacy wording. | A1, A2, A4 | V0.1 | PRIV-CTRL-006, -008. CI gates. Security review triggers. DoD privacy review. | Low |
| TM-016 | **Information disclosure:** an exported usage-history CSV is read by other apps or people, or uploaded by the location the user picks (for example a cloud folder); a crafted app label injects a spreadsheet formula. | A1 | V0.4 | Export only on explicit user action, after a warning that the file lists the apps the user uses and leaves NetMeter's control; Android's file picker, no cached copy (SEC-CTRL-012); no UID or device identifiers; formula guard (TC-V04-010). | Low (user's choice, disclosed) |
| TM-017 | **Information disclosure:** another app learns what NetMeter found about the user's apps, or that the user runs NetMeter. | A1 | V0.5 | No exported component or provider beyond the allowlists (SEC-CTRL-002, -017); findings computed in memory; only finding marks stored, in app-private credential-encrypted storage, no backup (PRIV-CTRL-003); nothing about other apps logged or written to files (PRIV-CTRL-014). Residual, accepted and stated: NetMeter's own presence is visible to apps with broad package visibility. | Low |
| TM-018 | **Tampering / abuse:** a person with the phone marks a finding "dismissed" to hide an app from the owner. | A1 | V0.5 | Dismissed findings stay listed in a "Dismissed" section; a mark stops applying when the app's signer or evidence changes (OD-046); delete all and "Reset reviewed findings" remove all marks. | Low |
| TM-019 | **Spoofing / injection:** a crafted app label or package name in findings misleads the user or injects content. | A4 | V0.5 | Labels and package names shown as plain Compose text (no HTML, links, or formatting); used in intents only as the `package:` URI of that app's own settings; explanations are fixed texts with arguments, never text from the app. | Low |

## Review log

| Date | Version | Result |
|---|---|---|
| 2026-10-11 | V0.6 (review point, against the build; option B) | **What changed:** a passive Network Security screen reads the connected Wi-Fi network's security type, validation and sign-in state, Private DNS status, and whether a proxy is set, through `ConnectivityManager` callbacks with `ACCESS_NETWORK_STATE` only, while visible; the last check stays in memory for the dashboard. **What did not change:** no `INTERNET`, no location, no new permission, component, or dependency (merged release manifest = 0.5.0 except the version; negative pull requests #27–#31 red); nothing stored (no schema change); no SSID, BSSID, address, DNS host name, or proxy host read by Network Security; no log call on the path (phone log check 0). **TM-006, TM-011:** not triggered (no LAN access); they move with FR-NETSEC-003. **TM-012:** extended to network findings (all Informational, coverage card, "Last check:" on the dashboard). **TM-004, TM-013, TM-017:** unchanged (no new stored data; another app can't read the in-memory check). **New threats:** none. **Closed:** none. Risks: RISK-053 Mitigated, RISK-054 Open (accepted), RISK-055 Mitigated. |
| 2026-10-10 | V0.5 (final review, against the build) | **TM-012** re-checked against what was built and measured: rules R-01..R-09 with R-06 below SDK 23 (OD-055); labels "For your information" and "Review recommended" only; nothing above Suspicious can be built; gate 14 green; phone review 0 wrong facts in 29, 9 findings in the app, 0 Review recommended. **TM-017:** no new component (merged release manifest = 0.4.0 + version + four `<queries>` intents), marks in private storage with no backup, the exact log check found 0 installed package names in NetMeter's log, the scan is held in memory only and forgotten by Delete all; NetMeter's own presence stays visible to apps with broad visibility (accepted, stated). **TM-018:** dismissed findings stay listed under "Dismissed (n)" and on the dashboard card ("Reviewed or dismissed (n)"); a mark stops applying when the app's signer or the evidence changes (JVM and Room tests); Delete all removes every mark. **TM-019:** labels and package names are shown as plain Compose text (no HTML, no links); intents carry only the app's own `package:` URI or none. Residual risks unchanged. |
| 2026-10-08 | V0.5 (plan, app inventory) | TM-012 updated for the V0.5 rules, labels, and word gate; new TM-017 (another app learns findings or that NetMeter is used), TM-018 (dismissal used to hide an app), TM-019 (crafted labels). No new permission, component, or network access: package visibility through four targeted `<queries>` intents (ADR-0015). TM-004 unchanged (the only new stored data are finding marks in the same database). To be re-checked against the build at the V0.5 exit. |
| 2026-10-08 | V0.4 (final review, against the build) | TM-004 re-checked against what was built and measured on the phone: file-based encryption, daily totals only, `secure_delete`, VACUUM and WAL truncation on delete all, WAL truncation after every purge (the 9.7 MB WAL left by the first purge implementation was found by the performance test and fixed), backup and device transfer off (phone and CI gate). Residual stays **Low**. TM-003: the only new log is debug-only (counts and milliseconds), absent from the release build. TM-016: export busy state added; no copy kept. TM-002: unchanged (no component added; manifest identical to 0.3.0 apart from the version). No new threat. |
| 2026-10-07 | V0.4 (first stored data) | TM-004 residual lowered to Low with OD-002 (file-based encryption only) and the data minimisation of OD-038; TM-002 extended to hidden library components (SEC-CTRL-017, -018, RISK-040); TM-013 updated for history and export; TM-016 added for CSV export. No new permission, component, or network access. |

## Out of scope

- A fully compromised (rooted) device or a malicious OEM firmware. NetMeter cannot protect itself or the user against these, and must not claim to.
- Nation-state attackers.
