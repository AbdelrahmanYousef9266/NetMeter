# ADR-0003: Hilt for Dependency Injection

- **Status:** Accepted
- **Date:** 2026-10-04
- **Deciders:** Abdelrahman (sole developer)
- **Related:** NFR-MAINT-005, TC-V01-028

## Context

Components must be testable, and classes should not construct their own collaborators. Android components (Activity, ViewModel, later Service and Worker) need injection that is aware of their lifecycles.

## Decision

- Use Hilt with KSP for code generation.
- `@HiltAndroidApp` Application in `:app`. `@AndroidEntryPoint` on `MainActivity`. `@HiltViewModel` ViewModels obtained with `hiltViewModel()`.
- Repositories and data sources are `@Singleton` and bound with `@Binds` in `:core:data`.
- `:core:domain` uses only `javax.inject.Inject` on constructors, so it stays a pure JVM module without Hilt.
- Coroutine dispatchers are provided with qualifiers.
- Tests: JVM tests construct classes directly with fakes. Instrumented tests use `hilt-android-testing`.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Manual DI | Workable for V0.1 but grows into boilerplate as data sources multiply. No lifecycle integration. |
| Koin | Runtime resolution means wiring errors show up at runtime instead of at compile time. |
| Dagger without Hilt | More setup for the same result on Android. |

## Consequences

- **Positive:** Compile-time-checked graph. Standard Android integration, including WorkManager and navigation.
- **Negative / costs:** Annotation processing adds build time. Hilt annotations appear in Android modules.

## Revisit when

Build time from code generation becomes a significant problem.
