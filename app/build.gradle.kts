import com.android.build.api.dsl.ApkSigningConfig

plugins {
    alias(libs.plugins.netmeter.android.application)
}

// V0.95 step 4 (OD-016, ADR-0020; docs/04-security-privacy/release-signing.md): the upload key's four values, read from
// the environment first, then as Gradle properties (~/.gradle/gradle.properties, or -P on the command line). Never from
// a file in this repository: verifyNoKeystoresInRepo fails on a NETMETER_UPLOAD_* key in any gradle.properties or
// local.properties here, and on any keystore file. No value is ever logged or printed, not even the store's path.
val uploadSigningNames = listOf(
    "NETMETER_UPLOAD_STORE_FILE",
    "NETMETER_UPLOAD_STORE_PASSWORD",
    "NETMETER_UPLOAD_KEY_ALIAS",
    "NETMETER_UPLOAD_KEY_PASSWORD",
)

fun uploadSigningValue(name: String): String? =
    providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
        ?: providers.gradleProperty(name).orNull?.takeIf { it.isNotBlank() }

/** The release signing config when all four values exist; otherwise null (an unsigned release build, as in CI). */
fun releaseSigning(): ApkSigningConfig? {
    val values = uploadSigningNames.associateWith(::uploadSigningValue)
    if (values.values.any { it == null }) {
        logger.lifecycle("Release signing not configured; building unsigned.")
        return null
    }
    val store = file(values.getValue("NETMETER_UPLOAD_STORE_FILE")!!).canonicalFile.toPath()
    if (store.startsWith(rootProject.projectDir.canonicalFile.toPath())) {
        throw GradleException(
            "NETMETER_UPLOAD_STORE_FILE points inside the repository. The upload key must live outside the repository " +
                "(docs/04-security-privacy/release-signing.md).",
        )
    }
    return android.signingConfigs.create("release") {
        storeFile = store.toFile()
        storePassword = values.getValue("NETMETER_UPLOAD_STORE_PASSWORD")
        keyAlias = values.getValue("NETMETER_UPLOAD_KEY_ALIAS")
        keyPassword = values.getValue("NETMETER_UPLOAD_KEY_PASSWORD")
    }
}

android {
    namespace = "com.teckflame.netmeter"

    defaultConfig {
        applicationId = "com.teckflame.netmeter"
        versionCode = 9500
        versionName = "0.95.0"

        testInstrumentationRunner = "com.teckflame.netmeter.HiltTestRunner"
    }

    buildTypes {
        release {
            // SEC-CTRL-004 / NFR-SECURITY-003: shrink, optimize, and obfuscate release builds with R8.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // V0.95 step 4 (OD-016): signed only when the four NETMETER_UPLOAD_* values exist outside the repository
            // (environment, then Gradle properties); otherwise unsigned, as CI builds it. See releaseSigning() below.
            signingConfig = releaseSigning()
        }
        // V0.95 step 4 (OD-105, TC-V095-008): release-like, for measuring on the phone with perfetto. R8 exactly as
        // release, not debuggable, profileable by the shell (src/benchmark/AndroidManifest.xml only), its own
        // application ID so it installs beside NetMeter and never replaces it, debug-signed for local installs only.
        create("benchmark") {
            initWith(getByName("release"))
            isDebuggable = false
            matchingFallbacks += listOf("release")
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    sourceSets {
        // The benchmark build behaves as release: it compiles release's build-type sources (the no-op
        // HistorySyncDiagnostics, TC-V04-020: no diagnostics, no logging), the same files, not a copy.
        getByName("benchmark") {
            kotlin.directories += "src/release/kotlin"
        }
    }

    buildFeatures {
        // VERSION_NAME and VERSION_CODE for About & Privacy (FR-APP-003).
        buildConfig = true
    }

    lint {
        // ADR-0004 disabled this check while targetSdk 36 was below the newest SDK (compileSdk 37). Since V0.95
        // (OD-007, OD-100, ADR-0020) targetSdk is 37, the newest SDK, so the check reports nothing today; it stays
        // disabled, unchanged, and Play's deadlines are still enforced by ExpiringTargetSdkVersion.
        // Only this check is disabled, only in :app, besides the shared publication-dependent checks
        // (QualityConfiguration.kt, RISK-042). No baseline, no other suppressions.
        disable += "OldTargetApi"
    }
}

dependencies {
    // NEGATIVE TEST (V0.95 step 10, TC-V095-016-06, must fail; never merge):
    // WorkManager on the benchmark variant's runtime classpath only.
    "benchmarkImplementation"("androidx.work:work-runtime:2.10.1")
    implementation(project(":core:designsystem"))
    // :app is the DI root, so it wires the data layer. Features never depend on :core:data.
    implementation(project(":core:data"))
    // V0.7 (OD-066): the detection engine; only :app wires it (module-graph gate).
    implementation(project(":core:detection"))
    implementation(project(":feature:appsecurity"))
    implementation(project(":feature:dashboard"))
    implementation(project(":feature:network"))
    implementation(project(":feature:networksecurity"))
    implementation(project(":feature:alerts"))
    implementation(project(":feature:privacy"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:traffic"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    // Declared directly because AndroidManifest.xml references InitializationProvider to remove the
    // EmojiCompat initializer (PRIV-CTRL-011). Already on the runtime classpath transitively.
    implementation(libs.androidx.startup.runtime)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
