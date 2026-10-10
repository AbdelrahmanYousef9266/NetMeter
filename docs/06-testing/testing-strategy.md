# Testing Strategy

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-09

This strategy applies to every version. Each version has its own test plan; the first is the [V0.1 Test Plan](v0.1-test-plan.md). Test IDs follow `TC-V<ver>-nnn` (see the [SRS](../02-requirements/system-requirements-specification.md#3-requirement-identifiers)).

## 1. Test levels

| Level | Location | Runs on | Scope | Tools |
|---|---|---|---|---|
| Unit (JVM) | `src/test` | JVM in CI | Domain models, use cases, repositories with fake sources, ViewModels, detection rules, mappers | JUnit 4, kotlinx-coroutines-test, Turbine |
| UI (instrumented) | `src/androidTest` | Emulator | Compose screens, navigation, accessibility semantics | Compose UI test, AndroidX Test, Hilt testing |
| Integration (instrumented) | `src/androidTest` | Emulator / device | Room DAOs and migrations (V0.4+), Android-API data sources against the real platform | AndroidX Test |
| Architecture | Gradle checks | CI | Module dependency rules, pure-JVM modules | Gradle build, custom check task |
| Privacy and security | CI scripts + instrumented | CI / emulator | Merged manifest, exported components, dependency denylist, no-network behaviour | Scripts over merged manifest and dependency report |
| Manual / exploratory | — | Device matrix | Edge-to-edge, predictive back, TalkBack, font scale, OEM behaviour | Checklists in each test plan |
| Performance and battery | — | Reference device | NFR-PERF, NFR-BATTERY | Macrobenchmark (V0.95), Battery Historian / system battery stats |

## 2. Principles

- **Fakes over mocks.** Shared fakes of repository interfaces live in `:core:testing`. Mocking libraries are not added unless an ADR justifies one.
- **Test through public behaviour.** ViewModel tests assert emitted `UiState`, not internal calls.
- **Deterministic time and threads.** Injected dispatchers and, from V0.3, an injected `Clock`.
- **Table-driven detection tests.** Each detection rule (V0.5+) has a table of evidence inputs and expected classification, evidence level, and explanation keys. The Finding model invariants have dedicated tests.
- **Golden explanation tests.** Generated explanation text is compared against approved text (V0.7) and checked against the [language rules](../05-design/design-principles.md#language-rules).
- **Every Must requirement has at least one test** in the [Traceability Matrix](../02-requirements/traceability-matrix.md) before its version is done.

## 3. Coverage targets

From NFR-MAINT-002: at least 80% line coverage for domain and ViewModel code, and at least 90% for `:core:detection`. Coverage is reported in CI. UI code has no line-coverage target and is covered by UI tests of each state.

## 4. Device and API matrix

| Tier | API levels | When |
|---|---|---|
| CI emulators | 29, 33, 36 (NFR-COMPAT-003) | API 36 on every pull request and every push to `main`. API 29 and 33 only on the weekly scheduled run (Mondays 06:17 UTC) and on manual runs (`workflow_dispatch`), to stay within the CI-minutes budget (OD-012). x86_64 images, Pixel 6 profile: AOSP Automated Test Device (`aosp_atd`) for API 36; Google APIs (`google_apis`) for API 29, which has no ATD image, and for API 33. The API 33 `aosp_atd` emulator exited during start-up on the GitHub runner in the weekly run of 2026-10-04 (KVM usable, no out-of-memory, no crash report), while `google_apis` boots on the same runner, so API 33 was moved back to the known-good `google_apis` image. **Runner disk:** the manual run of 2026-10-06 failed on API 29 and 33 with "Timeout waiting for emulator to boot"; the real cause was too little free disk on the runner (7.2 GB and 2.2 GB) for the emulator's 6 GiB data partition (RISK-024). The instrumented job therefore removes large preinstalled toolchains it never uses (.NET, Haskell, Swift, Android NDK, CodeQL, Docker images) and prints the space freed, sets the data partition to 4096 MiB by editing the AVD's `config.ini` in the action's `pre-emulator-launch-script` (the action's `disk-size` input did not take effect: the profile's own value came first), and fails with a clear "Not enough disk for the emulator" error before the emulator starts if less than 10 GB is free, and again just before launch if less than 1.2 times the partition plus 1 GB is free. **System image (V0.5 step 9b, RISK-051):** the job installs the image itself before the emulator runner, with `sdkmanager --verbose`, up to 3 attempts, removing partial downloads between attempts and printing the installed revision; the manual runs of 2026-10-09 had failed in the runner's own API 33 download ("Error on ZipFile unknown archive") while the package on Google's repository is intact (revision 17, SHA-1 checked), so API 33 stays on `google_apis`. **Emulator readiness (V0.5 step 9c, RISK-052):** after the pre-build the job stops the Gradle and Kotlin compile daemons (memory printed before and after), and the test script first runs `.github/scripts/wait-for-emulator.sh`: three checks in a row, 5 s apart (boot completed, API level equals the matrix level, `pm path android`, an `am broadcast` that nobody receives), at most 300 s, otherwise a clear error. On 2026-10-09 the first module was skipped with "Unknown API Level" because the Android Gradle plugin's property read timed out while the just-booted system was still settling. The first test command (all modules except `:core:data`) runs with `--continue`, so one module's failure no longer stops the others' tests; the job still fails if any module fails (both exit codes are checked). KVM is required: the job checks it before the emulator starts and fails with a clear message if it is missing, and prints emulator diagnostics on any failure. Defined in `.github/workflows/ci.yml`. |
| Extended emulators | 31, 34, 35 | From V0.2, as manual CI runs only (OD-022, decided 2026-10-05). Revisit at V0.95. |
| Physical devices | At least one Pixel and one non-Pixel OEM device (Samsung preferred). Available: Samsung Galaxy S22 Ultra (SM-S908U), Android 16 / One UI 8, used as the API 36 physical test device (One UI Auto Blocker must be disabled for USB testing). | From V0.1. A Pixel device is still open (OD-018). |

## 5. CI gates

Every pull request and push to main (NFR-BUILD-002):

1. Gradle wrapper validation.
2. Build: `assembleDebug` and `assembleRelease` (R8 enabled).
3. Android Lint and detekt. Lint runs with warnings as errors and no baseline. Disabled in every module (from V0.4, RISK-042): the checks whose result depends on what has been published on the internet that day rather than on the repository, namely `AndroidGradlePluginVersion` (a newer AGP or Gradle exists), `GradleDependency` and `NewerVersionAvailable` (a newer library version exists), and `KtxExtensionAvailable` (a `-ktx` artifact exists). Upgrades are deliberate changes through the [dependency register](../04-security-privacy/third-party-dependencies.md), not lint findings. Kept on although their data also comes from outside: the Google Play SDK Index checks (`PlaySdkIndexVulnerability`, `PlaySdkIndexNonCompliant`, `PlaySdkIndexGenericIssues`, `PlaySdkIndexDeprecated`, `OutdatedLibrary`, `RiskyLibrary`) and `ExpiringTargetSdkVersion` / `ExpiredTargetSdkVersion`, because they report a problem with what NetMeter ships. `:app` also disables `OldTargetApi` (ADR-0004, OD-007). The list is in `build-logic` `QualityConfiguration.kt`.
4. JVM unit tests with coverage report.
5. Merged-manifest checks: permission allowlist (SEC-CTRL-001), exported-component allowlist (SEC-CTRL-002), backup and cleartext attributes.
6. Dependency denylist check on the resolved release runtime classpath (SEC-CTRL-005).
7. Module dependency rule check.
8. Package-visibility check on the merged manifest: only the launcher `<queries>` intent (SEC-CTRL-016, from V0.3).
9. Usage-events API check (`verifyNoUsageEventsApi`, PRIV-CTRL-012, from V0.3): production sources must not reference `UsageStatsManager`, `UsageEvents`, `UsageStats`, `queryUsageStats`, `queryEvents`, `queryEventStats`, `queryAndAggregateUsageStats`, or `USAGE_STATS_SERVICE`. Fixture tests prove each rule, as for INTERNET.
10. Component allowlist (SEC-CTRL-017, from V0.4): every activity, service, receiver, and provider in the merged manifest, exported or not, is allowlisted; the Room multi-instance invalidation service and `enableMultiInstanceInvalidation` are banned (SEC-CTRL-018).
11. No silent destructive migration (PRIV-CTRL-013, from V0.4): production sources must not call `fallbackToDestructiveMigration*`.
12. Java API level of pure-JVM modules (`:app:verifyReleaseJvmModuleApiLevel`, RISK-041, from V0.4): Android Lint's NewApi check never runs on a pure-JVM module (AGP lints each module separately, and lint checks API levels only in Android modules), so the compiled classes of every pure-JVM module on the release runtime classpath (today `:core:domain`; new ones are included automatically) are checked against the compile SDK's `platforms/android-<compileSdk>/data/api-versions.xml`, the table lint uses. Every `java.*` and `javax.*` class, method and field they reference must exist on Android at minSdk 29; members are resolved through supertypes as the table lists them (for example `LocalDate.isAfter`, listed on `ChronoLocalDate`). The failure names the API, the level it needs and the class file. A `javax.*` class that Android lacks but a library on the runtime classpath ships (`javax.inject`) is not flagged; the lambda and string-concatenation bootstraps that D8 rewrites are skipped only when used as bootstraps. A missing or unreadable `api-versions.xml` fails the build. Fixture tests (`AndroidApiVerificationTest`) prove each rule. `:core:testing` is not checked (it is not shipped).
13. Backup rules (`:app:verifyReleaseBackupRules`, PRIV-CTRL-003, from V0.4): the `data_extraction_rules` and `backup_rules` files that the merged release manifest names must exclude the `root`, `file`, `database` and `sharedpref` domains with path "." in cloud backup, device transfer, and the API 29–30 rules, with no `<include>`. Fixture tests (`BackupRulesVerificationTest`).
14. Banned words in user-facing text (`verifyNoBannedWords`, root task in `./gradlew build`, so it runs in the CI Checks job; from V0.5 build step 6; OD-044, NFR-TRUST-001, FR-PRIVACY-008): the build fails if any user-facing text source contains a banned word or phrase (virus, malware, spyware, stalkerware, infected, hacked, hacker, spying, threat, dangerous, danger, attack, compromised, "is safe", "is secure", protected). Sources: every `strings.xml` of every module, the explanation keys and texts in the feature modules, and the export/CSV texts. No allowlisted phrases or exceptions: a text that trips the gate is reworded. Fixture tests with a banned word in each source type. *As built (2026-10-09):* checks (1) every `strings.xml` in a `res/values` or `res/values-<qualifier>` folder of every module and source set (string names and values; XML comments are not checked) and (2) the **string literals** of the Kotlin files named in `KOTLIN_TEXT_FILES` (build-logic, next to the word list; comments, identifiers, and template expressions are not checked): `ExportUsageHistoryUseCase.kt` (CSV header, "Whole device"), `Rules.kt` and `RuleSupport.kt` (rule ids, explanation keys and argument values), `HistoryExport.kt` (the export file name suggested in the file picker). **A named file that is missing fails the gate.** *Extended 2026-10-09 (step 6b):* each of the 16 words matches an explicit list of its real English forms (`BANNED_WORD_FORMS`): virus: virus, viruses; malware; spyware; stalkerware; infected: infect, infects, infected, infecting, infection, infections; hacked: hack, hacks, hacked, hacking; hacker: hacker, hackers; spying: spy, spies, spied, spying; threat: threat, threats, threaten, threatens, threatened, threatening; dangerous: dangerous, dangerously; danger: danger, dangers; attack: attack, attacks, attacked, attacking, attacker, attackers; compromised: compromise, compromises, compromised, compromising; is safe: is safe, are safe, it's safe, that's safe, they're safe, you're safe; is secure: is secure, are secure, it's secure, that's secure, they're secure, you're secure (each contraction with the straight ' and the curly ’ apostrophe; in `strings.xml` Android's `\'` escape and the XML references `&apos;`, `&#39;`, `&#x27;`, `&#8217;`, `&#x2019;` are read as apostrophes, and in Kotlin literals `\'`, `\u0027`, `\u2019`; *added 2026-10-09, step 6c*); protected: protect, protects, protected, protecting. Case-insensitive, whole-word (a boundary is anything that is not a letter or digit, so `_threat_` in a name matches and "spyglass" or "hackathon" do not), the words of a phrase separated by any whitespace; no stemming or substring matching; no allowlist, suppression, or baseline; fails if no `strings.xml` is found. Fixture tests `BannedWordsVerificationTest` (13): clean XML passes; a phrase across a line break in mixed case and a word in a string name fail; every form in three casings; derived nouns and verbs fail; contractions with either apostrophe, also escaped, fail in XML and Kotlin; substrings and "Secure Folder" pass; a banned form in a Kotlin string or raw string fails; the same words only in comments, identifiers, and templates pass; a missing named file fails.

Instrumented tests run in CI on emulators: API 36 on every pull request and push to `main`; API 29 and 33 weekly and on manual runs. A weekly failure on API 29 or 33 is fixed before the next release tag. Concurrency cancels superseded runs only for pull requests, so every commit to `main` gets a result.

**Measured CI duration (2026-10-04, first successful run on `main`):** Checks 1 min 42 s (billed 2 min), Instrumented tests API 36 5 min 44 s (billed 6 min), with the ATD image and KVM available on the private-repository runner. Monthly estimate: 46.3 × 2 + 50.6 × 6 ≈ **396 minutes a month**, well under the 2,000 included minutes. The assumptions and the formula are in OD-012.

## 6. Defect handling

Severity definitions (P0–P3) are in the [Release Strategy](../07-release/release-strategy.md#bug-severity). Any privacy defect (unexpected permission, data egress, inaccurate privacy statement, or an overstated finding) is at least P1.

## 7. Per-version test focus

| Version | Additional focus |
|---|---|
| V0.2 | Fake ConnectivityManager sources. Permission granted, denied, and permanently denied paths. Network transitions. |
| V0.3 | Sampling math (2 s interval, Android 15+ `TrafficStats` cache, counter edge cases). Lifecycle tests proving no background sampling and one shared sampler. Accuracy (NFR-PERF-003 methods a and b). Usage Access granted, denied, and revoked. Tests that change Usage Access run on emulators only (`@EmulatorOnly`, instrumentation argument); never on the phone. Phone probe with an `adb` settings check before each scenario, output saved under `Claude outputs\probe-v03\`. [V0.3 Test Plan](v0.3-test-plan.md). |
| V0.4 | DAO and migration tests. Retention purge with a fake clock. Large dataset performance. Delete-all verification. See "Database schemas and migrations" below. |
| V0.5 | Rule fixtures. Finding invariants. False-positive review on common apps. |
| V0.6 | Lab network. Rate limiting. Consent and denied paths. |
| V0.7 | Engine table tests. Golden explanations. Deduplication and escalation property tests. |
| V0.8 | Packet parser fuzzing. Throughput and battery benchmarks. VPN conflict, always-on, and lockdown modes. Long-run stability. |
| V0.9 | Replay tests on synthetic datasets. False-positive budget (NFR-TRUST-002). Notification rate limits and quiet hours. |
| V0.95 | Full regression. Accessibility audit. Performance budgets. Release-build smoke on the full device matrix. |

## 8. Database schemas and migrations (from V0.4, ADR-0014)

- **Exported schemas are committed.** Room writes `core/database/schemas/<database class>/<version>.json`; every schema version is committed in the pull request that introduces it, and CI fails if a build changes a committed schema file without a version change, **or leaves a schema file uncommitted** (`git status --porcelain --untracked-files=all -- core/database/schemas`: modified and untracked files, each untracked file named; V0.5 step 9b). Manual check of the gate: create an untracked file under `core/database/schemas/` and run the step's command; it lists the file and the step fails.
- **Migration tests from version 1.** Instrumented tests with Room's `MigrationTestHelper` and `AndroidSQLiteDriver`: schema 1 is validated against its JSON; every later version N has a test N−1 → N and a chain test 1 → N (method proven by the V0.4 spike on the Galaxy S22 Ultra).
- **Build twice locally after a schema change.** The Room plugin copies the schemas into the test APK, but the first build after a change still packages the old set; the second build includes the new JSON. CI is unaffected because the schema files are committed before CI builds.
- **No silent destructive migration** (PRIV-CTRL-013): a destructive change needs an ADR, a user-visible notice, and re-copying from Android's records.
- **Time:** retention, "completed day", and backfill decisions use the injected `Clock`; tests cover DST changes and zones whose midnight is not on a 2-hour boundary (UTC−5, UTC+5:30).
