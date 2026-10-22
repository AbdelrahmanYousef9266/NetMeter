# System Architecture

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

This document describes NetLucid's overall structure, layers, runtime model, and how it evolves by version. Module-level detail and the Finding model are in [Component Architecture](component-architecture.md). Platform limits are in [Android Platform Constraints](android-platform-constraints.md).

## 1. Architectural drivers

| Driver | Source | Architectural response |
|---|---|---|
| Local-first, no data egress | NFR-PRIVACY-001..005 | No backend. No network client library. Manifest permission allowlist enforced in CI. |
| Testable, explainable detection | FR-DETECT, NFR-MAINT-002/003 | Domain and detection logic in pure Kotlin/JVM modules with no Android dependency. |
| Platform volatility and OEM variance | [Platform Constraints](android-platform-constraints.md) | Each Android API is wrapped by one data source in the data layer, so quirks are isolated. |
| Practical, not ceremonial | NFR-MAINT-006 | Modules and interfaces only where they buy isolation or testability. See [ADR-0002](../08-decisions/0002-module-and-architecture-strategy.md). |
| Growth through V1.0 | [Roadmap](../07-release/roadmap.md) | Feature modules and core modules added only in the version that needs them. |

## 2. Layers

NetLucid uses a layered MVVM / Clean Architecture structure. Dependencies point downwards only.

```mermaid
flowchart TB
    UI["UI (Jetpack Compose screens)"] --> VM["ViewModels (StateFlow UI state)"]
    VM --> UC["Use cases (domain)"]
    UC --> RI["Repository interfaces (domain)"]
    RD["Repository implementations (data)"] -. implements .-> RI
    RD --> DS["Data sources (data)"]
    DS --> API["Android APIs / Room (from V0.4)"]
```

| Layer | Responsibility | Rules |
|---|---|---|
| UI | Render a UI state and emit user events. | Stateless screen composables take `UiState` and event lambdas. A thin "route" composable connects the screen to its ViewModel. No business logic, formatting rules, or data access. |
| ViewModel | Turn use-case output into one UI state; handle events. | Exactly one `StateFlow<XUiState>` per ViewModel, collected with `collectAsStateWithLifecycle()`. |
| Use case | One business operation. | Concrete class with an `@Inject` constructor and a single `operator fun invoke`. Returns `Flow` or a suspend result. No interface. |
| Repository | Domain-facing access to a data type. | Interface in the domain layer, implementation in the data layer. |
| Data source | Wraps exactly one Android API or store. | An interface is added only when the source wraps an Android API that tests need to fake. |

### Error handling

- Expected failures (permission missing, API unavailable on this device, empty data) are returned as sealed result types defined in the domain layer. Exceptions do not cross layer boundaries.
- Data sources catch platform exceptions (for example `SecurityException`) and map them to domain results.
- ViewModels map results to the UI state's error or "unavailable" variants.

### Concurrency

- Coroutines and Flow throughout. Dispatchers are injected with qualifiers, never hard-coded, so tests can substitute a test dispatcher.
- Main thread: UI only. IO dispatcher: platform and storage calls. Default dispatcher: detection and aggregation.
- Long-running observation (for example network callbacks) is exposed as cold `Flow`s scoped to the collecting screen, which is how NFR-BATTERY-001 is achieved.

## 3. Runtime structure

- Single activity (`MainActivity`) hosting Compose Navigation. Routes are type-safe and use kotlinx-serialization.
- Hilt application component is the DI root (`@HiltAndroidApp`). Repositories and data sources are `@Singleton`. ViewModels are `@HiltViewModel`.
- V0.1 has no services, receivers, providers, or background work.
- Components added later, all reviewed under [SEC-CTRL-002](../04-security-privacy/security-architecture.md):
  - VpnService, protected by `BIND_VPN_SERVICE`, run as a foreground service: not before V1.0 (V0.8 spike verdict D, 2026-10-14).

## 4. V0.1 end-to-end data path

V0.1 proves every layer with one real path and no fake monitoring data.

```mermaid
sequenceDiagram
    participant S as DashboardScreen
    participant VM as DashboardViewModel
    participant UC as GetDashboardModulesUseCase
    participant R as DashboardRepository (impl)
    participant D as Static product-area source
    S->>VM: collect uiState
    VM->>UC: invoke()
    UC->>R: observeProductAreas()
    R->>D: read
    D-->>R: 6 areas, status Planned, target version
    R-->>UC: Flow<List<ProductArea>>
    UC-->>VM: ordered list
    VM-->>S: Loading → Content(areas)
```

