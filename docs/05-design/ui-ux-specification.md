# Initial UI/UX Specification

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-24 (V0.96 step 5: §3h)
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

This specification defines the V0.1 screens in detail and lists later screens at inventory level. Principles and wording rules are in [Design Principles](design-principles.md). All copy below is English and lives in string resources (NFR-L10N-001).

## 1. Global

| Topic | Specification |
|---|---|
| Theme | Material 3. Follows system light/dark. The NetLucid color scheme (seed `#0B6E79`, Lucid Teal) on every Android version; no dynamic color ([ADR-0022](../08-decisions/0022-v0.96-brand-color-scheme.md), V0.96; until 0.95.1: dynamic color on Android 12+ with a fallback palette on Android 10–11). Launch screen on Android 12+: the brand colour behind the "Graph N" glyph (platform attributes). No theme setting. |
| Layout | Edge-to-edge on all supported API levels. Content respects system bar and display cutout insets. Scrollable content may draw behind the navigation bar with bottom padding equal to the inset. |
| Navigation | Single activity, Compose Navigation. Top app bar with Up on non-root screens. System back and predictive back return to the previous screen. |
| Window sizes | Phone portrait and landscape. Tablets use the same layout with a maximum content width (proposed 840 dp) in V0.1. |
| Typography and tokens | Material 3 type scale and shape tokens from `:core:designsystem`. |
| Icons | Material Symbols, copied as Android vector drawables into `:core:designsystem`. Only the icons used are copied. Apache-2.0, listed in the dependency register and in the in-app license list (UI-SCR-003). |

## 2. Navigation graph (V0.1)

```mermaid
flowchart LR
    D[UI-SCR-001 Dashboard] -->|Settings action| S[UI-SCR-002 Settings]
    S -->|About & Privacy| A[UI-SCR-003 About & Privacy]
```

Dashboard cards are not clickable in V0.1, because no product area is available yet.

## 3. V0.1 screens

### UI-SCR-001 Dashboard

**Requirements:** FR-DASH-001..004. **Component:** CMP-FEAT-DASHBOARD.

Layout, top to bottom:

1. **Top app bar.** Title "NetLucid". Trailing action: Settings icon, content description "Settings".
2. **Privacy banner.** Tonal surface card with a lock icon.
   - Title: "All data stays on this device"
   - Body: "NetMeter reads your network details and data usage to show them to you. It stores nothing and has no internet access." *(V0.3; V0.2 read "NetMeter reads your current network details to show them to you. It stores nothing and has no internet access."; V0.1 read "This version of NetMeter has no network access and collects nothing.")*
3. **Section header:** "Product areas"
4. **Product area cards**, one per area, in this order:

| Area | Icon (Material Symbols) | Description | Chip |
|---|---|---|---|
| Network | `wifi` | "Connection type, IP and DNS details, and Wi-Fi signal." | Planned for V0.2 |
| Traffic | `swap_vert` | "Live data rates and per-app data usage." | Planned for V0.3 |
| App Security | `apps` | "Review apps' permissions and special access." | Planned for V0.5 |
| Network Security | `router` | "Check Wi-Fi security, DNS, and devices on your network." | Planned for V0.6 |
| Privacy Monitor | `privacy_tip` | "See which apps can use your microphone, camera, and other sensitive capabilities." | Planned for V0.5 |
| Security Alerts | `notifications` (outlined bell, no badge or dot) | "Explained findings from NetLucid's on-device checks." | Planned for V0.7 |

