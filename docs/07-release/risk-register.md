# Risk Register

> **Status:** Living · **Owner:** Project owner · **Last updated:** 2026-10-04

Likelihood (L) and Impact (I) are rated 1 (low) to 3 (high). Score = L × I. Review at every version exit.

| ID | Risk | Category | L | I | Score | Mitigation | Owner | Version | Status |
|---|---|---|---|---|---|---|---|---|---|
| RISK-001 | Google Play rejects the `QUERY_ALL_PACKAGES` declaration. | Play policy | 2 | 3 | 6 | Prepare the declaration around the device-security use case. Fall back to a `<queries>`-based partial inventory and state the reduced coverage in the UI. | Project owner | V0.5 | Open |
| RISK-002 | Usage Access draws Play scrutiny, or most users decline it. | Play policy / adoption | 2 | 2 | 4 | Clear onboarding (UC-04). Device-wide features work without it. Re-check current Play policy at V0.3. | Project owner | V0.3 | Open |
| RISK-003 | Google Play rejects the VpnService declaration for a monitoring use. | Play policy | 2 | 2 | 4 | Feature flag (FR-VPN-006). V1.0 does not depend on it (OD-003). Frame as a device-security / network tool. Prominent disclosure. | Project owner | V0.8 | Open |
| RISK-004 | VpnService is technically unfit: throughput, battery, IPv6, QUIC, DNS-over-HTTPS blind spots, one-VPN conflict, FGS type rules on API 34+. | Technical | 3 | 2 | 6 | Spike before V0.8 planning. Benchmarks against NFR-PERF-005 and NFR-BATTERY-004. Feature flag. | Tech lead | V0.8 | Open |
| RISK-005 | Android further reduces network or app visibility (local network permission, attribution limits). | Platform | 3 | 2 | 6 | Track Android betas each year. Isolate each API in one data source. Unavailable states (NFR-COMPAT-004). | Tech lead | All | Open |
| RISK-006 | Monitoring drains the battery. | Technical | 2 | 3 | 6 | No background work through V0.3. WorkManager constraints. Battery budgets (NFR-BATTERY). | Tech lead | V0.3+ | Open |
| RISK-007 | False positives damage user trust or cause users to remove legitimate apps. | Product / trust | 3 | 3 | 9 | Finding model ceilings and invariants. Evidence levels. Language rules. False-positive budget (NFR-TRUST-002). Learning period for baselines. | Tech lead | V0.5+ | Open |
| RISK-008 | Google Play requires targetSdk 37 before V1.0 ships. | Play policy | 3 | 2 | 6 | Budget a targetSdk upgrade in V0.95. Track OD-007. | Tech lead | V0.95 | Open |
| RISK-009 | A personal developer account requires a closed test (currently 12 testers for 14 continuous days for new personal accounts) before production access. | Release | 2 | 2 | 4 | Decide OD-006 early. Recruit testers before V0.95. Start closed testing as early as feasible. | Project owner | V0.95 | Open |
| RISK-010 | Data Safety, privacy policy, or in-app privacy statements become inaccurate as features are added. | Compliance | 2 | 3 | 6 | PRIV-CTRL-008 every release. Data inventory kept in the Privacy Architecture. | Privacy & security reviewer | All | Open |
| RISK-011 | NetMeter is perceived by Google Play or users as a monitoring/stalkerware tool, or violates deceptive-behaviour policy with overstated threats. | Play policy / ethics | 2 | 3 | 6 | Self-device only. No hidden mode. Persistent notification for any background monitoring. Evidence-based language. Store listing reviewed against language rules. | Project owner | V0.5+ | Open |
| RISK-012 | Platform behaviours marked "Verify" in the Platform Constraints are wrong on some API levels or OEM builds. | Technical | 2 | 2 | 4 | Verification spikes before V0.2, V0.5, V0.6, and V0.8 planning. Requirements degrade to "unavailable". | Tech lead | V0.2+ | Open |
| RISK-013 | OEM builds change connectivity, Wi-Fi, or usage-stats behaviour. | Technical | 3 | 1 | 3 | Physical non-Pixel device in the matrix (OD-018). Defensive data sources. | QA owner | V0.2+ | Open |
| RISK-014 | AndroidX libraries add a self-permission or exported receiver, or add different entries after an upgrade than the documented allowlists expect. | Technical / compliance | 3 | 1 | 3 | OD-009 decided: documented CI allowlists. Verify entries against the real merged manifest (TC-V01-033) and after every AndroidX upgrade. CI fails on anything unlisted. | Tech lead | V0.1 | Mitigated |
| RISK-015 | Scope grows faster than a small team can deliver and test. | Project | 2 | 2 | 4 | Roadmap gates. VPN and other "Could" items can be cut. Exit criteria enforced. | Project owner | All | Open |
| RISK-016 | The app name is decided late, delaying Play internal testing, or the domain behind the application ID lapses. | Project | 1 | 2 | 2 | Application ID decided (ADR-0011, OD-001 closed). Decide OD-013 before Play internal testing. Keep teckflame.com on automatic renewal. | Project owner | V0.3 | Open |
| RISK-017 | The name "NetMeter" conflicts with an existing app or trademark. | Legal / branding | 2 | 2 | 4 | Trademark and Play search before publishing (OD-013). | Project owner | Before V0.5 | Open |
| RISK-018 | The database encryption decision is made late, forcing a migration of stored data. | Technical | 2 | 2 | 4 | Decide OD-002 before V0.4 starts. | Tech lead | V0.4 | Open |
