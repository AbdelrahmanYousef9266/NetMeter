# ADR-0011: Application ID and Package Namespace

- **Status:** Accepted; **amended by [ADR-0021](0021-v0.95.1-netlucid-application-id.md)** (2026-10-21: the application ID only)
- **Date:** 2026-10-04
- **Deciders:** Abdelrahman (sole developer)
- **Related:** OD-001 (closed), [ADR-0002](0002-module-and-architecture-strategy.md), [Component Architecture](../03-architecture/component-architecture.md), RISK-016

## Context

Android identifies an app by its application ID. Google Play binds a listing to that ID at the first upload, and it can never be changed afterwards: a different ID is a different app with no update path, reviews, or install base. The Kotlin root package and each module's Gradle `namespace` also need a stable, collision-free prefix.

## Decision

| Item | Value |
|---|---|
| Application ID | `com.teckflame.netmeter` (*2026-10-21: `com.teckflame.netlucid` from 0.95.1, before the first upload, [ADR-0021](0021-v0.95.1-netlucid-application-id.md); the rows below stay*) |
| Kotlin root package / `:app` Gradle namespace | `com.teckflame.netmeter` |
| Module namespaces and packages | `com.teckflame.netmeter.<area>`, for example `com.teckflame.netmeter.core.domain`, `com.teckflame.netmeter.feature.dashboard` |
| Owning domain | `teckflame.com`, owned by Abdelrahman (sole developer) |

**Why the reverse company domain.** Reverse-DNS naming of a domain the publisher controls is the Android and Java convention. It makes collisions with other publishers practically impossible, and it shows who publishes the app. Using a domain Abdelrahman (sole developer) controls avoids claiming a name that belongs to someone else.

**Permanence.** The application ID is permanent once the first build is uploaded to any Google Play track, including internal testing. Before that first upload it can still be changed, at the cost of renaming packages. After it, it cannot.

**Domain renewal.** `teckflame.com` must be set to renew automatically, with a valid payment method and current registrar contact details. Losing the domain would not break the app, but it would let someone else register the domain the ID is based on. It would also cost the Play developer website and the privacy-policy host if those are placed on it (OD-006, OD-011).

## Alternatives considered

| Option | Why not chosen |
|---|---|
| A name not based on an owned domain | Risk of collisions and of implying an affiliation that does not exist. |
| A personal or GitHub-based namespace (for example `io.github.<user>`) | Ties the permanent ID to an account name instead of the publishing organisation's domain. |

## Consequences

- **Positive:** Permanent, collision-free identity that matches the owner's domain. The docs no longer need placeholders.
- **Negative / costs:** The domain must be maintained for the life of the app.
- **Follow-up actions:**
  - Use the ID and namespaces in the V0.1 project initialisation.
  - The AndroidX self-permission on the manifest allowlist is `com.teckflame.netmeter.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
  - Confirm that automatic renewal is enabled for `teckflame.com`.

## Revisit when

Not before the first Play upload. After that, this decision cannot be revisited.
