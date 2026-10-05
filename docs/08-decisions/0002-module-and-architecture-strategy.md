# ADR-0002: Module and Architecture Strategy

- **Status:** Accepted (module changes approved by Abdelrahman (sole developer) on 2026-10-04)
- **Date:** 2026-10-04
- **Deciders:** Abdelrahman (sole developer)
- **Amended:** 2026-10-05: rule for pass-through use cases (OD-021).
- **Related:** NFR-MAINT-003, NFR-MAINT-006, OD-021, [System Architecture](../03-architecture/system-architecture.md), [Component Architecture](../03-architecture/component-architecture.md)

## Context

NetMeter's architecture follows a layered flow: UI → ViewModels → Use Cases → Repositories → Data Sources → Android APIs / Room. The project also requires practical modularisation: every module and abstraction must have a current or near-term purpose, and nothing is added for architectural purity alone.

The approved baseline plan proposed seven V0.1 modules: `:app`, `:core:model`, `:core:domain`, `:core:data`, `:core:designsystem`, `:core:testing`, `:feature:dashboard`. This ADR re-evaluates each one.

## Decision

### Layering

Use MVVM with Clean Architecture layering as described in the [System Architecture](../03-architecture/system-architecture.md#2-layers). Interfaces are used only where the [interfaces policy](../03-architecture/component-architecture.md#3-interfaces-policy) allows: repositories, data sources that wrap Android APIs, and (from V0.7) detection rules. Use cases, ViewModels, and mappers are concrete classes.

### V0.1 modules

| Module | Decision | Justification |
|---|---|---|
| `:app` | **Keep** | Required: application entry point, manifest, nav host, DI root. |
| `:core:model` | **Merge into `:core:domain`** | In V0.1 every consumer of the models also needs the domain module. A separate module would add build configuration with no isolation benefit. It will be extracted only if a module needs models without use cases, for example `:core:detection` or `:core:database`. |
| `:core:domain` | **Keep, pure Kotlin/JVM** | The compiler enforces that domain logic has no Android dependency (NFR-MAINT-003). Detection logic in later versions must be JVM-testable. It holds repository interfaces, which the data layer implements. |
| `:core:data` | **Keep, Android library** | Isolates Android API wrappers from features. Features cannot reach platform APIs directly. In V0.1 it holds only the static product-area source, but V0.2 adds ConnectivityManager sources. |
| `:core:designsystem` | **Keep, Android library** | Shared Material 3 theme and components are used by both V0.1 feature modules and every later feature. |
| `:core:testing` | **Keep, changed to pure Kotlin/JVM** | Shared fakes are used by tests in two modules from V0.1 (`:core:domain` use-case tests and `:feature:dashboard` ViewModel tests). A JVM module can serve both JVM and Android unit tests. Compose test helpers stay in each module's `androidTest` until they are shared. |
| `:feature:dashboard` | **Keep** | First feature. Proves the feature-module pattern. |
| `:feature:settings` | **Add** | Holds Settings and About & Privacy. Keeps UI out of `:app`. V0.2 adds persisted settings with a ViewModel, so the module has a near-term purpose. |

Result: seven V0.1 modules (`:app`, `:core:domain`, `:core:data`, `:core:designsystem`, `:core:testing`, `:feature:dashboard`, `:feature:settings`).

### Later modules

Added only in the version that needs them, as listed in [Component Architecture](../03-architecture/component-architecture.md#2-planned-modules). Each addition must state its trigger in the pull request.

### Build configuration

- Version catalog `gradle/libs.versions.toml` for all versions.
- A small `build-logic` included build with at most four convention plugins (Android application, Android library, Compose feature, JVM library). With seven modules of three kinds, this removes duplicated SDK levels, Kotlin options, and lint/detekt setup, and ensures every module gets the same settings. If it grows beyond these four plugins without a clear need, reconsider.

### Walking-skeleton exception: GetDashboardModulesUseCase

`GetDashboardModulesUseCase` only passes the repository's output through. That conflicts with the rule that no abstraction is added without a purpose (NFR-MAINT-006). It is accepted as a **deliberate V0.1 walking-skeleton exception**: its purpose is to prove the full required layer path (UI → ViewModel → use case → repository → data source) end to end. It is not a precedent for other pass-through use cases.

**Revisit at V0.2 planning:** decided on 2026-10-05, see the amendment below.

### Amendment (2026-10-05): a use case on every path, with real logic (OD-021)

- Every path from a ViewModel to data goes through a use case. ViewModels do not call repositories directly. This keeps the layer path UI → ViewModel → use case → repository → data source uniform.
- Each new use case must contain real logic: combining sources, applying a domain rule, or deciding what is available or restricted. A use case that only forwards a repository call is not added. If a use case would be a pass-through, the logic it lacks belongs in it, or the ViewModel's need is reconsidered.
- `GetDashboardModulesUseCase` stays the single documented exception. Its only logic is enforcing the display order.
- First application: `ObserveNetworkStatusUseCase` (V0.2) combines the default-network, Wi-Fi, and device-state flows into one `NetworkStatus` and decides which facts are available.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Single `:app` module with packages | No compiler-enforced isolation of domain and detection logic from Android. Harder to test JVM-only. |
| Baseline plan as proposed (separate `:core:model`) | One module with no current isolation benefit. |
| Use-case interfaces and data-source interfaces everywhere | Single implementations with no testing or platform benefit. |
| `buildSrc` instead of an included build | Any change invalidates the whole build cache. Included builds are the current Gradle recommendation. |
| No convention plugins | Duplicated configuration across seven modules, with drift risk. |

## Consequences

- **Positive:** Domain and detection logic are JVM-testable and isolated from Android. Features cannot depend on data implementations. The module count stays small.
- **Negative / costs:** Some modules are thin in V0.1. `GetDashboardModulesUseCase` is a pass-through (see the exception below).
- **Follow-up actions:** Implement the dependency-rule check in CI (TC-V01-017).

## Revisit when

- A module stays empty or trivial for two versions after its trigger.
- `:core:detection` or `:core:database` needs models without use cases (extract `:core:model`).
- Build times become a problem.
