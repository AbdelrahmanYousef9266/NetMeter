package com.teckflame.netmeter.buildlogic

import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.Lint
import dev.detekt.gradle.extensions.DetektExtension
import dev.detekt.gradle.extensions.FailOnSeverity
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport
import java.math.BigDecimal

/**
 * NFR-MAINT-001 / TC-V01-018: detekt with zero allowed issues (any severity fails), including ktlint
 * formatting rules. Runs on main, unit-test, and instrumented-test sources; `check` depends on `detekt`.
 */
internal fun Project.configureDetekt() {
    pluginManager.apply("dev.detekt")
    extensions.configure<DetektExtension> {
        buildUponDefaultConfig.set(true)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        source.setFrom(files("src/main/kotlin", "src/test/kotlin", "src/androidTest/kotlin"))
        failOnSeverity.set(FailOnSeverity.Info)
        basePath.set(rootProject.layout.projectDirectory)
        parallel.set(true)
    }
    dependencies {
        add("detektPlugins", libs.findLibrary("detekt.rules.ktlint.wrapper").get())
    }
}

/** NFR-MAINT-001: Android Lint fails on warnings too. No baseline (Testing Strategy). */
internal fun Lint.configureLintAsErrors() {
    warningsAsErrors = true
    abortOnError = true
}

/** Line-coverage minimums (NFR-MAINT-002). Detection engine (≥ 90%) is added with `:core:detection` in V0.7. */
private val DOMAIN_MIN_LINE_COVERAGE = BigDecimal("0.80")
private val VIEW_MODEL_MIN_LINE_COVERAGE = BigDecimal("0.80")

/**
 * JaCoCo for pure JVM modules: XML/HTML report after tests. `:core:domain` must reach 80% line coverage,
 * enforced by `jacocoTestCoverageVerification`, which `check` depends on.
 */
internal fun Project.configureJvmCoverage() {
    pluginManager.apply("jacoco")
    tasks.withType<JacocoReport>().configureEach {
        reports {
            xml.required.set(true)
            html.required.set(true)
        }
    }
    tasks.named("test") { finalizedBy("jacocoTestReport") }
    if (path == ":core:domain") {
        tasks.withType<JacocoCoverageVerification>().configureEach {
            violationRules {
                rule {
                    limit {
                        counter = "LINE"
                        minimum = DOMAIN_MIN_LINE_COVERAGE
                    }
                }
            }
        }
        tasks.named("check") { dependsOn("jacocoTestCoverageVerification") }
    }
}

/**
 * JaCoCo for Android library modules. AGP instruments debug unit tests and writes the report with
 * `createDebugUnitTestCoverageReport`. Feature modules also verify ≥ 80% line coverage of ViewModel classes.
 */
internal fun Project.configureAndroidCoverage(extension: CommonExtension) {
    extension.buildTypes.getByName("debug").enableUnitTestCoverage = true
    // AGP's report task fails when a module has no unit tests, so wire it only where tests exist.
    if (file("src/test").exists()) {
        tasks.named("check") { dependsOn("createDebugUnitTestCoverageReport") }
    }
}

/** Feature modules: ViewModel classes need ≥ 80% line coverage from debug unit tests (NFR-MAINT-002). */
internal fun Project.configureViewModelCoverage() {
    pluginManager.apply("jacoco")
    val viewModelSources = fileTree("src/main/kotlin") { include("**/*ViewModel.kt") }
    val verify = tasks.register<JacocoCoverageVerification>("verifyViewModelCoverage") {
        group = "verification"
        description = "Fails if ViewModel line coverage is below 80% (NFR-MAINT-002)."
        dependsOn("testDebugUnitTest")
        executionData.setFrom(
            layout.buildDirectory.file("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"),
        )
        classDirectories.setFrom(
            layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes").map { dir ->
                fileTree(dir) { include("**/*ViewModel.class", "**/*ViewModel$*.class") }
            },
        )
        sourceDirectories.setFrom(files("src/main/kotlin"))
        // Guard against passing vacuously if the compiled-classes location changes.
        doFirst {
            if (!viewModelSources.isEmpty && classDirectories.asFileTree.isEmpty) {
                throw org.gradle.api.GradleException("ViewModel sources exist but no ViewModel classes were found for coverage.")
            }
        }
        violationRules {
            rule {
                limit {
                    counter = "LINE"
                    minimum = VIEW_MODEL_MIN_LINE_COVERAGE
                }
            }
        }
    }
    tasks.named("check") { dependsOn(verify) }
}
