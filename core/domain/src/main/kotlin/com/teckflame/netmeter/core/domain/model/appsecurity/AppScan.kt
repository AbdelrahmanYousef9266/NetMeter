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
 */
data class AppInventory(val apps: List<InstalledApp>, val coreComponentsLeftOut: Int)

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
 */
data class AppScan(
    val scannedAt: Instant,
    val apps: List<ScannedApp>,
    val coreComponentsLeftOut: Int,
    val markedOn: Map<String, LocalDate> = emptyMap(),
    val correlation: CorrelationReport? = null,
    val sinceMarked: Map<String, SinceMarked> = emptyMap(),
)

/** One special access and the apps that hold it; [readable] is false when no app's state could be read. */
data class SpecialAccessEntry(val access: SpecialAccess, val apps: List<ScannedApp>, val readable: Boolean)

/** One runtime-permission group and the apps granted any of its permissions. */
data class PermissionGroupEntry(val group: PermissionGroup, val apps: List<ScannedApp>)

/** The Privacy Monitor capability view (FR-PRIVACY-001, OD-048): who is allowed what; nothing about use. */
data class CapabilityView(val specialAccess: List<SpecialAccessEntry>, val permissions: List<PermissionGroupEntry>)
