plugins {
    alias(libs.plugins.netmeter.android.library)
    alias(libs.plugins.kotlin.compose)
}

// V0.7 (OD-074, ADR-0017, step 10): CMP-FINDING-UI. Finding strings, the explanation-key-to-text mapping, and the
// shared finding composables only; no rule logic. Depends only on :core:domain and :core:designsystem (module gate);
// features may depend on it.
android {
    namespace = "com.teckflame.netmeter.core.findingui"
    buildFeatures {
        compose = true
    }
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    api(project(":core:domain"))
    api(project(":core:designsystem"))
    implementation(libs.androidx.compose.foundation)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

// V0.7 step 10a (TC-V07-022): the golden records are recorded only with -Pnetmeter.recordFindingTexts=true (never in
// CI); without it the tests only compare with the committed records.
// V0.7 step 13b: the golden tests read these files from disk at run time, so they are declared as inputs: a change
// to any of them (a text-only edit of strings.xml included) re-runs the tests instead of leaving them up to date.
tasks.withType<Test>().configureEach {
    val name = "netmeter.recordFindingTexts"
    providers.gradleProperty(name).orNull?.let { systemProperty(name, it) }
    inputs.files(
        "src/main/res/values/strings.xml",
        "src/androidTest/assets/golden/string-templates.txt",
        "src/test/resources/golden/appsecurity-finding-texts.txt",
        "src/test/resources/golden/networksecurity-finding-texts.txt",
        rootProject.file("core/detection/src/test/resources/snapshot/rule-outputs.txt"),
        rootProject.file("core/detection/src/test/resources/snapshot/correlation-outputs.txt"),
    ).withPropertyName("findingTextSources").withPathSensitivity(PathSensitivity.RELATIVE)
}
