plugins {
    alias(libs.plugins.netmeter.jvm.library)
}

dependencies {
    // Flow appears in the public repository and use-case API.
    api(libs.kotlinx.coroutines.core)
    // @Inject constructors and @Qualifier annotations, without depending on Hilt or Android.
    api(libs.javax.inject)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// V0.5 TC-V05-007: InstallSourceReplayTest reads the local probe output from `-Pnetmeter.probeDir=<path>` if given,
// otherwise from `Claude outputs/v05-probe`; it is skipped when the folder is absent (CI).
tasks.withType<Test>().configureEach {
    providers.gradleProperty("netmeter.probeDir").orNull?.let { systemProperty("netmeter.probeDir", it) }
}
