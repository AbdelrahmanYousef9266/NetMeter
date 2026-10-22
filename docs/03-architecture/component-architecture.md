# Component Architecture

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

This document defines modules (components), their contents and dependency rules, and the shared Finding model. The reasoning for the module set is in [ADR-0002](../08-decisions/0002-module-and-architecture-strategy.md). The root package and Gradle namespace are `com.teckflame.netmeter` ([ADR-0011](../08-decisions/0011-application-id-and-package-namespace.md)); the application ID is `com.teckflame.netlucid` since 0.95.1 ([ADR-0021](../08-decisions/0021-v0.95.1-netlucid-application-id.md)). Each module's Gradle namespace equals its root package in the table below.

## 1. V0.1 modules

| ID | Module | Type | Responsibility | Package |
|---|---|---|---|---|
| CMP-APP | `:app` | Android application | `@HiltAndroidApp` Application, `MainActivity`, navigation host and graph, manifest, Hilt bindings that span modules. | `com.teckflame.netmeter` |
| CMP-DOMAIN | `:core:domain` | Pure Kotlin/JVM | Domain models, repository interfaces, use cases, domain result types. | `com.teckflame.netmeter.core.domain` (`model/`, `repository/`, `usecase/`) |
| CMP-DATA | `:core:data` | Android library | Repository implementations, data sources, Hilt modules binding them. | `com.teckflame.netmeter.core.data` (`repository/`, `source/`, `di/`) |
| CMP-DESIGNSYSTEM | `:core:designsystem` | Android library | Material 3 theme (light, dark, dynamic color), tokens, shared composables, icons. *V0.5 step 11:* `VisibleLimitsCard` ("What NetLucid checks", the four approved lines) and `ExpandableHeading`, used by App Security and Privacy Monitor. | `com.teckflame.netmeter.core.designsystem` (`theme/`, `component/`, `icon/`) |
| CMP-TESTING | `:core:testing` | Pure Kotlin/JVM | Shared test fakes of repository interfaces, `MainDispatcherRule`, test dispatchers. Used only as a test dependency. | `com.teckflame.netmeter.core.testing` |
| CMP-FEAT-DASHBOARD | `:feature:dashboard` | Android library | Dashboard route, screen, ViewModel, UI state, navigation entry. | `com.teckflame.netmeter.feature.dashboard` |
| CMP-FEAT-SETTINGS | `:feature:settings` | Android library | Settings and About & Privacy screens, license list. | `com.teckflame.netmeter.feature.settings` |
| CMP-BUILDLOGIC | `build-logic` | Included build | Convention plugins: Android application, Android library, Compose feature, JVM library. | — |
| CMP-CI | `.github/workflows` | CI config | Quality and privacy gates (NFR-BUILD-002). | — |

### V0.1 contents

