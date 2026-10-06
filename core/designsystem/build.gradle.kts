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
}
