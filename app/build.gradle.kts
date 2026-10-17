plugins {
    alias(libs.plugins.netmeter.android.application)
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
            // Release signing is not configured until OD-016 is decided; CI builds an unsigned APK.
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
