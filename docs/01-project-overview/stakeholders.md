# Stakeholders and Target Users

> **Status:** Draft · **Owner:** Project owner · **Last updated:** 2026-10-04

## Project roles

These are roles, not people. In a small team one person may hold several. Document owners in the [documentation index](../README.md) refer to these roles.

| Role | Responsibility |
|---|---|
| Project owner | Product scope, priorities, approval of requirements, roadmap, open decisions, and releases. |
| Tech lead | Architecture, module boundaries, ADRs, code review standards. |
| Privacy & security reviewer | Privacy impact reviews, threat model, permission and dependency approvals. Signs off any change that adds a permission, an SDK, or a data flow. |
| QA owner | Test strategy, test plans, device matrix, release verification. |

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

All personas use NetMeter only on their own device. NetMeter is not designed or marketed for monitoring another person.
