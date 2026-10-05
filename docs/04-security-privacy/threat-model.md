# Initial Threat Model

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04

This is the initial threat model. It is revisited at V0.4 (first stored data), V0.5 (app inventory), V0.6 (first network access), and V0.8 (VpnService). Controls are defined in [Security Architecture](security-architecture.md) and [Privacy Architecture](privacy-architecture.md).

## Assets

| Asset | Class | Present from |
|---|---|---|
| A1 Usage history, findings, baselines, app inventory | DC-3 | V0.4–V0.9 |
| A2 DNS/destination metadata, SSID/BSSID, LAN device data | DC-4 | V0.2 (display), V0.8 (stored) |
| A3 Integrity of NetMeter's code and release | — | V0.1 |
| A4 User trust: correctness and honesty of findings | — | V0.5 |
| A5 The user's network and other users on it | — | V0.6 |

## Threat actors

| Actor | Capability |
|---|---|
| Malicious app on the same device | Normal app permissions. Can send intents to exported components. Can try to read shared storage. |
| Attacker on the local network | Can observe or tamper with unencrypted local traffic and run hostile services. |
| Person with physical access to the unlocked device | Can open NetMeter, change settings, and read what it shows. |
| Supply-chain attacker | Can compromise a dependency, Gradle plugin, or CI action. |
| Repackager | Can publish a modified NetMeter outside Google Play. |
| NetMeter developers (unintentional) | Can introduce data egress, a permission, or misleading wording by mistake. |

## Threats

| ID | Threat (STRIDE) | Asset | Version | Mitigations | Residual risk |
|---|---|---|---|---|---|
| TM-001 | **Information disclosure:** app data uploaded through Android cloud backup or device transfer. | A1, A2 | V0.1 | PRIV-CTRL-003 | Low |
| TM-002 | **Elevation / tampering:** another app invokes an exported component or receives a leaked file URI. | A1, A3 | V0.1 | SEC-CTRL-002, -008, -012 | Low |
| TM-003 | **Information disclosure:** sensitive data in logs or a debuggable release. | A1, A2 | V0.1 | SEC-CTRL-004, NFR-SECURITY-009 | Low |
| TM-004 | **Information disclosure:** local database read from a rooted, compromised, or forensically imaged device. | A1, A2 | V0.4 | File-based encryption (platform). SEC-CTRL-010/011 (OD-002). Retention limits. | Medium until OD-002 is decided |
| TM-005 | **Information disclosure:** a dependency silently adds INTERNET or another permission and transmits data. | A1, A2 | V0.1 | SEC-CTRL-001, SEC-CTRL-005 | Low |
| TM-006 | **Tampering / disclosure:** cleartext traffic intercepted on the local network (from V0.6). | A2, A5 | V0.6 | SEC-CTRL-003. LAN results treated as untrusted input. | Low |
| TM-007 | **Tampering:** compromised dependency, Gradle plugin, or GitHub Action. | A3 | V0.1 | SEC-CTRL-005, -006. Review of every dependency change. | Medium (inherent to the ecosystem) |
| TM-008 | **Elevation:** code injection through dynamic loading or WebView. | A3 | V0.1 | SEC-CTRL-007 | Low |
| TM-009 | **Spoofing:** release key loss or theft enables malicious updates. | A3 | V0.95 | SEC-CTRL-009, Play App Signing | Low |
| TM-010 | **Tampering / DoS:** malformed packets crash or exploit the VPN packet parser. | A2, A3 | V0.8 | SEC-CTRL-013, fuzz tests | Medium |
| TM-011 | **Repudiation / abuse:** NetMeter's LAN scan is used against a network the user does not own, or triggers an intrusion detection system. | A5 | V0.6 | SEC-CTRL-014 | Low |
| TM-012 | **Trust harm:** a false positive frightens a user or leads them to remove a legitimate app. A false negative falsely reassures. | A4 | V0.5 | Finding model invariants. Evidence levels. Language rules. False-positive budget (NFR-TRUST-002). "What this does not prove" text. | Medium |
| TM-013 | **Abuse:** a person with physical access uses NetMeter to inspect the owner's app usage and destinations. | A1, A2 | V0.4 | No hidden mode. No remote export. Visible VPN notification. Retention limits. App lock considered for V0.9 (OD-015). | Medium |
| TM-014 | **Spoofing:** a repackaged NetMeter with tracking is distributed outside Play. | A3, A4 | V1.0 | Play distribution. Signing-certificate fingerprint published in the README. | Medium (cannot be fully prevented) |
| TM-015 | **Information disclosure:** a developer mistake adds data egress or misleading privacy wording. | A1, A2, A4 | V0.1 | PRIV-CTRL-006, -008. CI gates. Security review triggers. DoD privacy review. | Low |

## Out of scope

- A fully compromised (rooted) device or a malicious OEM firmware. NetMeter cannot protect itself or the user against these, and must not claim to.
- Nation-state attackers.
