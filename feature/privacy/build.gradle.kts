plugins {
    alias(libs.plugins.netmeter.android.feature)
}

android {
    namespace = "com.teckflame.netmeter.feature.privacy"
}

dependencies {
    // V0.7 step 10 (plan §3.4): the correlation status texts.
    implementation(project(":core:findingui"))
}