Icons identify the area and never indicate status ([Design Principles](design-principles.md#principles), principle 11). Card anatomy: leading icon, title (area name), description (up to 3 lines, wraps at large font), and an assist chip "Planned for V0.x" with a schedule icon. Planned cards use the default surface colour. The chip is not interactive. TalkBack reads each card as one item: "Network. Connection type, IP and DNS details, and Wi-Fi signal. Planned for version 0.2."

States:

| State | Presentation |
|---|---|
| Loading | Centered circular progress indicator, content description "Loading". |
| Content | Banner and cards as above. |
| Error | Message "Couldn't load the dashboard." and a "Try again" button. |

The dashboard must not show scores, counts, status colours, "protected" or "safe" wording, or any monitoring value.

### UI-SCR-002 Settings

**Requirements:** FR-APP-001, FR-APP-002. **Component:** CMP-FEAT-SETTINGS.

- Top app bar "Settings" with Up.
- List item: "About & Privacy", supporting text "Version, privacy, and open-source licenses", opens UI-SCR-003.
- Text (non-interactive): "Theme follows your system setting."

### UI-SCR-003 About & Privacy

**Requirements:** FR-APP-003, FR-DASH-004. **Component:** CMP-FEAT-SETTINGS.

Content, top to bottom:

1. App identity, without a section heading: "NetLucid" as the title, followed by "Version {versionName} ({versionCode})". *(Approved 2026-10-04: no "App" heading.)*
2. **Privacy** (section heading "Privacy").
   - "NetLucid is designed to work on your device. Information it reads about your network and apps is processed on this device and is not sent to us or anyone else."
   - "This version: NetMeter reads network details and data usage only while you view them. With Usage Access, it also reads how much data each app used, as recorded by Android. It does not read which apps you open or when. It stores nothing and has no internet access." *(V0.3; V0.2 read "This version: NetMeter reads your network connection details only while you view them. It stores nothing and has no internet access."; V0.1 read "This version: NetMeter collects nothing and has no network access.")*
   - "Android backup and device-to-device transfer are turned off for NetLucid, so its data is not copied to your cloud backup or to a new phone." *(V0.95 step 9, 2026-10-19, owner-approved: [V0.95 Language Review](v0.95-language-review.md) §7 addendum.)*
3. **Open-source licenses** (section heading "Open-source licenses"). A list of bundled libraries with name, license name, and an expandable license text. Built from a hand-maintained resource. Includes Material Symbols (Apache-2.0).

When later versions change data handling, the second Privacy line changes in the same pull request (PRIV-CTRL-008).

## 3a. V0.2 screens

Approved scope: [V0.2 Plan](../07-release/v0.2-plan.md). No runtime permission is requested in V0.2 (ADR-0012).

### UI-SCR-001 Dashboard (V0.2 change)

**Requirements:** FR-DASH-005.

- The **Network** card becomes available: clickable (role button, whole card at least 48 dp tall), opens UI-SCR-010. Its chip "Planned for V0.2" is replaced by a summary from real data, one line (no summary until the first network status arrives):

  | Situation | Summary |
  |---|---|
  | Wi-Fi | "Wi-Fi · Internet access verified" / "Wi-Fi · Internet access not verified" |
  | Ethernet | "Ethernet · Internet access verified" / "Ethernet · Internet access not verified" |
  | Other network | "Other network · Internet access verified" / "Other network · Internet access not verified" |
  | Mobile data | "Mobile data · Metered" / "Mobile data · Not metered" / "Mobile data · Not metered (temporarily)" |
  | VPN is the connection | "VPN active" |
  | No default network | "No connection", or "Airplane mode" when airplane mode is on |

- TalkBack reads the card as one item: the name, the description, then the summary as sentences, for example "Network. Connection type, IP and DNS details, and Wi-Fi signal. Wi-Fi. Internet access verified."
- The other five cards are unchanged ("Planned for V0.x").
- No score, count, status colour, "safe", or "protected".

### UI-SCR-010 Network details

**Requirements:** FR-NET-001..007, NFR-COMPAT-004. **Component:** CMP-FEAT-NETWORK.

Top app bar "Network" with Up. Content is a scrollable list of sections. Each row is one TalkBack item, read as "label, value" (for example "IP address, 192.168.1.20").

1. **Connection**
   - "Connection": Wi-Fi / Mobile data / Ethernet / VPN / Other
   - "Internet access": "Verified by Android" / "Not verified"
   - "Metered": "Yes" / "No" (Android 11+: "No (temporarily)" when temporarily unmetered)
   - "VPN": "Active" / "Not active"
   - Mobile data only: "Roaming": "Yes" / "No"
2. **Wi-Fi** (only when Wi-Fi is the connection or is underneath a VPN)
   - "Signal": level word and dBm, for example "Good (−58 dBm)". Level words: Excellent, Good, Fair, Weak, from Android's signal level.
   - "Frequency": band and MHz, for example "5 GHz (5180 MHz)"
   - "Link speed": "866 Mbps" (Android 10+: "Send 866 Mbps, receive 780 Mbps")
   - "Wi-Fi standard": for example "Wi-Fi 6 (802.11ax)", or "Not available on Android 10"
   - "Security": for example "WPA3-Personal", "Open (no password)", or "Not available on Android 10 and 11". A fact only; no assessment in V0.2.
   - "Network name": "Not shown". Supporting text: "Android shares the Wi-Fi network name only with apps that have location access. NetLucid doesn't ask for location." Button "Open Wi-Fi settings" (opens Android's Wi-Fi settings).
3. **Addresses**: each IPv4 and IPv6 address with prefix length, for example "192.168.1.20/24".
4. **DNS**
   - "DNS servers": list
   - "Private DNS": "In use (dns.example)" / "In use (automatic)" / "Not in use"
5. **Link**: "Interface" (for example wlan0), "MTU" (Android 10+), "Proxy": "None" or host and port.

| State | Presentation |
|---|---|
| Loading | Centered progress indicator, content description "Loading". |
| Connected | Sections as above. |
| No connection | Text "No network connection." If airplane mode is on, a second line "Airplane mode is on." No warning icon or colour. |
| VPN active | "VPN: Active" in Connection, and a note above Addresses: "A VPN is active. The addresses below belong to the VPN connection." Wi-Fi section shown when Android provides the underlying Wi-Fi details; otherwise "Wi-Fi details: Not available while a VPN is active on this device." |
| Value not available on this Android version | Row value "Not available on Android 10" (or the matching version), never left blank. |
| Value not provided by the device | Row value "Not provided by this device". |
| Error | "Couldn't read network information." and a "Try again" button. |

## 3b. V0.3 screens

Approved scope: [V0.3 Plan](../07-release/v0.3-plan.md) (2026-10-06, OD-023..030) and [ADR-0013](../08-decisions/0013-v0.3-usage-access-and-launcher-visibility.md). Usage Access is the only special access requested. Nothing is stored. Final copy below.

### Number formats (OD-025)

SI units (1 kB = 1000 bytes), English number format.

| Value | Range | Format | Example |
|---|---|---|---|
| Rate | below 10 kB/s | kB/s, 1 decimal | "0.4 kB/s", "8.2 kB/s" |
| Rate | 10 kB/s to below 1000 kB/s | kB/s, no decimals | "80 kB/s" |
| Rate | 1000 kB/s and above | MB/s, 1 decimal | "1.2 MB/s", "54.0 MB/s" |
| Usage | 0 bytes | "0 MB" | "0 MB" |
| Usage | above 0 and below 0.1 MB | "Less than 0.1 MB" | |
| Usage | 0.1 MB to below 10 MB | MB, 1 decimal | "3.4 MB" |
| Usage | 10 MB to below 1000 MB | MB, no decimals | "245 MB" |
| Usage | 1000 MB and above | GB, 2 decimals | "1.28 GB" |

TalkBack reads units in words: "kB/s" as "kilobytes per second", "MB/s" as "megabytes per second", "MB" as "megabytes", "GB" as "gigabytes".

### UI-SCR-001 Dashboard (V0.3 change)

**Requirements:** FR-DASH-006.

- The **Traffic** card becomes available: clickable (whole card, at least 48 dp tall), opens UI-SCR-020. Its chip "Planned for V0.3" is replaced by a live summary (OD-026):

  | Situation | Summary |
  |---|---|
  | First reading not yet compared (first 2 seconds) | "Measuring…" |
  | Live | "↓ 1.2 MB/s · ↑ 80 kB/s" |
  | Device provides no counters | "Not provided by this device" |

- TalkBack reads the card as one item, for example "Traffic. Live data rates and per-app data usage. Download 1.2 megabytes per second, upload 80 kilobytes per second."
- Sampling runs only while the dashboard or the Traffic screen is visible, with one shared sampler (FR-DASH-006, NFR-BATTERY-001).
- The banner text changes (§3, PRIV-CTRL-008): body "NetMeter reads your network details and data usage to show them to you. It stores nothing and has no internet access."

### UI-SCR-003 About & Privacy (V0.3 change)

Second Privacy line (PRIV-CTRL-008): "This version: NetMeter reads network details and data usage only while you view them. With Usage Access, it also reads how much data each app used, as recorded by Android. It does not read which apps you open or when. It stores nothing and has no internet access."

### UI-SCR-020 Traffic (live)

**Requirements:** FR-TRAFFIC-001, -002, -005. **Component:** CMP-FEAT-TRAFFIC.

Top app bar "Traffic" with Up. Scrollable content. Each row is one TalkBack item ("label, value").

1. **Now** (section heading "Now")
   - "Download": rate; "Upload": rate.
   - "Mobile data": "↓ 0.4 kB/s · ↑ 0.1 kB/s"; "Other networks (Wi-Fi, Ethernet, VPN)": same format.
   - Supporting text: "Live rates are for the whole device. Android doesn't let apps see other apps' live traffic."
   - When the V0.2 network status reports a VPN: "A VPN is active. Android may count VPN traffic twice in these totals."
2. **This session** (section heading "Since you opened this screen")
   - "Downloaded": usage; "Uploaded": usage.
3. **Per-app data usage** (section heading "Per-app data usage")
   - With Usage Access: list item "App usage", supporting text "Today and the last 24 hours, by app", opens UI-SCR-021.
   - Without Usage Access: text "Per-app data usage needs Usage Access." and a button "Set up", which opens UI-SCR-011.

| State | Presentation |
|---|---|
| Measuring | Rates show "Measuring…" until the second reading. |
| Live | As above, updated every 2 seconds. |
| Not provided | "This device doesn't provide traffic counters." The per-app section is still shown. |
| Error | "Couldn't read traffic counters." and a "Try again" button. |

Rows whose value Android does not provide (for example no mobile counters) show "Not provided by this device", as on the Network screen. While measuring, all four rate rows show "Measuring…". TalkBack reads each row as one item, "label, value" with units in words, for example "Download, 1.2 megabytes per second" and "Mobile data, download 0.4 kilobytes per second, upload 0.1 kilobytes per second". *(Added 2026-10-06 during implementation.)*

### UI-SCR-021 App usage

**Requirements:** FR-TRAFFIC-003, -004, -009. **Component:** CMP-FEAT-TRAFFIC.

Top app bar "App usage" with Up and a "Refresh" action (icon button, content description "Refresh", at least 48 × 48 dp). Loaded when the screen opens and on Refresh only (OD-027).

1. Range selector, two segmented buttons of equal width: "Today" and "Last 24 hours" (each at least 48 dp tall).
2. Header row: "Whole device: Wi-Fi 1.28 GB · Mobile data 245 MB", supporting text "Includes other users and profiles."
3. List of apps, sorted by total usage, largest first. Each row is one TalkBack item:
   - Leading: the app icon, or the generic `apps` icon for labelled rows. Icons identify; they never indicate status.
   - Title: the app name, or a label: "System component", "Removed app", "Hotspot / tethering", "Other app (not visible to NetLucid)".
   - Trailing: the total, for example "312 MB".
   - Supporting lines: "Wi-Fi 280 MB · Mobile data 32 MB" and "Foreground 290 MB · Background 22 MB".
4. Footer text: "Android records per-app usage in 2-hour periods, so recent values are estimates. Apps in a work profile or Secure Folder aren't included. NetLucid names apps that have an icon in your app list; others are grouped under a label."

| State | Presentation |
|---|---|
| Loading | Centered progress indicator, content description "Loading". |
| Content | As above. |
| Empty | "No data usage recorded for this period." |
| Usage Access not granted or revoked | "Per-app data usage needs Usage Access." and a "Set up" button (opens UI-SCR-011). No dialog, no repeated prompt. |
| Error | "Couldn't read data usage." and a "Try again" button. |

No warning colour, badge, or judgement for high usage: usage is a fact, not a finding.

Implementation notes (2026-10-06): category rows combine every UID of that category and keep the singular label of this table; the header is read as "Whole device: Wi-Fi 1.28 gigabytes, mobile data 245 megabytes."; a row is read as "Browser, 312 megabytes. Wi-Fi 280 megabytes, mobile data 32 megabytes. Foreground 290 megabytes, background 22 megabytes."; "Try again" in the error state runs the same query as Refresh.

### UI-SCR-011 Permission rationale: Usage Access

**Requirements:** FR-APP-006, FR-TRAFFIC-005, NFR-PERM-003. **Component:** reusable rationale screen (starts in `:feature:traffic`). Full screen (OD-030), top app bar with Up. Scrollable.

- Title: "Allow Usage Access?"
- **"What NetLucid will read"**: "How much data each app used on Wi-Fi and mobile data, as recorded by Android."
- **"What NetLucid won't read"**: "NetLucid reads only network data usage. It does not read which apps you open or when." *(Enforced by a CI check, PRIV-CTRL-012.)*
- **"What is stored"**: "Nothing. NetMeter shows the numbers and keeps nothing."
- **"Where it goes"**: "Nowhere. NetLucid has no internet access. Only you can take it off the phone, by exporting it as a file you save." *(V0.95 step 9, 2026-10-19, owner-approved: [V0.95 Language Review](v0.95-language-review.md) §7 addendum.)*
- **"How to turn it off"**: "Android Settings › Apps › Special access › Usage access › NetLucid. NetLucid keeps working without it, with live rates for the whole device."
- **Restricted-settings help, only after a failed attempt** *(changed 2026-10-06)*: hidden by default. Shown at the top of the screen only when the user chose "Continue", came back from Android's settings, and Usage Access is still off; it then stays until the screen closes. Heading **"Couldn't turn on Usage Access?"**, text "Android may restrict this setting for apps installed outside an app store. If Android said the setting is restricted, open NetLucid's App info, tap ⋮ (More), choose Allow restricted settings, and try again.", and a text button "Open App info". Why: telling people to allow restricted settings is a pattern Android warns about (malware uses it), probe P0 showed USB installs are not restricted, and app-store installs never are (CDD 9.8, RISK-026). Whether Android restricts the setting is not read: the app-op behind it has no public API constant (API 37 SDK), so NetLucid does not guess.
- Buttons **"Continue"** and **"Not now"**: same style (`OutlinedButton`), same width, side by side ("Not now" first); stacked full-width from font scale 1.5; each at least 48 dp tall. "Continue" opens Android's Usage Access setting for NetLucid (falling back to the Usage Access list, then App info). "Not now" closes the screen; NetLucid does not ask again by itself.

When the user returns from Settings, NetLucid checks Usage Access again and shows UI-SCR-021 if it was granted.

## 3c. V0.4 screens

Approved scope: [V0.4 Plan](../07-release/v0.4-plan.md) (2026-10-07, OD-002, OD-014, OD-033..039) and [ADR-0014](../08-decisions/0014-v0.4-persistence.md). No new permission. Wording rules (plan §16): say when old days are removed ("when NetLucid is next opened"), say that the 1-year history only fills if NetLucid is opened within Android's window, say that Android keeps its own records, and say that an exported file lists the apps the user uses. Calm wording: usage is a fact, never a finding. The texts below replace the V0.3 texts in build step 9 (PRIV-CTRL-008); the screens arrive in steps 7 and 8.

### UI-SCR-001 Dashboard (V0.4 change)

- Banner body: "NetMeter reads your network details and data usage to show them to you. It keeps a daily usage history on this phone only and has no internet access."

### UI-SCR-002 Settings (V0.4 change)

- New list item above "About & Privacy": "Data management", supporting text "History period and delete all data", opens UI-SCR-023.

### UI-SCR-003 About & Privacy (V0.4 change)

- Second Privacy line: "This version: NetLucid reads network details and data usage only while you view them. With Usage Access, it also reads how much data each app used, as recorded by Android, and keeps a daily total per app on this phone for as long as you choose (90 days by default). It does not read which apps you open or when, and has no internet access."
- Open-source licenses: add Room, AndroidX SQLite, and DataStore (Apache-2.0).

### UI-SCR-011 Permission rationale (V0.4 change)

- **"What is stored"**: "A daily total per app, on this phone only, for as long as you choose (90 days by default). You can delete it at any time in Settings."

### UI-SCR-020 Traffic and UI-SCR-021 App usage (V0.4 change)

- UI-SCR-020, per-app section: a second list item "Usage history", supporting text "By day, week, and month", opens UI-SCR-022. *Built in step 7:* always shown, with or without Usage Access, because stored days stay viewable (OD-039).
- UI-SCR-021: a "History" action is not added; history is reached from UI-SCR-020 only (one entry point).

### UI-SCR-022 Usage history and export

**Requirements:** FR-TRAFFIC-006, -008, -010. **Component:** CMP-FEAT-TRAFFIC.

Top app bar "Usage history" with Up and an "Export" action (text button "Export", at least 48 × 48 dp). Reads NetLucid's own table only; the copy from Android runs at app open (OD-033).

1. Period selector, three segmented buttons of equal width: "Day", "Week", "Month" (each at least 48 dp tall). The screen opens on yesterday (today is never stored). Below it the selected period in the user's locale (Android's best pattern), for example "Mon, Oct 5", "Oct 5 – Oct 11", "October 2026", with the year for days and weeks outside the current year, with "Previous" and "Next" icon buttons (content descriptions "Previous period", "Next period"; "Next" disabled for the current period). Weeks start on the locale's first day of the week.
2. Header row: "Whole device: Wi-Fi 1.28 GB · Mobile data 245 MB".
3. List of apps for the period, sorted by total, largest first, in the UI-SCR-021 row format (icon, name or label, total, "Wi-Fi … · Mobile data …", "Foreground … · Background …"). An uninstalled app is shown by its package name with "(removed)".
4. Footer text: "Android records usage in 2-hour periods, so values near midnight may be counted on the neighbouring day. NetLucid copies each day from Android after the day ends, when you open the app."

| State | Presentation |
|---|---|
| Loading | Centered progress indicator, content description "Loading". |
| Content | As above. |
| No history yet | "No history yet. NetLucid copies each day's usage from Android after the day ends, when you open the app." |
| Period without data | "No data recorded for this period." (days are never invented, RISK-035) |
| Copying stopped (Usage Access off, OD-039) | Note above the list: "History stopped on {date} because Usage Access is off." and a "Set up" button (opens UI-SCR-011). Stored days stay visible. |
| Error | "Couldn't read your history." and a "Try again" button. |

**Export (OD-035).** "Export" opens a dialog first:
- Title: "Export usage history?"
- Body: "The file lists the apps you use and how much data each one used on each day. Once saved, it is outside NetLucid's control: anyone or any app that can open the file can read it, and saving it to a cloud folder uploads it."
- Buttons "Cancel" and "Export", same style and size ("Cancel" first). "Export" opens Android's file picker with the suggested name `netmeter-usage-history-{yyyy-MM-dd}.csv` (today's local date); nothing is written if the user cancels the picker. *Built in step 8:* "Export" is disabled while there is no stored history and while a file is being written; names in the file are looked up at export time (the current label, else the package name, else the category label). *Step 10a:* while the file is written (about 2 s for a year of history on the reference phone), "Export" shows a small progress indicator before its label (content description "Exporting usage history", *approved 2026-10-08*) and is disabled; a second Export or a second picked file is ignored. After saving: a snackbar "Usage history exported."; if writing fails: "Couldn't export usage history."

### UI-SCR-023 Data management

**Requirements:** FR-APP-005, FR-TRAFFIC-007, FR-APP-004. **Component:** CMP-FEAT-SETTINGS.

Top app bar "Data management" with Up. Scrollable.

1. **History period** (section heading "Keep usage history for"): three radio rows, each at least 48 dp tall: "30 days", "90 days" (default), "1 year".
   - Supporting text under the group: "Older days are removed when NetLucid is next opened."
   - Under "1 year": "Android keeps about 90 days of records. History fills without gaps only if you open NetLucid at least once in that time."
   - Choosing a shorter period opens a confirmation: title "Keep history for {period}?", body "Days older than {period} will be deleted now.", buttons "Cancel" and "Delete older days".
2. **Delete all data** (section heading "Delete all data"): text "Deletes your stored usage history and resets your settings." and a button "Delete all data".
   - Confirmation dialog: title "Delete all NetLucid data?"; body "This deletes your stored usage history and resets your settings. History starts again from now. Android keeps its own usage records, which NetMeter can't delete."; buttons "Cancel" and "Delete", same style and size.
   - After deleting: a snackbar "All NetLucid data deleted."

No warning colours; the delete actions use the standard error colour only for the confirming button, as Material 3 does for destructive actions.

Failure snackbars (*approved 2026-10-07*): "Couldn't delete all data. Try again." and "Couldn't change the history period. Try again." The period rows are disabled until the stored setting is read and while a change is written.

## 3d. V0.5 screens

Approved scope: [V0.5 Plan](../07-release/v0.5-plan.md) (2026-10-08, OD-041..052) and [ADR-0015](../08-decisions/0015-v0.5-app-scanning-and-package-visibility.md). No new permission. Wording rules (plan §4.3, §5, §17): describe what an app *can* do and how Android lets the user allow it; never say an app *is* doing it; never "virus", "malware", "spyware", "stalkerware", "threat", "infected", "hacked", "dangerous", "attack", "compromised", "protected", or a safety claim (banned-word gate, Testing Strategy gate 14, which has no allowlisted phrases). Labels: "For your information" (Informational) and "Review recommended" (Suspicious), always as text, in neutral and tertiary tonal colours; no red, no warning icons, no counters in the error colour. High Risk and Confirmed Threat cannot occur in V0.5 and have no text. Copy below is final for build; changes go through this section.

### Visible limits (approval addition 1, RISK-043)

Shown on UI-SCR-030 and UI-SCR-040 as a card "What NetLucid checks", always visible (above the lists; collapsible after the first view, the choice kept in `SavedStateHandle`):
1. "Apps in Secure Folder or a work profile aren't checked."
2. "Without access to the full list of apps, NetLucid can't see some apps that have no icon in your app list. Apps that offer accessibility, notification access, device admin, or VPN services are checked even when they have no icon." (second sentence changed in the language review, 2026-10-10: "always" contradicted the Secure Folder and core-component lines of the same card)
3. "No findings doesn't mean nothing is wrong. NetLucid can only check what Android lets it see." (approved 2026-10-08)
4. "Android's own core components aren't listed." (approved 2026-10-09: capability lists leave out core system packages with UID below 10 000)

### UI-SCR-001 Dashboard (V0.5 change)

**Changed in build step 11 (2026-10-10, owner instruction):** the App Security card's lines mirror App Security's list sections: "Review recommended ({n})" (apps; shown **only** when an R-01 finding is active), "For your information ({n})" (apps), "Reviewed or dismissed ({n})" (findings, *new*), or "No findings from NetLucid's checks"; before any scan in this process "Check the access your apps have". This replaces "{n} apps to review" and "{n} findings for your information" below. The dashboard never starts a scan (OD-047).

- **App Security** card becomes available (opens UI-SCR-030); chip "Planned for V0.5" replaced by a summary from the last scan in this process: "{n} apps to review" (Review recommended), "{n} findings for your information", "No findings from NetLucid's checks", or, before any scan, "Check the access your apps have". The dashboard never starts a scan (OD-047).
- **Privacy Monitor** card becomes available (opens UI-SCR-040): "See which apps can use your camera, microphone, and more".
- Banner (**final, build step 12, 2026-10-10**): title "All data stays on this device" (unchanged); body "NetLucid reads your network details, data usage, and the access your apps have, to show them to you. It keeps a daily usage history on this phone only and has no internet access."

### UI-SCR-030 App Security list and app detail

**Requirements:** FR-APPSEC-001..005, FR-DETECT-001. **Component:** CMP-FEAT-APPSECURITY.

Top app bar "App security" with Up and a "Check again" icon button (refresh icon, at least 48 × 48 dp). A scan runs each time the screen becomes visible (OD-047).

1. Card "What NetLucid checks" (visible limits above).
2. Section "Review recommended ({n})", then "For your information ({n})": one row per app, icon, name, the summary of its highest finding, the label as text. Tap opens the app detail.
3. Collapsed sections: "No findings ({n} apps)", "Reviewed ({n})", "Dismissed ({n})"; at the end of "Dismissed": text button "Reset reviewed findings" (dialog: "Reset reviewed findings? Findings you marked as reviewed or dismissed will show again." Buttons "Cancel" and "Reset", equal size).
4. Pre-installed apps are listed within the sections with the supporting text "Pre-installed".

| State | Presentation |
|---|---|
| Loading | "Checking your apps…" with a progress indicator. |
| Content | As above. |
| No findings at all | "No findings from the checks NetLucid can perform." and the visible-limits card. |
| Error | "Couldn't check your apps." and a "Try again" button. |

**App detail** (same screen module, own route): app icon and name; package name; "Version {name}"; install source by category (OD-053): "Installed from {store}" (APP_STORE), "Pre-installed or installed by the phone maker or carrier" (PREINSTALLED_OR_OEM), "Restored from another phone — original source unknown" (RESTORED), "Web app installed by {browser}" (WEB_APP), "Installed from a file or by another app" with "({installer})" or "(from a computer over USB)" when known (SIDELOADED), "Install source unknown" (UNKNOWN); "Installed on {date}", "Updated on {date}"; "Signing certificate SHA-256: {first 16 hex}…" (full value on tap, selectable); its findings (rows as above, tap opens UI-SCR-031); "Access this app has": each special access and granted permission group (accessibility and notification access as "turned on", never "running": NetLucid reads the setting, not whether the app is running; probe P12), or "Not available on this device" for a row Android does not let NetLucid read; button "Open app info" (FR-APPSEC-005).

**Clarified in build step 10 (2026-10-09; new copy marked *new*, all of it in `strings.xml` and checked by gate 14):**
- The "What NetLucid checks" card starts expanded; its title row expands and collapses it (announced with "Expanded" / "Collapsed"). The same pattern for "No findings", "Reviewed", and "Dismissed".
- An app is in "Review recommended" or "For your information" by its most serious finding that is not marked; the row shows that finding's summary. "Reviewed ({n})" and "Dismissed ({n})" count and list **findings** (app name, label, summary); tapping one opens UI-SCR-031, where "Undo" is. "No findings ({n} apps)" lists apps without any finding ("No findings (1 app)" for one). "Reset reviewed findings" is shown after the last section when any mark exists.
- While a scan runs and this process already has a result, the result stays on screen under "Checking your apps…" with a progress bar (RISK-050); a failed new scan shows "Couldn't check your apps." and "Try again" above the last result.
- App detail: the top app bar shows the app's name and "Check again"; headings "Findings" (*new*) and "Access this app has"; no findings: "No findings from the checks NetLucid can perform."; no access: "This app has none of the access NetLucid checks." (*new*); access lines "Accessibility: turned on", "Notification access: turned on", "Device admin: turned on", "Offers a VPN service", "Usage Access: allowed", "Display over other apps: allowed", "Install unknown apps: allowed", "Unrestricted battery use: allowed", and "{permission group}: allowed" ("Location in the background: allowed"); a row NetLucid cannot read is "{access}: Not available on this device"; an app-op allowed through "default" with the permission is "allowed" (OD-054, decided 2026-10-10). An app the scan no longer has: "NetLucid can no longer see this app. It may have been uninstalled." (*new*). The certificate line toggles between the first 16 hex characters and the full, selectable value (TalkBack: "Show the full value" / "Show the short value", *new*).
- Install source fallbacks (*new*): "Installed from an app store" (a store not on the named list) and "Web app installed by a browser" (a web app whose browser is not named); store and browser names: Google Play, Galaxy Store, Amazon Appstore, AppGallery, F-Droid; Chrome, Chrome Beta, Samsung Internet, Microsoft Edge, Firefox. "({installer})" is the installer's app name.
- Summaries are the plan §4.2 sentences with {App} as the app's name. R-01 names what comes with accessibility ("…and can also read your notifications.", "…and can also stop you from uninstalling it (device admin).", or both); R-03 ends with the install source sentence; R-06 says "Android {version}" for API 21–22 and "API level {n}" below (R-06 reports target SDK below 23 since OD-055); R-09: "parental control" (`child_monitoring`), "employee management" (`enterprise_management`), otherwise "monitoring".
- "Why you're seeing this" (*new*, for owner review with the step 11 screens): R-01: "{App} was installed from a file or by another app, not from an app store, and has this combination of access. Some legitimate tools use this access, but it's also the access that monitoring apps rely on. This doesn't mean {App} is misusing it. If you don't recognise {App} or don't remember allowing this, review its access." (plan §4.2 R-01 text); all other rules: "NetLucid shows this for your information: it describes what {App} can do or how it was built. Many apps have this for good reasons."
- Evidence items: the access line as above, the install source sentence, "Built for API level {n}", "Test (debuggable) version", "Declares itself a {kind} app"; each followed by "From {source}, checked {date and time}" with the sources "Android package information", "Android special app access settings", "Android accessibility settings", "Android notification access settings", "Android device admin settings", "Android battery settings" (*new*).
- Actions: "Open Accessibility settings", "Open Notification access settings", "Open Install unknown apps settings", "Open app info" (each falls back to App info). A finding the scan no longer has: "This finding no longer applies." (*new*). From font scale 1.5, "Mark as reviewed" and "Dismiss" are stacked, full width.
- The dashboard card that opens App Security comes with build step 11.

**Changed in the language review (build step 15b, 2026-10-10, TC-V05-006; reviewer and owner):** R-02 summary: "{App} can see what's on your screen and act for you. This can only be turned on in Settings › Accessibility. {App} was installed from a file or by another app." R-09 summary: "{App} declares itself a {kind} app. Apps like this are required to say so. If you didn't install it or don't expect it on this phone, review it." (NetLucid reads the app's own declaration on the phone, not Google Play.) These replace the plan §4.2 sentences for R-02 and R-09.

### UI-SCR-031 Finding detail

**Requirements:** FR-DETECT-001, FR-PRIVACY-007, -008. Sections, in order:
1. Label ("Review recommended" / "For your information") and the summary (plan §4.2).
2. **Why you're seeing this:** the rule's reason and the evidence level in words: "Based on what this app is allowed to do. NetLucid didn't observe what the app does."
3. **What NetLucid found:** the evidence items, each with where it came from ("Android accessibility settings", "Android package information") and the scan time.
4. **What this doesn't show:** "Having this access doesn't show that {App} misuses it. NetLucid can't see what {App} does with it."
5. **What you can do:** buttons opening the matching Android settings (Accessibility, Notification access, App info, "Install unknown apps" for this app); fallback App info.
6. **Safety note** (rules R-01 and R-09 only): "If you think someone else installed this app to monitor you, think about your safety before removing it: removing it or turning off its access may alert the person who installed it. You can get advice from a support service first."
7. Actions "Mark as reviewed" and "Dismiss" (text buttons, equal size). After marking: "You marked this as {reviewed / dismissed} on {date}. It shows again if the app's access or signing certificate changes." with "Undo".

### UI-SCR-040 Privacy Monitor capabilities

**Requirements:** FR-PRIVACY-001, -002. **Component:** CMP-FEAT-PRIVACY.

Top app bar "Privacy Monitor" with Up. A scan runs when the screen becomes visible.
1. Header text (FR-PRIVACY-002): "These apps are allowed to use these features. Being allowed doesn't mean an app is using them. To see which apps actually used the camera, microphone, or location, open Android's Privacy dashboard in Settings." (the last sentence on Android 12 and later only).
2. Card "What NetLucid checks" (visible limits).
3. Group "Special access": Accessibility · Notification access · Device admin · VPN · Usage Access · Display over other apps · Install unknown apps · Unrestricted battery use. Group "Permissions": Camera · Microphone · Location · Contacts · SMS · Call logs · Phone · Calendar · Nearby devices · Physical activity · Body sensors · Photos and videos · Music and audio · Files · Notifications (rows shown only where the API level has the permission). Each row: name, "{n} apps", tap → list of apps (icon, name; "Location in the background" noted for background location; pre-installed apps in a collapsed "Pre-installed apps ({n})" section), each app opening the UI-SCR-030 app detail.
4. A row Android does not let NetLucid read: "Not available on this device" and one line why.
5. Each capability list has a button to the matching Android settings page (plan §8.4), falling back to App info. NetLucid changes nothing itself.

| State | Presentation |
|---|---|
| Loading | "Checking your apps…" |
| Content | As above. |
| Error | "Couldn't check your apps." and "Try again". |

**Clarified in build step 11 (2026-10-10; new copy marked *new*):**
- The "What NetLucid checks" card is the same component as on UI-SCR-030 (`:core:designsystem`), starts expanded, and keeps its state on recreation.
- Rows by API level: Nearby devices from Android 12; Photos and videos, Music and audio, Notifications from Android 13; Files below Android 13; background location is never its own row: apps allowed it are in Location with the note "Location in the background". Location counts apps allowed fine, coarse, or background location.
- Row: name and "{n} apps" ("1 app"). Unreadable: "Not available on this device" and "Android doesn't let NetLucid read this setting on this phone." (*new*); not a button.
- Capability list (*new* lines): Accessibility "Apps with an accessibility service turned on in Settings."; Notification access "Apps with notification access turned on in Settings."; Device admin "Apps turned on as device admin apps in Settings. Open an app to find its App info."; VPN "Apps that offer a VPN service. Android doesn't show NetLucid which VPN is in use."; Usage Access "Apps allowed Usage Access."; Display over other apps "Apps allowed to display over other apps."; Install unknown apps "Apps allowed to install other apps."; Unrestricted battery use "Apps allowed unrestricted battery use."; permission groups "Apps allowed this permission. Open an app to find its App info."; none: "NetLucid found no apps with this access."
- Settings buttons (*new* labels): "Open Accessibility settings", "Open Notification access settings", "Open VPN settings", "Open Usage Access settings", "Open Display over other apps settings", "Open Install unknown apps settings", "Open battery settings" (plan §8.4 pages). Fallback when a page does not open: Android's list of apps (`ACTION_APPLICATION_SETTINGS`), where each app's App info is; a capability-level page has no single app, so App info itself cannot be the fallback. Device admin and the permission groups have no public page: no button; each app opens its App Security detail, which has "Open app info".
- Top app bar: "Privacy Monitor" (a list: the capability's name) with Up and "Check again". The screens scan while visible with the same scan as App Security; the last result stays on screen while a new scan runs.

### UI-SCR-003 About & Privacy (V0.5 change)

- Privacy section (**final, build step 12, 2026-10-10**), after the two V0.4 statements and before the backup statement, three statements: (1) "App Security and Privacy Monitor read which apps are installed and what access they have, such as which permissions are allowed and which accessibility services are turned on. They read this on this phone only, while you view them. They can't check apps in Secure Folder or a work profile, some apps that have no icon in your app list, or Android's own core components. No findings doesn't mean nothing is wrong." (2) "Stored on this phone: your daily usage history, your settings, and the findings you marked as reviewed or dismissed. A mark is saved with a code made from the app's package name and with a fingerprint of the app's signing certificate, so the finding shows again if the app changes. Together they identify the app." (3) "Delete all data, in Settings › Data management, removes the usage history and the marks from NetMeter's files and resets your settings." The earlier proposal ("NetMeter stores only which findings you marked…") was not used: NetLucid also stores the history and settings, so "only" would be wrong.

### UI-SCR-023 Data management (V0.5 change)

- Delete all text (build step 12): "Deletes your stored usage history and your reviewed or dismissed findings, and resets your settings."
- Dialog body: "This deletes your stored usage history and the findings you marked as reviewed or dismissed, and resets your settings. History starts again from now. Android keeps its own usage records, which NetMeter can't delete."
- After Delete all, App Security and Privacy Monitor show no earlier result and scan when opened; the dashboard's App Security card says "Check the access your apps have" again.

## 3e. V0.6 screens

Approved scope: [V0.6 Plan](../07-release/v0.6-plan.md) (2026-10-11, OD-056..065, [ADR-0016](../08-decisions/0016-v0.6-network-security-and-internet.md)): passive checks of the connected Wi-Fi network only, no `INTERNET`, no new permission. Wording rules as §3d (gate 14, no allowlist): describe how the network is set up, as Android reports it; never name a network, device, address, or host; never say a network is fine or unsafe ("secure network", "protected" are not used). Every network finding is "For your information" (level-1 evidence). New copy is marked *new*; all of it is in `:feature:networksecurity`'s `strings.xml` (build step 7, 2026-10-11).

### UI-SCR-050 Network Security

**Requirements:** FR-NETSEC-001, -002, -004. **Component:** CMP-FEAT-NETSECURITY. Reads Android only while visible; follows network changes live; nothing in the background, nothing stored (OD-059).

Top app bar "Network Security" with Up. In order:
1. Card "What NetLucid checks" (`VisibleLimitsCard` with this screen's lines; starts expanded, state kept): "NetLucid checks only the Wi-Fi network you're connected to now: its security type (Android 12 and later), whether it asks you to sign in, whether Private DNS is in use, and whether a proxy is set." (*new*) · "Android reports WPA and WPA2 as one type, so NetLucid can't tell which of the two this network uses." (*new*, OD-064) · "NetLucid doesn't look for other devices on the network and doesn't test your router." (*new*) · "No findings doesn't mean nothing is wrong. NetLucid can only check what Android lets it see." (approved V0.5 line).
2. Heading "The Wi-Fi network you're connected to" (*new*); facts, each one TalkBack item "label, value":
   - **Security type** (*new* labels, OD-064): Open (no password) · Enhanced Open (encrypted, no password) · WEP · WPA/WPA2-Personal (password) · WPA3-Personal · WPA/WPA2-Enterprise · WPA3-Enterprise · WPA3-Enterprise 192-bit · WAPI-Personal · WAPI-Enterprise · Passpoint · OSEN · Wi-Fi Easy Connect (DPP). Never "WPA2" alone; a WPA2/WPA3 transition network shows the type the phone connected with. API 29–30: "Not available on this device" with "On Android 10 and 11, apps can only read the security type with location access, which NetLucid doesn't ask for." (*new*). Unknown: "Android didn't report it" (*new*).
   - **Internet access:** "Verified by Android" / "Not verified by Android" (*new*).
   - **Sign-in:** "This network asks you to sign in" / "No sign-in needed" (*new*).
   - **Private DNS** (OD-065, never the chosen setting): "In use (provider set)" / "In use (automatic)" / "Not in use on this network" (*new*); no link properties: "Android didn't report it".
   - **Proxy:** "Set" / "Not set" (*new*); when set, a text button "See it on the Network screen" (*new*). No host on this screen (the Network screen shows it).
3. Heading "Findings"; none: "No findings from the checks NetLucid can perform." Each finding is a card: its title as an expandable heading (announced "Expanded" / "Collapsed"), the label "For your information" as text (neutral tone), and the summary. Titles (*new*): NS-01 "Open Wi-Fi network", NS-02 "WEP Wi-Fi security", NS-03 "Sign-in page", NS-04 "Proxy set". Summaries and "what this doesn't show": V0.6 Plan §4, with these final texts after the language review (step 8b, 2026-10-11): NS-01 "what this doesn't show": "Most apps and websites encrypt their own traffic (HTTPS). It doesn't show that anyone on this network is reading your traffic." (V0.7 step 10c, owner decision, "actually" dropped in step 12b; was "… that anyone is watching this network.", which gate 14's V0.7 form "is watching" flags; "reading" is a deliberate exception, gate unchanged: language review §4); NS-04 summary: "Web traffic on this network is set to go through a proxy. Workplaces and schools often use one. If you didn't set it up, check your Wi-Fi settings, or ask whoever manages this phone." (names no host; a proxy set by whoever manages the phone does not appear in Wi-Fi settings); NS-04 "what this doesn't show": "Apps can ignore the proxy setting. It doesn't show what the proxy does." Expanded, the UI-SCR-031 sections: **Why you're seeing this:** "NetLucid shows this for your information: it describes how the Wi-Fi network you're connected to is set up, as Android reports it." and "Based on the network's settings. NetLucid doesn't look at your traffic." (*new*); **What NetLucid found:** "Security type: {type}", "Android reports that this network asks you to sign in", "A proxy is set for this network" (*new*), each with "From {source}, checked {date and time}" — sources "Android Wi-Fi information", "Android network information", "Android connection settings" (*new*); **What this doesn't show**; **What you can do:** "Open Wi-Fi settings"; if Wi-Fi settings don't open, Android's network settings, then the main Settings page (never an App info page: a network finding has no app; step 7b, reviewer decision). App Security keeps its App info fallback. **No "Mark as reviewed" or "Dismiss"** (OD-059).

| State | Presentation |
|---|---|
| Loading | "Checking the Wi-Fi network…" (*new*) with a progress bar. |
| Wi-Fi | As above. |
| Not on Wi-Fi | "Not connected to Wi-Fi." (*new*) and "Network Security checks the Wi-Fi network you're connected to. Connect to Wi-Fi to see it here." (*new*); the card; no facts, no findings. |
| No network | "No network connection." (*new*) and the same line. |
| Error | "Couldn't read this connection." (*new*) and "Try again". |

Expanded findings and the card's state survive recreation and process death (TC-V06-008). Touch targets ≥ 48 dp, 200% font, dark theme (TC-V06-006).

### UI-SCR-001 Dashboard (V0.6 change)

- **Network Security** card becomes available (opens UI-SCR-050); the chip "Planned for V0.6" is removed. Description changed (OD-056): "Check your Wi-Fi network's security, sign-in pages, and Private DNS." (replaces "Check Wi-Fi security, DNS, and devices on your network.").
- Lines from the **last check the Network Security screen showed in this process** (the dashboard reads no network data): "Last check: Wi-Fi" (*new*) with "No findings from NetLucid's checks" or "For your information ({n})"; "Last check: not on Wi-Fi" (*new*); before the screen was first opened: "Check the Wi-Fi network you're connected to" (*new*). Counts only, no warning words.

### UI-SCR-003 About & Privacy (V0.6 change)

- Privacy section (build step 8, 2026-10-11): one new statement after the App Security and Privacy Monitor statement (*new*): "Network Security reads the security type of the Wi-Fi network you're connected to, whether Android verified its internet access, whether it asks you to sign in, whether Private DNS is in use, and whether a proxy is set. It reads this on this phone only, while you view it, and stores nothing. It doesn't read the network's name, any address, or the proxy's host, and doesn't look for other devices on the network. NetLucid still has no internet access." The banner and the other statements are unchanged: checked against 0.6.0, they still hold (Network Security reads network details only while visible and stores nothing; no internet access).

### UI-SCR-010 Network details (V0.6 change)

- The Wi-Fi section (also when its details are not available under a VPN) ends with the button "Open Network Security" (*new*). The V0.2 security-type fact stays a fact there. Going between the two screens returns to the other one when it is the screen just behind.

## 3f. V0.7 screens

Approved scope: [V0.7 Plan](../07-release/v0.7-plan.md) §7 (2026-10-11, OD-071..074, [ADR-0017](../08-decisions/0017-v0.7-detection-engine-and-alert-center.md)). No new permission, no notification, no badge (notifications are V0.9, UI-SCR-080). Wording rules as §3d and §3e (gate 14, no allowlist). The findings' own words (labels, summaries, the detail sections) are the shared texts of `:core:findingui`, identical to App Security and Network Security (golden records, TC-V07-022). New copy is marked **DRAFT**: written in build step 11 (2026-10-12), in `:feature:alerts`' and `:feature:dashboard`'s `strings.xml`, checked by gate 14, and **for the step 12 language review**.

### UI-SCR-060 Security Alerts (alert center)

**Requirements:** FR-ALERT-001 (as amended), -002, -003 (as amended). **Component:** CMP-FEAT-ALERTS (`:feature:alerts`, depends only on `:core:domain`, `:core:designsystem`, `:core:findingui`). Opened from the dashboard's Security Alerts card only (no bottom bar, no other entry). While the list or an alert's detail is on screen, it runs App Security's scan and Network Security's check (the same in-memory sessions, `AlertSession`); nothing runs when neither is visible (OD-072). Nothing is stored except the marks App Security already stores (OD-071).

Top app bar "Security Alerts" (DRAFT) with Up and a "Check again" text button (DRAFT). In order:
1. Card "What NetLucid checks" (`VisibleLimitsCard`, starts expanded, state kept): "Without access to the full list of apps, NetLucid can't see some apps that have no icon in your app list. Apps that offer accessibility, notification access, device admin, or VPN services are checked even when they have no icon." (App Security's approved line, the same resource; step 12b) · "NetLucid also checks how the Wi-Fi network you're connected to is set up." (step 12c) · "With Usage Access, it also compares what apps can do with how much data they sent in the background." · "NetLucid doesn't check when the microphone or the camera is used." (OD-070) · "No findings doesn't mean nothing is wrong. NetLucid can only check what Android lets it see." (approved V0.5 line). All approved in step 12b.
2. Filters, each group with its own heading (announced as a heading): **"Area"**: chips "All areas" · "Apps" · "Network"; **"Type"**: chips "All types" · "Review recommended" · "For your information" (the label texts). Chips wrap at large font sizes; one chip per group is selected. (Step 12b: "All" twice and "Classification" replaced.)
3. The correlation status, when NetLucid couldn't compare access with data use (plan §3.4): the shared status texts of `:core:findingui` ("NetLucid needs Usage Access to compare what apps can do with how much data they sent in the background. You can allow it on the Traffic screen.", "NetLucid needs at least 3 days of usage history from the last 7 days to compare what apps can do with how much data they sent in the background ({n} day(s) so far)." with "{n} day so far" / "{n} days so far" as a plural, "NetLucid couldn't read its usage history, so it didn't compare what apps can do with how much data they sent in the background."; step 12b); nothing when it compared. Hidden with the area filter "Network".
4. Without a network check on Wi-Fi (and the area filter not "Apps"): "The network check runs while this screen is open and needs a Wi-Fi connection." (DRAFT).
5. Sections, as expandable headings with their counts (announced "Expanded" / "Collapsed"), in this order: **"Review recommended ({n})"** (Suspicious, active; expanded at first), **"For your information ({n})"** (Informational, active; collapsed at first), **"Reviewed ({n})"**, **"Dismissed ({n})"** (app findings marked in App Security or here; collapsed at first) (DRAFT; the same words as App Security's sections). Empty sections are not shown. Within a section: highest classification first, then the most recent `lastSeen`, then rule and subject (stable).
6. Rows (one button each, at least 48 dp high, read by TalkBack in this order): an **app finding**: the app's name, the label as text ("Review recommended" / "For your information"), the summary; a **network finding**: its title as on Network Security ("Open Wi-Fi network", "WEP Wi-Fi security", "Sign-in page", "Proxy set"), "The Wi-Fi network you're connected to" (DRAFT), the label, the summary. Tap opens the detail.

| State | Presentation |
|---|---|
| Loading (the app scan has no result yet in this process; a network check alone, which usually finishes first, is not shown, so the empty state never appears before the apps were checked) | "Checking your apps and network…" (DRAFT) with a progress bar, under the card and the filters. |
| Content | As above; while new checks run, the last result stays under "Checking your apps and network…". |
| No findings at all | "No findings from the checks NetLucid can perform." (the approved V0.5/V0.6 sentence; plan §7.1 proposed "No alerts from NetMeter's checks.", not used so that the three screens say the same; step 12 review) and the card. Never "safe", "secure", or "no problems". |
| No finding matches the filters | "No findings match these filters." (DRAFT) |
| Error (the app scan failed and there is no earlier result) | "Couldn't check your apps." and "Try again" (the App Security texts, kept in `:feature:alerts`). A failed new scan shows them above the last result. |

The filters, the sections' expanded state, and the card's state survive recreation and process death (`SavedStateHandle`); the list keeps its scroll position.

**Alert detail** (same module, own route; the finding id is kept by navigation). Top app bar: the app's name, or "The Wi-Fi network you're connected to" (DRAFT), with Up. The shared finding detail of `:core:findingui`, the same sections and text as UI-SCR-031 and Network Security's cards: label and summary; **Why you're seeing this** with the evidence level in words; **What NetLucid found** (each evidence item with one "From {source}, checked {date and time}" line per run of items from the same source and time, step 10d); **What changed** (escalated or re-shown app findings only); **What this doesn't show**; **What you can do** (Android settings, at least one); the safety note for R-01 and R-09. **App findings:** "Mark as reviewed" / "Dismiss" (stacked from font scale 1.5), after marking "You marked this as {reviewed / dismissed} on {date}. …" with "Undo" (the App Security texts and marks: a mark set here shows in App Security and the other way round). **Network findings:** the title, then "Network findings can't be marked as reviewed or dismissed: NetLucid keeps nothing that identifies a Wi-Fi network." (DRAFT; OD-059); no mark buttons. A finding the last checks no longer have: "This finding no longer applies." The detail runs the checks while visible, like the list.

Touch targets ≥ 48 dp (also at 200% font), dark theme, headings and expandable state for TalkBack (TC-V07-011); state restoration TC-V07-014.

**Partial scans (V0.7 step 11c, App Security UI-SCR-030 and Security Alerts UI-SCR-060):** when the last app scan couldn't read every app (Android had no package information for a listed app at that moment, or an access read failed), the list shows "Some apps couldn't be fully checked this time. Tap Check again." (`:core:findingui`, step 12b; no app names) above the sections, and **never** "No findings from the checks NetLucid can perform." for that scan. The dashboard's App Security and Security Alerts cards then show their "check" line ("Check the access your apps have", "Check your apps and network") instead of "No findings from NetLucid's checks" when nothing was counted.

**About & Privacy (V0.7, approved in step 12b):** after the App Security statement, two new statements: (P1) "With Usage Access, App Security, Privacy Monitor, and Security Alerts compare what each app is allowed to do, such as accessibility, the microphone, or the camera, with how much data it sent in the background on each of the last 7 days. The comparison uses the usage history NetLucid already keeps on this phone, runs on this phone while you view these screens, and stores nothing new." (P2) "Security Alerts shows the findings of App Security and Network Security in one list. It is built from the checks NetMeter runs while you view it: NetMeter keeps no list of alerts and sends no notifications. The only thing it stores is the marks you set." Then "Stored on this phone" (P3, replaces the V0.5 text): "Stored on this phone: your daily usage history, your settings, and the findings you marked as reviewed or dismissed. A mark is saved with a code made from the app's package name, a fingerprint of the app's signing certificate, the classification you marked, and the kinds of evidence the finding had (not the evidence itself), so the finding shows again if the app changes. Together they identify the app." Then the mark lifetime (step 11c): "A mark stays on this phone until you undo it, reset reviewed findings, or delete all data, or until the marked app is uninstalled or signed with a different certificate."

**Correlation texts (C-01, C-02; approved in step 12b; the exact texts are in the [language review](v0.7-language-review.md) and the golden record):** C-02 summaries say the app "is allowed to use" the microphone, the camera, or both and end with "This doesn't mean it used the microphone." / "… the camera." / "… the microphone or the camera." (shown on rows and details); C-02's "why" names the capability; "on 3 or more of the last 7 days" replaces "several"; evidence "{capability}, plus data sent in the background"; C-01's "what changed" starts "Now also:". No titles for app findings in V0.7 (OD-078).

### UI-SCR-001 Dashboard (V0.7 change)

- **Security Alerts** card becomes available (opens UI-SCR-060); the chip "Planned for V0.7" is removed. Icon: Material Symbols Outlined `notifications` (outlined bell), **no badge, no dot, no colour**. Description unchanged: "Explained findings from NetLucid's on-device checks."
- Lines from the **last checks of this process** (`AlertSession`; the dashboard never starts a check, OD-072), the same counts as the alert center's sections: "Review recommended ({n})", "For your information ({n})", "Reviewed or dismissed ({n})" (each only when n > 0), or "No findings from NetLucid's checks"; before any app scan in this process (a network check alone is not enough): "Check your apps and network" (DRAFT, all five). Counts only, no warning words. Plan §7.3 lists the first two and the "before" line; the marked count and the "no findings" line follow the App Security card (V0.5 step 11).
- **Changed in build step 11 (all cards):** a card with three summary parts now shows all three on screen, joined by " · " (before, only the first two were shown, while TalkBack read all of them; it affected the App Security card when it had a "Reviewed or dismissed" count).

## 3g. V0.9 screens

Approved scope: [V0.9 Plan](../07-release/v0.9-plan.md) §7, OD-092, OD-096, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md); owner decisions for step 8 (2026-10-14). No new screen, no notification, no new permission. New copy is the plan's §7 **DRAFT** wording (three strings beyond it are marked below), in `:core:findingui` and the features' `strings.xml`, checked by gate 14, **for the step 9 language review**. *Step 9 (2026-10-15):* reworded in the [V0.9 language review](v0.9-language-review.md), **approved by the owner on 2026-10-15** with two changes; the texts below are the final ones.

### UI-SCR-030 / UI-SCR-031 App Security (V0.9 change)

- **B-01 findings** ("unusual for this app", FR-PRIVACY-006): rows and detail like C-02. Label "For your information"; summary "{App} sent much more data in the background than it usually does, on at least 2 of the last 3 days."; why "NetLucid compares how much data {App} sends in the background with its own usual amount over the last 4 weeks."; evidence "Data sent in the background, compared with this app's usual amount" (no number: the finding holds none, owner decision); what this doesn't show "This doesn't show what {App} sent or why. Apps can send more than usual after an update, a new account, or a backup. NetLucid can't see the content of any data."; actions "Open app info" and **"Reset what NetLucid learned"** (a recommended action, owner decision).
- **"Still learning ({n})"** (not in the plan's drafts): a collapsed section before "No findings", listing the apps without findings that are still learning their baseline (fewer than 14 covered days since the anchor). Such an app is **never under "No findings"** (RISK-068).
- **App detail:** for a learning app, the line "NetLucid is still learning how much data {App} usually sends in the background (needs 14 days of history)." under Findings, instead of "No findings from the checks NetLucid can perform."; when the app has no other finding, a second line under it: "No findings from NetLucid's other checks." (step 9, owner; never with a finding, never instead of the learning line); **"Reset what NetLucid learned"** below "Open app info", only for an app with a baseline (not pre-installed, own user ID, with stored history).
- **Reset** (FR-BASELINE-004), from the app detail and from B-01's actions: a dialog "NetLucid will start learning again, from today, how much data {App} usually sends in the background. For at least 14 days, it won't show when this app sends more than usual. Your usage history isn't deleted." with "Cancel" (not in the plan's drafts) and "Reset what NetLucid learned" (equal text buttons). On confirm the app's anchor moves to today (reason `reset`), then a new scan starts at once (owner decision): B-01 goes away if the scan is complete, and the app shows as learning. No Undo. The dialog survives recreation and process death.

### UI-SCR-060 Security Alerts (V0.9 change)

- **B-01** findings in "For your information", with the same detail and the Reset action as App Security.
- **Learning line** next to the correlation status (not with the Network filter): "NetLucid is still learning how much data {n} apps usually send in the background (needs 14 days of history)." (plural form not in the plan's drafts; one: "… how much data 1 app usually sends …").
- **"New"** (OD-096): a label (a word, never a dot or a colour alone; read by TalkBack with the row) on the app findings first seen after the previous visit, during the visit. **The visit (owner decision):** when the list first shows a completed scan's result, the previous last visit is kept for this visit and "now" is written at once; it is written again when this screen's own scan has finished. With no last visit recorded (the first visit after the upgrade, or after Delete all) nothing is new.

### UI-SCR-040 Privacy Monitor (V0.9 change)

- The same **learning line** next to the correlation status.

### UI-SCR-001 Dashboard (V0.9 change)

- Security Alerts card: **"New since your last visit ({n})"** first, **only when n > 0** (owner decision): the active app findings (not reviewed, not dismissed) first seen after the last visit. No badge, dot, or colour.

### UI-SCR-003 About & Privacy (V0.9 change, step 9, approved 2026-10-15)

- **New statement** after the correlation statement: "With Usage Access, App Security, Privacy Monitor, and Security Alerts also compare how much data each app sent in the background with its own usual amount over the last 4 weeks. NetLucid works this out on this phone while you view these screens, from the usage history it already keeps, and doesn't store the result. For each app it compares, it stores the day it started learning and why, with the app's package name and a fingerprint of the app's signing certificate. This is removed after the app is uninstalled, or when you delete all data."
- **Security Alerts statement**, last sentence (was "The only thing it stores is the marks you set."): "It stores the marks you set, when you last viewed it, and when each app finding was first shown, so it can show what's new."
- **"Stored on this phone"**: "Stored on this phone: your daily usage history, your settings, the findings you marked as reviewed or dismissed, when each app finding was first shown, and the day NetLucid started learning each app's usual background data. A mark is saved with a code made from the app's package name, a fingerprint of the app's signing certificate, the classification you marked, and the kinds of evidence the finding had (not the evidence itself), so the finding shows again if the app changes. A first-shown time is saved with the same code. Together they identify the app."
- **Delete all statement**: "Delete all data, in Settings › Data management, removes your usage history, your marks, when findings were first shown, what NetLucid learned about your apps, and when you last opened Security Alerts, and resets your settings. It keeps only the date you used it, so the deleted days aren't copied back from Android." *(V0.95 step 9, 2026-10-19, owner-approved: [V0.95 Language Review](v0.95-language-review.md) §7 addendum.)*
- Unchanged and still true: the local-first, "This version", App Security, correlation, Network Security, marks-lifetime, and backup statements (review §5).

### UI-SCR-023 Data management (V0.9 change, step 9, approved 2026-10-15)

- Delete all text: "Deletes your stored usage history, your reviewed or dismissed findings, what NetLucid learned about your apps, and when findings were first shown, and resets your settings. Only the date of the deletion is kept, so deleted days aren't copied back." *(V0.95 step 9, 2026-10-19, owner-approved: [V0.95 Language Review](v0.95-language-review.md) §7 addendum.)*
- Dialog body: "This deletes your stored usage history, the findings you marked as reviewed or dismissed, and what NetLucid learned about your apps, and resets your settings. History starts again from now. Android keeps its own usage records, which NetLucid can't delete."

## 3h. V0.96 screens (brand and polish)

Approved scope: [V0.96 Plan](../07-release/v0.96-plan.md), the [V0.96 UI Polish Review](v0.96-ui-polish-review.md) (UX-01 … UX-23; owner decisions D-1 … D-9, OD-109 B, OD-110 A) and its §9 language review (L-01 … L-29, approved 2026-10-23). No new screen, no new permission. Texts are given by their §9 number; the wording is the review's. *Written in step 5 (2026-10-24), with the screenshot review; each screen's note is dated.*

### Shared components (`:core:designsystem`, V0.96 step 3, applied in step 4)

| Component | Use | Specification |
|---|---|---|
| Header card (`HeaderCard`) | Finding and alert details, App details, Settings, About & Privacy | The icon (the app's own icon, an area icon, or the app's mark), the full name as a **heading** (wraps, never cut), then subtitle lines (each its own text: the package name and the version on App details; the version on Settings and About), the status pills, and the screen's **one filled button** (the main action). `onSecondaryContainer` on `secondaryContainer` (review §6 C32; step 5, owner's choice; it was `primaryContainer` in step 4); the button stays `primary` (C05, C33). TalkBack: name, subtitle lines, pills, action. |
| Status pills (`StatusPillRow`) | Finding rows, header cards | Text pills on one wrapping row, 8 dp apart, "New" first; never colour alone (C07–C09). |
| One-count summary (`OneCountSummaryLine`) | Dashboard | One count as plain text, the most important (L-01 … L-03), only for n > 0 (OD-109 B). |
| Empty state (`EmptyState`) | Network, Network Security, Dashboard error | The area's icon, a heading line, the explanation, one action (L-21 … L-23). |
| Navigation row (`NavigationRow`) | Traffic, Privacy Monitor, Settings, the Dashboard's privacy row, About's policy row | A title, an optional supporting line, a chevron; one button, at least 48 dp, with an optional TalkBack action label. |
| Facts card (`FactsCard`, `LabeledValueRow`) | Network, Traffic, Network Security | Label left, value right; at large font sizes the value wraps under the label. One TalkBack item per row ("label, value"). |
| Buttons | Every screen | Filled (`PrimaryButton`) for the screen's main action only; outlined (`SecondaryButton`) for the others; text buttons inline and in dialogs; an error-coloured outlined button for "Delete all data" and "Reset what NetLucid learned", error-coloured text for their dialog confirmations (D-9). All at least 48 dp. |
| Top-bar action (`TopBarAction`) | Check again (L-19), Refresh, Settings, Export usage history (L-20) | An icon button, laid out at 48 dp, with a content description and a plain tooltip of the same text (D-4). |
| Check status (`CheckStatus`) | The check screens | "Checked {time}" (L-05) once a check has finished, the device's time format, kept across recreation; one polite live region from the first frame. |
| "What NetLucid checks" card | Security Alerts, App Security, Privacy Monitor, Network Security | Expanded on the screen's first view, then the user's last choice (remembered; reset by Delete all data, UX-06). |
| Number formats | Every amount | A no-break space between a number and its unit (UX-01), and in the usage rows between each label and its amount (step 5), so a line breaks only between parts. |

### UI-SCR-001 Dashboard (V0.96 change, 2026-10-24)

- **Layout:** top bar "NetLucid" with Settings as a top-bar action; the top count line (L-01 or L-02; only for n > 0; opens Security Alerts); the privacy card, **full on the first launch only**, then a one-line row "All data stays on this device" with the phone icon (L-04; opens About & Privacy); the six area cards.
- **Cards:** App Security and Security Alerts show one count as plain text (UX-08, OD-109 B); Privacy Monitor shows no summary line (L-28); Privacy Monitor's icon `tune`, Security Alerts' `list_alt` (UX-03, UX-22).
- **Error:** an empty state with the app's mark, "Couldn't load the dashboard." and "Try again" (L-23).
- **TalkBack order:** title, Settings, the count line (one button), the privacy card or row (row action "Open About & Privacy"), then each card as one button reading its title, description, and **every** count (the visible line shows one).

### UI-SCR-030 App Security list and UI-SCR-030 App details (V0.96 change, 2026-10-24)

- **List:** top bar "App Security" (L-27) with Check again (L-19); "Checked {time}" (L-05); the "What NetLucid checks" card (remembered); finding rows as before, with the pills on one row.
- **App details:** top bar "App details" (L-17). A header card: the app's icon, its name (heading), **the package name and the version as two lines** (a look-alike can be told from the real app; step 4 fix), and "Open app info" as the filled button; then the install source, install and update days, the signing certificate line, Findings, and "Access this app has". "Reset what NetLucid learned", where offered, is the error-coloured outlined button; its dialog confirms in error-coloured text.
- **TalkBack order:** App details: title, the header card (name, package name, version, "Open app info"), the install lines, the certificate line (with "Expanded" / "Collapsed"), each finding row (one button: title, label, summary), then the access list.

### UI-SCR-031 Finding detail and UI-SCR-060 alert detail (V0.96 change, 2026-10-24)

- **Top bar:** "Finding" (L-18) in every state, also when the finding no longer applies.
- **Header card:** the app's own icon (UX-05; Security Alerts loads it for display only), the full name, the label as a pill, and the main action (the first recommended action that isn't "Reset what NetLucid learned") as the filled button. For a network finding: the Network Security icon, "The Wi-Fi network you're connected to", "For your information", "Open Wi-Fi settings".
- **Body:** the finding's title (a heading); the summary (with the app's name); "Why you're seeing this" and "What this doesn't show" say **"this app"** (L-06 … L-16); "What NetLucid found" lists each evidence item; "What changed" for escalated findings; "What this doesn't show" stays **visible** (D-2); then **"Details"** (L-29), collapsed when the detail opens, with the evidence level and one "From …, checked …" line per run of items from the same source; "What you can do" with the other actions outlined and "Reset what NetLucid learned" last in the error colour; the safety note for R-01 and R-09; "Mark as reviewed" / "Dismiss" (app findings) or the network finding's unmarkable note.
- **TalkBack order:** title "Finding"; the header card (name, label, main action); the finding title; the summary; the section headings in order ("Why you're seeing this", "What NetLucid found", "What changed", "What this doesn't show", "Details" with "Expanded" / "Collapsed", "What you can do"); the mark buttons.

### UI-SCR-060 Security Alerts (V0.96 change, 2026-10-24)

- **Layout:** Check again as a top-bar action (L-19); "Checked {time}" (L-05); the remembered "What NetLucid checks" card; the area and type filters on **one wrapping row** with a divider between the groups (UX-15); the sections as before.
- **Rows:** an app finding row reads **app name, finding title, "New", label, summary** ("New" and the label on one pill row, UX-11); a network row: title, "The Wi-Fi network you're connected to", label, summary.
- **TalkBack:** each filter chip reads its group and label ("Area, Apps"; the existing texts joined in code); each row is one button.

### UI-SCR-040 Privacy Monitor (V0.96 change, 2026-10-24)

- Check again as a top-bar action (L-19); "Checked {time}" (L-05); the remembered "What NetLucid checks" card; each capability is a navigation row (one button with its count); the capability screen's actions are outlined buttons.

### UI-SCR-050 Network Security (V0.96 change, 2026-10-24)

- **Layout:** the Wi-Fi network's facts in a facts card (label left, value right); "Checked {time}" (L-05); the remembered "What NetLucid checks" card; the finding cards as before, each finding's body as in the finding detail (including the collapsed "Details", L-29); the proxy row's "See it on the Network screen" as an inline text button. **No host, address, or port** anywhere on the screen (unchanged; the test checks it with a host/IP pattern since the step 4 fix).
- **Not on Wi-Fi:** an empty state with the Network Security icon, "Not connected to Wi-Fi.", the existing explanation, and "Open Wi-Fi settings" (L-22).
- **TalkBack order:** title, status, the facts (one item per row), the card's heading ("Expanded" / "Collapsed"), "Findings", each finding's heading with its state.

### UI-SCR-010 Network details (V0.96 change, 2026-10-24)

- Each section's rows in a facts card (UX-16); "Try again" (error) is the filled button. **No connection:** an empty state with "No network connection." or "Airplane mode is on." and "Open Wi-Fi settings" (L-21).
- **TalkBack:** each row is one item, "label, value".

### UI-SCR-020 Traffic, UI-SCR-021 App usage, UI-SCR-011 rationale, UI-SCR-022 Usage history (V0.96 change, 2026-10-24)

- **Traffic:** "Now": the download and upload rates as **large numbers** side by side (wrapping at large font sizes); by network and this session in facts cards; "App usage" and "Usage history" as navigation rows; "Set up" (Usage Access) as the filled button.
- **Usage Access rationale:** "Continue" filled, "Not now" outlined, the same width (equal weight, §4 "Permission rationale").
- **App usage:** Refresh as a top-bar action. The whole-device line and each row's lines join each label to its amount with no-break spaces ("Wi-Fi 280 MB · Mobile data 30 MB", "Foreground 290 MB · Background 20 MB"), so a line breaks only at " · " (and after "Whole device:"); TalkBack reads each row as one sentence, unchanged.
- **Usage history:** Export as a top-bar action "Export usage history" (L-20); while the file is written the action stays, disabled, under its progress indicator. The same no-break spaces in its rows.

### UI-SCR-002 Settings and UI-SCR-003 About & Privacy (V0.96 change, 2026-10-24)

- **Settings:** a header card with the app's mark, "NetLucid" (heading), and "Version {name} ({code})" (UX-19); the rows as navigation rows.
- **About & Privacy:** the same header card; the statements under the headings "On this phone only", "What NetLucid reads", "What's stored", "Delete your data" (L-24); the baseline statement's new opening (L-26); "Privacy policy" (L-25) as a navigation row, **shown only once the policy's address is published** (OD-110 A; it opens the browser, no `INTERNET` permission); "Open-source licenses" as an expandable list under its heading.
- **Data management:** "Delete all data" is the error-coloured outlined button; its dialog confirms in error-coloured text.
- **TalkBack order:** title, the header card (name, version), each heading and its statements, the policy row, the licenses heading ("Expanded" / "Collapsed").

## 4. Shared patterns (introduced later)

| Pattern | Version | Specification |
|---|---|---|
| Permission rationale | V0.3 (moved from V0.2: V0.2 requests no runtime permission) | Full-screen explanation (OD-030; first consumer UI-SCR-011, §3b): what is requested, why, what is stored, that nothing leaves the device, and how to revoke it. Buttons "Continue" and "Not now", with equal visual weight. |
| Unavailable state | V0.2 | Icon, one-sentence reason ("Not available on this device" or "Needs permission"), and an action if one exists. |
| Finding card | V0.5 | Classification badge (text + icon + colour), evidence level line ("Based on: capability"), one-sentence summary. |
| Finding detail | V0.5 | Sections: What we found · Evidence (items with source and time) · Why it's classified this way · What this does not prove · What you can do (with a link to app settings). |
| Classification badge | V0.5 | Normal and Informational: neutral. Suspicious: warning tone. High Risk and Confirmed Threat: error tone. Always labelled with text. *V0.5 (OD-043, §3d):* text labels "For your information" and "Review recommended" in neutral and tertiary tonal colours, no warning or error tone; High Risk and Confirmed Threat do not occur. |

## 5. Screen inventory

| ID | Screen | Version | Requirements |
|---|---|---|---|
| UI-SCR-001 | Dashboard | V0.1 | FR-DASH |
| UI-SCR-002 | Settings | V0.1 | FR-APP-001/002 |
| UI-SCR-003 | About & Privacy | V0.1 | FR-APP-003 |
| UI-SCR-010 | Network details | V0.2 | FR-NET |
| UI-SCR-011 | Permission rationale | V0.3 (moved from V0.2) | FR-APP-006 |
| UI-SCR-020 | Live traffic | V0.3 | FR-TRAFFIC-001/002 |
| UI-SCR-021 | Per-app usage and Usage Access onboarding | V0.3 | FR-TRAFFIC-003..005 |
| UI-SCR-022 | Usage history and export | V0.4 | FR-TRAFFIC-006..008 |
| UI-SCR-023 | Data management (retention, delete all) | V0.4 | FR-APP-005, FR-TRAFFIC-007 |
| UI-SCR-030 | App Security list and app detail | V0.5 | FR-APPSEC |
| UI-SCR-031 | Finding detail | V0.5 | FR-DETECT-001, FR-PRIVACY-007 |
| UI-SCR-040 | Privacy Monitor capabilities | V0.5 | FR-PRIVACY-001/002 |
| UI-SCR-050 | Network Security (§3e; LAN scan consent deferred with FR-NETSEC-003, OD-056) | V0.6 | FR-NETSEC |
| UI-SCR-060 | Alert center | V0.7 | FR-ALERT-001..003 |
| UI-SCR-070 | VPN monitoring control | After V1.0 (not committed) (V0.8 spike verdict D) | FR-VPN |
| UI-SCR-080 | Notification settings | After V1.0 (not committed) (OD-089, 2026-10-14) | FR-ALERT-004/005 |
