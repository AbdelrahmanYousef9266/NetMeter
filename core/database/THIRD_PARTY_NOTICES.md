# Third-Party Notices: `:core:database`

*Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

Libraries this module adds to NetLucid (ADR-0014, OD-036). All are AndroidX libraries by The Android Open Source Project, licensed under the **Apache License 2.0** (https://www.apache.org/licenses/LICENSE-2.0). Register entries: `docs/04-security-privacy/third-party-dependencies.md` ("V0.4 runtime"). In-app attribution: the "AndroidX libraries" entry of the open-source licenses list on About & Privacy (UI-SCR-003), which names Room and SQLite.

## Shipped in the app (release runtime classpath)

| Library | Coordinates | Version | Purpose |
|---|---|---|---|
| Room 3 runtime | `androidx.room3:room3-runtime` (`-android`) | 3.0.3 | Database, DAOs, transactions, migrations |
| Room 3 common | `androidx.room3:room3-common` (`-jvm`) | 3.0.3 | Room annotations and shared types (transitive) |
| AndroidX SQLite | `androidx.sqlite:sqlite` (`-android`) | 2.7.1 | SQLite driver API (transitive) |
| AndroidX SQLite async | `androidx.sqlite:sqlite-async` (`-android`) | 2.7.1 | Coroutine connection API (transitive) |
| AndroidX SQLite framework | `androidx.sqlite:sqlite-framework` (`-android`) | 2.7.1 | `AndroidSQLiteDriver`: Android's built-in SQLite, no native library |

Also raised by these libraries: `androidx.annotation:annotation-experimental` 1.4.1 → 1.5.0 (Apache License 2.0).

## Build and test only (not in the app)

| Library | Coordinates | Version | Scope |
|---|---|---|---|
| Room 3 compiler | `androidx.room3:room3-compiler` | 3.0.3 | KSP code generation |
| Room 3 Gradle plugin | `androidx.room3` | 3.0.3 | Schema export to `core/database/schemas/` |
| Room 3 testing | `androidx.room3:room3-testing` | 3.0.3 | `MigrationTestHelper` (androidTest) |

## Manifest

`androidx.room3:room3-runtime` declares `androidx.room3.MultiInstanceInvalidationService`. It is removed with `tools:node="remove"` in this module's manifest (SEC-CTRL-018); the merged release manifest is unchanged.
