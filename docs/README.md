# NetMeter Documentation

> **Status:** Living · **Owner:** Project owner · **Last updated:** 2026-10-04

This is the index of NetMeter's SDLC documentation. The project is in the documentation phase. No Android code exists yet.

**Status values.** *Draft*: initial version, open to change. *Baseline*: approved, changed only through review. *Living*: a register or log that changes continuously.

**Owners** are roles defined in [Stakeholders](01-project-overview/stakeholders.md#project-roles).

## 01 · Project overview

| Document | Status | Owner |
|---|---|---|
| [Project Vision](01-project-overview/project-vision.md) | Draft | Project owner |
| [Scope](01-project-overview/scope.md) | Draft | Project owner |
| [Goals and Non-Goals](01-project-overview/goals-and-non-goals.md) | Draft | Project owner |
| [Stakeholders and Target Users](01-project-overview/stakeholders.md) | Draft | Project owner |
| [Glossary](01-project-overview/glossary.md) | Living | Tech lead |

## 02 · Requirements

| Document | Status | Owner |
|---|---|---|
| [System Requirements Specification](02-requirements/system-requirements-specification.md) | Draft | Project owner |
| [Functional Requirements](02-requirements/functional-requirements.md) | Draft | Project owner |
| [Non-Functional Requirements](02-requirements/non-functional-requirements.md) | Draft | Project owner |
| [User Stories](02-requirements/user-stories.md) | Draft | Project owner |
| [Use Cases](02-requirements/use-cases.md) | Draft | Project owner |
| [Requirements Traceability Matrix](02-requirements/traceability-matrix.md) | Living | QA owner |

## 03 · Architecture

| Document | Status | Owner |
|---|---|---|
| [System Architecture](03-architecture/system-architecture.md) | Draft | Tech lead |
| [Component Architecture](03-architecture/component-architecture.md) | Draft | Tech lead |
| [Android Platform Constraints](03-architecture/android-platform-constraints.md) | Draft | Tech lead |

## 04 · Security and privacy

| Document | Status | Owner |
|---|---|---|
| [Privacy Architecture](04-security-privacy/privacy-architecture.md) | Draft | Privacy & security reviewer |
| [Security Architecture](04-security-privacy/security-architecture.md) | Draft | Privacy & security reviewer |
| [Initial Threat Model](04-security-privacy/threat-model.md) | Draft | Privacy & security reviewer |
| [Permissions Strategy](04-security-privacy/permissions-strategy.md) | Living | Privacy & security reviewer |
| [Third-Party Dependency Policy and Register](04-security-privacy/third-party-dependencies.md) | Living | Privacy & security reviewer |

## 05 · Design

| Document | Status | Owner |
|---|---|---|
| [Initial UI/UX Specification](05-design/ui-ux-specification.md) | Draft | Project owner |
| [Design Principles](05-design/design-principles.md) | Draft | Project owner |

## 06 · Testing

| Document | Status | Owner |
|---|---|---|
| [Testing Strategy](06-testing/testing-strategy.md) | Draft | QA owner |
| [V0.1 Test Plan](06-testing/v0.1-test-plan.md) | Draft | QA owner |

## 07 · Release and management

| Document | Status | Owner |
|---|---|---|
| [Development Roadmap](07-release/roadmap.md) | Baseline | Project owner |
| [Definition of Done](07-release/definition-of-done.md) | Baseline | Tech lead |
| [Risk Register](07-release/risk-register.md) | Living | Project owner |
| [Initial Release Strategy](07-release/release-strategy.md) | Draft | Project owner |
| [Open Decisions Log](07-release/open-decisions.md) | Living | Project owner |
| [V0.1 Implementation Plan](07-release/v0.1-implementation-plan.md) | Baseline | Tech lead |

## 08 · Decisions

| Document | Status | Owner |
|---|---|---|
| [ADR index](08-decisions/README.md) | Living | Tech lead |
| [ADR template](08-decisions/adr-template.md) | Baseline | Tech lead |
| [ADR-0001 Kotlin, Jetpack Compose, and Material 3](08-decisions/0001-kotlin-compose-material3.md) | Accepted | Tech lead |
| [ADR-0002 Module and architecture strategy](08-decisions/0002-module-and-architecture-strategy.md) | Accepted | Tech lead |
| [ADR-0003 Hilt for dependency injection](08-decisions/0003-hilt-dependency-injection.md) | Accepted | Tech lead |
| [ADR-0004 minSdk 29, targetSdk 36, compileSdk 37](08-decisions/0004-minsdk-29-targetsdk-36.md) | Accepted (amended) | Tech lead |
| [ADR-0005 No third-party analytics or telemetry](08-decisions/0005-no-third-party-analytics-or-telemetry.md) | Accepted | Privacy & security reviewer |
| [ADR-0006 No INTERNET permission in V0.1](08-decisions/0006-no-internet-permission-in-v0.1.md) | Accepted | Privacy & security reviewer |
| [ADR-0007 Android backup disabled](08-decisions/0007-android-backup-disabled.md) | Accepted | Privacy & security reviewer |
| [ADR-0008 Room deferred until persistence is needed](08-decisions/0008-room-deferred-until-persistence.md) | Accepted | Tech lead |
| [ADR-0009 Local-first privacy architecture](08-decisions/0009-local-first-privacy-architecture.md) | Accepted | Privacy & security reviewer |
| [ADR-0010 English only through V1.0](08-decisions/0010-english-only-through-v1.md) | Accepted | Project owner |
| [ADR-0011 Application ID and package namespace](08-decisions/0011-application-id-and-package-namespace.md) | Accepted | Project owner |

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
| AS-01 | NetMeter targets phones and tablets only. Wear OS, TV, Auto, and ChromeOS-specific layouts are out of scope. | Scope, UI/UX |
| AS-02 | The team is small. One person may hold several of the defined roles. | Stakeholders, DoD |
| AS-03 | Distribution is through Google Play only. No other app stores before V1.0. | Release strategy |
| AS-04 | NetMeter is free for V1.0 unless OD-017 decides otherwise. | Dependencies, scope |
| AS-05 | Numeric NFR targets marked "proposed" are starting points pending OD-010. | NFRs |
| AS-06 | Play policy facts (target API dates, closed-testing rule for personal accounts, restricted permissions) reflect policy as understood on 2026-10-04 and must be re-checked before each Play submission. | Risks, release strategy |
| AS-07 | Platform behaviours marked "Verify" in the Platform Constraints are believed correct but unconfirmed on devices. | Privacy Monitor, network features |
| AS-08 | Dashboard area target versions follow the roadmap, with the Privacy Monitor card targeting V0.5. | UI-SCR-001 |
| AS-09 | Settings and About & Privacy live in a new `:feature:settings` module rather than in `:app`. | ADR-0002 |
| AS-10 | *(Resolved 2026-10-04)* Instrumented tests run in CI: API 36 on every pull request, API 29 and 33 on pushes to `main`. | Testing strategy |
