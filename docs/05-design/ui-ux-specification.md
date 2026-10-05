# Initial UI/UX Specification

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04

This specification defines the V0.1 screens in detail and lists later screens at inventory level. Principles and wording rules are in [Design Principles](design-principles.md). All copy below is English and lives in string resources (NFR-L10N-001).

## 1. Global

| Topic | Specification |
|---|---|
| Theme | Material 3. Follows system light/dark. Dynamic color on Android 12+, with a NetMeter fallback palette on Android 10–11. No theme setting in V0.1. |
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

1. **Top app bar.** Title "NetMeter". Trailing action: Settings icon, content description "Settings".
2. **Privacy banner.** Tonal surface card with a lock icon.
   - Title: "All data stays on this device"
   - Body: "This version of NetMeter has no network access and collects nothing."
3. **Section header:** "Product areas"
4. **Product area cards**, one per area, in this order:

| Area | Icon (Material Symbols) | Description | Chip |
|---|---|---|---|
| Network | `wifi` | "Connection type, IP and DNS details, and Wi-Fi signal." | Planned for V0.2 |
| Traffic | `swap_vert` | "Live data rates and per-app data usage." | Planned for V0.3 |
| App Security | `apps` | "Review apps' permissions and special access." | Planned for V0.5 |
| Network Security | `router` | "Check Wi-Fi security, DNS, and devices on your network." | Planned for V0.6 |
| Privacy Monitor | `privacy_tip` | "See which apps can use your microphone, camera, and other sensitive capabilities." | Planned for V0.5 |
| Security Alerts | `notifications` (outlined bell, no badge or dot) | "Explained findings from NetMeter's on-device checks." | Planned for V0.7 |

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

1. App identity, without a section heading: "NetMeter" as the title, followed by "Version {versionName} ({versionCode})". *(Approved 2026-10-04: no "App" heading.)*
2. **Privacy** (section heading "Privacy").
   - "NetMeter is designed to work on your device. Information it reads about your network and apps is processed on this device and is not sent to us or anyone else."
   - "This version: NetMeter collects nothing and has no network access."
   - "Android backup is turned off for NetMeter, so its data is not copied to your cloud backup."
3. **Open-source licenses** (section heading "Open-source licenses"). A list of bundled libraries with name, license name, and an expandable license text. Built from a hand-maintained resource. Includes Material Symbols (Apache-2.0).

When later versions change data handling, the second Privacy line changes in the same pull request (PRIV-CTRL-008).

## 4. Shared patterns (introduced later)

| Pattern | Version | Specification |
|---|---|---|
| Permission rationale | V0.2 | Full-screen or bottom-sheet explanation: what is requested, why, what is stored, that nothing leaves the device, and how to revoke it. Buttons "Continue" and "Not now", with equal visual weight. |
| Unavailable state | V0.2 | Icon, one-sentence reason ("Not available on this device" or "Needs permission"), and an action if one exists. |
| Finding card | V0.5 | Classification badge (text + icon + colour), evidence level line ("Based on: capability"), one-sentence summary. |
| Finding detail | V0.5 | Sections: What we found · Evidence (items with source and time) · Why it's classified this way · What this does not prove · What you can do (with a link to app settings). |
| Classification badge | V0.5 | Normal and Informational: neutral. Suspicious: warning tone. High Risk and Confirmed Threat: error tone. Always labelled with text. |

## 5. Screen inventory

| ID | Screen | Version | Requirements |
|---|---|---|---|
| UI-SCR-001 | Dashboard | V0.1 | FR-DASH |
| UI-SCR-002 | Settings | V0.1 | FR-APP-001/002 |
| UI-SCR-003 | About & Privacy | V0.1 | FR-APP-003 |
| UI-SCR-010 | Network details | V0.2 | FR-NET |
| UI-SCR-011 | Permission rationale | V0.2 | FR-APP-006 |
| UI-SCR-020 | Live traffic | V0.3 | FR-TRAFFIC-001/002 |
| UI-SCR-021 | Per-app usage and Usage Access onboarding | V0.3 | FR-TRAFFIC-003..005 |
| UI-SCR-022 | Usage history and export | V0.4 | FR-TRAFFIC-006..008 |
| UI-SCR-023 | Data management (retention, delete all) | V0.4 | FR-APP-005, FR-TRAFFIC-007 |
| UI-SCR-030 | App Security list and app detail | V0.5 | FR-APPSEC |
| UI-SCR-031 | Finding detail | V0.5 | FR-DETECT-001, FR-PRIVACY-007 |
| UI-SCR-040 | Privacy Monitor capabilities | V0.5 | FR-PRIVACY-001/002 |
| UI-SCR-050 | Network Security and LAN scan consent | V0.6 | FR-NETSEC |
| UI-SCR-060 | Alert center | V0.7 | FR-ALERT-001..003 |
| UI-SCR-070 | VPN monitoring control | V0.8 | FR-VPN |
| UI-SCR-080 | Notification settings | V0.9 | FR-ALERT-004/005 |