The data source returns the product areas defined in FR-DASH-001 with status `Planned` and their target version. This is product metadata, not monitoring output.

## 5. Configuration and feature flags

- Build-time flags only (Gradle `BuildConfig` fields per build type), for example the VPN feature flag (FR-VPN-006).
- No remote configuration (NFR-PRIVACY-002).
- User preferences use DataStore from V0.2.

## 6. Time

- A `Clock` abstraction is introduced with the first time-dependent logic (V0.3 sampling, V0.4 retention) so tests can control time. It is not added in V0.1.

## 7. Build and CI architecture

- Gradle Kotlin DSL with a version catalog (`gradle/libs.versions.toml`).
- A small `build-logic` included build with convention plugins (justified in [ADR-0002](../08-decisions/0002-module-and-architecture-strategy.md)).
- GitHub Actions runs the gates listed in NFR-BUILD-002. The merged-manifest check compares the release merged manifest with the approved permission and exported-component allowlists for the current version.

## 8. Evolution by version

| Version | Architectural change |
|---|---|
| V0.1 | Initial modules, DI, navigation, design system, CI, manifest hardening. |
| V0.2 | First Android-API data sources: `ConnectivityManager` default-network callback, capabilities, and link properties, Wi-Fi details (`WifiInfo` from the network's transport info, `WifiManager.getConnectionInfo()` on API 29–30), airplane mode; read only while the screen is visible. Normal permissions only (`ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`; no runtime permission, no location, ADR-0012). `:feature:network` and the dashboard's Network card summary. *Corrected 2026-10-11 (V0.7 step 1c): DataStore was deferred to V0.4 (OD-020) and the permission-rationale pattern to V0.3 (FR-APP-006).* |
| V0.3 | TrafficStats and NetworkStatsManager sources. `Clock`. `:feature:traffic`. The permission-rationale pattern (UI-SCR-011, FR-APP-006, moved from V0.2); Usage Access (`PACKAGE_USAGE_STATS`, special access granted by the user, ADR-0013); launcher-only `<queries>` for app names and icons (ADR-0013). *Completed 2026-10-11 (V0.7 step 1d).* |
| V0.4 | `:core:database` (Room 3.0.3 with the AndroidX SQLite framework driver), the daily usage history copied from Android's records and purged when NetLucid is opened (no WorkManager, no background work, OD-033, OD-034), settings in DataStore, file-based encryption only (OD-002), CSV export through Android's file picker (`ACTION_CREATE_DOCUMENT`, no `FileProvider`, OD-035). *Corrected 2026-10-11 (V0.7 step 1b): WorkManager and `FileProvider` were planned but never built.* |
| V0.5 | PackageManager-based inventory sources. Finding model in `:core:domain`. `:feature:appsecurity`, `:feature:privacy`. The first Room migration (schema 1 → 2, the finding-marks table `finding_acknowledgement`); four targeted `<queries>` entries (accessibility service, notification listener, device admin, VPN service) next to the launcher query (ADR-0015); the shared in-memory `AppScanSession` (one scan at a time, only while a screen is visible); CI gate 14 (banned words in user-facing text). *Completed 2026-10-11 (V0.7 step 1d).* |
| V0.6 | **No `INTERNET` permission** (OD-056 option B, [ADR-0016](../08-decisions/0016-v0.6-network-security-and-internet.md)): passive Network Security reads the connected Wi-Fi network's security type, sign-in state, Private DNS status, and whether a proxy is set from `ConnectivityManager` callbacks while visible; nothing stored. `:feature:networksecurity`. LAN discovery and the network-egress controls ([Privacy Architecture](../04-security-privacy/privacy-architecture.md#network-egress-controls-from-v06)) are deferred until a version adds `INTERNET`. *Corrected 2026-10-11 (V0.7 step 1b).* |
| V0.7 | `:core:detection` (pure JVM rule engine: rules, deduplication, escalation, correlation; depends only on `:core:domain`). **The Finding model stays in `:core:domain`** (OD-066, ADR-0017). `:core:findingui` (shared finding text and composables, OD-074). `:feature:alerts`. Alerts are built from the current checks, not stored (OD-071). |
| V0.8 | Closed as a spike (2026-10-14, verdict D): no `:core:vpn`, no app change; VPN monitoring not in V1.0 ([ADR-0018](../08-decisions/0018-v0.8-vpn-spike-default-defer.md)). |
| V0.9 | Baseline computation in `:core:detection`, computed on demand in visible scans; schema 4 (`baseline_anchor`, `seen_finding`); no notifications, no background work (OD-088, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)). |
