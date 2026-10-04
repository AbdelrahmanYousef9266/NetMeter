# Third-Party Dependency Policy and Register

> **Status:** Living · **Owner:** Privacy & security reviewer · **Last updated:** 2026-10-04

## Policy

1. **Justify.** Every dependency (library, Gradle plugin, annotation processor, CI action) is added only with a written reason in this register. NFR-COMPLY-003.
2. **No data collection.** A dependency must not collect, transmit, or store user data, and must not require network access or Google Play services. The denylist below is enforced in CI (SEC-CTRL-005).
3. **License.** Allowed: Apache-2.0, MIT, BSD-2/3-Clause, EPL-1.0 (test only). Anything else needs review.
4. **Pinned.** Versions are pinned in `gradle/libs.versions.toml`. Exact versions are recorded at initialisation as the latest stable release at that time.
5. **Reviewed.** Adding or upgrading a dependency triggers a security review and a check that the merged manifest did not change unexpectedly.
6. **Prefer the platform.** If AndroidX or Kotlin already covers a need, do not add another library.
7. **Licenses screen.** Runtime dependencies appear in the in-app license list (FR-APP-003), maintained by hand because the Google oss-licenses plugin depends on Play services.

## Denylist

| Category | Examples | Reason |
|---|---|---|
| Google Play services and Firebase | `com.google.android.gms:*`, `com.google.firebase:*` (including Crashlytics, Analytics, Remote Config) | Telemetry and Play services dependency. |
| Analytics, ads, attribution | Any analytics, ad network, attribution, or mediation SDK | NFR-PRIVACY-002 |
| Crash reporting | Sentry, Bugsnag, ACRA with remote sender, and similar | NFR-PRIVACY-002 |
| HTTP clients | OkHttp, Retrofit, Ktor client, Volley | No internet use. Any exception needs an ADR (from V0.6). |
| oss-licenses plugin | `com.google.android.gms:oss-licenses-plugin` | Play services dependency. |

OkHttp can arrive transitively. The denylist check covers the full resolved runtime classpath, not only direct dependencies.

## Register

Version column: "latest stable at init" means the exact version is chosen and recorded when the Android project is created.

### V0.1 runtime

| Dependency | Purpose | License | Scope | Data/network behaviour | Status |
|---|---|---|---|---|---|
| Kotlin stdlib | Language runtime | Apache-2.0 | runtime | None | Approved |
| kotlinx-coroutines-core / -android | Async and Flow | Apache-2.0 | runtime | None | Approved |
| kotlinx-serialization-json | Type-safe navigation routes only | Apache-2.0 | runtime | None | Approved |
| androidx.core:core-ktx | Platform helpers | Apache-2.0 | runtime | None. May add a signature-level self-permission to the manifest, which is on the CI permission allowlist. | Approved |
| androidx.activity:activity-compose | Compose host, edge-to-edge, back handling | Apache-2.0 | runtime | None | Approved |
| Compose BOM: ui, foundation, material3, ui-tooling-preview | UI toolkit | Apache-2.0 | runtime | None. Pulls in ProfileInstaller, whose `DUMP`-protected receiver is on the CI exported-component allowlist. | Approved |
| androidx.compose.ui:ui-tooling | Previews | Apache-2.0 | debug only | None | Approved |
| material-icons-extended | Extra icons | Apache-2.0 | runtime | None | **Optional.** Decide at init. Importing only the needed vector icons is preferred because the artifact is large. |
| lifecycle-viewmodel-compose, lifecycle-runtime-compose | ViewModel and lifecycle-aware collection | Apache-2.0 | runtime | None | Approved |
| navigation-compose | Navigation | Apache-2.0 | runtime | None | Approved |
| Hilt: hilt-android, hilt-compiler (KSP), hilt-navigation-compose | Dependency injection | Apache-2.0 | runtime / build | None | Approved ([ADR-0003](../08-decisions/0003-hilt-dependency-injection.md)) |
| javax.inject | `@Inject` in pure JVM domain module | Apache-2.0 | runtime | None | Approved |

### V0.1 test

| Dependency | Purpose | License | Scope | Status |
|---|---|---|---|---|
| JUnit 4 | Unit test framework | EPL-1.0 | test | Approved |
| kotlinx-coroutines-test | Coroutine testing | Apache-2.0 | test | Approved |
| androidx.test core, runner, ext-junit | Instrumented tests | Apache-2.0 | androidTest | Approved |
| compose ui-test-junit4, ui-test-manifest | Compose UI tests | Apache-2.0 | androidTest / debug | Approved |
| hilt-android-testing | Hilt in instrumented tests | Apache-2.0 | androidTest | Approved |
| Turbine (app.cash.turbine) | Flow assertions | Apache-2.0 | test | **Optional.** Third-party, test only, no runtime footprint. Decide at init. |

### V0.1 build tooling

| Tool | Purpose | License | Status |
|---|---|---|---|
| Android Gradle Plugin | Build | Apache-2.0 | Approved |
| Kotlin Gradle plugin + Compose compiler plugin | Build | Apache-2.0 | Approved |
| KSP | Annotation processing for Hilt | Apache-2.0 | Approved |
| detekt (+ ktlint formatting rules) | Static analysis | Apache-2.0 | Approved |
| Coverage tool (Kover or JaCoCo) | NFR-MAINT-002 | Apache-2.0 / EPL | Choose at init |
| GitHub Actions: checkout, setup-java, Gradle setup, wrapper validation | CI | MIT / Apache-2.0 | Approved. Pinned by commit SHA. |

### Deferred

| Dependency | Version | Reason | Status |
|---|---|---|---|
| Room | V0.4 | Persistence ([ADR-0008](../08-decisions/0008-room-deferred-until-persistence.md)) | Planned |
| DataStore (Preferences) | V0.2 | Settings | Planned |
| WorkManager | V0.4 | Retention purge | Planned |
| SQLCipher | V0.4 | Only if OD-002 selects it | Open |
