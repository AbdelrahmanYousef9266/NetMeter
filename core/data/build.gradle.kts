plugins {
    alias(libs.plugins.netmeter.android.library)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.teckflame.netmeter.core.data"
}

dependencies {
    api(project(":core:domain"))

    // Hilt modules binding repositories and dispatchers (ADR-0003).
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
