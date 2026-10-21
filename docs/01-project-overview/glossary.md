# Glossary

> **Status:** Living · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

Terms are defined once here. Other documents link to this page instead of redefining them.

## NetLucid terms

| Term | Definition |
|---|---|
| Capability | Something an app *is able to do* because of a permission or special access it holds, for example recording audio. A capability is not evidence that the app does it. |
| Classification | The severity assigned to a finding: Normal, Informational, Suspicious, High Risk, or Confirmed Threat. Defined in the [Finding model](../03-architecture/component-architecture.md#finding-model). |
| Evidence level | How strong the evidence behind a finding is: (1) Capability / Permission, (2) Observed Behavior, (3) Suspicious Correlation, (4) Evidence of Malicious Behavior. Independent of classification but caps it. See the [Finding model](../03-architecture/component-architecture.md#finding-model). |
| Evidence item | One fact supporting a finding, recorded with its source (which Android API or data source), time window, and evidence level. |
| Finding | The output of a detection rule about a subject (an app, a network, or the device). It holds a classification, an evidence level, evidence items, and an explanation. |
| Detection rule | A versioned, deterministic function that turns evidence into zero or more findings. |
| Behavioral baseline | A per-app statistical profile of normal network behaviour learned on the device from NetLucid's stored daily history: background data sent per day (median and spread over 28 days) (V0.9, OD-090). Time of day is deferred past V0.9 (OD-091). Computed when a screen is open, not stored. |
| Product area | One of the six dashboard areas: Network, Traffic, App Security, Network Security, Privacy Monitor, Security Alerts. |
| Walking skeleton | The V0.1 build: a minimal end-to-end implementation that proves build, architecture, DI, navigation, tests, CI, and privacy controls, with no product functionality. |
| Local-first | Data is collected, processed, and stored on the device. Nothing leaves the device by default. See [ADR-0009](../08-decisions/0009-local-first-privacy-architecture.md). |
| Data class | The privacy classification (DC-1 to DC-4) of a data category. Defined in [Privacy Architecture](../04-security-privacy/privacy-architecture.md#data-classification). |

## Android terms

| Term | Definition |
|---|---|
| API level | Android platform version number. API 29 = Android 10, 31 = 12, 33 = 13, 34 = 14, 35 = 15, 36 = 16. |
| minSdk / targetSdk / compileSdk | Lowest supported API level / API level whose behaviour the app opts into / API level the app is compiled against. |
| Special app access | Permissions granted by the user on a system Settings screen rather than a runtime dialog, for example Usage Access, overlay ("display over other apps"), notification access, accessibility, and device admin. |
| Usage Access | The special access backed by `PACKAGE_USAGE_STATS`. Required to read other apps' data usage from `NetworkStatsManager` and app usage events. |
| Package visibility | Android 11+ filtering that hides other installed apps unless the app declares `<queries>` or holds `QUERY_ALL_PACKAGES`. |
| VpnService | Android API that lets an app create a local virtual network interface (TUN) and see all device traffic routed through it. Only one VPN can be active at a time. |
| Foreground service (FGS) | A service that shows a persistent notification and may keep running while the app is not visible. Android 14+ requires a declared FGS type. |
| Merged manifest | The final AndroidManifest produced after merging the app's manifest with all library manifests. Libraries can add permissions and components. |
| Edge-to-edge | App content draws behind the system bars and must handle insets. Enforced when targeting API 35+, no opt-out at API 36. |
| Predictive back | Back-gesture animation system. Enabled by default when targeting API 36. |
| R8 | Code shrinker and obfuscator used for release builds. |
| Data Safety section | The Google Play listing section declaring what user data an app collects and shares. |
| Metered / validated network | Metered: the user may be charged per byte. Validated: Android confirmed the network reaches the internet. |
| Private DNS | Android's DNS-over-TLS setting (Android 9+). |
| Captive portal | A network that requires sign-in in a browser before granting internet access. |
| NSD / mDNS | Network Service Discovery / multicast DNS, used to find services on the local network. |
| SSID / BSSID / RSSI | Wi-Fi network name / access point hardware address / received signal strength. |
| UID | The Linux user ID Android assigns to each app. Traffic statistics are keyed by UID. |

## Process terms

| Term | Definition |
|---|---|
| ADR | Architecture Decision Record. See [08-decisions](../08-decisions/README.md). |
| RTM | Requirements Traceability Matrix. See [traceability matrix](../02-requirements/traceability-matrix.md). |
| MoSCoW | Priority scheme: Must, Should, Could, Won't (for this release). |
| P0–P3 | Bug severities defined in the [Release Strategy](../07-release/release-strategy.md#bug-severity). |
| OD-nnn | An open decision in the [Open Decisions log](../07-release/open-decisions.md). |
| DoD | [Definition of Done](../07-release/definition-of-done.md). |
