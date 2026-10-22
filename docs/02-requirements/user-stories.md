# User Stories

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

Personas (P1–P4) are defined in [Stakeholders](../01-project-overview/stakeholders.md#target-users-personas). Acceptance criteria are the linked requirements; each story is done when they pass.

| ID | Persona | Story | Requirements | Ver. |
|---|---|---|---|---|
| US-001 | P1 | As a privacy-conscious user, I want to see which NetLucid features exist and which are planned, so that I am never misled about what the app checks. | FR-DASH-001, FR-DASH-002, NFR-TRUST-003 | V0.1 |
| US-002 | P1 | As a privacy-conscious user, I want to read exactly what data NetLucid handles and where it goes, so that I can decide whether to trust it. | FR-DASH-004, FR-APP-003, NFR-PRIVACY-009 | V0.1 |
| US-003 | P2 | As a technical user, I want to see licenses for bundled open-source components, so that I know what the app is built from. | FR-APP-003 | V0.1 |
| US-004 | P1 | As a user who relies on TalkBack or large fonts, I want every screen to be readable, so that I can use the app. | NFR-A11Y-001..005 | V0.1 |
| US-005 | P2 | As a technical user, I want to see my connection type, IP addresses, DNS servers, and Wi-Fi signal, so that I can diagnose connectivity problems. | FR-NET-001..004, FR-NET-006 | V0.2 |
| US-006 | P1 | As a user, I want to understand why NetLucid asks for a permission before Android asks me, and to keep using the app if I say no. | FR-APP-006, FR-NET-005, NFR-PERM-003 | V0.2 |
| US-007 | P1 | As a user, I want to see how fast data is moving right now, so that I can tell if something is using my connection. | FR-TRAFFIC-001, FR-TRAFFIC-002 | V0.3 |
| US-008 | P1 | As a user on a limited data plan, I want to see which apps used the most data today, including in the background. | FR-TRAFFIC-003..005 | V0.3 |
| US-009 | P2 | As a technical user, I want daily, weekly, and monthly usage history per app, and to export it. | FR-TRAFFIC-006, FR-TRAFFIC-008 | V0.4 |
| US-010 | P1 | As a user, I want to control how long history is kept and delete everything, so that my data stays under my control. | FR-TRAFFIC-007, FR-APP-005, NFR-PRIVACY-008 | V0.4 |
| US-011 | P3 | As a concerned user, I want to see which apps hold accessibility, device-admin, notification, or overlay access, so that I can spot an app I did not authorise. | FR-APPSEC-002, FR-PRIVACY-001 | V0.5 |
| US-012 | P3 | As a concerned user, I want each finding to explain why it was raised and what it does not prove, so that I can act without panicking. | FR-DETECT-001, FR-PRIVACY-002, FR-PRIVACY-007, FR-PRIVACY-008 | V0.5 |
| US-013 | P1 | As a user, I want a quick way to open an app's system settings from a finding, so that I can revoke access. | FR-APPSEC-005 | V0.5 |
| US-014 | P4 | As a home network owner, I want to know whether my Wi-Fi security is weak. | FR-NETSEC-001, FR-NETSEC-002 | V0.6 |
| US-015 | P4 | As a home network owner, I want to discover devices on my own network when I choose to. | FR-NETSEC-003 | V0.95 (deferred from V0.6, OD-056; OD-086) |
| US-016 | P3 | As a concerned user, I want one place listing everything NetLucid found, ordered by severity, that I can mark as reviewed. | FR-ALERT-001..003 | V0.7 |
| US-017 | P3 | As a concerned user, I want NetLucid to point out when an app with sensitive capabilities also behaves unusually, with honest wording about what that means. | FR-PRIVACY-004, FR-PRIVACY-006, FR-BASELINE-001..003 | V0.7–V0.9 |
| US-018 | P2 | As a technical user, I want to optionally see which domains each app connects to, and to turn this off at any time. | FR-VPN-001..005, FR-PRIVACY-005 | After V1.0 (not committed) |
| US-019 | P1 | As a user, I want to be notified only about important findings, and not at night. | FR-ALERT-004, FR-ALERT-005 | After V1.0 (not committed) (OD-089, 2026-10-14) |
