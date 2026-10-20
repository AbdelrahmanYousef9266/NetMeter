package com.teckflame.netmeter.buildlogic.verification

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import java.util.jar.JarFile

private fun failOrReport(report: RegularFileProperty, title: String, violations: List<String>) {
    val file = report.get().asFile
    file.parentFile.mkdirs()
    if (violations.isEmpty()) {
        file.writeText("$title: OK\n")
        return
    }
    val message = buildString {
        appendLine("$title: ${violations.size} violation(s)")
        violations.forEach { appendLine(" - $it") }
    }
    file.writeText(message)
    throw GradleException(message)
}

/**
 * SEC-CTRL-001, SEC-CTRL-002, SEC-CTRL-016, SEC-CTRL-017, SEC-CTRL-018, PRIV-CTRL-003, PRIV-CTRL-011: checks one
 * variant's merged manifest.
 */
@CacheableTask
abstract class VerifyMergedManifestTask : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val permissionAllowlist: RegularFileProperty

    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val forbiddenPermissions: RegularFileProperty

    /** SEC-CTRL-016: the only allowed `<queries>` intents. */
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val queriesAllowlist: RegularFileProperty

    /** Exported-component allowlist files. Release uses only the main file; debug adds the debug-only file. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val exportedAllowlists: ConfigurableFileCollection

    /** SEC-CTRL-017 component allowlist files. Release uses only the main file; debug adds the debug-only file. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val componentAllowlists: ConfigurableFileCollection

    /** AGP's manifest-merger blame report, if present; only used to name where a component came from. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergeBlameReport: ConfigurableFileCollection

    /** Only used to print manifest paths relative to the repository root. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:Input
    abstract val applicationId: Property<String>

    @get:Input
    abstract val requireNonDebuggable: Property<Boolean>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val policy = ManifestPolicy(
            permissionAllowlist = parsePermissionAllowlist(permissionAllowlist.get().asFile.readText(), applicationId.get()),
            forbiddenPermissions = policyLines(forbiddenPermissions.get().asFile.readText()).toSet(),
            exportedAllowlist = exportedAllowlists.files.sortedBy { it.name }
                .map { parseExportedAllowlist(it.readText()) }
                .fold(emptyMap()) { all, next -> all + next },
            requireNonDebuggable = requireNonDebuggable.get(),
            allowedQueryIntents = parseQueriesAllowlist(queriesAllowlist.get().asFile.readText()),
            componentAllowlist = componentAllowlists.files.flatMap { parseComponentAllowlist(it.readText()) }.toSet(),
        )
        val origins = mergeBlameReport.files.filter { it.isFile }
            .fold(emptyMap<String, String>()) { all, file ->
                all + parseManifestBlameOrigins(file.readText(), rootDirectory.get().asFile.path)
            }
        val violations = mergedManifest.get().asFile.inputStream().use { verifyManifest(it, policy, origins) }
        failOrReport(report, "Merged manifest check (${mergedManifest.get().asFile.name})", violations)
    }
}

/** SEC-CTRL-005: no denylisted group on the resolved runtime classpath. */
@CacheableTask
abstract class VerifyDependencyDenylistTask : DefaultTask() {
    /** Resolved runtime modules as `group:module:version`. */
    @get:Input
    abstract val resolvedModules: SetProperty<String>

    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val denylist: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val denied = findDeniedDependencies(resolvedModules.get(), policyLines(denylist.get().asFile.readText()))
        failOrReport(report, "Dependency denylist check", denied.map { "Denylisted dependency: $it" })
    }
}

/** NFR-MAINT-003: module dependency rules (Component Architecture). */
@CacheableTask
abstract class VerifyModuleGraphTask : DefaultTask() {
    @get:Input
    abstract val modules: ListProperty<ModuleInfo>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        failOrReport(report, "Module dependency rules", verifyModuleGraph(modules.get()))
    }
}

/**
 * PRIV-CTRL-012 (ADR-0013): production sources must not reference `UsageStatsManager` or any other usage-events
 * API ([FORBIDDEN_USAGE_APIS]). `NetworkStatsManager` is allowed. Fails if no source files are found, so it cannot
 * pass vacuously.
 */
