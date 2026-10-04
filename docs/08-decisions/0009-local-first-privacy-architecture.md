# ADR-0009: Local-First Privacy Architecture

- **Status:** Accepted
- **Date:** 2026-10-04
- **Deciders:** Project owner, Privacy & security reviewer
- **Related:** NFR-PRIVACY-001..009, [Privacy Architecture](../04-security-privacy/privacy-architecture.md), ADR-0005, ADR-0006, ADR-0007

## Context

NetMeter reads information that reveals a person's behaviour: which apps they use, how much data each sends, which networks they join, and, with VPN monitoring, which domains they visit. Users install a privacy and security tool expecting it not to become a new source of exposure.

## Decision

NetMeter processes and stores data on the device whenever technically possible. It is not designed around uploading user activity to any server.

The following do not leave the device by default: browsing history, raw network traffic, installed-app inventory, security events, behavioral baselines, network history, and app activity history.

Any future feature that transmits data off the device must have a documented technical reason, a privacy review, an explicit data classification, user disclosure and consent where required, and its own ADR. This process is the [external transmission gate](../04-security-privacy/privacy-architecture.md#external-transmission-gate).

User-initiated export through the Android share sheet is allowed, because the user chooses the destination.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Cloud analysis of traffic or app data | Privacy exposure, server cost, and a much larger Data Safety footprint. Not needed for the planned features. |
| Hybrid with cloud reputation lookups by default | Leaks app inventory or destinations. Deferred to OD-004, behind the gate. |

## Consequences

- **Positive:** Strong, simple privacy promise. No backend to secure or operate.
- **Negative / costs:** No cloud threat intelligence, so level-4 evidence sources are limited (OD-008). No cross-device sync. No remote diagnostics.

## Revisit when

A feature cannot be built on the device. The decision is then made per feature through the gate, not by changing this ADR.
