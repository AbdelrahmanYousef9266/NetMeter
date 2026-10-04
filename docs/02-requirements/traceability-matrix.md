# Requirements Traceability Matrix (RTM)

> **Status:** Living · **Owner:** QA owner · **Last updated:** 2026-10-04

Chain: **Requirement → Design → Implementation → Test → Release.** ID formats are defined in the [SRS](system-requirements-specification.md#3-requirement-identifiers).

- **Design** cites components (CMP), screens (UI-SCR), and controls (SEC-CTRL, PRIV-CTRL).
- **Implementation** is filled with module and class when code exists. It is `TBD` until then.
- **Test** cites test cases, or `I` (inspection) when no executable test applies. Later versions show `TBD` until their test plan exists.
- **Release** is the version tag in which the requirement was first verified. It is empty until release.
- **Status:** Draft → Approved → Implemented → Verified.

How the V0.1 implementation and tests will be produced is described in the [V0.1 Implementation Plan](../07-release/v0.1-implementation-plan.md).

## V0.1

| Requirement | Source | Design | Implementation | Test | Release | Status |
|---|---|---|---|---|---|---|
| FR-DASH-001 | US-001, UC-01 | CMP-FEAT-DASHBOARD, CMP-DOMAIN, CMP-DATA, UI-SCR-001 | TBD | TC-V01-001, -002, -005 | | Draft |
| FR-DASH-002 | US-001, UC-01 | UI-SCR-001 | TBD | TC-V01-002, -005, -006 | | Draft |
| FR-DASH-003 | UC-01 | CMP-FEAT-DASHBOARD, UI-SCR-001 | TBD | TC-V01-003, -004 | | Draft |
| FR-DASH-004 | US-002, UC-01 | UI-SCR-001, PRIV-CTRL-008 | TBD | TC-V01-007 | | Draft |
| FR-APP-001 | UC-02 | CMP-APP, CMP-FEAT-SETTINGS, UI-SCR-002 | TBD | TC-V01-008 | | Draft |
| FR-APP-002 | — | CMP-DESIGNSYSTEM | TBD | TC-V01-023 | | Draft |
| FR-APP-003 | US-002, US-003, UC-02 | UI-SCR-003 | TBD | TC-V01-009 | | Draft |
| NFR-PRIVACY-001 | — | PRIV-CTRL-001, -002, -006 | TBD | TC-V01-010, -013, -015 | | Draft |
| NFR-PRIVACY-002 | — | PRIV-CTRL-002, SEC-CTRL-005 | TBD | TC-V01-015, -016 | | Draft |
| NFR-PRIVACY-003 | — | PRIV-CTRL-001, SEC-CTRL-001 | TBD | TC-V01-010, -013, -014 | | Draft |
| NFR-PRIVACY-004 | — | PRIV-CTRL-003 | TBD | TC-V01-011 | | Draft |
| NFR-PRIVACY-005 | — | PRIV-CTRL-006 | — | I | | Draft |
| NFR-PRIVACY-006 | — | PRIV-CTRL-007 | TBD | TC-V01-032 | | Draft |
| NFR-PRIVACY-007 | — | PRIV-CTRL-004 | — | I | | Draft |
| NFR-PRIVACY-009 | US-002 | PRIV-CTRL-008 | TBD | TC-V01-007, -009 | | Draft |
| NFR-SECURITY-001 | — | SEC-CTRL-003 | TBD | TC-V01-011 | | Draft |
| NFR-SECURITY-002 | — | SEC-CTRL-002, -008, V0.1 manifest allowlists | TBD | TC-V01-012, -033 | | Draft |
| NFR-SECURITY-003 | — | SEC-CTRL-004 | TBD | TC-V01-019 | | Draft |
| NFR-SECURITY-004 | — | SEC-CTRL-001, V0.1 manifest allowlists | TBD | TC-V01-010, -033 | | Draft |
| NFR-SECURITY-007 | — | SEC-CTRL-006 | TBD | TC-V01-027, I | | Draft |
| NFR-SECURITY-008 | — | SEC-CTRL-007 | — | I | | Draft |
| NFR-SECURITY-009 | — | SEC-CTRL-004 | — | I | | Draft |
| NFR-SECURITY-010 | — | SEC-CTRL-009 | — | I | | Draft |
| NFR-PERM-001 | — | [Permissions Strategy](../04-security-privacy/permissions-strategy.md) | — | I | | Draft |
| NFR-PERM-002 | — | SEC-CTRL-001, V0.1 manifest allowlists | TBD | TC-V01-010, -033 | | Draft |
| NFR-PERF-006 | — | SEC-CTRL-015 | TBD | TC-V01-031 | | Draft |
| NFR-BATTERY-001 | — | System architecture §2 (Concurrency) | TBD | TC-V01-032 | | Draft |
| NFR-COMPAT-001 | — | [ADR-0004](../08-decisions/0004-minsdk-29-targetsdk-36.md) | TBD | TC-V01-022 | | Draft |
| NFR-COMPAT-002 | — | UI/UX spec §1 | TBD | TC-V01-020, -021 | | Draft |
| NFR-COMPAT-003 | — | Testing strategy §4 | — | TC-V01-022 | | Draft |
| NFR-COMPAT-005 | — | CMP-APP, CMP-FEAT-* | TBD | TC-V01-030 | | Draft |
| NFR-A11Y-001 | US-004 | UI-SCR-001..003 | TBD | TC-V01-024 | | Draft |
| NFR-A11Y-002 | US-004 | UI-SCR-001..003 | TBD | TC-V01-024 | | Draft |
| NFR-A11Y-003 | US-004 | CMP-DESIGNSYSTEM | TBD | TC-V01-025 | | Draft |
| NFR-A11Y-004 | US-004 | CMP-DESIGNSYSTEM | TBD | TC-V01-025 | | Draft |
| NFR-A11Y-005 | US-004 | UI-SCR-001 | TBD | TC-V01-025 | | Draft |
| NFR-MAINT-001 | — | CMP-CI | TBD | TC-V01-018 | | Draft |
| NFR-MAINT-002 | — | CMP-CI | TBD | CI coverage report | | Draft |
| NFR-MAINT-003 | — | Component architecture: dependency rules | TBD | TC-V01-017 | | Draft |
| NFR-MAINT-004 | — | System architecture §2 | TBD | TC-V01-003, I | | Draft |
| NFR-MAINT-005 | — | [ADR-0003](../08-decisions/0003-hilt-dependency-injection.md) | TBD | TC-V01-028 | | Draft |
| NFR-MAINT-006 | — | [ADR-0002](../08-decisions/0002-module-and-architecture-strategy.md) | — | I | | Draft |
| NFR-BUILD-001 | — | CMP-BUILDLOGIC | TBD | TC-V01-026 | | Draft |
| NFR-BUILD-002 | — | CMP-CI | TBD | TC-V01-027 | | Draft |
| NFR-L10N-001 | — | [ADR-0010](../08-decisions/0010-english-only-through-v1.md) | TBD | TC-V01-029 | | Draft |
| NFR-TRUST-001 | — | Design principles: language rules | — | TC-V01-006, I | | Draft |
| NFR-TRUST-003 | US-001 | UI-SCR-001 | TBD | TC-V01-006 | | Draft |
| NFR-COMPLY-003 | — | Dependency register | — | TC-V01-016 | | Draft |

## V0.2 – V1.0

Design references are initial. Tests are defined in each version's test plan.

| Requirement | Source | Design | Implementation | Test | Release | Status |
|---|---|---|---|---|---|---|
| FR-DASH-005 | US-005 | UI-SCR-001 | TBD | TBD (V0.2) | | Draft |
| FR-APP-004 | — | CMP-DATA (DataStore) | TBD | TBD (V0.2) | | Draft |
| FR-APP-005 | UC-09, US-010 | UI-SCR-023, PRIV-CTRL-005 | TBD | TBD (V0.4) | | Draft |
| FR-APP-006 | UC-03, US-006 | UI-SCR-011, PRIV-CTRL-010 | TBD | TBD (V0.2) | | Draft |
| FR-NET-001..004, -006 | US-005 | CMP-FEAT-NETWORK, CMP-DATA, UI-SCR-010 | TBD | TBD (V0.2) | | Draft |
| FR-NET-005 | US-006, UC-03 | UI-SCR-010, UI-SCR-011 | TBD | TBD (V0.2) | | Draft |
| FR-TRAFFIC-001, -002 | US-007 | CMP-FEAT-TRAFFIC, UI-SCR-020 | TBD | TBD (V0.3) | | Draft |
| FR-TRAFFIC-003..005 | US-008, UC-04 | CMP-FEAT-TRAFFIC, UI-SCR-021 | TBD | TBD (V0.3) | | Draft |
| FR-TRAFFIC-006, -007 | US-009, US-010 | CMP-DATABASE, UI-SCR-022, UI-SCR-023 | TBD | TBD (V0.4) | | Draft |
| FR-TRAFFIC-008 | US-009, UC-10 | UI-SCR-022, SEC-CTRL-012 | TBD | TBD (V0.4) | | Draft |
| FR-APPSEC-001..005 | US-011, US-013, UC-05 | CMP-FEAT-APPSECURITY, UI-SCR-030 | TBD | TBD (V0.5) | | Draft |
| FR-PRIVACY-001, -002 | US-011 | CMP-FEAT-PRIVACY, UI-SCR-040 | TBD | TBD (V0.5) | | Draft |
| FR-PRIVACY-007, -008 | US-012 | Finding model, UI-SCR-031, design principles | TBD | TBD (V0.5) | | Draft |
| FR-PRIVACY-003, -004 | US-017 | CMP-DETECTION | TBD | TBD (V0.7) | | Draft |
| FR-PRIVACY-005 | US-018 | CMP-VPN, CMP-DETECTION | TBD | TBD (V0.8) | | Draft |
| FR-PRIVACY-006 | US-017 | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| FR-NETSEC-001..004 | US-014, US-015, UC-06 | CMP-FEAT-NETSECURITY, UI-SCR-050, SEC-CTRL-014 | TBD | TBD (V0.6) | | Draft |
| FR-DETECT-001..003, -008 | US-012 | Finding model | TBD | TBD (V0.5) | | Draft |
| FR-DETECT-004..007 | US-016 | CMP-DETECTION | TBD | TBD (V0.7) | | Draft |
| FR-ALERT-001..003 | US-016, UC-07 | CMP-FEAT-ALERTS, UI-SCR-060 | TBD | TBD (V0.7) | | Draft |
| FR-ALERT-004, -005 | US-019 | UI-SCR-080 | TBD | TBD (V0.9) | | Draft |
| FR-VPN-001..006 | US-018, UC-08 | CMP-VPN, UI-SCR-070, SEC-CTRL-013, PRIV-CTRL-007, -009 | TBD | TBD (V0.8) | | Draft |
| FR-BASELINE-001..004 | US-017 | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| NFR-PRIVACY-008 | US-010 | PRIV-CTRL-004, -005 | TBD | TBD (V0.4) | | Draft |
| NFR-SECURITY-005, -006 | — | SEC-CTRL-010, -011 | TBD | TBD (V0.4) | | Draft |
| NFR-PERM-003 | US-006 | UI-SCR-011 | TBD | TBD (V0.2) | | Draft |
| NFR-PERF-001, -002 | — | — | TBD | TBD (V0.95) | | Draft |
| NFR-PERF-003 | — | CMP-FEAT-TRAFFIC | TBD | TBD (V0.3) | | Draft |
| NFR-PERF-004 | — | CMP-DATABASE | TBD | TBD (V0.4) | | Draft |
| NFR-PERF-005, NFR-BATTERY-004 | — | CMP-VPN | TBD | TBD (V0.8) | | Draft |
| NFR-BATTERY-002 | — | WorkManager | TBD | TBD (V0.4) | | Draft |
| NFR-BATTERY-003 | — | — | TBD | TBD (V0.9) | | Draft |
| NFR-COMPAT-004 | — | Unavailable-state pattern | TBD | TBD (V0.2) | | Draft |
| NFR-TRUST-002 | — | CMP-DETECTION | TBD | TBD (V0.9) | | Draft |
| NFR-COMPLY-001 | — | Release strategy | — | I (V0.95) | | Draft |
| NFR-COMPLY-002 | — | OD-007 | — | I (V1.0) | | Draft |
