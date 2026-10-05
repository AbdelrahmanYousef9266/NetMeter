# ADR-0001: Kotlin, Jetpack Compose, and Material 3

- **Status:** Accepted
- **Date:** 2026-10-04
- **Deciders:** Abdelrahman (sole developer)
- **Related:** NFR-MAINT-004, NFR-A11Y, [Design Principles](../05-design/design-principles.md)

## Context

NetMeter is a new Android-only app with no legacy code. It needs a modern, testable UI stack with good accessibility support and long-term platform backing.

## Decision

- Kotlin is the only application language.
- The UI is built entirely with Jetpack Compose. There are no XML layouts, except for resources Android requires in XML (manifest, network security config, backup rules, launcher icon).
- Material 3 is the design system, including dynamic color on Android 12+.
- UI state is held in ViewModels as `StateFlow` and collected with lifecycle awareness. Composables contain no business logic.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Android Views + XML | Legacy for new apps. More boilerplate. Weaker previews and test APIs. |
| Kotlin Multiplatform / Compose Multiplatform | No requirement for other platforms. Adds build complexity. |
| Material 2 or a custom design system | Material 3 is the current Android standard with dynamic color and accessibility defaults. |

## Consequences

- **Positive:** One language, a declarative UI that is easy to test, and platform-aligned theming.
- **Negative / costs:** Compose adds runtime size and brings a `DUMP`-protected ProfileInstaller receiver into the manifest. It is handled by the [exported-component allowlist](../04-security-privacy/security-architecture.md#v01-manifest-allowlists).
- **Follow-up actions:** Shared theme and components live in `:core:designsystem`.

## Revisit when

Never expected to change before V1.0.
