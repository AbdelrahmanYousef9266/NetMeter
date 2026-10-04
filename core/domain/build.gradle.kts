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
