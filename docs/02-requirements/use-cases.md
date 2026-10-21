# Use Cases

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

Use cases describe user–system interactions for flows with meaningful branches. The primary actor is always the device owner. Screens are specified in the [UI/UX Specification](../05-design/ui-ux-specification.md).

## UC-01 View dashboard (V0.1)

- **Requirements:** FR-DASH-001..004
- **Precondition:** App installed.
- **Main flow:**
  1. User opens NetLucid.
  2. System shows the loading state, then one card per product area with status and target version, and the privacy banner.
- **Alternate flows:**
  - 2a. Module data cannot be loaded. System shows the error state with Retry. Retry restarts step 2.
- **Postcondition:** No data has been read from other apps, and nothing has been stored or transmitted.

## UC-02 Review privacy information and licenses (V0.1)

- **Requirements:** FR-APP-001, FR-APP-003
- **Main flow:**
  1. From the dashboard the user opens Settings, then About & Privacy.
  2. System shows version, local-first statement, the data-handling statement for this version, and the license list.
  3. User navigates back with the system back gesture or button, and returns to Settings, then Dashboard.

## UC-03 Grant or decline a runtime permission (V0.2+)

- **Requirements:** FR-APP-006, FR-NET-005, NFR-PERM-003
- **Main flow:**
  1. User opens a feature needing a permission, for example SSID display.
  2. System shows the rationale screen: what is needed, why, what is stored, and that nothing leaves the device.
  3. User chooses Continue. Android shows its permission dialog. The user grants it.
  4. System shows the full feature.
- **Alternate flows:**
  - 3a. User chooses Not now, or denies in the Android dialog. System shows the feature in reduced mode, with a way to reconsider later.
  - 3b. Permission permanently denied. System explains how to enable it in system Settings and offers a link.

## UC-04 Grant Usage Access (V0.3)

- **Requirements:** FR-TRAFFIC-003, FR-TRAFFIC-005
- **Main flow:**
  1. User opens per-app traffic.
  2. System explains Usage Access: what it reveals to NetLucid, that data stays on the device, and how to revoke it.
  3. User chooses Open settings. System opens the Usage Access settings screen.
  4. User grants access and returns. System detects the grant on resume and shows per-app usage.
- **Alternate flows:**
  - 4a. User returns without granting. System shows device-wide data only.

## UC-05 Review an app security or privacy finding (V0.5)

- **Requirements:** FR-APPSEC-003, FR-APPSEC-005, FR-DETECT-001, FR-PRIVACY-007
- **Main flow:**
  1. User opens App Security or Privacy Monitor.
  2. System lists apps and findings with classification and evidence level.
  3. User opens a finding. System shows evidence items, why it was classified that way, what it does not prove, and recommended actions.
  4. User opens the app's system settings from the finding to review or revoke access.

## UC-06 Run a LAN discovery scan (deferred from V0.6, OD-056)

*Deferred 2026-10-11: planned with the first version that needs `INTERNET` (V0.8 if VPN monitoring stays in scope), otherwise re-decided at V0.95. 2026-10-14: V0.8 closed with verdict D, so re-decided at V0.95 (OD-086) ([ADR-0016](../08-decisions/0016-v0.6-network-security-and-internet.md)).*

- **Requirements:** FR-NETSEC-003
- **Main flow:**
  1. User opens Network Security and chooses Scan my network.
  2. System asks the user to confirm they own or administer this network and explains what the scan does.
  3. User confirms. System runs a rate-limited discovery and shows found devices.
- **Alternate flows:**
  - 2a. User does not confirm. No scan runs.
  - 3a. The local-network permission is required and denied. System explains and does not scan.
  - 3b. User cancels during the scan. System stops immediately.

## UC-07 Review and dismiss an alert (V0.7)

- **Requirements:** FR-ALERT-001..003, FR-DETECT-006
- **Main flow:**
  1. User opens Security Alerts.
  2. System lists every active finding, "Review recommended" (Suspicious) first, then "For your information"; the user can filter by classification and by area (apps, network).
  3. User opens one, reads it, and marks it Reviewed or Dismissed (app findings; network findings can't be marked, OD-059).
- **Alternate flows:**
  - 3a. The evidence of a reviewed or dismissed finding later changes: the mark stops applying and the finding reappears, showing what changed since it was marked.
  - 3b. New evidence escalates a reviewed or dismissed finding: it always reappears, with an explanation of what changed (FR-DETECT-006).
- *Amended 2026-10-11 (V0.7 step 1b) to match FR-ALERT-001 and FR-ALERT-003 as amended (OD-071, OD-073).*

## UC-08 Start and stop VPN monitoring (after V1.0, not committed; V0.8 spike verdict D)

- **Requirements:** FR-VPN-001..006
- **Precondition:** The feature is included in the build.
- **Main flow:**
  1. User enables VPN monitoring.
  2. System explains what is recorded (metadata only), battery impact, and that it replaces any other active VPN.
  3. User confirms. Android shows its VPN consent dialog. User accepts.
  4. System starts monitoring and shows a persistent notification with Stop.
  5. User later chooses Stop. System stops monitoring and removes the notification.
- **Alternate flows:**
  - 3a. User declines the Android dialog. Nothing starts.
  - 4a. Another VPN takes over. System stops monitoring and informs the user.

## UC-09 Delete all local data (V0.4)

- **Requirements:** FR-APP-005, NFR-PRIVACY-008
- **Main flow:**
  1. User opens Settings and chooses Delete all data.
  2. System lists what will be deleted and asks for confirmation.
  3. User confirms. System deletes all stored data and settings and confirms completion.

## UC-10 Export usage history (V0.4)

- **Requirements:** FR-TRAFFIC-008
- **Main flow:**
  1. User opens history and chooses Export.
  2. System states that the file will leave NetLucid and go wherever the user sends it.
  3. User confirms. System creates the CSV and opens the Android share sheet.
