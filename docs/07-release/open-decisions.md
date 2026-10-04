# Open Decisions Log

> **Status:** Living · **Owner:** Project owner · **Last updated:** 2026-10-04

Decisions that have not been made. None of these may be decided silently in code or docs. When one is decided, record the outcome here, set the status to **Decided**, and write an ADR if it is architectural.

| ID | Decision | Context | Options | Needed by | Owner | Status |
|---|---|---|---|---|---|---|
| OD-002 | Database encryption strategy | Stored DC-3/DC-4 data from V0.4 (TM-004). | (a) Android file-based encryption only; (b) SQLCipher with a Keystore-wrapped key. | Before V0.4 | Tech lead + Privacy & security reviewer | **Open** |
| OD-003 | Whether VpnService monitoring ships in V1.0 | Must not block V1.0. Depends on V0.8 exit criteria and Play declaration. | Include behind opt-in; or exclude via build flag. | V0.95 | Project owner | **Open** |
| OD-004 | Threat-intelligence provider or API strategy | Needed for any reputation lookup and for most level-4 evidence. Would transmit data off the device. | None; on-device bundled lists; a third-party API behind the external transmission gate. | Post-V1.0 unless pulled in | Project owner | **Open** |
| OD-005 | External service or backend requirements | None planned. Any would need the external transmission gate. | None; specific service with an ADR. | When a feature proposes one | Project owner | **Open** |
| OD-006 | Google Play developer account type | Personal accounts have closed-testing requirements before production. Organisation accounts need verification such as a D-U-N-S number. Note: teckflame.com (owned by the project owner) can serve as the Play developer website for either account type. This does not decide the account type. | Personal; organisation. | Before Play internal testing (V0.3 recommended) | Project owner | **Open** |
| OD-007 | targetSdk at V1.0 release | Play may require API 37 before V1.0 (expected around August 2027). | Stay on 36; upgrade to 37 in V0.95. | V0.95 | Tech lead | **Open** |
| OD-008 | Definition of future admissible level-4 evidence ("Evidence of Malicious Behavior") | Partly decided on 2026-10-04 (see below): Confirmed Threat is intentionally unreachable until a real, admissible source exists (FR-DETECT-008). What remains open is the definition of what a future source must provide to count as admissible. | Criteria for a known-malware package/certificate list bundled on device; Play Protect signals (if any are exposed); an OD-004 provider. | When a candidate source is proposed (tied to OD-004) | Project owner + Privacy & security reviewer | **Open** (scope narrowed) |
| OD-010 | Numeric NFR targets marked "proposed" | Performance, battery, VPN throughput, live-rate accuracy, false-positive budget. | Approve, adjust, or replace each value. Also choose the reference device. | Before the version that verifies each target | Project owner | **Open** |
| OD-011 | Support channel, vulnerability-report channel, and privacy-policy hosting | Play requires a privacy policy URL and contact. Hosting must not add tracking. Note: teckflame.com (owned by the project owner) can host the privacy policy. This does not decide the hosting or channels. | teckflame.com; GitHub Pages or repository file; dedicated email; other. | V0.95 | Project owner | **Open** |
| OD-012 | NetMeter's own license and repository visibility | Affects contribution, the licenses screen, and CI minutes. | Open source (which license); proprietary; private repository. | Before first public build | Project owner | **Open** |
| OD-013 | Final app name and trademark clearance | "NetMeter" may conflict with existing apps (RISK-017). | Keep after clearance; rename. | Before Play internal testing | Project owner | **Open** |
| OD-014 | Default history retention period | FR-TRAFFIC-007 needs a default. | For example 30, 90, or 365 days. | V0.4 | Project owner | **Open** |
| OD-015 | Optional app lock (biometric or device credential) | Mitigates TM-013 (inspection by someone with physical access). | Add in V0.9; defer; never. | V0.9 | Project owner | **Open** |
| OD-016 | Upload-key custody and CI signing | SEC-CTRL-009. | Local only with offline backup; CI with encrypted secrets. | V0.3 (first Play upload) | Project owner | **Open** |
| OD-017 | Monetisation model | Ads are excluded. Paid features would need Google Play Billing, which is a Google library and needs a policy review against the dependency denylist. | Free; paid app; in-app purchase; donations. | Before V0.95 | Project owner | **Open** |
| OD-018 | Physical test devices | Testing strategy calls for a Pixel and a non-Pixel OEM device. The non-Pixel OEM device is available: the project owner's Samsung Galaxy S22 Ultra (API 36), recorded 2026-10-04. A Pixel device is still undecided. | Owned devices; cloud device lab (data stays within test accounts). | V0.2 | QA owner | **Open** |

## Decided

Architectural decisions are also recorded as ADRs in [08-decisions](../08-decisions/README.md).

| ID | Decision | Outcome | Date | Recorded in |
|---|---|---|---|---|
| OD-001 | Permanent application ID and root package namespace | **Closed.** Application ID and Kotlin root package / Gradle namespace: `com.teckflame.netmeter`. Module namespaces follow `com.teckflame.netmeter.<area>`. Based on the owned domain teckflame.com. | 2026-10-04 | [ADR-0011](../08-decisions/0011-application-id-and-package-namespace.md) |
| OD-008 (part) | Confirmed Threat reachability | Confirmed Threat is intentionally unreachable until a real, admissible evidence source exists (see OD-004). The admissible-source list is empty. The rest of OD-008 stays open. | 2026-10-04 | FR-DETECT-008, [Finding model](../03-architecture/component-architecture.md#finding-model), [Design Principles](../05-design/design-principles.md#confirmed-threat-is-not-currently-possible) |
| OD-009 | Handling library-added manifest entries | **Closed.** Documented CI allowlists. No permissions except an explicit, documented CI allowlist. INTERNET and all dangerous, special-access, and other sensitive permissions are forbidden. Only the launcher activity and allowlisted, permission-protected library components are exported. Initial entries: `com.teckflame.netmeter.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature, AndroidX Core) and `ProfileInstallReceiver` (protected by `android.permission.DUMP`, AndroidX ProfileInstaller), both verified against the real merged manifest during V0.1. The V0.1 privacy criterion is unchanged. | 2026-10-04 | [Security Architecture](../04-security-privacy/security-architecture.md#v01-manifest-allowlists), [ADR-0006](../08-decisions/0006-no-internet-permission-in-v0.1.md) |