@CacheableTask
abstract class VerifyNoUsageEventsApiTask : DefaultTask() {
    /** Kotlin and Java files under every module's `src/main`. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    /** Only used to print paths relative to the repository root. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val root = rootDirectory.get().asFile
        val files = sources.asFileTree.files.sortedBy { it.path }
        if (files.isEmpty()) throw GradleException("Usage-events API check found no production sources to check.")
        val violations = files.flatMap { findForbiddenUsageApis(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }
        failOrReport(report, "Usage-events API check (${files.size} files)", violations)
    }
}

/**
 * SEC-CTRL-018 (OD-036): production sources must not enable Room's multi-instance invalidation
 * ([FORBIDDEN_ROOM_APIS]). Fails if no source files are found, so it cannot pass vacuously.
 */
/**
 * CI gate 14 (OD-044, NFR-TRUST-001, FR-PRIVACY-008): no `strings.xml` of any module, and no string literal in the
 * named Kotlin text files ([KOTLIN_TEXT_FILES]), contains a banned word or one of its forms ([BANNED_WORD_FORMS]).
 * No exceptions. Fails if no `strings.xml` is found, so it cannot pass vacuously, and if a named Kotlin file is
 * missing.
 */
@CacheableTask
abstract class VerifyNoBannedWordsTask : DefaultTask() {
    /** Every `strings.xml` in a `res/values` or `res/values-<qualifier>` folder of every module and source set. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    /** The named Kotlin text files, as files (so a change or a deletion reruns the check). */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val kotlinSources: ConfigurableFileCollection

    /** The named Kotlin text files, relative to [rootDirectory] ([KOTLIN_TEXT_FILES]). */
    @get:Input
    abstract val kotlinFiles: ListProperty<String>

    /** Resolves [kotlinFiles] and prints paths relative to the repository root. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val root = rootDirectory.get().asFile
        val files = sources.asFileTree.files.sortedBy { it.path }
        if (files.isEmpty()) throw GradleException("Banned-word check found no strings.xml to check.")
        val named = kotlinFiles.get()
        val violations = files.flatMap { findBannedWords(it.relativeTo(root).invariantSeparatorsPath, it.readText()) } +
            missingKotlinTextFiles({ root.resolve(it).isFile }, named) +
            named.filter { root.resolve(it).isFile }.flatMap { findBannedWordsInKotlin(it, root.resolve(it).readText()) }
        val title = "Banned-word check, gate 14 (${files.size} strings.xml files, ${named.size} Kotlin text files)"
        failOrReport(report, title, violations)
    }
}

@CacheableTask
abstract class VerifyNoMultiInstanceInvalidationTask : DefaultTask() {
    /** Kotlin and Java files under every module's `src/main`. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    /** Only used to print paths relative to the repository root. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val root = rootDirectory.get().asFile
        val files = sources.asFileTree.files.sortedBy { it.path }
        if (files.isEmpty()) throw GradleException("Room invalidation check found no production sources to check.")
        val violations = files.flatMap { findForbiddenRoomApis(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }
        failOrReport(report, "Room multi-instance invalidation check (${files.size} files)", violations)
    }
}

/**
 * OD-097, NFR-BATTERY-001 (V0.9): no background work. Production sources must not reference a scheduling or
 * background API ([FORBIDDEN_BACKGROUND_SCHEDULING_APIS], comments ignored, strings checked) or extend a service or
 * receiver class ([FORBIDDEN_BACKGROUND_SUPERCLASSES]), and no module manifest may declare NetMeter's own `<service>`
 * or `<receiver>`. Permissions and library components stay with `verify<Variant>MergedManifest`. Fails if no source
 * files are found, so it cannot pass vacuously.
 */
@CacheableTask
abstract class VerifyNoBackgroundSchedulingTask : DefaultTask() {
    /** Kotlin and Java files under every module's `src/main`. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    /** Every module's `src/main/AndroidManifest.xml`. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val manifests: ConfigurableFileCollection

    /** NetMeter's package (`com.teckflame.netmeter`): components under it are NetMeter's own. */
    @get:Input
    abstract val ownPackage: Property<String>

    /** Only used to print paths relative to the repository root. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val root = rootDirectory.get().asFile
        val files = sources.asFileTree.files.sortedBy { it.path }
        if (files.isEmpty()) throw GradleException("Background scheduling check found no production sources to check.")
        val manifestFiles = manifests.asFileTree.files.sortedBy { it.path }
        val violations = files.flatMap { findBackgroundScheduling(it.relativeTo(root).invariantSeparatorsPath, it.readText()) } +
            manifestFiles.flatMap { file ->
                file.inputStream().use { findOwnBackgroundComponents(file.relativeTo(root).invariantSeparatorsPath, it, ownPackage.get()) }
            }
        failOrReport(report, "Background scheduling check (${files.size} files, ${manifestFiles.size} manifests)", violations)
    }
}

/**
 * PRIV-CTRL-013 (ADR-0014): production sources must not use Room's destructive migration fallbacks
 * ([findDestructiveMigrations]). Fails if no source files are found, so it cannot pass vacuously.
 */
@CacheableTask
abstract class VerifyNoDestructiveMigrationTask : DefaultTask() {
    /** Kotlin and Java files under every module's `src/main`. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    /** Only used to print paths relative to the repository root. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val root = rootDirectory.get().asFile
        val files = sources.asFileTree.files.sortedBy { it.path }
        if (files.isEmpty()) throw GradleException("Destructive-migration check found no production sources to check.")
        val violations = files.flatMap { findDestructiveMigrations(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }
        failOrReport(report, "Destructive-migration check (${files.size} files)", violations)
    }
}

/**
 * RISK-041: the classes of every pure-JVM module in the app must not use a `java.*` or `javax.*` class, method or
 * field that Android does not have at [minSdk] ([findApiViolations]). Fails if `api-versions.xml` is missing or
 * unreadable, or if there are no classes to check, so it cannot pass vacuously.
 */
@CacheableTask
abstract class VerifyJvmModuleApiLevelTask : DefaultTask() {
    /** The jars of the pure-JVM project modules on the app's runtime classpath (today `:core:domain`). */
    @get:Classpath
    abstract val moduleJars: ConfigurableFileCollection

