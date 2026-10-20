package com.teckflame.netmeter.buildlogic.verification

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.attributes.Attribute
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

private val ARTIFACT_TYPE: Attribute<String> = Attribute.of("artifactType", String::class.java)

/**
 * The build types that ship or measure the release build: `release`, and `benchmark` (V0.95 step 4, OD-105: R8 as
 * release, not debuggable, profileable). Each gets every release gate and the release allowlists.
 */
private val RELEASE_LIKE_BUILD_TYPES = setOf("release", "benchmark")

/**
 * Registers the merged-manifest checks (every variant) and, for the release-like build types (release, benchmark), the
 * backup-rules, dependency-denylist, and pure-JVM API-level checks for the application module, and makes `check` depend
 * on them (NFR-BUILD-002; benchmark since V0.95 step 4).
 */
internal fun Project.registerAppVerificationTasks() {
    val manifestConfig = rootProject.layout.projectDirectory.dir("config/manifest")
    val denylistFile = rootProject.layout.projectDirectory.file("config/dependencies/denylist.txt")

    // Read when the release runtime classpath is resolved, after every project is configured.
    val pureJvmProjects by lazy {
        rootProject.subprojects
            .filter { it.pluginManager.hasPlugin("java") && !it.pluginManager.hasPlugin("com.android.base") }
            .map { it.path }
            .toSet()
    }

    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants { variant ->
            val variantName = variant.name.replaceFirstChar { it.uppercase() }
            val releaseLike = variant.buildType in RELEASE_LIKE_BUILD_TYPES
            tasks.register<VerifyMergedManifestTask>("verify${variantName}MergedManifest") {
                group = "verification"
                description = "Checks the ${variant.name} merged manifest against the allowlists in config/manifest."
                mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                applicationId.set(variant.applicationId)
                requireNonDebuggable.set(releaseLike)
                permissionAllowlist.set(manifestConfig.file("permission-allowlist.txt"))
                forbiddenPermissions.set(manifestConfig.file("forbidden-permissions.txt"))
                queriesAllowlist.set(manifestConfig.file("queries-allowlist.txt"))
                exportedAllowlists.from(manifestConfig.file("exported-allowlist.txt"))
                componentAllowlists.from(manifestConfig.file("component-allowlist.txt"))
                if (!releaseLike) {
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
            if (releaseLike) {
                // PRIV-CTRL-003 (TC-V04-017): the rule files the manifest names exclude every NetMeter file.
                tasks.register<VerifyBackupRulesTask>("verify${variantName}BackupRules") {
                    group = "verification"
                    description = "Checks that the backup rules exclude all app data from backup and device transfer."
                    mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                    xmlDirectory.set(layout.projectDirectory.dir("src/main/res/xml"))
                    xmlResources.from(layout.projectDirectory.dir("src/main/res/xml"))
                    report.set(layout.buildDirectory.file("reports/verification/${variant.name}-backup-rules.txt"))
                }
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
                // RISK-041: Lint's NewApi never checks pure-JVM modules, so their classes are checked against the
                // compile SDK's api-versions.xml. Every pure-JVM project on the release runtime classpath is included
                // automatically; Android libraries are left to Lint.
                fun runtimeJars(pureJvmProjectsOnly: Boolean) = variant.runtimeConfiguration.incoming.artifactView {
                    attributes { attribute(ARTIFACT_TYPE, "jar") }
                    lenient(true)
                    if (pureJvmProjectsOnly) {
                        componentFilter { it is ProjectComponentIdentifier && it.projectPath in pureJvmProjects }
                    }
                }.files
                tasks.register<VerifyJvmModuleApiLevelTask>("verify${variantName}JvmModuleApiLevel") {
                    group = "verification"
                    description = "Fails if a pure-JVM module uses a Java API newer than minSdk (RISK-041)."
                    moduleJars.from(runtimeJars(pureJvmProjectsOnly = true))
                    libraryJars.from(runtimeJars(pureJvmProjectsOnly = false))
                    apiVersions.from(
                        sdkComponents.bootClasspath.map { files ->
                            files.map { it.asFile }.filter { it.name == "android.jar" }
                                .map { it.parentFile.resolve("data/api-versions.xml") }
                        },
                    )
                    minSdk.set(variant.minSdk.apiLevel)
                    rootDirectory.set(rootProject.layout.projectDirectory)
                    report.set(layout.buildDirectory.file("reports/verification/${variant.name}-jvm-module-api-level.txt"))
                }
            }
        }
    }

    tasks.named("check").configure {
        dependsOn(
            "verifyDebugMergedManifest",
            "verifyReleaseMergedManifest",
            "verifyReleaseDependencyDenylist",
            "verifyReleaseJvmModuleApiLevel",
            "verifyReleaseBackupRules",
            "verifyBenchmarkMergedManifest",
            "verifyBenchmarkDependencyDenylist",
            "verifyBenchmarkJvmModuleApiLevel",
            "verifyBenchmarkBackupRules",
        )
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
