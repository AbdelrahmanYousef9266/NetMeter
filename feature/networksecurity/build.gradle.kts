plugins {
    alias(libs.plugins.netmeter.android.feature)
}

android {
    namespace = "com.teckflame.netmeter.feature.networksecurity"
}

dependencies {
    // V0.7 step 10 (OD-074): finding strings, the key-to-text mapping, and shared finding composables.
    implementation(project(":core:findingui"))

    // V0.7 step 6 (option A): the real rules for the instrumented fixtures, through the domain ports only
    // (`:core:testing` depends on `:core:detection` with `implementation`, so no detection class is visible here).
    androidTestImplementation(project(":core:testing"))
}

// V0.7 step 10a (TC-V07-022): FindingTextsGoldenTest records its golden texts and string templates only with
// -Pnetmeter.recordFindingTexts=true (never in CI); without it the test only compares with the committed records.
tasks.withType<Test>().configureEach {
    val name = "netmeter.recordFindingTexts"
    providers.gradleProperty(name).orNull?.let { systemProperty(name, it) }
}
