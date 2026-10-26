# Third-Party Dependency Policy and Register

> **Status:** Living · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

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

Versions are the latest stable releases verified on 2026-10-04 and recorded in the [V0.1 Implementation Plan](../07-release/v0.1-implementation-plan.md#1-toolchain-and-versions). The version catalog `gradle/libs.versions.toml` is authoritative.

**V0.1 release check (2026-10-04, build-order step 15):** every version below is the version Gradle actually resolves, taken from `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` (the same report CI uploads as `release-runtime-dependencies.txt`) and from the test runtime classpaths. Two register rows were corrected by this check: `androidx.core:core-ktx` resolves to 1.18.0 and is only transitive (it is not declared directly), and `kotlinx-serialization-json` is not on the classpath at all (navigation uses `kotlinx-serialization-core` 1.7.3).

### V0.1 runtime

| Dependency | Version | Purpose | License | Scope | Data/network behaviour | Status |
|---|---|---|---|---|---|---|
| Kotlin stdlib | 2.4.20 | Language runtime | Apache-2.0 | runtime | None | Approved |
| kotlinx-coroutines-core / -android | 1.11.0 | Async and Flow | Apache-2.0 | runtime | None | Approved |
| kotlinx-serialization-core | 1.7.3 (resolved; transitive through navigation-compose, not declared directly) | Type-safe navigation routes only. The serialization Gradle plugin generates the route serializers. | Apache-2.0 | runtime | None | Approved |
| ~~kotlinx-serialization-json~~ | — | Listed before implementation, never added. Not on the release runtime classpath (checked 2026-10-04). | — | — | — | **Not used** |
| androidx.core:core, core-ktx | 1.18.0 (resolved; transitive through Activity, Lifecycle, and Compose, not declared directly) | Platform helpers | Apache-2.0 | runtime | None. Adds the signature-level self-permission `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which is on the CI permission allowlist. | Approved |
| androidx.activity:activity-compose | 1.13.0 | Compose host, edge-to-edge, back handling | Apache-2.0 | runtime | None | Approved |
| Compose BOM: ui, foundation, material3, ui-tooling-preview | BOM 2026.09.00 → Compose UI, foundation, runtime, animation 1.12.1; material3 1.4.0 | UI toolkit | Apache-2.0 | runtime | None. Pulls in ProfileInstaller, whose `DUMP`-protected receiver is on the CI exported-component allowlist. | Approved |
| androidx.compose.ui:ui-tooling | 1.12.1 (from BOM) | Previews | Apache-2.0 | debug only | None | Approved |
| lifecycle-viewmodel-compose, lifecycle-runtime-compose | 2.11.0 | ViewModel and lifecycle-aware collection | Apache-2.0 | runtime | None | Approved |
| navigation-compose | 2.10.2 | Navigation | Apache-2.0 | runtime | None | Approved |
| Hilt: hilt-android, hilt-compiler (KSP) | 2.60.1 | Dependency injection | Apache-2.0 | runtime / build | None | Approved ([ADR-0003](../08-decisions/0003-hilt-dependency-injection.md)) |
| androidx.hilt:hilt-lifecycle-viewmodel-compose | 1.4.0 | `hiltViewModel()` for Compose. Replaces hilt-navigation-compose, from which this API moved in androidx.hilt 1.3.0. | Apache-2.0 | runtime | None | Approved (2026-10-04) |
| javax.inject | 1 | `@Inject` in pure JVM domain module | Apache-2.0 | runtime | None | Approved |
| androidx.startup:startup-runtime | 1.2.0 | Declared directly because the app manifest references `InitializationProvider` to remove the EmojiCompat initializer (PRIV-CTRL-011). Previously transitive (1.1.1). | Apache-2.0 | runtime | None | Approved (2026-10-04, as part of the EmojiCompat decision) |
| Material Symbols (vector drawables copied into `:core:designsystem`) | downloaded 2026-10-04 (later additions dated in the notices); 17 icons listed in `core/designsystem/THIRD_PARTY_NOTICES.md` (V0.96: `tune`, `list_alt`, `smartphone`, `category`, `download` added; `privacy_tip`, `notifications`, `lock` removed) | Icons. Only the icons used are copied, as Android vector drawables. | Apache-2.0 | runtime (bundled asset) | None. Static files, no code. | Approved (2026-10-04). Must appear in the in-app open-source license list. |
| ~~hilt-navigation-compose~~ | — | — | — | — | — | **Replaced** by hilt-lifecycle-viewmodel-compose (2026-10-04) |
| ~~material-icons-extended~~ | — | — | — | — | — | **Not used.** Material Symbols vector drawables chosen (2026-10-04). |

### V0.4 runtime (ADR-0014)

| Dependency | Version | Purpose | License | Scope | Data/network behaviour | Status |
|---|---|---|---|---|---|---|
| androidx.room3:room3-runtime (+ room3-common, transitive) | 3.0.3 | History database in `:core:database` (`api`, because DAO and database types reach `:core:data`) | Apache-2.0 | runtime | Stores DC-3 daily usage in app-private storage (`databases/netmeter.db`). No network. Declares `MultiInstanceInvalidationService`, removed with `tools:node="remove"` (SEC-CTRL-018). | Approved (OD-036, Room spike 2026-10-07) |
| androidx.sqlite:sqlite-framework (+ sqlite, sqlite-async, transitive) | 2.7.1 | `AndroidSQLiteDriver`: Room over Android's built-in SQLite | Apache-2.0 | runtime | None beyond the database file. No native library. | Approved (OD-036) |
| androidx.room3:room3-compiler, Gradle plugin `androidx.room3` | 3.0.3 | KSP code generation; schema export to `core/database/schemas/` | Apache-2.0 | build | None (build time) | Approved (OD-036) |
| androidx.room3:room3-testing | 3.0.3 | `MigrationTestHelper` | Apache-2.0 | androidTest | None | Approved (OD-036) |

| androidx.datastore:datastore-preferences (+ datastore, datastore-core, datastore-preferences-core, -proto, -external-protobuf, datastore-core-okio) | 1.2.1 | Settings file (FR-APP-004, OD-020) in `:core:data` | Apache-2.0, except `datastore-preferences-external-protobuf`: **BSD-3-Clause** (a repackaged copy of Protocol Buffers; its POM and bundled `LICENSE.txt` say so; corrected in V0.4 step 11, 2026-10-08) | runtime | Stores DC-1 settings in `files/datastore/netmeter_settings.preferences_pb`. No network. No manifest entry. | Approved (OD-020) |
| com.squareup.okio:okio (transitive through DataStore) | 3.9.1 | File input and output for DataStore; NetLucid uses `OkioStorage` with `FileSystem.SYSTEM` directly (so writes replace the file atomically on every platform) | Apache-2.0 | runtime | File I/O only. No network (Square's HTTP clients stay denylisted). | **Approved** (Abdelrahman (sole developer), 2026-10-07): Apache-2.0, no networking, required by DataStore. Okio storage kept. |
| org.jetbrains.kotlinx:kotlinx-serialization-json (transitive through DataStore) | 1.7.3 | Used internally by DataStore | Apache-2.0 | runtime | None | **Approved** (Abdelrahman (sole developer), 2026-10-07): Apache-2.0, no networking, required by DataStore. |

Release runtime classpath change (measured in the spike, 2026-10-07): 121 → 131 coordinates with Room; 131 → 147 with DataStore (step 6); `androidx.annotation:annotation-experimental` 1.4.1 → 1.5.0. Notices: `core/database/THIRD_PARTY_NOTICES.md`. The in-app "AndroidX libraries" entry covers both groups and names Room and SQLite.

### V0.1 transitive runtime components

Pulled in by the dependencies above and bundled in the APK. Verified on the release runtime classpath on 2026-10-04. All are Apache-2.0 (checked in each artifact's published POM, or the parent POM for `listenablefuture`) and are covered by the in-app license list. None is on the denylist.

| Component | Pulled in by | License |
|---|---|---|
| Other AndroidX libraries (for example profileinstaller, emoji2, savedstate, collection, annotation) | Compose, Activity, Lifecycle, Navigation | Apache-2.0 |
| com.google.guava:listenablefuture | AndroidX | Apache-2.0 |
| org.jspecify:jspecify | AndroidX, Dagger | Apache-2.0 |
| org.jetbrains:annotations | Kotlin, AndroidX | Apache-2.0 |
| jakarta.inject:jakarta.inject-api | Dagger | Apache-2.0 |
| com.google.code.findbugs:jsr305 | Dagger | Apache-2.0 |
| kotlinx-serialization-core | navigation-compose | Apache-2.0 |

### V0.1 resolved release runtime classpath (exact versions, 2026-10-04)

121 module coordinates, including platform BOMs that contribute no code. Kotlin Multiplatform `-android` / `-jvm` variants share the version of their parent artifact.

| Group | Artifacts | Version |
|---|---|---|
| org.jetbrains.kotlin | kotlin-stdlib | 2.4.20 |
| org.jetbrains.kotlinx | kotlinx-coroutines-core, -android (+ BOM) | 1.11.0 |
| org.jetbrains.kotlinx | kotlinx-serialization-core (+ BOM) | 1.7.3 |
| com.google.dagger | dagger, dagger-lint-aar, hilt-android, hilt-core | 2.60.1 |
| javax.inject | javax.inject | 1 |
| jakarta.inject | jakarta.inject-api | 2.0.1 |
| com.google.code.findbugs | jsr305 | 3.0.2 |
| com.google.guava | listenablefuture | 1.0 |
| org.jspecify | jspecify | 1.0.0 |
| org.jetbrains | annotations | 23.0.0 |
| androidx.compose (BOM) | compose-bom | 2026.09.00 |
| androidx.compose.ui / foundation / runtime / animation / material | ui, ui-geometry, ui-graphics, ui-text, ui-unit, ui-util, ui-tooling-preview, foundation, foundation-layout, runtime, runtime-annotation, runtime-retain, runtime-saveable, animation, animation-core, material-ripple | 1.12.1 |
| androidx.compose.material3 | material3 | 1.4.0 |
| androidx.activity | activity, activity-ktx, activity-compose | 1.13.0 |
| androidx.lifecycle | lifecycle-common, -common-java8, -livedata, -livedata-core, -livedata-core-ktx, -process, -runtime, -runtime-ktx, -runtime-compose, -viewmodel, -viewmodel-ktx, -viewmodel-compose, -viewmodel-savedstate | 2.11.0 |
| androidx.navigation | navigation-common, navigation-runtime, navigation-compose | 2.10.2 |
| androidx.navigationevent | navigationevent, navigationevent-compose | 1.1.2 |
| androidx.hilt | hilt-lifecycle-viewmodel, hilt-lifecycle-viewmodel-compose | 1.4.0 |
| androidx.savedstate | savedstate, savedstate-ktx, savedstate-compose | 1.5.0 |
| androidx.core | core, core-ktx | 1.18.0 |
| androidx.core | core-viewtree | 1.0.0 |
| androidx.startup | startup-runtime | 1.2.0 |
| androidx.profileinstaller | profileinstaller | 1.4.0 |
| androidx.emoji2 | emoji2 (its initializer is removed, PRIV-CTRL-011) | 1.4.0 |
| androidx.window | window, window-core | 1.5.0 |
| androidx.fragment | fragment | 1.5.1 |
| androidx.collection | collection, collection-ktx | 1.5.0 |
| androidx.annotation | annotation | 1.9.1 |
| androidx.annotation | annotation-experimental | 1.4.1 |
| androidx.arch.core | core-common, core-runtime | 2.2.0 |
| androidx.tracing | tracing | 1.2.0 |
| androidx.graphics | graphics-path | 1.0.1 |
| androidx.concurrent | concurrent-futures | 1.1.0 |
| androidx.versionedparcelable | versionedparcelable | 1.1.1 |
| androidx.autofill, androidx.customview (customview, customview-poolingcontainer), androidx.interpolator, androidx.loader, androidx.viewpager | one artifact each | 1.0.0 |

### In-app license list check (TC-V01-016, FR-APP-003, 2026-10-04)

The hand-maintained list in `feature/settings/src/main/kotlin/com/teckflame/netmeter/feature/settings/license/OpenSourceLicense.kt` has 11 entries (V0.4): all Apache-2.0 except Protocol Buffers (BSD-3-Clause). Every group on the release runtime classpath above maps to exactly one entry, and every entry maps to at least one bundled component:

| In-app entry | Covers |
|---|---|
| AndroidX libraries | every `androidx.*` group above |
| Dagger and Hilt | com.google.dagger |
| Kotlin standard library | org.jetbrains.kotlin |
| kotlinx.coroutines | org.jetbrains.kotlinx coroutines |
| kotlinx.serialization | org.jetbrains.kotlinx serialization |
| javax.inject | javax.inject |
| Guava ListenableFuture | com.google.guava:listenablefuture |
| Okio (added 2026-10-07, V0.4 step 6) | com.squareup.okio |
| Protocol Buffers (added 2026-10-08, V0.4 step 11; BSD 3-Clause License with Google's copyright line) | androidx.datastore:datastore-preferences-external-protobuf (repackaged Protocol Buffers) |
| Annotation libraries | org.jspecify, org.jetbrains:annotations, jakarta.inject, com.google.code.findbugs:jsr305 |
| Material Symbols | icons bundled in `:core:designsystem` (not a Maven dependency) |

**Result: no missing entry and no extra entry.** The list is grouped by project, not one line per artifact. The instrumented test `licenseListCoversEveryBundledComponent` (strengthened 2026-10-04) asserts these exact 9 names in this order, each under the Apache License 2.0. It cannot see the classpath, so this manual comparison must still be repeated after any dependency change, and the test updated with it.

**V0.4 license check (step 11, 2026-10-08).** The release runtime classpath of 0.4.0 was compared with 0.3.0's (both resolved with `:app:dependencies --configuration releaseRuntimeClasspath`, 0.3.0 from `git archive v0.3.0`): 122 → 148 coordinates. Added: Room 3.0.3 (4), AndroidX SQLite 2.7.1 (6), DataStore 1.2.1 (13), Okio 3.9.1 (2), kotlinx-serialization-json 1.7.3 (2), and `annotation-experimental` 1.4.1 → 1.5.0; nothing else. The license in each added module's POM: Apache-2.0 for all except `androidx.datastore:datastore-preferences-external-protobuf`, which is **BSD-3-Clause**. That component was registered as Apache-2.0 and had no in-app entry; both are corrected (the in-app list now has "Protocol Buffers" with the BSD 3-Clause License text from the artifact's `LICENSE.txt`, preceded by Protocol Buffers' copyright line "Copyright 2008 Google Inc. All rights reserved.", since the bundled text has none). The artifact's `LICENSE.txt` is also packaged in the APK under `META-INF/`. The test `licenseListCoversEveryBundledComponent` now expects 11 entries and the BSD license for Protocol Buffers. All approved; no new dependency.

**V0.5 dependency and license check (step 14, 2026-10-10).** The release runtime classpath 0.4.0 → now (both resolved with `:app:dependencies --configuration releaseRuntimeClasspath`; 0.4.0 from `git archive v0.4.0`): 147 → 147 external coordinates, **none added, removed, or changed**; the only difference is the two new project modules `:feature:appsecurity` and `:feature:privacy`. No new third-party component, so no new license; the in-app list keeps its 11 entries and the release dependency denylist check passes.

**V0.6 dependency and license check (step 9, 2026-10-11).** The release runtime classpath 0.5.0 → now (both resolved with `:app:dependencies --configuration releaseRuntimeClasspath`; 0.5.0 from `git archive v0.5.0`): 147 → 147 external coordinates, **none added, removed, or changed**; the only difference is the new project module `:feature:networksecurity`. The version catalog and the in-app license source are unchanged since `v0.5.0`: no new third-party component, so no new license; the in-app list keeps its 11 entries and the release dependency denylist check passes. No HTTP client or network library (denylist) was added: V0.6 has no `INTERNET` (OD-056).

### V0.1 test

| Dependency | Version | Purpose | License | Scope | Status |
|---|---|---|---|---|---|
| JUnit 4 | 4.13.2 | Unit test framework | EPL-1.0 | test | Approved |
| kotlinx-coroutines-test | 1.11.0 | Coroutine testing | Apache-2.0 | test | Approved |
| androidx.test core, runner / ext-junit | 1.7.0, 1.7.0 / 1.3.0 (core is transitive) | Instrumented tests | Apache-2.0 | androidTest | Approved |
| compose ui-test-junit4, ui-test-manifest | 1.12.1 (from BOM) | Compose UI tests | Apache-2.0 | androidTest / debug | Approved |
| hilt-android-testing | 2.60.1 | Hilt in instrumented tests | Apache-2.0 | androidTest | Approved |
| Turbine (app.cash.turbine) | 1.2.1 | Flow assertions | Apache-2.0 | test | Approved (2026-10-04). Third-party, test only, no runtime footprint. |

Transitive test-only components (not in the APK): androidx.test:monitor 1.8.0, androidx.test:annotation 1.0.1, androidx.test.services:storage 1.6.0, Espresso core and idling-resource 3.7.0 (Apache-2.0; constrained from 3.5.0 in V0.95 step 3 for API 37, owner-approved 2026-10-17); Hamcrest 1.3 (BSD-3-Clause), pulled in by JUnit 4.

### V0.1 build tooling

| Tool | Version | Purpose | License | Status |
|---|---|---|---|---|
| Gradle (wrapper) | 9.8.1 (from 9.8.0, 2026-10-08, V0.5 step 1; `distributionSha256Sum` `dce76f55f8e251a3a1f130eb120f30b3d271de2b76c9b0729d316b5a1b6dc01f` and wrapper JAR SHA-256 `3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98`, both as published on https://gradle.org/release-checksums/) | Build | Apache-2.0 | Approved |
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

- **Why:** The stable detekt line (1.23.8) is certified only for Kotlin 2.0.21 and AGP 8.8. The 2.0 line is the only one built for Kotlin 2.4 and AGP 9. Abdelrahman (sole developer) approved 2.0.0-alpha.6 on 2026-10-04.
- **Scope:** Build-time only. It is not packaged in the app and has no runtime or data footprint.
- **Conditions:**
  - The version is pinned exactly.
  - If detekt causes CI failures unrelated to NetLucid's code, work stops and the failure is reported to Abdelrahman (sole developer). Nobody works around it silently.
  - Fallback, which needs approval by Abdelrahman (sole developer): ktlint plus Android Lint, with an amendment to NFR-MAINT-001.
- **Exit:** Move to the first stable detekt 2.x release.

### Deferred

| Dependency | Version | Reason | Status |
|---|---|---|---|
| Room | V0.4 | Persistence ([ADR-0008](../08-decisions/0008-room-deferred-until-persistence.md)) | Planned |
| DataStore (Preferences) | V0.2 | Settings | Planned |
| WorkManager | — | — | **Not used, not planned:** V0.4 runs the purge at app open (OD-034, ADR-0014); V0.9 has no background work (OD-088, [ADR-0019](../08-decisions/0019-v0.9-baseline-without-notifications.md)) |
| SQLCipher | V0.4 | Only if OD-002 selects it | Open |
