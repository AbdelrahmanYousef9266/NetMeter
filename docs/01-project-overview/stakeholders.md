# Stakeholders and Target Users

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

## Project roles

NetLucid has one developer: Abdelrahman (sole developer). There are no other contributors, reviewers, or approvers, so Abdelrahman holds every responsibility below. Document owners in the [documentation index](../README.md) and owners in the risk register and open-decisions log name Abdelrahman.

No process step requires a second person. Where a document asks for a "review" (privacy review, security review, review of a change), it means a self-review by Abdelrahman, recorded in the pull request description or the relevant document, with CI as the independent automated check.

| Area | Held by | Responsibility |
|---|---|---|
| Product | Abdelrahman (sole developer) | Product scope, priorities, approval of requirements, roadmap, open decisions, and releases. |
| Architecture | Abdelrahman (sole developer) | Architecture, module boundaries, ADRs, self-review standards. |
| Privacy and security | Abdelrahman (sole developer) | Privacy impact reviews, threat model, permission and dependency approvals. Records a review for any change that adds a permission, an SDK, or a data flow. |
| Quality | Abdelrahman (sole developer) | Test strategy, test plans, device matrix, release verification. |

## External stakeholders

| Stakeholder | Interest |
|---|---|
| End users | Accurate information, privacy, low battery cost, no alarmism. |
| Google Play | Policy compliance: restricted permissions, VpnService, Data Safety, deceptive-behaviour policies. |
| Security researchers | A way to report vulnerabilities. The channel is part of OD-011. |
| Future contributors | Clear docs, ADRs, and a traceable requirements set. |

## Target users (personas)

| Persona | Description | Primary needs | Cautions |
|---|---|---|---|
| P1 Privacy-conscious user | Non-technical. Wants to know which apps use data and which can access the microphone or camera. | Plain language. A clear explanation of what a permission does and does not mean. | Most at risk of being frightened by alarmist output. |
| P2 Technical enthusiast | Comfortable with IP, DNS, and Wi-Fi concepts. | Detailed network information, per-app history, export. | Expects precision and honest limitations. |
| P3 Concerned user | Suspects their phone is being monitored, for example by stalkerware installed by someone with physical access. | Evidence-based review of apps with accessibility, device-admin, notification, or overlay access. | Findings must be careful and actionable. False reassurance and false accusation are both harmful. |
| P4 Home network owner | Wants to know whether their Wi-Fi is secure and what devices are on it. | Wi-Fi security assessment, user-initiated LAN discovery. | Scanning must be limited to networks the user controls. |

All personas use NetLucid only on their own device. NetLucid is not designed or marketed for monitoring another person.
