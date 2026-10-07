package com.teckflame.netmeter.buildlogic.verification

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

/**
 * Registers the merged-manifest checks (debug and release) and the release dependency denylist check
 * for the application module, and makes `check` depend on them (NFR-BUILD-002).
 */
internal fun Project.registerAppVerificationTasks() {
    val manifestConfig = rootProject.layout.projectDirectory.dir("config/manifest")
    val denylistFile = rootProject.layout.projectDirectory.file("config/dependencies/denylist.txt")

    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants { variant ->
            val variantName = variant.name.replaceFirstChar { it.uppercase() }
            tasks.register<VerifyMergedManifestTask>("verify${variantName}MergedManifest") {
                group = "verification"
                description = "Checks the ${variant.name} merged manifest against the allowlists in config/manifest."
                mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                applicationId.set(variant.applicationId)
                requireNonDebuggable.set(variant.buildType == "release")
                permissionAllowlist.set(manifestConfig.file("permission-allowlist.txt"))
                forbiddenPermissions.set(manifestConfig.file("forbidden-permissions.txt"))
                queriesAllowlist.set(manifestConfig.file("queries-allowlist.txt"))
                exportedAllowlists.from(manifestConfig.file("exported-allowlist.txt"))
                componentAllowlists.from(manifestConfig.file("component-allowlist.txt"))
                if (variant.buildType != "release") {
                    exportedAllowlists.from(manifestConfig.file("exported-allowlist-debug.txt"))
                    componentAllowlists.from(manifestConfig.file("component-allowlist-debug.txt"))
                }
                // Written by the same AGP task as the merged manifest; names the source of each component.
                mergeBlameReport.from(
                    layout.buildDirectory.file(
                        "intermediates/manifest_merge_blame_file/${variant.name}/process${variantName}MainManifest/" +
                            "manifest-merger-blame-${variant.name}-report.txt",
                    ),
                )
                dependsOn("process${variantName}MainManifest")
                rootDirectory.set(rootProject.layout.projectDirectory)
                report.set(layout.buildDirectory.file("reports/verification/${variant.name}-merged-manifest.txt"))
            }
            if (variant.buildType == "release") {
                tasks.register<VerifyDependencyDenylistTask>("verify${variantName}DependencyDenylist") {
                    group = "verification"
                    description = "Fails if a denylisted dependency is on the ${variant.name} runtime classpath."
                    resolvedModules.set(
                        variant.runtimeConfiguration.incoming.resolutionResult.rootComponent.map { root ->
                            root.moduleCoordinates()
                        },
                    )
                    denylist.set(denylistFile)
                    report.set(layout.buildDirectory.file("reports/verification/${variant.name}-dependency-denylist.txt"))
                }
            }
        }
    }

    tasks.named("check").configure {
        dependsOn("verifyDebugMergedManifest", "verifyReleaseMergedManifest", "verifyReleaseDependencyDenylist")
    }
}

/** All external modules reachable from [this] root component, as `group:module:version`. */
private fun ResolvedComponentResult.moduleCoordinates(): Set<String> {
    val seen = mutableSetOf<ResolvedComponentResult>()
    val result = mutableSetOf<String>()
    fun visit(component: ResolvedComponentResult) {
        if (!seen.add(component)) return
        (component.id as? ModuleComponentIdentifier)?.let { result += "${it.group}:${it.module}:${it.version}" }
        component.dependencies.filterIsInstance<ResolvedDependencyResult>().forEach { visit(it.selected) }
    }
    visit(this)
    return result
}

/** Declared main (non-test) dependencies of this project, for [verifyModuleGraph]. */
fun Project.toModuleInfo(): ModuleInfo {
    val declared = listOf("api", "implementation", "compileOnly", "runtimeOnly")
        .mapNotNull { configurations.findByName(it) }
        .flatMap { it.dependencies }
    return ModuleInfo(
        path = path,
        isAndroid = pluginManager.hasPlugin("com.android.application") || pluginManager.hasPlugin("com.android.library"),
        projectDependencies = declared.filterIsInstance<ProjectDependency>().map { it.path }.toSet(),
        externalGroups = declared.filterIsInstance<ExternalModuleDependency>().mapNotNull { it.group }.toSet(),
    )
}
