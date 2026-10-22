# Data Safety and Declarations (draft)

> **Status:** Approved (owner, 2026-10-19; target audience 18 and over); every Play answer stays **Verify** for filing (V0.95 build step 9, 2026-10-19; RISK-010, TC-V095-015). Nothing is filed: Play Console filing is the Play track's step P4, after OD-006 · **Owner:** Abdelrahman (sole developer)
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

NetLucid's answers to Google Play's **Data safety** form, its **permission and API declarations**, and the drafts of the **content rating questionnaire**, the **target audience**, and the other **App content** pages. From the [V0.95 Plan](v0.95-plan.md) §4, the earlier drafts (V0.5–V0.9 Test Plans, Appendix A), the [Privacy Architecture](../04-security-privacy/privacy-architecture.md), and the [privacy policy draft](../04-security-privacy/privacy-policy.md).

**Every question and answer is marked Verify:** the questions below follow Play's Data safety help as the drafts since V0.5 recorded it; Play changes the form. Before filing, the owner opens the live form, matches each question to this table, and records any difference here (RISK-010).

## 1. Why "no data collected" and "no data shared"

Play counts data as **collected** when it is transmitted off the device, and as **shared** when it is transferred to a third party. NetLucid has **no internet access**: no `INTERNET` permission, so it can't transmit anything (the external transmission gate, PRIV-CTRL-006). Everything it reads is processed on the phone, and everything it stores stays in its private storage on the phone.

**Evidence for every answer:**

| Control | What it shows | Where |
|---|---|---|
| Permission and manifest gate | The merged manifest requests only `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `PACKAGE_USAGE_STATS`, and AndroidX's own dynamic-receiver permission; `INTERNET`, location, `NEARBY_WIFI_DEVICES`, `QUERY_ALL_PACKAGES`, `POST_NOTIFICATIONS` are forbidden; no own service or receiver | `verify<Variant>MergedManifest` (debug, release, benchmark), `verifyNoBackgroundScheduling`; TC-V095-016; merged release manifest = 0.9.0 except the version and target SDK (step 3) |
| No network at run time | A socket can't connect; `INTERNET` is neither requested nor granted | `NoNetworkAccessTest` (instrumented, every API level) |
| Dependency denylist | No analytics, ads, crash-reporting, attribution, remote-config, or similar SDK | `verify<Variant>DependencyDenylist`; PRIV-CTRL-002; [third-party dependencies](../04-security-privacy/third-party-dependencies.md) |
| Backup rules | Excluded from cloud backup and device-to-device transfer | `allowBackup="false"`, `data_extraction_rules.xml`, `backup_rules.xml`; `verify<Variant>BackupRules`; PRIV-CTRL-003 |
| No library network fetch | The EmojiCompat startup initializer is removed | PRIV-CTRL-011; the merged-manifest component allowlist |
| No app-use history | Usage Access is used for network data usage only | PRIV-CTRL-012, `verifyNoUsageEventsApi` |

## 2. The Data safety form, question by question

| # | Question (as Play's help describes it; **Verify**) | Answer (**Verify**) | Reason and evidence |
|---|---|---|---|
| 1 | Does your app collect or share any of the required user data types? | **No** | §1: no `INTERNET`; nothing is transmitted (PRIV-CTRL-006). Play then shows "No data collected" and "No data shared" |
| 2 | Data types collected (location, personal info, financial info, health and fitness, messages, photos and videos, audio, files and docs, calendar, contacts, app activity, web browsing, app info and performance, device or other IDs) | **None** (skipped after answer 1) | What NetLucid reads (network details, data usage per app, installed apps and their access, Wi-Fi security state) is processed on the phone and never transmitted. "Installed apps" (app activity) and "Other app performance data": read and kept on the phone only: not collected |
| 3 | Data types shared | **None** | Nothing is transferred to a third party |
| 4 | Is all of the user data collected by your app encrypted in transit? | **Not applicable**: no data is collected or transmitted. If the form asks it after answer 1 (**Verify**: it usually doesn't), there is no transmission to encrypt | §1 |
| 5 | Do you provide a way for users to request that their data is deleted? | **Yes, in the app** (Delete all data, Settings › Data management), if the form asks it after answer 1 (**Verify**: the V0.5 draft recorded it as not asked when no data is collected) | `DeleteAllDataUseCase`, PRIV-CTRL-005; uninstalling removes everything; the policy's "How to delete it" |
| 6 | Account creation: does your app let users create an account? (and the account deletion URL) | **No**: NetLucid has no accounts (**Verify** the question's current wording) | No sign-in or account code; no account permission |
| 7 | Has your app been independently validated against a global security standard? | **No** | — |
| 8 | Privacy policy URL (App content › Privacy policy) | `[POLICY URL]` | [privacy-policy.md](../04-security-privacy/privacy-policy.md), the page [privacy-policy.html](../04-security-privacy/privacy-policy.html) on teckflame.com (P3c); for example `https://netlucid.teckflame.com/privacy` (the planned subdomain form, an example, not a decided address; no netlucid.com domain, owner 2026-10-21) |

