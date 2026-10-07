# ADR-0008: Room Deferred Until Persistence Is Needed

- **Status:** Accepted; implemented by [ADR-0014](0014-v0.4-persistence.md) (2026-10-07), which chooses Room 3, file-based encryption only (OD-002), and no WorkManager purge
- **Date:** 2026-10-04
- **Deciders:** Abdelrahman (sole developer)
- **Related:** NFR-MAINT-006, OD-002, [Roadmap V0.4](../07-release/roadmap.md#v04--traffic-history-and-persistence)

## Context

Room is the intended persistence library. V0.1 to V0.3 store no structured data. V0.2 settings use DataStore. Adding Room early would add a schema, KSP processing, migration obligations, and an encryption decision without any data to store.

## Decision

Room is added in V0.4, in a new `:core:database` module, when traffic history is introduced. It will be added with exported schemas, migration tests, a `Clock` abstraction for time-based logic, retention purge, and the encryption approach chosen in OD-002.

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Add Room in V0.1 to "prepare" | No current purpose. Creates a schema to migrate later. |
| SQLDelight or another database | Room is the AndroidX standard with good Kotlin and Flow support and migration testing. |

## Consequences

- **Positive:** Smaller V0.1. The schema is designed with real requirements in hand.
- **Negative / costs:** V0.4 carries the persistence setup work.

## Revisit when

A requirement before V0.4 needs structured persistence.
