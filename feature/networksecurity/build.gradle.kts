plugins {
    alias(libs.plugins.netmeter.android.feature)
}

android {
    namespace = "com.teckflame.netmeter.feature.networksecurity"
}

dependencies {
    // V0.7 step 6 (option A): the real rules for the instrumented fixtures, through the domain ports only
    // (`:core:testing` depends on `:core:detection` with `implementation`, so no detection class is visible here).
    androidTestImplementation(project(":core:testing"))
}
