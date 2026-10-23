plugins {
    alias(libs.plugins.netmeter.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.teckflame.netmeter.core.designsystem"
    resourcePrefix = "core_designsystem_"
    buildFeatures {
        compose = true
    }
    defaultConfig {
        // V0.96 step 3: the shared components' Compose semantics tests (headings, 48 dp, merged rows, wrapping).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    // Theme and shared components expose Compose and Material 3 types in their public API.
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)

    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // JVM tests of the data formats (DataFormatTest).
    testImplementation(libs.junit)

    // V0.96 step 3: the components' Compose semantics tests. The same test libraries as the feature modules'
    // (netmeter.android.feature); test scopes only, so the app's runtime classpath is unchanged.
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
