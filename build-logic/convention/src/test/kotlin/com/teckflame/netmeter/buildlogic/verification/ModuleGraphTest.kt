package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Test

/** Fixture tests for the module dependency rules (TC-V01-017). */
class ModuleGraphTest {
    private val validGraph = listOf(
        ModuleInfo(":app", true, setOf(":core:designsystem", ":core:data", ":feature:dashboard", ":feature:settings"), setOf("androidx.activity")),
        ModuleInfo(":core:domain", false, emptySet(), setOf("org.jetbrains.kotlinx", "javax.inject")),
        ModuleInfo(":core:testing", false, setOf(":core:domain"), setOf("junit", "org.jetbrains.kotlinx")),
        ModuleInfo(":core:data", true, setOf(":core:domain"), setOf("com.google.dagger")),
        ModuleInfo(":core:designsystem", true, emptySet(), setOf("androidx.compose")),
        ModuleInfo(":feature:dashboard", true, setOf(":core:domain", ":core:designsystem"), setOf("androidx.navigation")),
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
                // :core:domain is now an Android module, so the pure-JVM :core:testing depending on it is also a violation.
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
}
