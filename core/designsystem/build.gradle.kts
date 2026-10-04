plugins {
    alias(libs.plugins.netmeter.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.teckflame.netmeter.core.designsystem"
    buildFeatures {
        compose = true
    }
}