**The user-initiated CSV export (Verify):** Usage history › Export writes a CSV file, after a warning, only to the document the **user** picks in Android's file picker (OD-035). NetLucid itself transmits nothing: it has no internet access, keeps no copy, and doesn't choose where the file goes. If the user picks a cloud storage provider, that transfer is the user's own action through Android's system file picker and the provider's app. **Answer:** not collection and not sharing by NetLucid. **Verify** against Play's current wording on user-initiated transfers before filing; if Play counts it, the affected type is "App activity / Other user-generated content" or "App info and performance": record the change here and in the policy.

## 3. Permission and API declarations

| Permission or API | NetLucid | Declaration |
|---|---|---|
| `PACKAGE_USAGE_STATS` (Usage Access) | **Used** since V0.3: network data usage per app only (no app-use history, PRIV-CTRL-012); granted by the user in Android's settings after NetLucid's explanation (UI-SCR-011) | **No declaration form found** in the V0.5 check (RISK-002). **Verify** at filing whether Play now has one; if so, the reason is the explanation's own words (per-app network data usage; not which apps you open or when) |
| `QUERY_ALL_PACKAGES` | **Not requested** (OD-041 option b; forbidden in the manifest gate) | **None.** Package visibility comes from targeted `<queries>` (launcher apps, accessibility services, notification listeners, device admin receivers, VPN services): Play's "less broad" method |
| AccessibilityService API | NetLucid declares **no** accessibility service; it only reads which services are turned on (`Settings.Secure`) | **None** |
| VPN service (`VpnService`) | **Not offered** (the V0.8 spike stored nothing; verdict D) | **None** |
| Notification listener | **Not offered**; NetLucid only reads which apps have notification access | **None** |
| Device admin | **Not offered**; NetLucid only reads which apps are device admins | **None** |
| Location (foreground and background) | **Not requested** (OD-019, OD-057; forbidden) | **None** |
| Foreground service (any type) | **None**: no service at all (OD-097, `verifyNoBackgroundScheduling`) | **None** |
| Exact alarms (`SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`) | **Not requested** | **None** |
| `POST_NOTIFICATIONS` | **Not requested** (no notifications) | **None** |
| SMS, call log, photos and videos, all-files access, `INTERNET` | **Not requested** | **None** |
| `isMonitoringTool` | NetLucid doesn't declare it; it reads other apps' value (R-09) | **None** |

## 4. Other App content pages (drafts; every answer **Verify** against Play Console)

| Page | Draft answer | Reason |
|---|---|---|
| **App access** | **All functionality is available without special access**: no login, no account, no code. Usage Access is an Android setting the user turns on, not a login | No account code |
| **Ads** | **No, my app does not contain ads** | PRIV-CTRL-002, the dependency denylist |
| **Content rating questionnaire** (IARC) | Category: **Utility, Productivity, Communication, or Other** (**Verify** the category name). Violence, fear, sexuality, language, controlled substances, crude humor, gambling: **none**. Users interact or exchange content: **No**. Shares the user's current location with others: **No**. Digital purchases: **No**. Unrestricted internet access: **No** (no internet access at all) | The app shows facts about the phone; no user content, chat, purchases, or location |
| **Target audience and content** | **18 and over only** (owner, 2026-10-19). Appeals to children: **No** (**Verify** the age groups Play offers when filing) | Plan §4 ("not directed at children"); the owner's choice; the store listing is a technical utility |
| **News app** | **No** | — |
| **Government app** | **No** | — |
| **Financial features** | **None** | — |
| **Health apps** | **No health features** | — |
| **Data safety** | §2 | — |

## 5. Re-check list before filing (P4)

1. Open each App content page in Play Console and match its questions to §2–§4; mark each line checked or changed.
2. Replace `[POLICY URL]` once the policy page is live (P3c), and open it on a phone: only the page itself loads (RISK-077).
3. The CSV export and `PACKAGE_USAGE_STATS` items above (**Verify**).
4. Any app change after this draft that adds a permission, a dependency, a stored data type, or a network path re-opens this file (the [privacy impact review checklist](../04-security-privacy/privacy-architecture.md#privacy-impact-review-checklist)).
