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

Versions are the latest stable releases verified on 2026-10-04 and recorded in the [V0.1 Implementation Plan](../07-release/v0.1-implementation-plan.md#1-toolchain-and-versions). The version catalog `gradle/libs.versions.toml` is authoritative once it exists.

### V0.1 runtime

| Dependency | Version | Purpose | License | Scope | Data/network behaviour | Status |
|---|---|---|---|---|---|---|
| Kotlin stdlib | 2.4.20 | Language runtime | Apache-2.0 | runtime | None | Approved |
| kotlinx-coroutines-core / -android | 1.11.0 | Async and Flow | Apache-2.0 | runtime | None | Approved |
| kotlinx-serialization-json | 1.11.0 | Type-safe navigation routes only | Apache-2.0 | runtime | None | Approved |
| androidx.core:core-ktx | 1.19.1 | Platform helpers | Apache-2.0 | runtime | None. May add a signature-level self-permission to the manifest, which is on the CI permission allowlist. | Approved |
| androidx.activity:activity-compose | 1.13.0 | Compose host, edge-to-edge, back handling | Apache-2.0 | runtime | None | Approved |
| Compose BOM: ui, foundation, material3, ui-tooling-preview | BOM 2026.09.00 | UI toolkit | Apache-2.0 | runtime | None. Pulls in ProfileInstaller, whose `DUMP`-protected receiver is on the CI exported-component allowlist. | Approved |
| androidx.compose.ui:ui-tooling | from BOM | Previews | Apache-2.0 | debug only | None | Approved |
| lifecycle-viewmodel-compose, lifecycle-runtime-compose | 2.11.0 | ViewModel and lifecycle-aware collection | Apache-2.0 | runtime | None | Approved |
| navigation-compose | 2.10.2 | Navigation | Apache-2.0 | runtime | None | Approved |
| Hilt: hilt-android, hilt-compiler (KSP) | 2.60.1 | Dependency injection | Apache-2.0 | runtime / build | None | Approved ([ADR-0003](../08-decisions/0003-hilt-dependency-injection.md)) |
| androidx.hilt:hilt-lifecycle-viewmodel-compose | 1.4.0 | `hiltViewModel()` for Compose. Replaces hilt-navigation-compose, from which this API moved in androidx.hilt 1.3.0. | Apache-2.0 | runtime | None | Approved (2026-10-04) |
| javax.inject | 1 | `@Inject` in pure JVM domain module | Apache-2.0 | runtime | None | Approved |
| androidx.startup:startup-runtime | 1.2.0 | Declared directly because the app manifest references `InitializationProvider` to remove the EmojiCompat initializer (PRIV-CTRL-011). Previously transitive (1.1.1). | Apache-2.0 | runtime | None | Approved (2026-10-04, as part of the EmojiCompat decision) |
| Material Symbols (vector drawables copied into `:core:designsystem`) | downloaded 2026-10-04; 12 icons listed in `core/designsystem/THIRD_PARTY_NOTICES.md` | Icons. Only the icons used are copied, as Android vector drawables. | Apache-2.0 | runtime (bundled asset) | None. Static files, no code. | Approved (2026-10-04). Must appear in the in-app open-source license list. |
| ~~hilt-navigation-compose~~ | — | — | — | — | — | **Replaced** by hilt-lifecycle-viewmodel-compose (2026-10-04) |
| ~~material-icons-extended~~ | — | — | — | — | — | **Not used.** Material Symbols vector drawables chosen (2026-10-04). |

### V0.1 transitive runtime components

Pulled in by the dependencies above and bundled in the APK. Verified on the release runtime classpath on 2026-10-04. All are Apache-2.0 and are covered by the in-app license list. None is on the denylist.

| Component | Pulled in by | License |
|---|---|---|
| Other AndroidX libraries (for example profileinstaller, emoji2, savedstate, collection, annotation) | Compose, Activity, Lifecycle, Navigation | Apache-2.0 |
| com.google.guava:listenablefuture | AndroidX | Apache-2.0 |
| org.jspecify:jspecify | AndroidX, Dagger | Apache-2.0 |
| org.jetbrains:annotations | Kotlin, AndroidX | Apache-2.0 |
| jakarta.inject:jakarta.inject-api | Dagger | Apache-2.0 |
| com.google.code.findbugs:jsr305 | Dagger | Apache-2.0 |
| kotlinx-serialization-core | navigation-compose | Apache-2.0 |

### V0.1 test

| Dependency | Version | Purpose | License | Scope | Status |
|---|---|---|---|---|---|
| JUnit 4 | 4.13.2 | Unit test framework | EPL-1.0 | test | Approved |
| kotlinx-coroutines-test | 1.11.0 | Coroutine testing | Apache-2.0 | test | Approved |
| androidx.test core, runner / ext-junit | 1.7.0 / 1.3.0 | Instrumented tests | Apache-2.0 | androidTest | Approved |
| compose ui-test-junit4, ui-test-manifest | from BOM | Compose UI tests | Apache-2.0 | androidTest / debug | Approved |
| hilt-android-testing | 2.60.1 | Hilt in instrumented tests | Apache-2.0 | androidTest | Approved |
| Turbine (app.cash.turbine) | 1.2.1 | Flow assertions | Apache-2.0 | test | Approved (2026-10-04). Third-party, test only, no runtime footprint. |

### V0.1 build tooling

| Tool | Version | Purpose | License | Status |
|---|---|---|---|---|
| Gradle (wrapper) | 9.8.0 | Build | Apache-2.0 | Approved |
| Android Gradle Plugin | 9.4.1 | Build. Kotlin support is built in, so `org.jetbrains.kotlin.android` is not applied. | Apache-2.0 | Approved |
| Kotlin Gradle plugin (JVM modules) + Compose compiler plugin | 2.4.20 | Build | Apache-2.0 | Approved |
| kotlinx-serialization Gradle plugin | 2.4.20 | Generates serializers for type-safe navigation routes | Apache-2.0 | Approved (2026-10-04) |
| KSP | 2.3.12 | Annotation processing for Hilt | Apache-2.0 | Approved |
| Hilt Gradle plugin (`com.google.dagger.hilt.android`) | 2.60.1 | Hilt bytecode transform and aggregation | Apache-2.0 | Approved (2026-10-04) |
| detekt (`dev.detekt`) with ktlint wrapper rules | **2.0.0-alpha.6** | Static analysis (NFR-MAINT-001) | Apache-2.0 | Approved as a **pre-release exception** (see below) |
| JaCoCo | bundled with Gradle and AGP | Coverage reports and thresholds (NFR-MAINT-002) | EPL-2.0 | Approved (2026-10-04). Chosen over Kover. No extra plugin needed. |
| GitHub Actions: checkout, setup-java, gradle/actions (setup-gradle, wrapper validation) | v7.0.1, v6.0.1, v6.4.0 | CI | MIT | Approved. Pinned by commit SHA. |
| GitHub Action: actions/upload-artifact | v7.0.1 | Uploads merged manifest, dependency report, test reports | MIT | Approved (2026-10-04). Pinned by commit SHA. |
| GitHub Action: reactivecircus/android-emulator-runner | v2.38.0 | Instrumented tests on emulators in CI | Apache-2.0 | Approved (2026-10-04). Pinned by commit SHA. |

### Pre-release exception: detekt 2.0.0-alpha.6

- **Why:** The stable detekt line (1.23.8) is certified only for Kotlin 2.0.21 and AGP 8.8. The 2.0 line is the only one built for Kotlin 2.4 and AGP 9. The project owner approved 2.0.0-alpha.6 on 2026-10-04.
- **Scope:** Build-time only. It is not packaged in the app and has no runtime or data footprint.
- **Conditions:**
  - The version is pinned exactly.
  - If detekt causes CI failures unrelated to NetMeter's code, work stops and the failure is reported to the project owner. Nobody works around it silently.
  - Fallback, which needs project-owner approval: ktlint plus Android Lint, with an amendment to NFR-MAINT-001.
- **Exit:** Move to the first stable detekt 2.x release.

### Deferred

| Dependency | Version | Reason | Status |
|---|---|---|---|
| Room | V0.4 | Persistence ([ADR-0008](../08-decisions/0008-room-deferred-until-persistence.md)) | Planned |
| DataStore (Preferences) | V0.2 | Settings | Planned |
| WorkManager | V0.4 | Retention purge | Planned |
| SQLCipher | V0.4 | Only if OD-002 selects it | Open |
