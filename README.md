# NetLucid

*Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

NetLucid is an Android app for understanding your device's network activity, data usage, and the privacy-sensitive capabilities of installed apps. It works on the device: the information it reads stays on the device.

## Status

**V0.4 (0.4.0): usage history.** With Usage Access, NetLucid keeps a daily total of each app's data usage, and of the whole device, **on this phone only**. It copies each finished day from Android's own records when you open the app; it never runs in the background. Usage history shows it by day, week, or month. You choose how long it is kept (30 days, 90 days by default, or 1 year) and can delete everything at any time in Settings › Data management; deleted days are not copied back. Export saves the history as a CSV file to a place you pick, after a warning that the file lists the apps you use. If Usage Access is turned off, copying stops and the stored days stay viewable. The database is in NetLucid's private storage, encrypted by Android's file-based encryption, and excluded from backup and device transfer. NetLucid still has **no internet access** and needs no new permission. See [CHANGELOG.md](CHANGELOG.md) and [V0.4 Release Readiness](docs/07-release/v0.4-release-readiness.md).

**V0.5 (0.5.0, released 2026-10-10): App Security and Privacy Monitor.** App Security shows which of your apps hold powerful access (an accessibility service turned on, notification access, device admin, a VPN service, permission to install other apps) and explains each finding: what the app can do, why NetLucid shows it, and what that does not show. Each finding opens the matching page of Android's own settings; NetLucid changes nothing itself. Privacy Monitor shows which apps are allowed each special access and permission, such as camera, microphone, or location; being allowed is not proof that an app uses it. Both read the apps on this phone only, while you view them; nothing is scanned in the background. NetLucid sees the apps that have an icon in your app list and the apps that offer accessibility, notification access, device admin, or VPN services (four targeted package-visibility entries, no `QUERY_ALL_PACKAGES`); apps in Secure Folder or a work profile, some apps without an icon, and Android's own core components are not checked, and no findings doesn't mean nothing is wrong. NetLucid stores only what V0.4 stores plus the findings you mark as reviewed or dismissed; a mark is saved with a code made from the app's package name and a fingerprint of its signing certificate, so it identifies the app. Delete all removes the history, the marks, and the settings. No new permission and no internet access. See the [V0.5 Plan](docs/07-release/v0.5-plan.md).

**V0.6 (0.6.0, released 2026-10-11): Network Security.** Shows how the Wi-Fi network you're connected to is set up, as Android reports it: its security type, whether Android verified internet access, whether it asks you to sign in, whether Private DNS is in use, and whether a proxy is set, with findings for open and WEP networks, sign-in pages, and proxies. Passive only: it reads this while you view it, stores nothing, and doesn't look for other devices on the network. No new permission and still no `INTERNET` permission. See the [V0.6 Plan](docs/07-release/v0.6-plan.md).

**V0.7 (0.7.0, released 2026-10-13): Detection engine and Security Alerts.** One rule engine for all of NetLucid's findings, and a Security Alerts screen that lists them in one place, with what changed when a finding rises. With Usage Access, NetLucid also compares what an app is allowed to do with how much data it sent in the background (on this phone only; it can't see what an app sent). Still no internet access and no new permission. See the [V0.7 Plan](docs/07-release/v0.7-plan.md).

**V0.8: closed as a spike, verdict D (2026-10-14).** VPN monitoring is not part of V1.0.

**V0.9 (0.9.0, released 2026-10-16): Behavioral baseline.** With Usage Access, NetLucid learns how much data each app usually sends in the background, from the history it already keeps on this phone, and points out a clear jump as "For your information"; apps still learning are listed apart, and Security Alerts says what's new since your last visit. Still no internet access, no background work, no notifications, and no new permission. See the [V0.9 Plan](docs/07-release/v0.9-plan.md).

