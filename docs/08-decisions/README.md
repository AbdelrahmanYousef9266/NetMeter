# Architecture Decision Records

> **Status:** Living · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-26

An ADR records one decision that has actually been made. Undecided questions belong in the [Open Decisions log](../07-release/open-decisions.md), not here. New ADRs copy the [template](adr-template.md), take the next number, and are never deleted. A reversed decision is marked *Superseded* by the new ADR.

| ADR | Title | Status | Date |
|---|---|---|---|
| [ADR-0001](0001-kotlin-compose-material3.md) | Kotlin, Jetpack Compose, and Material 3 | Accepted | 2026-10-04 |
| [ADR-0002](0002-module-and-architecture-strategy.md) | Module and architecture strategy | Accepted (amended 2026-10-05) | 2026-10-04 |
| [ADR-0003](0003-hilt-dependency-injection.md) | Hilt for dependency injection | Accepted | 2026-10-04 |
| [ADR-0004](0004-minsdk-29-targetsdk-36.md) | minSdk 29, targetSdk 36, compileSdk 37 | Accepted (amended) | 2026-10-04 |
| [ADR-0005](0005-no-third-party-analytics-or-telemetry.md) | No third-party analytics or telemetry | Accepted | 2026-10-04 |
| [ADR-0006](0006-no-internet-permission-in-v0.1.md) | No INTERNET permission in V0.1 | Accepted | 2026-10-04 |
| [ADR-0007](0007-android-backup-disabled.md) | Android backup disabled | Accepted | 2026-10-04 |
| [ADR-0008](0008-room-deferred-until-persistence.md) | Room deferred until persistence is needed | Accepted | 2026-10-04 |
| [ADR-0009](0009-local-first-privacy-architecture.md) | Local-first privacy architecture | Accepted | 2026-10-04 |
| [ADR-0010](0010-english-only-through-v1.md) | English only through V1.0 | Accepted | 2026-10-04 |
| [ADR-0011](0011-application-id-and-package-namespace.md) | Application ID and package namespace | Accepted (amended by ADR-0021, 2026-10-21) | 2026-10-04 |
| [ADR-0012](0012-v0.2-network-permissions.md) | V0.2 network permissions (no location) | Accepted | 2026-10-05 |
| [ADR-0013](0013-v0.3-usage-access-and-launcher-visibility.md) | V0.3 Usage Access and launcher-app visibility (no usage-events access) | Accepted (`<queries>` extended by ADR-0015) | 2026-10-06 |
| [ADR-0014](0014-v0.4-persistence.md) | V0.4 persistence: Room 3 history copied at app open, file-based encryption, file-picker export | Accepted | 2026-10-07 |
| [ADR-0015](0015-v0.5-app-scanning-and-package-visibility.md) | V0.5 app scanning: targeted package visibility, level-1 findings, acknowledgements only | Accepted | 2026-10-08 |
| [ADR-0016](0016-v0.6-network-security-and-internet.md) | V0.6 network security without the INTERNET permission (passive checks; LAN discovery deferred) | Accepted | 2026-10-11 |
| [ADR-0017](0017-v0.7-detection-engine-and-alert-center.md) | V0.7 detection engine boundary (Finding model stays in `:core:domain`), shared finding text, alerts not stored, microphone/camera deferred | Accepted | 2026-10-11 |
| [ADR-0018](0018-v0.8-vpn-spike-default-defer.md) | V0.8 is a spike; VPN monitoring decided by evidence; the default is to defer it past V1.0 | Accepted | 2026-10-14 |
| [ADR-0019](0019-v0.9-baseline-without-notifications.md) | V0.9 behavioral baseline computed on demand, deviation findings Informational, no notifications before V1.0 | Accepted | 2026-10-14 |
| [ADR-0020](0020-v0.95-target-37-play-signing-no-internet.md) | V0.95: target SDK 37, Play distribution with Play App Signing, no `INTERNET` in V1.0 | Accepted | 2026-10-16 |
| [ADR-0021](0021-v0.95.1-netlucid-application-id.md) | V0.95.1: the product name NetLucid and the application ID `com.teckflame.netlucid` (amends ADR-0011's application ID) | Accepted | 2026-10-21 |
| [ADR-0022](0022-v0.96-brand-color-scheme.md) | V0.96: brand color scheme instead of dynamic color (amends FR-APP-002) | Accepted (2026-10-26, merged in #72) | 2026-10-22 |