- **`:core:domain`**: `ProductArea` (id, availability, target version), `Availability` (`Planned`, `Available`), `DashboardRepository` interface, `GetDashboardModulesUseCase`. The use case is a pass-through, kept as a deliberate walking-skeleton exception ([ADR-0002](../08-decisions/0002-module-and-architecture-strategy.md#walking-skeleton-exception-getdashboardmodulesusecase)).
- **`:core:data`**: `DefaultDashboardRepository`, a static product-area source (plain class, no interface, see [rules](#3-interfaces-policy)), `DataModule` with `@Binds`.
- **`:feature:dashboard`**: `DashboardRoute`, `DashboardScreen`, `DashboardViewModel`, `DashboardUiState` (`Loading`, `Content`, `Error`), navigation entry.
- **`:feature:settings`**: `SettingsScreen`, `AboutPrivacyScreen`, a hand-maintained license list resource.

Display strings (names, descriptions) for product areas live in `:feature:dashboard` string resources, keyed by `ProductArea` id. The domain holds no user-facing text.

## 2. Planned modules

Each is added only in the version that needs it.

| ID | Module | Type | Version | Trigger |
|---|---|---|---|---|
| CMP-FEAT-NETWORK | `:feature:network` | Android library | V0.2 | Network information screen. |
| CMP-FEAT-TRAFFIC | `:feature:traffic` | Android library | V0.3 | Traffic screens. |
| CMP-DATABASE | `:core:database` | Android library | V0.4 | Room entities, DAOs, migrations. Kept separate so schema and migration tests have one home. **Active from V0.4 (ADR-0014):** Room 3.0.3 with `androidx.sqlite:sqlite-framework` (`AndroidSQLiteDriver`); `room3-runtime` is `api`, because the DAO and database types it exposes to `:core:data` are Room types; only `:core:data` depends on it (features never do, module rule); schemas in `core/database/schemas/`; the Room invalidation service removed (SEC-CTRL-018). DataStore (settings) lives in `:core:data`, not a separate module. |
| CMP-FEAT-APPSECURITY | `:feature:appsecurity` | Android library | V0.5 | App Security screens (UI-SCR-030, -031). *V0.5 (ADR-0015):* explanation keys mapped to strings here. *Step 10:* the process's one in-memory scan is `AppScanSession` in `:core:domain` (a singleton: one scan at a time, on the I/O dispatcher, started only by a visible screen and cancelled when it leaves; marks applied in memory at once), so `:feature:privacy` and the dashboard (step 11) share it without depending on this module. |
| CMP-FEAT-PRIVACY | `:feature:privacy` | Android library | V0.5 | Privacy Monitor screens (UI-SCR-040). Opens the app detail through a route registered in `:app`. *Step 11:* reads the same `AppScanSession` scan as App Security (no second scan); capability list per special access and permission group. |
| CMP-FEAT-NETSECURITY | `:feature:networksecurity` | Android library | V0.6 | Network Security screens. |
| CMP-DETECTION | `:core:detection` | Pure Kotlin/JVM | V0.7 | Rule engine: the rules R-01..R-09, NS-01..NS-04, C-01, C-02, the registry, deduplication, escalation, and the V0.7 ceiling; explanation keys and arguments (no text); baseline (V0.9). Depends only on `:core:domain`; **the Finding model stays in `:core:domain`** (OD-066, ADR-0017). |
| CMP-FINDING-UI | `:core:findingui` | Android library | V0.7 | Finding strings, the explanation-key-to-text mapping, and shared finding card and detail composables, used by App Security, Network Security, and the alert center. **No rule logic.** Depends only on `:core:domain` and `:core:designsystem` (OD-074). |
| CMP-FEAT-ALERTS | `:feature:alerts` | Android library | V0.7 | Alert center. |
| CMP-VPN | `:core:vpn` | Android library | After V1.0 (not committed); V0.8 spike verdict D | VpnService, packet parsing, metadata extraction. Isolated so it can be excluded by flag. Not created; the module-graph rule that keeps features off `:core:vpn` stays. |

## Dependency rules

| Module | May depend on | Must not depend on |
|---|---|---|
| `:app` | every module | — |
| `:feature:*` | `:core:domain`, `:core:designsystem`, `:core:findingui` (V0.7) (+ `:core:testing` for tests) | `:core:data`, `:core:database`, `:core:detection`, `:core:vpn`, other `:feature:*` |
| `:core:data` | `:core:domain`, later `:core:database`, `:core:vpn` | `:feature:*`, `:core:designsystem` |
| `:core:domain` | Kotlin stdlib, kotlinx-coroutines-core, `javax.inject` | any Android artifact |
| `:core:detection` | `:core:domain` only (OD-066); declared in production code only by `:app` (gate) | any Android artifact, any other module |
| `:core:findingui` | `:core:domain`, `:core:designsystem` | `:core:data`, `:core:database`, `:core:detection`, `:feature:*` |
| `:core:testing` | `:core:domain`, `:core:detection` (**`implementation` only**, V0.7 step 6 option A: the real rules offered to tests only as the domain ports, `TestFindingRules`), JUnit, kotlinx-coroutines-test | any Android artifact, any other module; **never a production dependency**: it may appear only in test and androidTest configurations (module-graph gate) |

Feature modules navigate to one another only through routes registered in `:app`. These rules are enforced in CI (TC-V01-017).

## 3. Interfaces policy

To apply NFR-MAINT-006:

| Element | Interface? | Reason |
|---|---|---|
| Repository | Yes | Required for dependency inversion: the domain cannot see the data layer. Also lets ViewModel tests use fakes. |
| Data source wrapping an Android API | Yes | Lets repository tests replace the platform with a fake. |
| Data source with no platform dependency (for example V0.1 static product areas) | No | Can be used directly in tests. |
| Use case | No | Tests use the real use case with fake repositories. |
| ViewModel, mapper, formatter | No | Single implementation, no platform boundary. |
| Detection rule | Yes (V0.7) | Many implementations by design. |

## Finding model

*V0.5 implementation decisions (OD-043, ADR-0015):* built in `:core:domain` with a factory that enforces the invariants; `Explanation` holds keys and arguments, and the feature modules map them to text; the V0.5 rules (R-01..R-09) and the app inventory models live in `:core:domain`; *V0.7 (OD-066, ADR-0017):* the rules (R-01..R-09, NS-01..NS-04) move to `:core:detection` behind domain ports, while the Finding model and the inventory models stay in `:core:domain` (features and the domain's own use cases need them, and `:core:domain` may depend on no other module); V0.5 findings are level 1 only (ceiling Suspicious); `NORMAL` is not emitted; `status` comes from the stored marks (OD-046).

The Finding model is introduced in V0.5 in `:core:domain` and is shared by App Security, Privacy Monitor, Network Security, the Detection Engine, and Security Alerts. **Classification** (severity) and **evidence level** (strength of evidence) are separate fields. The evidence level caps the classification.

### Structure

```
Finding
  id               stable hash of (ruleId, subject)
  ruleId, ruleVersion
  subject          App(packageName) | Network(identifier) | Device
  classification   NORMAL | INFORMATIONAL | SUSPICIOUS | HIGH_RISK | CONFIRMED_THREAT
  evidenceLevel    CAPABILITY(1) | OBSERVED_BEHAVIOR(2) | SUSPICIOUS_CORRELATION(3) | MALICIOUS_EVIDENCE(4)
  evidence         non-empty list of EvidenceItem
  explanation      Explanation
  firstSeen, lastSeen
  status           ACTIVE | REVIEWED | DISMISSED | RESOLVED

EvidenceItem
  kind             e.g. PERMISSION_GRANTED, SPECIAL_ACCESS_ENABLED, BACKGROUND_TRAFFIC, MIC_IN_USE_UNATTRIBUTED
  level            evidence level of this single item
  source           the data source / Android API it came from
  window           time or time range observed
  detail           structured values (not free text)

Explanation
  summary              one sentence
  whyClassified        why this classification and evidence level
  whatThisDoesNotProve required when classification < CONFIRMED_THREAT
  recommendedActions   list of user actions
```

### Evidence levels

| Level | Name | Meaning | Example |
|---|---|---|---|
| 1 | Capability / Permission | The app is able to do something. | App holds microphone permission. |
| 2 | Observed Behavior | Something was observed happening, possibly unattributed. | App transferred 40 MB in the background overnight. A microphone was in use (app unknown). |
| 3 | Suspicious Correlation | Several indicators coincide in a way documented by a rule as suspicious. | App has microphone permission **and** unusual background upload at a time when the microphone was in use. |
| 4 | Evidence of Malicious Behavior | An admissible source shows malicious behaviour. | **Intentionally unreachable.** The admissible-source list is empty until a real source exists (OD-004). OD-008 defines what will qualify. |

### Classification ceilings

| Evidence level (max of items) | Highest allowed classification |
|---|---|
| 1 Capability | Suspicious. Suspicious only for documented high-risk capability combinations, for example a sideloaded app holding accessibility and device-admin access. |
| 2 Observed Behavior | Suspicious |
| 3 Suspicious Correlation | High Risk |
| 4 Malicious Evidence | Confirmed Threat (unreachable until an admissible source exists) |

### Invariants

Enforced in the model's factory function (construction fails otherwise) and covered by tests:

1. `evidence` is non-empty.
2. `evidenceLevel` equals the highest `level` among `evidence`.
3. `classification` does not exceed the ceiling for `evidenceLevel`.
4. `CONFIRMED_THREAT` requires an evidence item at level 4 whose source is on the admissible list. The list is empty by design (FR-DETECT-008), so `CONFIRMED_THREAT` cannot be constructed today. The enum value exists so the model does not change when a source is approved. A test asserts that the list is empty and that construction fails.
5. `explanation.whyClassified` is non-empty, and `whatThisDoesNotProve` is non-empty unless the classification is `CONFIRMED_THREAT`.
6. Escalation of an existing finding requires at least one new evidence item (FR-DETECT-006).
7. Every finding offers at least one user action (added 2026-10-09, V0.5 Test Plan §3.1).
8. *(V0.7, OD-067; built in V0.7 step 7)* A finding produced by an escalation carries `Explanation.whatChanged` (what changed and why the classification rose).

The wording rules for explanations are in [Design Principles](../05-design/design-principles.md#language-rules).
