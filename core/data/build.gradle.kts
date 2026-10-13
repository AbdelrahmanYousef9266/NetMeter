plugins {
    alias(libs.plugins.netmeter.android.library)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.teckflame.netmeter.core.data"

    defaultConfig {
        // Platform probe for the network data sources (V0.2 build step 4).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    api(project(":core:domain"))
    // History database (ADR-0014). The repositories and their Hilt bindings come in V0.4 build step 6.
    implementation(project(":core:database"))
    // Settings (FR-APP-004, OD-020): one Preferences DataStore file.
    implementation(libs.androidx.datastore.preferences)

    // Hilt modules binding repositories and dispatchers (ADR-0003).
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    // V0.7 step 6 (option A): the real rules for instrumented tests, through the domain ports only.
    androidTestImplementation(project(":core:testing"))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
