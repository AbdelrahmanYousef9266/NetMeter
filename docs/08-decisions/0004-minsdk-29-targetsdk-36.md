# ADR-0004: minSdk 29 and compileSdk/targetSdk 36

- **Status:** Accepted
- **Date:** 2026-10-04
- **Deciders:** Project owner, Tech lead
- **Related:** NFR-COMPAT-001..003, NFR-COMPLY-002, OD-007, [Platform Constraints](../03-architecture/android-platform-constraints.md)

## Context

NetMeter depends heavily on network and app-visibility APIs whose behaviour changed significantly up to Android 10. Google Play has required new apps and updates to target API 36 since 31 August 2026.

## Decision

- **minSdk = 29** (Android 10). From this level, rules for network identifiers, MAC addresses, `/proc/net` access, and `getConnectionOwnerUid` are stable, which avoids legacy code paths.
- **compileSdk = targetSdk = 36** (Android 16) for the current development baseline.
- Consequences of targeting 36 are accepted from V0.1: edge-to-edge without opt-out and predictive back by default.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| minSdk 26 | More devices, but adds pre-Android 10 branches for exactly the APIs NetMeter depends on. |
| minSdk 31 | Simpler Wi-Fi APIs, but excludes Android 10–11 devices still in use. |
| targetSdk 35 | No longer accepted by Google Play for updates after 31 August 2026. |

## Consequences

- **Positive:** One consistent platform behaviour baseline. Play-compliant today.
- **Negative / costs:** Android 9 and older devices are not supported. A targetSdk 37 upgrade is likely needed around August 2027 (OD-007, RISK-008).
- **Follow-up actions:** Test matrix API 29, 33, 36 (NFR-COMPAT-003).

## Revisit when

Google Play announces a new target API requirement, or when V0.95 planning starts.
