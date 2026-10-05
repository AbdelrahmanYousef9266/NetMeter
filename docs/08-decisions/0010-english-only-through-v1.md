# ADR-0010: English Only Through V1.0

- **Status:** Accepted
- **Date:** 2026-10-04
- **Deciders:** Abdelrahman (sole developer)
- **Related:** NFR-L10N-001, TC-V01-029

## Context

Translation and localisation testing multiply the cost of every user-facing change. NetMeter's security and privacy wording is especially sensitive (see the [language rules](../05-design/design-principles.md#language-rules)), and each translation would need the same careful review.

## Decision

NetMeter V1.0 supports English only. All user-facing strings are still kept in Android string resources, as normal Android practice requires. No further localisation infrastructure, language selection, or translation work is planned before V1.0.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Ship additional languages at V1.0 | Cost and review burden before the product is proven. |
| Hard-code strings | Prevents future localisation and violates Android lint rules. |

## Consequences

- **Positive:** Lower cost per change. One reviewed wording set.
- **Negative / costs:** Smaller audience at launch.

## Revisit when

After V1.0, based on demand.
