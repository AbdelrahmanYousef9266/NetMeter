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

/** Modules that must stay pure Kotlin/JVM (NFR-MAINT-003). V0.7: the detection engine (OD-066). */
val PURE_JVM_MODULES: Set<String> = setOf(":core:domain", ":core:detection", ":core:testing")

/**
 * V0.7 (OD-066, step 6 option A): the only modules that may declare `:core:detection` in a production configuration.
 * `:app` wires the engine; `:core:testing` offers it to tests through the domain ports and is itself never a
 * production dependency (rule below).
 */
private val DETECTION_USERS = setOf(":app", ":core:testing")

/**
 * V0.7 (OD-074, step 10): `:core:findingui` holds finding strings, the explanation-key-to-text mapping, and shared
 * finding composables only, no rule logic; it is an Android library that may depend only on these modules. Features
 * may depend on it.
 */
private val FINDINGUI_DEPENDENCIES = setOf(":core:domain", ":core:designsystem")

/**
 * V0.7 (UI-SCR-060, OD-073, OD-074; step 11): the alert center reads findings through the domain and shows them with
 * the shared finding text and composables; it may depend only on these modules (never on another feature, the data
 * layer, or the detection engine).
 */
private val ALERTS_DEPENDENCIES = setOf(":core:domain", ":core:designsystem", ":core:findingui")

/** V0.7: what `:core:testing` may depend on. */
private val TESTING_DEPENDENCIES = setOf(":core:domain", ":core:detection")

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
        if (":core:detection" in module.projectDependencies && path !in DETECTION_USERS) {
            violations += "$path must not depend on :core:detection (only :app wires the detection engine)"
        }
        if (path == ":core:detection") {
            module.projectDependencies.filter { it != ":core:domain" }
                .forEach { violations += ":core:detection may depend only on :core:domain, not on $it" }
        }
        if (path == ":core:testing") {
            module.projectDependencies.filter { it !in TESTING_DEPENDENCIES }
                .forEach { violations += ":core:testing may depend only on :core:domain and :core:detection, not on $it" }
        }
        if (path == ":core:findingui") {
            if (!module.isAndroid) violations += ":core:findingui must be an Android library (it holds string resources)"
            module.projectDependencies.filter { it !in FINDINGUI_DEPENDENCIES }.forEach {
                violations += ":core:findingui may depend only on :core:domain and :core:designsystem, not on $it"
            }
        }
        if (path == ":feature:alerts") {
            module.projectDependencies.filter { it !in ALERTS_DEPENDENCIES }.forEach {
                violations += ":feature:alerts may depend only on :core:domain, :core:designsystem, and :core:findingui, " +
                    "not on $it"
            }
        }
        if (":core:testing" in module.projectDependencies) {
            violations += "$path must not depend on :core:testing in production code (test and androidTest only)"
        }
        if (path == ":core:data") {
            module.projectDependencies.filter { it.startsWith(":feature:") || it == ":core:designsystem" }
                .forEach { violations += ":core:data must not depend on $it" }
        }
    }
    return violations
}
