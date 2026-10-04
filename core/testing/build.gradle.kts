plugins {
    alias(libs.plugins.netmeter.jvm.library)
}

// Test-support module: used only as a test dependency of other modules (ADR-0002).
dependencies {
    api(project(":core:domain"))
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
}
