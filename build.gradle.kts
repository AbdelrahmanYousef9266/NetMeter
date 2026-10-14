// Root build file. Plugins are declared here with `apply false` so that every module
// and the build-logic convention plugins resolve the same versions from the catalog.
import com.teckflame.netmeter.buildlogic.verification.KOTLIN_TEXT_FILES
import com.teckflame.netmeter.buildlogic.verification.VerifyModuleGraphTask
import com.teckflame.netmeter.buildlogic.verification.VerifyNoBackgroundSchedulingTask
import com.teckflame.netmeter.buildlogic.verification.VerifyNoBannedWordsTask
import com.teckflame.netmeter.buildlogic.verification.VerifyNoDestructiveMigrationTask
import com.teckflame.netmeter.buildlogic.verification.VerifyNoMultiInstanceInvalidationTask
import com.teckflame.netmeter.buildlogic.verification.VerifyNoUsageEventsApiTask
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
    alias(libs.plugins.androidx.room3) apply false
    alias(libs.plugins.detekt) apply false
}

// NFR-MAINT-003 / TC-V01-017: module dependency rules (Component Architecture, dependency rules).
val verifyModuleGraph = tasks.register<VerifyModuleGraphTask>("verifyModuleGraph") {
    group = "verification"
    description = "Checks the module dependency rules."
    modules.set(provider { subprojects.filter { it.buildFile.exists() }.map { it.toModuleInfo() } })
    report.set(layout.buildDirectory.file("reports/verification/module-graph.txt"))
}

// PRIV-CTRL-012 / ADR-0013: Usage Access is for network data usage only. Fails if production code in any module
// references UsageStatsManager, usage events, or the other names in FORBIDDEN_USAGE_APIS (build-logic).
val verifyNoUsageEventsApi = tasks.register<VerifyNoUsageEventsApiTask>("verifyNoUsageEventsApi") {
    group = "verification"
    description = "Fails if production sources use UsageStatsManager or usage events (PRIV-CTRL-012)."
    sources.from(
        fileTree(layout.projectDirectory) {
            include("**/src/main/**/*.kt", "**/src/main/**/*.java")
            exclude("build-logic/**", "**/build/**", ".gradle/**", ".claude/**", "Claude outputs/**")
        },
    )
    rootDirectory.set(layout.projectDirectory)
    report.set(layout.buildDirectory.file("reports/verification/usage-events-api.txt"))
}

// SEC-CTRL-018 (OD-036): Room's multi-instance invalidation is never enabled in production sources.
val verifyNoMultiInstanceInvalidation =
    tasks.register<VerifyNoMultiInstanceInvalidationTask>("verifyNoMultiInstanceInvalidation") {
        group = "verification"
        description = "Fails if production sources enable Room multi-instance invalidation (SEC-CTRL-018)."
        sources.from(
            fileTree(layout.projectDirectory) {
                include("**/src/main/**/*.kt", "**/src/main/**/*.java")
                exclude("build-logic/**", "**/build/**", ".gradle/**", ".claude/**", "Claude outputs/**")
            },
        )
        rootDirectory.set(layout.projectDirectory)
        report.set(layout.buildDirectory.file("reports/verification/room-multi-instance-invalidation.txt"))
    }

// PRIV-CTRL-013 (ADR-0014): no Room destructive migration fallback in production sources.
val verifyNoDestructiveMigration = tasks.register<VerifyNoDestructiveMigrationTask>("verifyNoDestructiveMigration") {
    group = "verification"
    description = "Fails if production sources use a Room destructive migration fallback (PRIV-CTRL-013)."
    sources.from(
        fileTree(layout.projectDirectory) {
            include("**/src/main/**/*.kt", "**/src/main/**/*.java")
            exclude("build-logic/**", "**/build/**", ".gradle/**", ".claude/**", "Claude outputs/**")
        },
    )
    rootDirectory.set(layout.projectDirectory)
    report.set(layout.buildDirectory.file("reports/verification/destructive-migration.txt"))
}

// OD-097 / NFR-BATTERY-001 (V0.9): no background work. Fails if production sources in any module reference a
// scheduling or background API (WorkManager, JobScheduler, AlarmManager, foreground services, sync adapters; strings
// checked, comments ignored) or extend Service / BroadcastReceiver / LifecycleService, or if a module manifest
// declares NetMeter's own <service> or <receiver>. Permissions (forbidden-permissions.txt) and library components
// (component allowlist) stay with verify<Variant>MergedManifest; the WorkManager dependency with the denylist.
val verifyNoBackgroundScheduling = tasks.register<VerifyNoBackgroundSchedulingTask>("verifyNoBackgroundScheduling") {
    group = "verification"
    description = "Fails if production code schedules or runs background work, or declares its own service or receiver (OD-097)."
    sources.from(
        fileTree(layout.projectDirectory) {
            include("**/src/main/**/*.kt", "**/src/main/**/*.java")
            exclude("build-logic/**", "**/build/**", ".gradle/**", ".claude/**", "Claude outputs/**")
        },
    )
    manifests.from(
        fileTree(layout.projectDirectory) {
            include("**/src/main/AndroidManifest.xml")
            exclude("build-logic/**", "**/build/**", ".gradle/**", ".claude/**", "Claude outputs/**")
        },
    )
    ownPackage.set("com.teckflame.netmeter")
    rootDirectory.set(layout.projectDirectory)
    report.set(layout.buildDirectory.file("reports/verification/background-scheduling.txt"))
}

// Gate 14 (OD-044, NFR-TRUST-001, FR-PRIVACY-008): no user-facing text may contain a banned word or one of its forms
// (BANNED_WORD_FORMS in build-logic): every strings.xml of every module, source set, and locale, and the string
// literals of the Kotlin files named in KOTLIN_TEXT_FILES (a missing named file fails). No exceptions.
val verifyNoBannedWords = tasks.register<VerifyNoBannedWordsTask>("verifyNoBannedWords") {
    group = "verification"
    description = "Fails if user-facing text (strings.xml, named Kotlin files) has a banned word (gate 14)."
    sources.from(
        fileTree(layout.projectDirectory) {
            include("**/src/*/res/values*/strings.xml")
            exclude("build-logic/**", "**/build/**", ".gradle/**", ".claude/**", "Claude outputs/**")
        },
    )
    kotlinSources.from(KOTLIN_TEXT_FILES.map { layout.projectDirectory.file(it) })
    kotlinFiles.set(KOTLIN_TEXT_FILES)
    rootDirectory.set(layout.projectDirectory)
    report.set(layout.buildDirectory.file("reports/verification/banned-words.txt"))
}

tasks.named("check") {
    dependsOn(verifyModuleGraph)
    dependsOn(verifyNoDestructiveMigration)
    dependsOn(verifyNoUsageEventsApi)
    dependsOn(verifyNoMultiInstanceInvalidation)
    dependsOn(verifyNoBackgroundScheduling)
    dependsOn(verifyNoBannedWords)
    // Fixture tests of the verification rules live in the build-logic included build.
    dependsOn(gradle.includedBuild("build-logic").task(":convention:check"))
}
