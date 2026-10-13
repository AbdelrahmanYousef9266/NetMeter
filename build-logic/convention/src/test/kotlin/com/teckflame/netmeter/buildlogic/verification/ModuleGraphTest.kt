package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Test

/** Fixture tests for the module dependency rules (TC-V01-017). */
class ModuleGraphTest {
    private val validGraph = listOf(
        ModuleInfo(
            ":app",
            true,
            setOf(":core:designsystem", ":core:data", ":core:detection", ":feature:dashboard", ":feature:settings"),
            setOf("androidx.activity"),
        ),
        ModuleInfo(":core:domain", false, emptySet(), setOf("org.jetbrains.kotlinx", "javax.inject")),
        ModuleInfo(":core:detection", false, setOf(":core:domain"), emptySet()),
        ModuleInfo(":core:testing", false, setOf(":core:domain", ":core:detection"), setOf("junit", "org.jetbrains.kotlinx")),
        ModuleInfo(":core:data", true, setOf(":core:domain"), setOf("com.google.dagger")),
        ModuleInfo(":core:designsystem", true, emptySet(), setOf("androidx.compose")),
        ModuleInfo(":core:findingui", true, setOf(":core:domain", ":core:designsystem"), setOf("androidx.compose")),
        ModuleInfo(
            ":feature:dashboard",
            true,
            setOf(":core:domain", ":core:designsystem", ":core:findingui"),
            setOf("androidx.navigation"),
        ),
        ModuleInfo(":feature:settings", true, setOf(":core:domain", ":core:designsystem"), setOf("androidx.navigation")),
    )

    private fun check(modules: List<ModuleInfo>) = verifyModuleGraph(modules).also { println("violations=$it") }

    private fun List<ModuleInfo>.replace(module: ModuleInfo) = map { if (it.path == module.path) module else it }

    @Test
    fun validGraphPasses() {
        assertEquals(emptyList<String>(), check(validGraph))
    }

    @Test
    fun featureDependingOnDataFails() {
        val bad = validGraph.replace(
            ModuleInfo(":feature:dashboard", true, setOf(":core:domain", ":core:designsystem", ":core:data"), emptySet()),
        )
        assertEquals(listOf(":feature:dashboard must not depend on :core:data"), check(bad))
    }

    @Test
    fun featureDependingOnFeatureFails() {
        val bad = validGraph.replace(ModuleInfo(":feature:settings", true, setOf(":core:domain", ":feature:dashboard"), emptySet()))
        assertEquals(listOf(":feature:settings must not depend on :feature:dashboard"), check(bad))
    }

    @Test
    fun domainWithAndroidFails() {
        val bad = validGraph.replace(ModuleInfo(":core:domain", true, setOf(":core:designsystem"), setOf("androidx.core")))
        assertEquals(
            listOf(
                ":core:domain must be a pure Kotlin/JVM module but applies an Android plugin",
                ":core:domain must not depend on Android artifacts (androidx.core)",
                ":core:domain must not depend on Android module :core:designsystem",
                ":core:domain must not depend on other modules ([:core:designsystem])",
                // :core:domain is now an Android module, so the pure-JVM modules depending on it are also violations.
                ":core:detection must not depend on Android module :core:domain",
                ":core:testing must not depend on Android module :core:domain",
            ),
            check(bad),
        )
    }

    @Test
    fun dataDependingOnFeatureFails() {
        val bad = validGraph.replace(ModuleInfo(":core:data", true, setOf(":core:domain", ":feature:settings"), emptySet()))
        assertEquals(listOf(":core:data must not depend on :feature:settings"), check(bad))
    }

    /** V0.7 step 6: only :app (and the test-support module) may declare the detection engine. */
    @Test
    fun featureDependingOnDetectionFails() {
        val bad = validGraph.replace(
            ModuleInfo(":feature:dashboard", true, setOf(":core:domain", ":core:designsystem", ":core:detection"), emptySet()),
        )
        assertEquals(
            listOf(":feature:dashboard must not depend on :core:detection (only :app wires the detection engine)"),
            check(bad),
        )
    }

    @Test
    fun dataDependingOnDetectionFails() {
        val bad = validGraph.replace(ModuleInfo(":core:data", true, setOf(":core:domain", ":core:detection"), emptySet()))
        assertEquals(
            listOf(":core:data must not depend on :core:detection (only :app wires the detection engine)"),
            check(bad),
        )
    }