**V0.95 (0.95.0, released 2026-10-20): Release candidate and production hardening.** NetLucid targets Android 17 (API 37); every screen was checked for accessibility and fixed where needed; app findings have short titles; its speed was measured on a release-like build (on the reference phone: a cold start in about a quarter of a second, a full check of the apps in about half a second); the in-app privacy texts were checked against the code. Still no internet access, no background work, and no new permission. Not on Google Play yet: the Play account, the signed release, and the closed test are the open Play track. See the [V0.95 Plan](docs/07-release/v0.95-plan.md) and [V0.95 Release Readiness](docs/07-release/v0.95-release-readiness.md).

**V0.95.1 (0.95.1, released 2026-10-21): Rename to NetLucid.** NetMeter is now NetLucid, because another app on Google Play is already called NetMeter; its Android identity changed with the name (`com.teckflame.netlucid`), so a phone with the earlier test build gets NetLucid as a fresh install. Nothing else about what the app does or keeps changes. See the [V0.95.1 Plan](docs/07-release/v0.95.1-plan.md) and [V0.95.1 Release Readiness](docs/07-release/v0.95.1-release-readiness.md).

**V0.96 (0.96.0, released 2026-10-26): Brand and polish.** NetLucid has its own icon ("Graph N", with a themed version), a launch screen, and its Lucid Teal colors on every Android version instead of colors from the wallpaper; every screen was reworked after a screenshot review (the dashboard's hierarchy, finding details with a header card, About in sections). No permission, dependency, or background-work change. See the [V0.96 Plan](docs/07-release/v0.96-plan.md) and the [CHANGELOG](CHANGELOG.md).

**Next: the V0.95 Play track (OD-006), then V1.0, the Google Play production release.** See the [Development Roadmap](docs/07-release/roadmap.md).

**V0.3 (0.3.0): live traffic and per-app data usage.** The dashboard's Traffic card shows the live device-wide rate and opens a Traffic screen with download and upload rates and totals since it opened. With Usage Access, which you grant in Android's settings after NetLucid explains what it reads, App usage shows how much data each app used today or in the last 24 hours (Wi-Fi and mobile data, foreground and background), as Android records it. Without Usage Access, everything else keeps working. NetLucid reads only network data usage, not which apps you open or when (enforced in CI). The Network screen from V0.2 no longer stays on Loading when opened while a network is disconnecting. NetLucid 0.3.0 has **no internet access**, stores nothing, and does no background work. See [CHANGELOG.md](CHANGELOG.md), the [Development Roadmap](docs/07-release/roadmap.md), and [V0.3 Release Readiness](docs/07-release/v0.3-release-readiness.md). Requirements, architecture, security and privacy design, and test strategy are in [docs/](docs/README.md).

## Principles

- **Local-first.** User activity data is processed on the device and is not uploaded.
- **Evidence over alarm.** Every finding explains its evidence and what that evidence does not prove. A permission is a capability, not proof of misuse.
- **No hidden monitoring, no tracking SDKs, minimal permissions.** V0.3 and V0.4 have two normal permissions to read network state (`ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`) and Usage Access (`PACKAGE_USAGE_STATS`, which you grant in Android's settings, used only for network data usage); no runtime permission, no location, and no internet access. V0.4 adds no permission and no background work (the merged manifest is unchanged from 0.3.0). V0.5 adds no permission either: four `<queries>` entries let NetLucid see the apps that offer an accessibility service, a notification listener, a device admin receiver, or a VPN service; NetLucid itself offers none of these services and does not use `QUERY_ALL_PACKAGES`.

## Platform

- Kotlin, Jetpack Compose, Material 3, Hilt
- Android 10 (API 29) and later; targets API 36; compiles against API 37
- English only through V1.0

## Prerequisites

| Tool | Version | Notes |
|---|---|---|
| JDK | 21 (Temurin is used locally and in CI) | Runs Gradle. The code is compiled to Java 17 bytecode. |
| Android SDK | Platform **android-37.0** (API 37) and Build-Tools **36.0.0** | Install both with the Android Studio SDK Manager. Platform-Tools gives you `adb`. |
| Gradle | none to install | Use the wrapper (`./gradlew`), which downloads Gradle 9.8.1 and checks its SHA-256. |
| Git | any recent version | |

Gradle finds the SDK through `local.properties` (`sdk.dir=...`, not committed) or the `ANDROID_HOME` environment variable. The commands below set both variables for the current PowerShell session only, without changing machine settings:

```powershell
$env:JAVA_HOME    = "C:\Users\abodh\.jdks\jdk-21.0.12.1+1"      # your JDK 21 folder
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$adb              = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"   # adb is not on the PATH
```

## Build and test

All commands run in PowerShell from the repository root.

| Task | Command |
|---|---|
| Full build with every check (debug and R8 release builds, Lint, detekt, unit tests, coverage thresholds, manifest, dependency, and module-rule checks). This is what CI runs. | `./gradlew build` |
| Unit tests only (JVM) | `./gradlew test` |
| Compile the instrumented tests without a device | `./gradlew assembleAndroidTest` |
| Install the debug build on a connected phone | `./gradlew :app:installDebug` (if it fails on a Samsung phone, see the Secure Folder note below) |

If the Gradle daemon runs out of memory on a small machine, add `"-Dorg.gradle.jvmargs=-Xmx2560m" "-Pkotlin.compiler.execution.strategy=in-process" --max-workers=2` to that one command. Do not change `gradle.properties` for this.

### Device tests on a physical phone

The instrumented tests run on a phone connected over USB with USB debugging on. On Samsung phones, One UI **Auto Blocker must be off** for USB debugging and test installation. Turn on Settings › Developer options › **Stay awake** so the screen stays on while the tests run: if the screen turns off, Compose UI tests fail with "No compose hierarchies found".

```powershell
& $adb devices                                   # expect one line: <serial>  device
./gradlew connectedDebugAndroidTest              # every instrumented test in :app, :core:data, and the feature modules
# One test class only:
./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.teckflame.netmeter.NoNetworkAccessTest"
```

Reports: `app/build/reports/androidTests/connected/`, and the same path under each module.

**Network transition tests are emulator-only.** `NetworkTransitionTest` (in `:core:data`) switches Wi-Fi, mobile data, and airplane mode. It runs only on an emulator **and** only with the instrumentation argument `runTransitionTests=true`, which the CI workflow sets on scheduled and manual runs. On a phone it is always skipped, so `connectedDebugAndroidTest` never touches the phone's radios. The Usage Access tests (`UsageAccessEmulatorTest`, in `:core:data`) follow the same rule with the argument `runEmulatorOnlyTests=true`, so they never change the phone's Usage Access setting.

**History performance test (opt-in).** `HistoryPerformanceTest` (in `:core:data`) times the Usage history on 90 and 365 days of synthetic data in its own database; it runs only with `"-Pandroid.testInstrumentationRunnerArguments.runPerformanceTests=true"` and is skipped in CI. Procedure: [V0.4 Test Plan, section 5d](docs/06-testing/v0.4-test-plan.md#5d-step-10-on-the-phone-performance-first-run-copy-backup-tc-v04-013-tc-v04-017). Note: `adb shell run-as` takes the package name without `--user 0`.

**Network platform probe.** `NetworkPlatformProbeTest` (in `:core:data`) logs what Android reports under the logcat tag `NetMeterProbe`, for comparison with Android's own settings screens. Procedure, including the settings check before each run: [V0.2 Test Plan, section 5a](docs/06-testing/v0.2-test-plan.md#5a-platform-probe-procedure-tc-v02-003).

**Network callbacks stop when the screen is not visible.** Check with `dumpsys connectivity`, filtering out Android's timestamped history lines: [V0.2 Test Plan, section 5b](docs/06-testing/v0.2-test-plan.md#5b-callback-check-tc-v02-011).

**Samsung Secure Folder:** a phone with Secure Folder has a second Android user (user 150), and adb commands that act on all users fail with "Shell does not have permission to access user 150". Pass `--user 0` (the main profile) to package commands such as `adb install` and `pm list packages`. If `./gradlew :app:installDebug` fails with that message, run `& $adb install -r --user 0 app\build\outputs\apk\debug\app-debug.apk` instead.

### Release smoke test (R8 build)

The release APK is unsigned until release signing is decided (OD-016). For a local smoke test it is signed with the Android debug key **into `%TEMP%`**: anything inside `app/build/outputs` is deleted by the next build. Never commit a keystore or a signed APK.

```powershell
./gradlew :app:assembleRelease
$signer = "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat"
& $signer sign --ks "$env:USERPROFILE\.android\debug.keystore" --ks-pass pass:android `
    --key-pass pass:android --ks-key-alias androiddebugkey --out "$env:TEMP\netmeter-release-smoke.apk" `
    "app\build\outputs\apk\release\app-release-unsigned.apk"

& $adb install -r --user 0 "$env:TEMP\netmeter-release-smoke.apk"   # --user 0: see the Secure Folder note above
& $adb shell am start -n com.teckflame.netlucid/com.teckflame.netmeter.MainActivity
& $adb shell dumpsys package com.teckflame.netlucid | Select-String "versionName|pkgFlags"
```

**Expected:** `versionName` as set in `app/build.gradle.kts` (for example `0.3.0`), and `pkgFlags` does not contain `DEBUGGABLE`. If the install fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE` (the debug build is installed), run `& $adb uninstall com.teckflame.netlucid` first (a test device only: never on a phone with data you want to keep). The full procedure is in the [V0.1 Test Plan, section 5b](docs/06-testing/v0.1-test-plan.md#5b-tc-v01-019-release-smoke-test-procedure).

## Branch and pull-request workflow

NetLucid has one developer. `main` is always releasable. GitHub Free does not enforce branch rulesets for a private repository, so the rules below are kept by process (see the [Release Strategy](docs/07-release/release-strategy.md#merge-protection-on-main-recorded-2026-10-04) and RISK-019):

1. Never push to `main` directly. A local Git `pre-push` hook on the development machine blocks it. Hooks are not stored in the repository, so re-create the hook on any new clone.
2. Create a short-lived branch from an up-to-date `main`:
   ```powershell
   git switch main
   git pull
   git switch -c step-15-docs          # one branch per change
   ```
3. Run `./gradlew build` locally and commit. Each commit message names its requirement or test IDs, or says it is a chore or refactor.
4. Push the branch and open a pull request against `main`:
   ```powershell
   git push -u origin step-15-docs
   ```
5. Wait until **every** CI job on the pull request is green: Checks, Instrumented tests (API 36), and Instrumented tests (API 37) (required from 0.95.0). Self-review the full diff against the [Definition of Done](docs/07-release/definition-of-done.md).
6. Squash-merge only when CI is green. Never merge a red or still-running pull request. Then delete the branch.
7. Releases are tagged on a `main` commit whose CI run is green (`v0.1.0`, `v0.2.0`, …).

The weekly CI run (Mondays) and manual runs (GitHub › Actions › CI › **Run workflow**) also test API 29 and 33.

## Roadmap

V0.1 foundation → V0.2 network information → V0.3 live traffic → V0.4 history → V0.5 app security and Privacy Monitor → V0.6 network security → V0.7 detection engine and alerts → V0.8 optional VPN monitoring → V0.9 behavioral baseline → V0.95 release candidate → V1.0 Google Play release. Details are in the [Development Roadmap](docs/07-release/roadmap.md).

## License

Not yet decided (OD-012 in the [Open Decisions log](docs/07-release/open-decisions.md)).
