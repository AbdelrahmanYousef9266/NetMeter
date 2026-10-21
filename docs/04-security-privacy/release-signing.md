# Release Signing

> **Status:** Living · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-17
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

How NetLucid's release build is signed, and the controls that keep signing material out of the repository (V0.95 step 4; OD-016, [ADR-0020](../08-decisions/0020-v0.95-target-37-play-signing-no-internet.md), SEC-CTRL-009, NFR-SECURITY-010, TM-009, RISK-076).

## The model

- **Play App Signing:** Google holds the app signing key. NetLucid's owner holds only an **upload key**, used to sign the bundle uploaded to Play. A lost or exposed upload key can be reset through Play (verify the procedure on Play's pages when it is needed).
- **The upload key lives offline, outside the repository**, with two offline backups, and its password in a password manager. It is created only when the Play account exists (OD-006).
- **Signing happens only locally.** CI builds the release unsigned and holds no signing secret.
- **Never** in the repository, the docs, a CI log, a chat, or a commit message: the keystore, its password, the key password, or the key alias. Documents name only the variable names below.

## Where the build reads the values

The release build is signed only when all four values exist. They are read in this order, the first non-empty value of each name winning:

| Order | Source | Note |
|---|---|---|
| 1 | Environment variables | Set in the shell that runs Gradle, for that session only |
| 2 | Gradle properties | `~/.gradle/gradle.properties` (the user's Gradle home, outside the repository), or `-P<name>=…` on the command line only |

The four names:

| Name | Meaning |
|---|---|
| `NETMETER_UPLOAD_STORE_FILE` | Path to the upload keystore (must be outside the repository) |
| `NETMETER_UPLOAD_STORE_PASSWORD` | The keystore's password |
| `NETMETER_UPLOAD_KEY_ALIAS` | The upload key's alias |
| `NETMETER_UPLOAD_KEY_PASSWORD` | The upload key's password |

**Never put these values in a file in the repository**, including the repository's `gradle.properties` and `local.properties`: Gradle also reads those, so the build refuses them (the gate below). `local.properties` is never read for signing.

## What the build does

- **Any value missing:** the release build stays **unsigned**, as in CI, and Gradle prints one line: "Release signing not configured; building unsigned."
- **All four present:** the release build is signed with them.
- **Inside-repository guard:** if `NETMETER_UPLOAD_STORE_FILE` resolves to a path inside the repository, the build **fails**: "NETMETER_UPLOAD_STORE_FILE points inside the repository. The upload key must live outside the repository".
- **No value is ever logged or printed**, not even the keystore's path.
- Gradle and the Android Gradle plugin may keep values in their own state under the repository's `.gradle/` and `build/` folders while building (Gradle encrypts its configuration cache). Both folders are ignored by Git and never committed.
- The `benchmark` build type (V0.95, OD-105) is signed with the debug key, for local installs only; it never uses the upload key.

## The gate: `verifyNoKeystoresInRepo`

Part of `./gradlew build` (the root `check`, so the required "Checks (build, lint, detekt, unit tests, verification)" job runs it). It walks the whole project tree except `build/`, `.gradle/`, `.git/`, `.idea/`, and `Claude outputs/`, and fails on:

| Category | Matched |
|---|---|
| Keystore and key files (by extension, any case) | `.jks`, `.keystore`, `.p12`, `.pfx`, `.pk8`, `.pem` |
| Signing property files (by name) | `keystore.properties`, `signing.properties` |
| Upload-key values in a repository property file | any key starting with `NETMETER_UPLOAD_` in any `gradle.properties` or `local.properties`, in any module |

A failure names the file and, for a property, the key's name, never a value: "keys and their values must live outside the repository". The same file patterns are in `.gitignore` as a second line of defense. Tests: `KeystoreVerificationTest` (build-logic); TC-V095-011.

## Releasing a signed build (when the Play account exists)

1. Put the four values in the environment of one shell, or in `~/.gradle/gradle.properties`.
2. Build the release (`./gradlew :app:bundleRelease` or `:app:assembleRelease`); check that the line "Release signing not configured" does **not** appear.
3. Remove the values from the shell when done. Never paste them into a file in the repository, a document, or a chat.
