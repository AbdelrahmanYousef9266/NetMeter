# ADR-0005: No Third-Party Analytics or Telemetry

- **Status:** Accepted
- **Date:** 2026-10-04
- **Deciders:** Project owner, Privacy & security reviewer
- **Related:** NFR-PRIVACY-002, PRIV-CTRL-002, SEC-CTRL-005, [Dependency register](../04-security-privacy/third-party-dependencies.md)

## Context

NetMeter handles information about the user's network and apps. Analytics, telemetry, attribution, remote configuration, and crash-reporting SDKs transmit data off the device, often to third parties, and usually require the INTERNET permission. They would contradict the local-first architecture and the Data Safety position of "no data collected".

## Decision

NetMeter includes no analytics, advertising, telemetry, attribution, remote-configuration, or crash-reporting SDK, first-party or third-party. This includes Firebase (all products) and Google Play services. App stability is monitored only through Google Play Console vitals, which Android collects at the system level according to the user's own device settings. A dependency denylist in CI enforces this.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Crashlytics or Sentry | Transmits device and app data. Needs INTERNET. |
| Self-hosted, opt-in telemetry | Needs a backend and INTERNET. Would have to pass the external transmission gate. Not needed for V1.0. |
| Local-only crash log the user can share | Possible later through the user-initiated share sheet. Not needed now. |

## Consequences

- **Positive:** A simple, verifiable privacy story. No third-party code with network access.
- **Negative / costs:** Less diagnostic data. Bugs must be found through testing, Play vitals, pre-launch reports, and user reports.

## Revisit when

Only through a new ADR that passes the [external transmission gate](../04-security-privacy/privacy-architecture.md#external-transmission-gate).
