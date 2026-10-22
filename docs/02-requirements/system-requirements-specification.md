# System Requirements Specification (SRS)

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

## 1. Purpose

This SRS defines how NetLucid requirements are written, identified, prioritised, verified, and traced. The requirements themselves live in two documents so that each is stated once:

- [Functional Requirements](functional-requirements.md): what NetLucid does.
- [Non-Functional Requirements](non-functional-requirements.md): the qualities and constraints it must meet.

User-facing intent is captured in [User Stories](user-stories.md) and [Use Cases](use-cases.md). Links between all artifacts are kept in the [Traceability Matrix](traceability-matrix.md).

## 2. System context

NetLucid is a single Android application running on the user's device. It has no server component. It reads information from Android platform services and stores derived data locally from V0.4.

```mermaid
flowchart LR
    User((User)) -- interacts --> App[NetLucid app]
    App -- reads --> Platform["Android platform services<br/>ConnectivityManager, TrafficStats,<br/>NetworkStatsManager, PackageManager, ..."]
    App -- stores locally from V0.4 --> Store[(On-device storage)]
    App -. "user-initiated export only (V0.4+)" .-> Share[Android share sheet]
    App -. "optional, opt-in (after V1.0, not committed)" .-> VPN[Local VpnService TUN]
```

No arrow leads to an internet service. The constraints that shape what NetLucid can observe are in [Android Platform Constraints](../03-architecture/android-platform-constraints.md).

## 3. Requirement identifiers

| Prefix | Meaning |
|---|---|
| `FR-<AREA>-nnn` | Functional requirement. Areas: `DASH`, `APP`, `NET`, `TRAFFIC`, `APPSEC`, `PRIVACY`, `NETSEC`, `DETECT`, `ALERT`, `VPN`, `BASELINE`. |
| `NFR-<QUALITY>-nnn` | Non-functional requirement. Qualities: `PRIVACY`, `SECURITY`, `PERM`, `PERF`, `BATTERY`, `COMPAT`, `A11Y`, `MAINT`, `BUILD`, `L10N`, `TRUST`, `COMPLY`. |
| `US-nnn` | User story. |
| `UC-nn` | Use case. |
| `CMP-<NAME>` | Architecture component (module). Defined in [Component Architecture](../03-architecture/component-architecture.md). |
| `UI-SCR-nnn` | Screen design. Defined in the [UI/UX Specification](../05-design/ui-ux-specification.md). |
| `SEC-CTRL-nnn` / `PRIV-CTRL-nnn` | Security / privacy control. Defined in [Security Architecture](../04-security-privacy/security-architecture.md) and [Privacy Architecture](../04-security-privacy/privacy-architecture.md). |
| `TM-nnn` | Threat. Defined in the [Threat Model](../04-security-privacy/threat-model.md). |
| `TC-V<ver>-nnn` | Test case, for example `TC-V01-005`. Defined in versioned test plans. |
| `RISK-nnn` | Project risk. Defined in the [Risk Register](../07-release/risk-register.md). |
| `OD-nnn` | Open decision. Defined in the [Open Decisions log](../07-release/open-decisions.md). |
| `ADR-nnnn` | Architecture decision record. Defined in [08-decisions](../08-decisions/README.md). |

IDs are never reused. A withdrawn requirement keeps its ID and is marked **Withdrawn** with a reason.

## 4. Requirement attributes

Every requirement records:

| Attribute | Values |
|---|---|
| ID | As above. |
| Statement | One testable "shall" statement. |
| Rationale | Why the requirement exists. |
| Version | Target roadmap version (V0.1 … V1.0). |
| Priority | MoSCoW for the V1.0 release: **M**ust, **S**hould, **C**ould, **W**on't. |
| Verification | **T** Test (automated or manual), **I** Inspection (review of code, manifest, docs), **A** Analysis (measurement, profiling, calculation), **D** Demonstration (observed behaviour on device). |

## 5. Traceability chain

```
Requirement → Architecture/Design (CMP, UI-SCR, SEC-CTRL, PRIV-CTRL) → Implementation (module/class) → Test (TC) → Release (version tag)
```

Implementation and test columns stay `TBD` until code exists. A version cannot meet its [Definition of Done](../07-release/definition-of-done.md) while any of its Must requirements has a `TBD` test.

## 6. Change control

- Requirements change through a pull request that updates the requirement, the traceability matrix, and, if a decision is involved, an ADR.
- Adding a permission, SDK, or off-device data flow requires the approvals in the [Permissions Strategy](../04-security-privacy/permissions-strategy.md) and the [Privacy Architecture](../04-security-privacy/privacy-architecture.md#external-transmission-gate).
- Moving a requirement between versions updates the [Roadmap](../07-release/roadmap.md).

## 7. Assumptions and dependencies

- Target devices run Android 10 (API 29) or later with Google Play available for distribution. NetLucid itself does not depend on Google Play services.
- OEM builds may change or restrict platform APIs. Requirements that depend on such APIs state degraded behaviour.
- Assumptions made while writing these documents are listed in the [documentation index](../README.md#assumptions).