    @Test
    fun detectionDependingOnAnotherModuleFails() {
        val bad = validGraph.replace(ModuleInfo(":core:detection", false, setOf(":core:domain", ":core:testing"), emptySet()))
        assertEquals(
            listOf(
                ":core:detection may depend only on :core:domain, not on :core:testing",
                ":core:detection must not depend on :core:testing in production code (test and androidTest only)",
            ),
            check(bad),
        )
    }

    @Test
    fun testingDependingOnAnotherModuleFails() {
        val bad = validGraph.replace(
            ModuleInfo(":core:testing", false, setOf(":core:domain", ":core:detection", ":core:data"), emptySet()),
        )
        assertEquals(
            listOf(
                ":core:testing must not depend on Android module :core:data",
                ":core:testing may depend only on :core:domain and :core:detection, not on :core:data",
            ),
            check(bad),
        )
    }

    @Test
    fun productionCodeDependingOnTestingFails() {
        val bad = validGraph.replace(ModuleInfo(":core:data", true, setOf(":core:domain", ":core:testing"), emptySet()))
        assertEquals(
            listOf(":core:data must not depend on :core:testing in production code (test and androidTest only)"),
            check(bad),
        )
    }

    /** V0.7 step 10b (OD-074): `:core:findingui` may depend only on `:core:domain` and `:core:designsystem`. */
    @Test
    fun findinguiDependingOnDetectionFails() {
        val bad = validGraph.replace(findingui(":core:detection"))
        assertEquals(
            listOf(
                ":core:findingui must not depend on :core:detection (only :app wires the detection engine)",
                ":core:findingui may depend only on :core:domain and :core:designsystem, not on :core:detection",
            ),
            check(bad),
        )
    }

    @Test
    fun findinguiDependingOnDataFails() {
        val bad = validGraph.replace(findingui(":core:data"))
        assertEquals(
            listOf(":core:findingui may depend only on :core:domain and :core:designsystem, not on :core:data"),
            check(bad),
        )
    }

    @Test
    fun findinguiDependingOnAFeatureFails() {
        val bad = validGraph.replace(findingui(":feature:settings"))
        assertEquals(
            listOf(":core:findingui may depend only on :core:domain and :core:designsystem, not on :feature:settings"),
            check(bad),
        )
    }

    @Test
    fun findinguiAsAJvmModuleFails() {
        val bad = validGraph.replace(ModuleInfo(":core:findingui", false, setOf(":core:domain"), emptySet()))
        assertEquals(listOf(":core:findingui must be an Android library (it holds string resources)"), check(bad))
    }

    private fun findingui(extra: String) =
        ModuleInfo(":core:findingui", true, setOf(":core:domain", ":core:designsystem", extra), emptySet())

    /** V0.7 step 11 (OD-074): `:feature:alerts` may depend only on `:core:domain`, `:core:designsystem`, `:core:findingui`. */
    @Test
    fun alertsWithItsThreeModulesPasses() {
        assertEquals(emptyList<String>(), check(validGraph + alerts()))
    }

    @Test
    fun alertsDependingOnDetectionFails() {
        assertEquals(
            listOf(
                ":feature:alerts must not depend on :core:detection (only :app wires the detection engine)",
                alertsRule(":core:detection"),
            ),
            check(validGraph + alerts(":core:detection")),
        )
    }

    @Test
    fun alertsDependingOnDataFails() {
        assertEquals(
            listOf(":feature:alerts must not depend on :core:data", alertsRule(":core:data")),
            check(validGraph + alerts(":core:data")),
        )
    }

    @Test
    fun alertsDependingOnAnotherFeatureFails() {
        assertEquals(
            listOf(":feature:alerts must not depend on :feature:settings", alertsRule(":feature:settings")),
            check(validGraph + alerts(":feature:settings")),
        )
    }

    private fun alerts(vararg extra: String) = ModuleInfo(
        ":feature:alerts",
        true,
        setOf(":core:domain", ":core:designsystem", ":core:findingui") + extra,
        setOf("androidx.navigation"),
    )

    private fun alertsRule(target: String) =
        ":feature:alerts may depend only on :core:domain, :core:designsystem, and :core:findingui, not on $target"
}
