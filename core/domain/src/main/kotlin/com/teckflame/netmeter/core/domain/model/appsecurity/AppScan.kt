package com.teckflame.netmeter.core.domain.model.appsecurity

import com.teckflame.netmeter.core.domain.model.correlation.CorrelationReport
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import java.time.Instant
import java.time.LocalDate

/**
 * The apps a scan evaluates (V0.5 step 13b): every visible app except Android's core components (UID below 10 000),
 * which are only counted ([coreComponentsLeftOut]) for the "What NetMeter checks" card.
 *
 * V0.7 step 11c: [listedPackages] is every package name of the package list itself (core components included), which
 * is what decides whether an app is still installed; [incompletePackages] are the listed apps NetMeter couldn't read
 * fully in this scan (no package information at that moment, or a read of its access that failed). Such an app is
 * still installed: its marks are kept, and the scan counts it ([AppScan.incompleteApps]).
 */
data class AppInventory(
    val apps: List<InstalledApp>,
    val coreComponentsLeftOut: Int,
    val listedPackages: Set<String> = apps.map { it.packageName }.toSet(),
    val incompletePackages: Set<String> = emptySet(),
)

/** One scanned app: what was read, its install-source category, and its findings with the user's marks applied. */
data class ScannedApp(val app: InstalledApp, val installSource: InstallSource, val findings: List<Finding>) {
    /** The most serious active finding's classification, or null when the app has no active finding. */
    val highestActive: Classification?
        get() = findings.filter { it.status == FindingStatus.ACTIVE }.maxOfOrNull { it.classification }
}

/**
 * The result of one on-demand scan (OD-047). [apps] leaves out Android's core components; [coreComponentsLeftOut]
 * says how many there were, for the "What NetMeter checks" card. [markedOn] gives, for each finding whose mark
 * applies (status reviewed or dismissed), the day the user set it ("You marked this as reviewed on …").
 * [correlation] (V0.7) is the correlation pass of this scan: its status and, while `CorrelationDisplay` keeps them
 * out of the screens, its findings; null only for a scan made without one (test fixtures). [sinceMarked] (V0.7,
 * OD-071) gives, for each finding shown again after a mark, what changed since the mark, when the mark knows it.
 * [incompleteApps] (V0.7 step 11c) is how many apps couldn't be fully read in this scan: above 0, the screens say so,
 * and the scan is never shown as complete. [timings] (V0.7 step 11e) says how long its parts took.
 */
data class AppScan(
    val scannedAt: Instant,
    val apps: List<ScannedApp>,
    val coreComponentsLeftOut: Int,
    val markedOn: Map<String, LocalDate> = emptyMap(),
    val correlation: CorrelationReport? = null,
    val sinceMarked: Map<String, SinceMarked> = emptyMap(),
    val incompleteApps: Int = 0,
    val timings: ScanTimings? = null,
)

/**
 * How long one scan took (V0.7 steps 11e, 11f: the breakdown of the screens' time to first content, TC-V07-020):
 * [startedAt] and [finishedAt] in milliseconds since boot (elapsed real time, the clock a phone check reads too), and
 * the scan's parts in order, measured as consecutive laps, so they add up to [totalMs] exactly ([partsMs]):
 * the package inventory (with the signer and incompleteness checks, data layer); install-source classification and
 * the R rules (each app's engine pass is inside the rules port); the correlation's history read; the C rules (with
 * the engine's escalation); the correlation report, rejections, shown findings, and signers; the marks read; the ids
 * an installed app could have (step 11c); applying the marks (signer, fingerprint, absence); removing stale marks;
 * and building the result. Kept in memory with the scan only, never stored or logged (as the history copy's timing).
 */
data class ScanTimings(
    val startedAt: Long,
    val inventoryMs: Long,
    val rulesMs: Long,
    val historyReadMs: Long,
    val correlationMs: Long,
    val reportMs: Long,
    val marksReadMs: Long,
    val installedIdsMs: Long,
    val applyMarksMs: Long,
    val removeMarksMs: Long,
    val assembleMs: Long,
    val finishedAt: Long,
) {
    val totalMs: Long get() = finishedAt - startedAt

    val partsMs: Long
        get() = inventoryMs + rulesMs + historyReadMs + correlationMs + reportMs + marksReadMs + installedIdsMs +
            applyMarksMs + removeMarksMs + assembleMs
}

/** One special access and the apps that hold it; [readable] is false when no app's state could be read. */
data class SpecialAccessEntry(val access: SpecialAccess, val apps: List<ScannedApp>, val readable: Boolean)

/** One runtime-permission group and the apps granted any of its permissions. */
data class PermissionGroupEntry(val group: PermissionGroup, val apps: List<ScannedApp>)

/** The Privacy Monitor capability view (FR-PRIVACY-001, OD-048): who is allowed what; nothing about use. */
data class CapabilityView(val specialAccess: List<SpecialAccessEntry>, val permissions: List<PermissionGroupEntry>)
