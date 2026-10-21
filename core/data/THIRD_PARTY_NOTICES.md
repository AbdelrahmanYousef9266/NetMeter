# Third-Party Notices: `:core:data`

*Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

Libraries this module adds to NetLucid in V0.4 (settings, FR-APP-004, OD-020). All are licensed under the **Apache License 2.0** (https://www.apache.org/licenses/LICENSE-2.0), except `androidx.datastore:datastore-preferences-external-protobuf`, a repackaged copy of **Protocol Buffers** (Copyright 2008 Google Inc.), under the **BSD 3-Clause License** (https://opensource.org/licenses/BSD-3-Clause; full text in the app's open-source licenses and in the artifact's `META-INF/.../LICENSE.txt`). Register entries: `docs/04-security-privacy/third-party-dependencies.md` ("V0.4 runtime"). In-app attribution: the open-source licenses list on About & Privacy (UI-SCR-003): "AndroidX libraries" (names DataStore), "Okio", and "kotlinx.serialization".

## Shipped in the app (release runtime classpath)

| Library | Coordinates | Version | Author | Purpose |
|---|---|---|---|---|
| DataStore Preferences | `androidx.datastore:datastore-preferences` (+ `datastore`, `datastore-core`, `datastore-preferences-core`, `datastore-preferences-proto`, `datastore-preferences-external-protobuf`, `datastore-core-okio`, their `-android`/`-jvm` variants) | 1.2.1 | The Android Open Source Project | The settings file `files/datastore/netmeter_settings.preferences_pb` |
| Okio | `com.squareup.okio:okio` (`-jvm`) | 3.9.1 | Square, Inc. | File input and output for DataStore (`OkioStorage`, `FileSystem.SYSTEM`); no network use. Transitive through DataStore; NetLucid's code uses its `FileSystem` and `Path` to create the DataStore. |
| kotlinx.serialization JSON | `org.jetbrains.kotlinx:kotlinx-serialization-json` (`-jvm`) | 1.7.3 | JetBrains s.r.o. and contributors | Transitive through DataStore. (`kotlinx-serialization-core` was already bundled.) |

Release runtime classpath: 131 → 147 coordinates with DataStore (measured 2026-10-07). The dependency denylist passes: Okio is a file library; only Square's HTTP clients (`com.squareup.okhttp3`, `com.squareup.retrofit2`) are denylisted.

## Manifest

None of these libraries adds a manifest entry; the merged release manifest is unchanged (SEC-CTRL-017).
