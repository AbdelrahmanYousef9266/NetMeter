plugins {
    alias(libs.plugins.netmeter.android.feature)
}

android {
    namespace = "com.teckflame.netmeter.feature.network"
}

dependencies {
    // Shared network test values (NetworkTestData) for the instrumented screen tests.
    androidTestImplementation(project(":core:testing"))
}