    /** Every jar on the app's runtime classpath; a `javax.*` class that Android lacks but a jar here has ships in the APK. */
    @get:Classpath
    abstract val libraryJars: ConfigurableFileCollection

    /** `platforms/android-<compileSdk>/data/api-versions.xml`, next to the compile SDK's `android.jar`. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE)
    abstract val apiVersions: ConfigurableFileCollection

    @get:Input
    abstract val minSdk: Property<Int>

    /** Only used to print jar paths relative to the repository root. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val api = loadAndroidApiDatabase(apiVersions.files.singleOrNull())
        val libraryClasses = libraryJars.files.filter { it.isFile && it.extension == "jar" }
            .flatMap { jar -> JarFile(jar).use { file -> file.entries().toList().map { it.name } } }
            .filter { it.endsWith(".class") }
            .mapTo(mutableSetOf()) { it.removeSuffix(".class") }
        val root = rootDirectory.get().asFile
        val jars = moduleJars.files.filter { it.isFile && it.extension == "jar" }.sortedBy { it.path }
        var classCount = 0
        val violations = jars.flatMap { jar ->
            JarFile(jar).use { file ->
                file.entries().toList().filter { it.name.endsWith(".class") }.sortedBy { it.name }.flatMap { entry ->
                    classCount++
                    val references = readClassFileReferences(file.getInputStream(entry).use { it.readBytes() })
                    val location = "${jar.relativeToOrSelf(root).invariantSeparatorsPath}!/${entry.name}"
                    findApiViolations(location, references, api, ApiLevel(minSdk.get())) { it in libraryClasses }
                }
            }
        }
        if (classCount == 0) {
            throw GradleException("Android API level check (RISK-041) found no pure-JVM module classes to check.")
        }
        failOrReport(
            report,
            "Android API level check of pure-JVM modules (minSdk ${minSdk.get()}, " +
                "${jars.joinToString { it.name }}, $classCount classes)",
            violations,
        )
    }
}

/**
 * PRIV-CTRL-003 / NFR-PRIVACY-004 (TC-V04-017): the backup rule files that the merged manifest names
 * (`android:dataExtractionRules`, `android:fullBackupContent`, as `@xml/<name>`) must exclude every NetMeter file
 * from cloud backup and device transfer ([verifyDataExtractionRules], [verifyFullBackupContent]).
 */
@CacheableTask
abstract class VerifyBackupRulesTask : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    /** The module's `src/main/res/xml` directory, where `@xml/<name>` resolves. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val xmlResources: ConfigurableFileCollection

    @get:Internal
    abstract val xmlDirectory: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val manifest = mergedManifest.get().asFile.readText()
        val violations = mutableListOf<String>()
        fun ruleFile(attribute: String): java.io.File? {
            val reference = Regex("android:$attribute=\"@xml/([A-Za-z0-9_]+)\"").find(manifest)?.groupValues?.get(1)
            if (reference == null) {
                violations += "merged manifest: android:$attribute is not an @xml resource"
                return null
            }
            val file = xmlDirectory.get().file("$reference.xml").asFile
            if (!file.isFile) violations += "android:$attribute names @xml/$reference, but ${file.name} does not exist"
            return file.takeIf { it.isFile }
        }
        ruleFile("dataExtractionRules")?.let { violations += verifyDataExtractionRules(it.name, it.readText()) }
        ruleFile("fullBackupContent")?.let { violations += verifyFullBackupContent(it.name, it.readText()) }
        failOrReport(report, "Backup rules check (PRIV-CTRL-003)", violations)
    }
}

/**
 * V0.95 step 4 (OD-016, ADR-0020, SEC-CTRL-009, TC-V095-011): no signing material in the repository. Walks the whole
 * project tree except build outputs, Gradle and IDE state, `.git`, and "Claude outputs" ([findSigningMaterialIn]), and
 * fails on a keystore or key file, a signing property file, or a `NETMETER_UPLOAD_*` key in any `gradle.properties` or
 * `local.properties`. Untracked: a new file anywhere must be found, so it never reports up to date.
 */
@UntrackedTask(because = "It scans the whole project tree; a newly added file anywhere must always be found.")
abstract class VerifyNoKeystoresInRepoTask : DefaultTask() {
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val violations = findSigningMaterialIn(rootDirectory.get().asFile)
        failOrReport(report, "Signing material check (keys must live outside the repository)", violations)
    }
}
