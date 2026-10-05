# Scope

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04

This document defines the product boundary for NetMeter up to and including V1.0. The version in which each capability arrives is defined in the [Development Roadmap](../07-release/roadmap.md). Detailed behaviour is in [Functional Requirements](../02-requirements/functional-requirements.md).

## Product areas in scope for V1.0

| Area | Summary | Requirement group |
|---|---|---|
| Dashboard | Entry screen summarising each product area and its availability. | FR-DASH |
| App shell | Navigation, Settings, About & Privacy, local data management. | FR-APP |
| Network | Current connection details: type, metered/validated state, IP/DNS, Wi-Fi signal. | FR-NET |
| Traffic | Device-wide live rates, per-app usage from Android usage statistics, and local history. | FR-TRAFFIC |
| App Security | On-device inventory of installed apps, risky permissions, and special access, expressed as findings. | FR-APPSEC |
| Network Security | Wi-Fi security assessment, DNS and captive-portal checks, user-initiated LAN discovery. | FR-NETSEC |
| Privacy Monitor | Inventory of sensitive capabilities and evidence-graded correlation with observed behaviour. | FR-PRIVACY |
| Detection Engine | Shared rule engine producing classified, explained findings. | FR-DETECT |
| Security Alerts | In-app alert center and, later, rate-limited notifications. | FR-ALERT |
| Behavioral baseline | Per-app baseline of normal network behaviour, used to detect deviations. | FR-BASELINE |
| VPN-based monitoring | **Optional, experimental, opt-in.** Local VpnService that records connection metadata only. Must not block V1.0. | FR-VPN |

## Conditionally in scope

- **VpnService monitoring (V0.8).** Ships in V1.0 only if it meets its exit criteria. The inclusion decision is open (OD-003 in [Open Decisions](../07-release/open-decisions.md)).

## Out of scope for V1.0

- Any server-side component, user account, or cloud sync (see OD-005).
- Third-party threat-intelligence lookups (see OD-004).
- Blocking, filtering, or modifying traffic (firewall, ad-blocking, content filtering).
- Routing traffic to a remote VPN server.
- Malware signature scanning of app binaries.
- Root-only or ADB-granted capabilities.
- Monitoring a device other than the one NetMeter is installed on.
- Languages other than English, and language selection.
- Platforms other than Android phones and tablets running Android 10 (API 29) or later.

The reasons for the most important exclusions are in [Goals and Non-Goals](goals-and-non-goals.md#non-goals).
