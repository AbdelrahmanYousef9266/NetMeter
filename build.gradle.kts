// Root build file. Plugins are declared here with `apply false` so that every module
// and the build-logic convention plugins resolve the same versions from the catalog.
import com.teckflame.netmeter.buildlogic.verification.VerifyModuleGraphTask
import com.teckflame.netmeter.buildlogic.verification.toModuleInfo

plugins {
    // `check`/`build` lifecycle at the root, so `./gradlew build` runs the root-level checks below.
    base
    // Puts the build-logic classes (verification tasks) on this script's classpath.
    alias(libs.plugins.netmeter.jvm.library) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.detekt) apply false
}

// NFR-MAINT-003 / TC-V01-017: module dependency rules (Component Architecture, dependency rules).
val verifyModuleGraph = tasks.register<VerifyModuleGraphTask>("verifyModuleGraph") {
    group = "verification"
    description = "Checks the module dependency rules."
    modules.set(provider { subprojects.filter { it.buildFile.exists() }.map { it.toModuleInfo() } })
    report.set(layout.buildDirectory.file("reports/verification/module-graph.txt"))
}

tasks.named("check") {
    dependsOn(verifyModuleGraph)
    // Fixture tests of the verification rules live in the build-logic included build.
    dependsOn(gradle.includedBuild("build-logic").task(":convention:check"))
}
