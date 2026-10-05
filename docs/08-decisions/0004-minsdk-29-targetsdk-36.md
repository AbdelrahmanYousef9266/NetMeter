# ADR-0004: minSdk 29, targetSdk 36, compileSdk 37

- **Status:** Accepted (amended 2026-10-04)
- **Date:** 2026-10-04
- **Deciders:** Abdelrahman (sole developer)
- **Related:** NFR-COMPAT-001..003, NFR-COMPLY-002, OD-007, [Platform Constraints](../03-architecture/android-platform-constraints.md), [V0.1 Implementation Plan](../07-release/v0.1-implementation-plan.md)

## Context

NetMeter depends heavily on network and app-visibility APIs whose behaviour changed significantly up to Android 10. Google Play has required new apps and updates to target API 36 since 31 August 2026.

## Decision

- **minSdk = 29** (Android 10). From this level, rules for network identifiers, MAC addresses, `/proc/net` access, and `getConnectionOwnerUid` are stable, which avoids legacy code paths.
- **targetSdk = 36** (Android 16). This sets the platform behaviour NetMeter opts into. Its consequences are accepted from V0.1: edge-to-edge without opt-out and predictive back by default.
- **compileSdk = 37** (see the amendment below).

## Amendment (2026-10-04): compileSdk 37

The original decision set compileSdk = targetSdk = 36. While planning V0.1, the current stable AndroidX releases were found to declare a minimum compileSdk of 37 in their AAR metadata (`minCompileSdk`). Abdelrahman (sole developer) approved compileSdk 37 with targetSdk 36.

*Correction (2026-10-04, V0.1 step 15):* the list originally named "core 1.19". NetMeter does not declare `androidx.core` directly; it resolves transitively to **core and core-ktx 1.18.0**, which declare `minCompileSdk=36`. The justification is unchanged, because these resolved release dependencies declare `minCompileSdk=37` (checked in each AAR's `aar-metadata.properties`):

| Library | Resolved version | minCompileSdk |
|---|---|---|
| androidx.compose.ui:ui, androidx.compose.foundation:foundation | 1.12.1 | 37 |
| androidx.lifecycle:lifecycle-viewmodel-compose | 2.11.0 | 37 |
| androidx.navigation:navigation-compose | 2.10.2 | 37 |
| androidx.hilt:hilt-lifecycle-viewmodel-compose | 1.4.0 | 37 |

For comparison, core 1.18.0 and activity 1.13.0 declare 36, and material3 1.4.0 declares 35.

**compileSdk affects only compile-time API visibility.** It decides which Android SDK APIs the code can reference and which SDK the build compiles against. It does not change runtime behaviour. Runtime behaviour changes and Google Play's target API requirement both follow **targetSdk**, which stays 36. Any API 37 API used in code must still be guarded by a runtime API-level check, which Android Lint enforces.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| minSdk 26 | More devices, but adds pre-Android 10 branches for exactly the APIs NetMeter depends on. |
| minSdk 31 | Simpler Wi-Fi APIs, but excludes Android 10–11 devices still in use. |
| targetSdk 35 | No longer accepted by Google Play for updates after 31 August 2026. |
| compileSdk 36, with AndroidX pinned to the last releases that support it | Rejected in the amendment. It conflicts with the "latest stable at init" dependency policy and leaves the project behind on fixes. |

## Consequences

- **Positive:** One consistent platform behaviour baseline. Play-compliant today. Current AndroidX releases can be used.
- **Negative / costs:** Android 9 and older devices are not supported. The API 37 SDK platform must be installed to build. A targetSdk 37 upgrade is likely needed around August 2027 (OD-007, RISK-008).
- **Follow-up actions:** Test matrix API 29, 33, 36 (NFR-COMPAT-003).

## Revisit when

Google Play announces a new target API requirement, or when V0.95 planning starts.
