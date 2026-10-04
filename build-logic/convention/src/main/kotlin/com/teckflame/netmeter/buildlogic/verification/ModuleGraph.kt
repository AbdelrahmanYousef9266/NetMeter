package com.teckflame.netmeter.buildlogic.verification

import java.io.Serializable

/**
 * Declared (main, non-test) dependencies of one module.
 *
 * @property externalGroups groups of declared external dependencies.
 */
data class ModuleInfo(
    val path: String,
    val isAndroid: Boolean,
    val projectDependencies: Set<String>,
    val externalGroups: Set<String>,
) : Serializable

/** Modules that must stay pure Kotlin/JVM (NFR-MAINT-003). */
val PURE_JVM_MODULES: Set<String> = setOf(":core:domain", ":core:testing")

private val FEATURE_FORBIDDEN_TARGETS = setOf(":core:data", ":core:database", ":core:vpn")
private val ANDROID_GROUP_PREFIXES = listOf("androidx.", "com.android.", "com.google.android.")

/** Returns every violation of the dependency rules in Component Architecture. Empty means compliant. */
fun verifyModuleGraph(modules: Collection<ModuleInfo>): List<String> {
    val violations = mutableListOf<String>()
    modules.forEach { module ->
        val path = module.path
        if (path.startsWith(":feature:")) {
            module.projectDependencies.filter { it in FEATURE_FORBIDDEN_TARGETS || it.startsWith(":feature:") }
                .forEach { violations += "$path must not depend on $it" }
        }
        if (path in PURE_JVM_MODULES) {
            if (module.isAndroid) violations += "$path must be a pure Kotlin/JVM module but applies an Android plugin"
            module.externalGroups.filter { group -> ANDROID_GROUP_PREFIXES.any { group.startsWith(it) } }
                .forEach { violations += "$path must not depend on Android artifacts ($it)" }
            val androidModules = modules.filter { it.isAndroid }.map { it.path }.toSet()
            module.projectDependencies.filter { it in androidModules }
                .forEach { violations += "$path must not depend on Android module $it" }
        }
        if (path == ":core:domain" && module.projectDependencies.isNotEmpty()) {
            violations += ":core:domain must not depend on other modules (${module.projectDependencies.sorted()})"
        }
        if (path == ":core:data") {
            module.projectDependencies.filter { it.startsWith(":feature:") || it == ":core:designsystem" }
                .forEach { violations += ":core:data must not depend on $it" }
        }
    }
    return violations
}
