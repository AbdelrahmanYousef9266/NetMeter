# NetLucid Documentation

> **Status:** Living · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

This is the index of NetLucid's SDLC documentation. The project is in the documentation phase. No Android code exists yet.

**Status values.** *Draft*: initial version, open to change. *Baseline*: approved, changed only through review. *Living*: a register or log that changes continuously.

**Owners** are roles defined in [Stakeholders](01-project-overview/stakeholders.md#project-roles).

## 01 · Project overview

| Document | Status | Owner |
|---|---|---|
| [Project Vision](01-project-overview/project-vision.md) | Draft | Abdelrahman (sole developer) |
| [Scope](01-project-overview/scope.md) | Draft | Abdelrahman (sole developer) |
| [Goals and Non-Goals](01-project-overview/goals-and-non-goals.md) | Draft | Abdelrahman (sole developer) |
| [Stakeholders and Target Users](01-project-overview/stakeholders.md) | Draft | Abdelrahman (sole developer) |
| [Glossary](01-project-overview/glossary.md) | Living | Abdelrahman (sole developer) |

## 02 · Requirements

| Document | Status | Owner |
|---|---|---|
| [System Requirements Specification](02-requirements/system-requirements-specification.md) | Draft | Abdelrahman (sole developer) |
| [Functional Requirements](02-requirements/functional-requirements.md) | Draft | Abdelrahman (sole developer) |
| [Non-Functional Requirements](02-requirements/non-functional-requirements.md) | Draft | Abdelrahman (sole developer) |
| [User Stories](02-requirements/user-stories.md) | Draft | Abdelrahman (sole developer) |
| [Use Cases](02-requirements/use-cases.md) | Draft | Abdelrahman (sole developer) |
| [Requirements Traceability Matrix](02-requirements/traceability-matrix.md) | Living | Abdelrahman (sole developer) |

## 03 · Architecture

| Document | Status | Owner |
|---|---|---|
| [System Architecture](03-architecture/system-architecture.md) | Draft | Abdelrahman (sole developer) |
| [Component Architecture](03-architecture/component-architecture.md) | Draft | Abdelrahman (sole developer) |
| [Android Platform Constraints](03-architecture/android-platform-constraints.md) | Draft | Abdelrahman (sole developer) |

## 04 · Security and privacy

| Document | Status | Owner |
|---|---|---|
| [Privacy Architecture](04-security-privacy/privacy-architecture.md) | Draft | Abdelrahman (sole developer) |
| [Security Architecture](04-security-privacy/security-architecture.md) | Draft | Abdelrahman (sole developer) |
| [Initial Threat Model](04-security-privacy/threat-model.md) | Draft | Abdelrahman (sole developer) |
| [Permissions Strategy](04-security-privacy/permissions-strategy.md) | Living | Abdelrahman (sole developer) |
| [Third-Party Dependency Policy and Register](04-security-privacy/third-party-dependencies.md) | Living | Abdelrahman (sole developer) |

## 05 · Design

| Document | Status | Owner |
|---|---|---|
| [Initial UI/UX Specification](05-design/ui-ux-specification.md) | Draft | Abdelrahman (sole developer) |
| [Design Principles](05-design/design-principles.md) | Draft | Abdelrahman (sole developer) |

## 06 · Testing

| Document | Status | Owner |
|---|---|---|
| [Testing Strategy](06-testing/testing-strategy.md) | Draft | Abdelrahman (sole developer) |
| [V0.2 Test Plan](06-testing/v0.2-test-plan.md) | In execution | Abdelrahman (sole developer) |
| [V0.1 Test Plan](06-testing/v0.1-test-plan.md) | Draft | Abdelrahman (sole developer) |

## 07 · Release and management

| Document | Status | Owner |
|---|---|---|
| [Development Roadmap](07-release/roadmap.md) | Baseline | Abdelrahman (sole developer) |
| [Definition of Done](07-release/definition-of-done.md) | Baseline | Abdelrahman (sole developer) |
| [Risk Register](07-release/risk-register.md) | Living | Abdelrahman (sole developer) |
| [Initial Release Strategy](07-release/release-strategy.md) | Draft | Abdelrahman (sole developer) |
| [Open Decisions Log](07-release/open-decisions.md) | Living | Abdelrahman (sole developer) |
| [V0.1 Implementation Plan](07-release/v0.1-implementation-plan.md) | Baseline | Abdelrahman (sole developer) |
| [V0.1 Release Readiness](07-release/v0.1-release-readiness.md) | Living | Abdelrahman (sole developer) |
| [V0.2 Release Readiness](07-release/v0.2-release-readiness.md) | Living | Abdelrahman (sole developer) |
| [V0.2 Plan](07-release/v0.2-plan.md) | Approved | Abdelrahman (sole developer) |
| [V0.3 Release Readiness](07-release/v0.3-release-readiness.md) | Living | Abdelrahman (sole developer) |
| [V0.3 Plan](07-release/v0.3-plan.md) | Approved | Abdelrahman (sole developer) |
| [V0.3 Test Plan](06-testing/v0.3-test-plan.md) | Executed 2026-10-07 | Abdelrahman (sole developer) |
| [V0.4 Plan](07-release/v0.4-plan.md) | Approved | Abdelrahman (sole developer) |
| [V0.4 Test Plan](06-testing/v0.4-test-plan.md) | Draft | Abdelrahman (sole developer) |

## 08 · Decisions

| Document | Status | Owner |
|---|---|---|
| [ADR index](08-decisions/README.md) | Living | Abdelrahman (sole developer) |
| [ADR template](08-decisions/adr-template.md) | Baseline | Abdelrahman (sole developer) |
| [ADR-0001 Kotlin, Jetpack Compose, and Material 3](08-decisions/0001-kotlin-compose-material3.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0002 Module and architecture strategy](08-decisions/0002-module-and-architecture-strategy.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0003 Hilt for dependency injection](08-decisions/0003-hilt-dependency-injection.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0004 minSdk 29, targetSdk 36, compileSdk 37](08-decisions/0004-minsdk-29-targetsdk-36.md) | Accepted (amended) | Abdelrahman (sole developer) |
| [ADR-0005 No third-party analytics or telemetry](08-decisions/0005-no-third-party-analytics-or-telemetry.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0006 No INTERNET permission in V0.1](08-decisions/0006-no-internet-permission-in-v0.1.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0007 Android backup disabled](08-decisions/0007-android-backup-disabled.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0008 Room deferred until persistence is needed](08-decisions/0008-room-deferred-until-persistence.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0009 Local-first privacy architecture](08-decisions/0009-local-first-privacy-architecture.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0010 English only through V1.0](08-decisions/0010-english-only-through-v1.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0011 Application ID and package namespace](08-decisions/0011-application-id-and-package-namespace.md) | Accepted | Abdelrahman (sole developer) |
| [ADR-0012 V0.2 network permissions (no location)](08-decisions/0012-v0.2-network-permissions.md) | Accepted | Abdelrahman (sole developer) |

## How the documents connect

```
Vision → Scope → Requirements (FR/NFR) → Architecture (CMP) / Design (UI-SCR) / Controls (SEC-CTRL, PRIV-CTRL)
       → Implementation → Tests (TC) → Release (tag)
```

The [Traceability Matrix](02-requirements/traceability-matrix.md) holds these links. Each fact is stated in one document and linked from others.

## Assumptions

Assumptions made while writing the initial documents. Each one should be confirmed or corrected.

| ID | Assumption | Where it matters |
|---|---|---|
| AS-01 | NetLucid targets phones and tablets only. Wear OS, TV, Auto, and ChromeOS-specific layouts are out of scope. | Scope, UI/UX |
| AS-02 | **Confirmed 2026-10-04:** NetLucid has one developer, Abdelrahman (sole developer), who holds every role. No process step requires a second person. | Stakeholders, DoD, release strategy |
| AS-03 | Distribution is through Google Play only. No other app stores before V1.0. | Release strategy |
| AS-04 | NetLucid is free for V1.0 unless OD-017 decides otherwise. | Dependencies, scope |
| AS-05 | Numeric NFR targets marked "proposed" are starting points pending OD-010. | NFRs |
| AS-06 | Play policy facts (target API dates, closed-testing rule for personal accounts, restricted permissions) reflect policy as understood on 2026-10-04 and must be re-checked before each Play submission. | Risks, release strategy |
| AS-07 | Platform behaviours marked "Verify" in the Platform Constraints are believed correct but unconfirmed on devices. | Privacy Monitor, network features |
| AS-08 | Dashboard area target versions follow the roadmap, with the Privacy Monitor card targeting V0.5. | UI-SCR-001 |
| AS-09 | Settings and About & Privacy live in a new `:feature:settings` module rather than in `:app`. | ADR-0002 |
| AS-10 | *(Resolved 2026-10-04)* Instrumented tests run in CI: API 36 on every pull request, API 29 and 33 on pushes to `main`. | Testing strategy |
