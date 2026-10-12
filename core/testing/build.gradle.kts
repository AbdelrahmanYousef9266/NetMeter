plugins {
    alias(libs.plugins.netmeter.jvm.library)
}

// Test-support module: used only as a test dependency of other modules (ADR-0002).
dependencies {
    api(project(":core:domain"))
    // V0.7 (OD-066, step 6 approval addition): the real rules, offered to tests only through the domain ports
    // (TestFindingRules). `implementation`, never `api`: no test module sees a :core:detection class.
    implementation(project(":core:detection"))
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
}
