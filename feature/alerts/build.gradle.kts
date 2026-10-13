plugins {
    alias(libs.plugins.netmeter.android.feature)
}

android {
    namespace = "com.teckflame.netmeter.feature.alerts"
}

// V0.7 (UI-SCR-060, OD-073, OD-074): the alert center. Depends only on :core:domain, :core:designsystem (both from the
// feature convention) and :core:findingui (module gate); never on another feature, :core:data, or :core:detection.
dependencies {
    implementation(project(":core:findingui"))
    implementation(project(":core:detection"))

    androidTestImplementation(project(":core:testing"))
}
