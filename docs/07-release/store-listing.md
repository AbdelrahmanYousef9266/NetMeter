# Store Listing

> **Status:** Approved (owner, 2026-10-19; V0.95 build step 8; the "Your data" sentence updated in step 9, 2026-10-19, [V0.95 Language Review](../05-design/v0.95-language-review.md) §5) · **Owner:** Abdelrahman (sole developer)
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

The Google Play store listing text, pasted into Play Console at the Play track's step P4 ([V0.95 Plan](v0.95-plan.md) §13.3). Every claim is backed by the code or a privacy document (table below); a change to the app that makes a claim untrue changes this file in the same pull request (NFR-TRUST-001, RISK-011). **Character counts** (counted 2026-10-19): app name 8, short description 80 (at the limit), full description 2,420.

**Play's limits (Verify on Play Console's current help before filing, P4):** app name 30 characters, short description 80, full description 4,000.

**App name:** NetLucid (8 characters).

**Short description** (80 characters, at the limit):

> See your network, data usage, and app access. On your phone, no internet access.

**Full description** (2,420 characters):

> NetLucid shows you what Android reports about your network, your data usage, and the access your apps have. Everything it reads stays on this phone: NetLucid has no internet access, no account, no ads, and no analytics.
>
> What each area shows:
> • Network: your connection type, IP and DNS details, and Wi-Fi signal. The Wi-Fi network's name isn't shown, because Android shares it only with apps that have location access, and NetLucid doesn't ask for location.
> • Traffic: live data rates while the screen is open, and data usage per app for today and the last 24 hours.
> • Usage history: a daily total per app, kept on this phone for 30 days, 90 days (the default), or a year, as you choose. You can export it as a CSV file you save yourself.
> • App Security: which apps have powerful access, such as accessibility, notification access, or device admin, and how each app was installed, with an explanation of what that access allows.
> • Privacy Monitor: which apps are allowed to use your microphone, camera, location, and other sensitive features. Being allowed doesn't mean an app is using them.
> • Network Security: how the Wi-Fi network you're connected to is set up: its security type, whether it asks you to sign in, whether Private DNS is in use, and whether a proxy is set.
> • Security Alerts: the findings of these checks in one list, each with why you're seeing it, what NetLucid found, what it doesn't show, and what you can do in Android's settings.
>
> Usage Access: per-app data usage needs Android's Usage Access. NetLucid uses it only to read how much data each app sent and received. It doesn't read which apps you open or when. You can say no, and turn it off any time in Android's settings.
>
> What NetLucid doesn't do: it works only while you have it open, runs nothing in the background, and sends no notifications. It doesn't look at the content of your traffic, doesn't look for other devices on your network, and doesn't change any setting itself: its buttons open Android's own settings pages.
>
> Its limits: NetLucid can only check what Android lets it see. Apps in Secure Folder or a work profile aren't checked. No findings doesn't mean nothing is wrong.
>
> Your data: the usage history, your settings, and the findings you mark are stored on this phone only, are not included in Android backup or device-to-device transfer, and are removed with Delete all data in Settings, which keeps only the date you used it.

**Every claim and what backs it:**

| Claim | Backed by |
|---|---|
| No internet access | No `INTERNET` permission: merged release manifest gate (`verifyReleaseMergedManifest`, forbidden permissions), `NoNetworkAccessTest`; PRIV-CTRL-001 ([privacy architecture](../04-security-privacy/privacy-architecture.md)); About `feature_settings_privacy_this_version` |
| Stays on this phone | PRIV-CTRL-001; About `feature_settings_privacy_local_first` |
| No account | No sign-in or account code in any module; the release manifest's four permissions (V0.95 step 3), no account permission ([permissions strategy](../04-security-privacy/permissions-strategy.md)) |
| No ads, no analytics | PRIV-CTRL-002; the dependency denylist (`verify<Variant>DependencyDenylist`); [third-party dependencies](../04-security-privacy/third-party-dependencies.md) |
| Network: type, IP/DNS, Wi-Fi signal; name not shown, no location | Dashboard `feature_dashboard_area_network_description`; Network screen `feature_network_name_explanation` (OD-019); no location permission (forbidden in the manifest gate) |
| Traffic: live rates, per app today and last 24 hours | `feature_dashboard_area_traffic_description`; App usage's range selector (`feature_traffic_range_today`, `_last_24_hours`) |
| History 30/90/365 days, default 90; CSV export saved by the user | Data management (`RetentionPeriod`, `feature_settings_retention_*`); About `feature_settings_privacy_this_version`; export through Android's file picker (OD-035, `UsageHistoryScreen`) |
| App Security: powerful access, install source, explanation | `feature_settings_privacy_app_security`; the finding detail sections (`AppFindingDetail`) |
| Privacy Monitor: allowed ≠ using | `feature_privacy_header` ("Being allowed doesn't mean an app is using them.") |
| Network Security's five facts | `feature_settings_privacy_network_security`; `feature_networksecurity_limits_checks` (the listing names four; verified internet access is shown as a fact, not listed) |
| Security Alerts: findings in one list, with the detail sections | `feature_settings_privacy_security_alerts`; UI-SCR-060 |
| Usage Access only for data usage; not which apps you open | PRIV-CTRL-012, `verifyNoUsageEventsApi`; the Usage Access explanation (`feature_traffic_rationale_*`); "Not now" is a first-class choice (NFR-PERM-003) |
| Only while open; nothing in the background; no notifications | OD-097, `verifyNoBackgroundScheduling`; no `POST_NOTIFICATIONS` (forbidden in the manifest gate); `feature_settings_privacy_security_alerts` ("sends no notifications"); V0.9 step 11 Part 5 |
| Doesn't look at traffic content or for other devices | `feature_networksecurity_evidence_level_capability`; `feature_networksecurity_limits_no_devices`; no `INTERNET`, no NSD (V0.95 step 3) |
| Changes no setting; opens Android's settings pages | `SettingsLink.kt` ("NetMeter changes nothing itself"), SEC-CTRL-008 |
| Only what Android lets it see; Secure Folder and work profile not checked; no findings ≠ nothing wrong | `core_designsystem_limits_profiles`, `core_designsystem_limits_no_findings` |
| Stored on this phone; not in backup or device-to-device transfer; Delete all keeps only the date it was used | `feature_settings_privacy_stored`, `_backup`, `_delete_all` (as updated in step 9); PRIV-CTRL-003 (`data_extraction_rules.xml`); `DeleteAllDataUseCase` (`historyStart = now`) |

**RISK-011 check of the listing:** no "monitor your phone", "spy", "protect", "secure", "safe", "threat", "risk", "malicious", or "dangerous"; the screen names "App Security", "Network Security", and "Security Alerts" appear as names only (OD-078: kept), with no promise attached. It never says NetLucid finds or stops anything; it says what it shows and what it doesn't.

**Gate 14 and RISK-011 (checked by hand 2026-10-19, V0.95 Language Review §6):** gate 14's word list: 0 matches; RISK-011's words: only "Secure" in Samsung's product name "Secure Folder"; RISK-058's stems: 0 matches.
