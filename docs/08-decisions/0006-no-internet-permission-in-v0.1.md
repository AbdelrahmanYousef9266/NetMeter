# ADR-0006: No INTERNET Permission in V0.1

- **Status:** Accepted
- **Date:** 2026-10-04
- **Deciders:** Abdelrahman (sole developer)
- **Related:** NFR-PRIVACY-003, NFR-PERM-002, PRIV-CTRL-001, SEC-CTRL-001, TC-V01-010, TC-V01-013, TC-V01-014, TC-V01-033, OD-009 (decided)
- **Amended:** 2026-10-04: library-added permissions allowed only through the documented CI allowlist (OD-009).

## Context

V0.1 is a walking skeleton with no feature that needs the network. On Android, an app without the INTERNET permission cannot open network sockets. Leaving it out turns the privacy promise into a platform-enforced guarantee.

## Decision

V0.1 has no permissions except an explicit, documented CI allowlist. INTERNET and all dangerous, special-access, and other sensitive permissions are forbidden. CI fails if the merged release manifest contains a permission that is not on the [permission allowlist](../04-security-privacy/security-architecture.md#v01-manifest-allowlists).

The initial allowlist holds one entry, added by AndroidX Core: the signature-level permission `com.teckflame.netmeter.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. It is NetMeter's own permission and grants no capability. The entry is provisional until it is verified against the real merged manifest during V0.1 (decided under OD-009).

V0.1 privacy acceptance criterion: **NetMeter V0.1 has no INTERNET permission and cannot transmit application data to an Internet service.**

INTERNET is expected to be introduced in V0.6 for LAN features, through a new ADR together with the network egress controls in the [Privacy Architecture](../04-security-privacy/privacy-architecture.md#network-egress-controls-from-v06). *Updated 2026-10-14: that expectation was not met. V0.6 kept `INTERNET` out ([ADR-0016](0016-v0.6-network-security-and-internet.md), OD-056), and V0.8 is a spike that keeps it out of the app ([ADR-0018](0018-v0.8-vpn-spike-default-defer.md)). This decision still applies to every release build.*

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Declare INTERNET now "for later" | No current purpose. Weakens the guarantee. |
| Rely on code review alone | Libraries can add permissions through manifest merging. A CI check is needed. |
| Strip library-added entries with `tools:node="remove"` to reach literally zero `<uses-permission>` | Removing the AndroidX self-permission can break AndroidX receiver protection on older API levels. A documented allowlist is safer and equally verifiable. |

## Consequences

- **Positive:** The no-egress claim is verifiable by anyone inspecting the APK.
- **Negative / costs:** Nothing in V0.1 can use the network, including WebView and DownloadManager. Neither is planned.
- **Note:** Without INTERNET, data could still leave through other apps (intents, share sheet). V0.1 has no share feature, and exported components are restricted (SEC-CTRL-002).

## Revisit when

V0.6 planning, or earlier only through an ADR with a requirement that needs network access. *Revisited at V0.6 (2026-10-11, [ADR-0016](0016-v0.6-network-security-and-internet.md)): `INTERNET` not added; next revisit with the first version that needs it (V0.8 if VPN monitoring stays in scope), at the latest V0.95.*
