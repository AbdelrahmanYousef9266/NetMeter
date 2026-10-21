# Privacy Policy (draft)

> **Status:** Approved (owner, 2026-10-19; V0.95 build step 9; OD-011, TC-V095-015). Not published: the placeholders stay until the LLC, the support address, the URL, and the effective date exist (P0, OD-011, P3c) · **Owner:** Abdelrahman (sole developer)
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

The text of NetLucid's privacy policy, from the [V0.95 Plan](../07-release/v0.95-plan.md) §4 list "what the policy must say" (with the owner's decision of 2026-10-19 that adds the Security Alerts visit time and the date Delete all keeps) and the [Privacy Architecture](privacy-architecture.md) inventory. The page to upload is [privacy-policy.html](privacy-policy.html), with the same text. Every sentence is backed by the code, a gate, a test, or a document (the table at the end). Plain language in the [store listing](../07-release/store-listing.md)'s style; no safety or legal-compliance claim (RISK-011, gate 14).

**Placeholders** (filled in before publishing; never guessed):

| Placeholder | What it becomes | Settled by |
|---|---|---|
| `[LEGAL NAME — TeckFlame LLC, being formed]` | The publisher's legal name as registered | P0 (TeckFlame LLC formed), OD-006 |
| `[SUPPORT EMAIL @teckflame.com]` | The dedicated support address | OD-011 (owner's task) |
| `[EFFECTIVE DATE]` | The day the policy is published | P3c |
| `[POLICY URL]` | The page's address on teckflame.com, also entered in Play Console; for example `https://netlucid.teckflame.com/privacy` (the planned subdomain form, an example, not a decided address); owner 2026-10-21: no netlucid.com domain | P3c, P4 |

---

## The policy

# NetLucid Privacy Policy

Effective date: [EFFECTIVE DATE]
This policy is published at [POLICY URL].

NetLucid is an Android app published by [LEGAL NAME — TeckFlame LLC, being formed]. This policy explains what NetLucid reads on your phone, what it keeps, and how you can delete it.

### NetLucid has no internet access

NetLucid doesn't have Android's internet permission, so it can't send anything off your phone. Nothing NetLucid reads or stores leaves your phone, except a CSV file of your usage history that you choose to export and save yourself through Android's file picker. We don't receive any of your data.

### What NetLucid reads, and when

NetLucid reads the following only while it is open, as Android reports it:

- network details: the connection type, IP and DNS details, and the Wi-Fi signal;
- data usage for the whole phone, and, with Usage Access, for each app;
- the apps installed on your phone and the access they have, such as permissions, accessibility, notification access, and how each app was installed;
- for the Wi-Fi network you're connected to: its security type and state, such as whether it asks you to sign in, whether Private DNS is in use, and whether a proxy is set. NetLucid never reads the network's name or any address.

### Usage Access

Data usage per app needs Android's Usage Access. NetLucid uses it only to read how much data each app sent and received, as recorded by Android. It doesn't read which apps you open or when. You can say no, and you can turn Usage Access off at any time in Android's settings; NetLucid keeps working without it.

### What NetLucid keeps on your phone

NetLucid keeps these in its own storage on your phone:

- your daily usage history, per app and for the whole phone, for 30 days, 90 days (the default), or 365 days, as you choose;
- your settings;
- the findings you marked as reviewed or dismissed;
- when each app finding was first shown;
- when you last opened Security Alerts, so it can show what's new;
- for each app NetLucid compares with its own usual background data, the day it started learning.

A marked finding, a first-shown time, and a learning day are saved with the app's package name, or a code made from it, and a fingerprint of the app's signing certificate. Together they identify the app.

NetLucid's data is excluded from Android backup and from device-to-device transfer, so it isn't copied to your cloud backup or to a new phone.

### How to delete it

- **Delete all data**, in NetLucid's Settings › Data management, removes everything above except the date you used it, which stops NetLucid copying the deleted days back from Android. Your settings go back to their defaults.
- **The history period:** choosing a shorter period removes the older days.
- **Uninstalling NetLucid** removes all of its data from your phone.
- A CSV file you exported is yours: NetLucid keeps no copy of it and can't delete it.

### No analytics, ads, or accounts

NetLucid has no analytics, no ads, no crash reporting, and no accounts, and it contains no third-party software that collects data.

### Children

NetLucid is not directed at children.

### Changes to this policy

If this policy changes, the new version is published at the address above with a new effective date, and the change is announced in NetLucid's store listing.

### Contact

Questions about this policy or about NetLucid: [SUPPORT EMAIL @teckflame.com].

---

## Notes for the owner (not part of the policy)

- **Children (Verify):** "not directed at children" follows plan §4; the target audience is 18 and over (owner, 2026-10-19); check the wording against Play's current Families policy and the target-audience answer in [data-safety.md](../07-release/data-safety.md) before publishing.
- **Hosting:** teckflame.com, a static page with no third-party resources (plan §4, option A; RISK-077: check the browser's network panel after uploading: only the page itself loads).
- **"We":** the publisher named in the first paragraph; the policy makes no promise about other services.

## Claim table: every sentence and what backs it

| # | Policy sentence (short) | Backed by |
|---|---|---|
| 1 | No internet permission; can't send anything off the phone | No `INTERNET` in the merged manifest: `verify<Variant>MergedManifest` (forbidden permissions), `NoNetworkAccessTest`; PRIV-CTRL-001; [ADR-0020](../08-decisions/0020-v0.95-target-37-play-signing-no-internet.md) |
| 2 | Nothing leaves the phone except a CSV the user exports and saves through the file picker | The external transmission gate (PRIV-CTRL-006); the export: `ExportUsageHistoryUseCase`, the export warning (OD-035), the inventory row "Exported usage history" |
| 3 | We don't receive any data | Sentences 1–2; PRIV-CTRL-002 (no SDK that sends) |
| 4 | Reads only while it is open | No background work: `verifyNoBackgroundScheduling` (OD-097); the history copy runs when NetLucid is opened (OD-033); About `feature_settings_privacy_this_version`; the store listing |
| 5 | Network details: connection type, IP and DNS, Wi-Fi signal | Inventory "Network state, IP, DNS, Wi-Fi signal"; `feature_dashboard_area_network_description` |
| 6 | Data usage for the whole phone and, with Usage Access, per app | Inventory "Live device rates", "Per-app usage", "Per-app daily usage history"; `NetworkStatsManager` (Usage Access) |
| 7 | Installed apps and their access, how each was installed | Inventory "App inventory and capabilities"; `feature_settings_privacy_app_security` |
| 8 | Wi-Fi security type and state; never the name or an address | Inventory "Network Security facts" (enums and booleans only), "SSID, BSSID: not read" (OD-019, OD-057, no location permission); `feature_settings_privacy_network_security` |
| 9 | Usage Access only for data per app; not which apps you open | PRIV-CTRL-012, `verifyNoUsageEventsApi`; the Usage Access explanation (`feature_traffic_rationale_will_read`, `_wont_read`) |
| 10 | You can say no or turn it off; NetLucid keeps working | "Not now" (NFR-PERM-003); `feature_traffic_rationale_turn_off` |
| 11 | Daily history 30 / 90 (default) / 365 days | `RetentionPeriod` (`DAYS_30`, `DAYS_90` default, `DAYS_365`); Data management |
| 12 | Settings | Inventory "Settings" (DataStore `netmeter_settings.preferences_pb`) |
| 13 | Marked findings | Inventory "Finding marks"; `feature_settings_privacy_stored` |
| 14 | When each app finding was first shown | Inventory "First-shown times of app findings" (OD-096) |
| 15 | When you last opened Security Alerts | Inventory "Last visit of Security Alerts" (`alerts_last_visit_epoch_millis`, `HistorySettings.alertsLastVisit`); `feature_settings_privacy_security_alerts` |
| 16 | The day learning started, per compared app | Inventory "Baseline anchors" (OD-093); `feature_settings_privacy_baseline` |
| 17 | Saved with the package name or a code made from it and a signing-certificate fingerprint; together they identify the app | Inventory (marks: SHA-256 code from the package name, signer digest; anchors: `pkg:<package name>`, signer digest; first-shown: SHA-256 code); `feature_settings_privacy_stored` |
| 18 | Excluded from backup and device transfer | PRIV-CTRL-003: `allowBackup="false"`, `data_extraction_rules.xml`, `backup_rules.xml`; `verify<Variant>BackupRules` |
| 19 | Delete all removes everything except the date used, which stops re-copying; settings to defaults | `DeleteAllDataUseCase` (`HistorySettings(historyStart = now)`, `marks.removeAll()`, `history.deleteAll()`); PRIV-CTRL-005; `DeleteAllErasesDataTest`, `DeleteAllResetsScanTest` |
| 20 | A shorter history period removes older days | `PurgeExpiredHistoryUseCase`; the shorter-period confirmation (Data management) |
| 21 | Uninstalling removes all data | The data lives only in the app's private storage (inventory: `files/datastore/`, `databases/`), which Android deletes with the app; no backup (18) |
| 22 | NetLucid keeps no copy of an exported CSV and can't delete it | Inventory "Exported usage history" |
| 23 | No analytics, ads, crash reporting, accounts, data-collecting SDKs | PRIV-CTRL-002; `verify<Variant>DependencyDenylist`; [third-party dependencies](third-party-dependencies.md); no sign-in or account code, no account permission ([permissions strategy](permissions-strategy.md)) |
| 24 | Not directed at children | Plan §4; target audience draft in [data-safety.md](../07-release/data-safety.md) (**Verify**) |
| 25 | Changes: new version, new date, announced in the store listing | Plan §4 |
| 26 | Contact: the support address | OD-011 |
