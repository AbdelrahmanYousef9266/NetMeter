plugins {
    alias(libs.plugins.netmeter.android.application)
}

android {
    namespace = "com.teckflame.netmeter"

    defaultConfig {
        applicationId = "com.teckflame.netmeter"
        versionCode = 100
        versionName = "0.1.0"

        testInstrumentationRunner = "com.teckflame.netmeter.HiltTestRunner"
    }

    buildFeatures {
        // VERSION_NAME and VERSION_CODE for About & Privacy (FR-APP-003).
        buildConfig = true
    }

    lint {
        // targetSdk 36 is deliberately below the newest SDK (compileSdk 37).
        // Decided in ADR-0004; the move to targetSdk 37 is tracked as OD-007.
        // Only this check is disabled, only in :app. No baseline, no other suppressions.
        disable += "OldTargetApi"
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    // :app is the DI root, so it wires the data layer. Features never depend on :core:data.
    implementation(project(":core:data"))
    implementation(project(":feature:dashboard"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
