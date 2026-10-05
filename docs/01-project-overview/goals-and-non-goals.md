# Goals and Non-Goals

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04

## Goals

| ID | Goal | How it is measured | Related requirements |
|---|---|---|---|
| G-01 | Give users an accurate, understandable view of their device's network state and data use. | Network and traffic values agree with Android system Settings within the tolerances in the [NFRs](../02-requirements/non-functional-requirements.md). | FR-NET, FR-TRAFFIC, NFR-PERF |
| G-02 | Keep all user activity data on the device. | No INTERNET permission until V0.6. Afterwards, no transmission of the data categories in NFR-PRIVACY-001. Play Data Safety declares no data collected or shared. | NFR-PRIVACY |
| G-03 | Produce findings users can trust. | Every finding carries a classification, evidence level, and explanation. The false-positive target (NFR-TRUST-002) is met. No Confirmed Threat exists without malicious-behaviour evidence. | FR-DETECT, NFR-TRUST |
| G-04 | Be a well-behaved Android citizen. | Battery and performance budgets are met. No background work happens without visible, user-started monitoring. | NFR-BATTERY, NFR-PERF |
| G-05 | Be maintainable by a single developer. | Lint and detekt are clean, coverage targets are met, and every requirement traces to tests. | NFR-MAINT |
| G-06 | Publish on Google Play in compliance with its policies. | Play review approves V1.0 with all required declarations. | NFR-COMPLY |

## Non-goals

| Non-goal | Reason |
|---|---|
| Uploading telemetry, analytics, crash reports, or user activity to any server. | Contradicts the local-first principle. Stability is tracked only through Google Play Console vitals. |
| Claiming that an app is spying, listening, or recording based on permissions or anomalies. | Permissions are capabilities, not behaviour. Android does not let third-party apps attribute microphone or camera use to a specific app. See [Platform Constraints](../03-architecture/android-platform-constraints.md#privacy-monitor-observability-matrix). |
| Acting as a firewall, ad-blocker, or traffic modifier. | Increases risk, policy exposure, and breakage. The VPN feature only observes metadata. |
| Signature-based antivirus scanning. | Requires a threat-intelligence source and update channel that do not exist (OD-004). |
| Monitoring other people or other devices. | Ethical risk and Google Play stalkerware-policy risk. LAN discovery is limited to user-initiated scans of networks the user controls. |
| Root or ADB-only features. | Not available to typical users and not reviewable by Google Play. |
| Localization beyond English before V1.0. | Approved decision; see [ADR-0010](../08-decisions/0010-english-only-through-v1.md). |
