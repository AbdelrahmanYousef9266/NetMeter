// History database (CMP-DATABASE, ADR-0014): Room 3 with Android's framework SQLite (no native library).
plugins {
    alias(libs.plugins.netmeter.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room3)
}

android {
    namespace = "com.teckflame.netmeter.core.database"

    defaultConfig {
        // DAO and migration tests run against the real framework SQLite (TC-V04-001, TC-V04-007).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

// Exported schemas, committed to the repository (Testing Strategy §8). The plugin also copies them into the
// instrumented-test APK for the migration tests; build twice locally after a schema change.
room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // api: the database and DAO types that :core:data uses are Room types.
    api(libs.androidx.room3.runtime)
    implementation(libs.androidx.sqlite.framework)
    ksp(libs.androidx.room3.compiler)

    androidTestImplementation(libs.androidx.room3.testing)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
