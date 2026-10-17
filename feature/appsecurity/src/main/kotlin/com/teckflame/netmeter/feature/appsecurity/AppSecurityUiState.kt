package com.teckflame.netmeter.feature.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import java.time.Instant
import java.time.LocalDate

/** Where the current scan stands (OD-047, RISK-050): the last result stays on screen while a new scan runs. */
internal data class ScanProgress(val checking: Boolean = false, val failed: Boolean = false)

/** What a screen shows of a scan: nothing yet (loading or failed), or a result with the scan's progress. */
internal sealed interface ScanContent<out T> {
    /** No result in this process yet; a scan is running: "Checking your apps…". */
    data object Loading : ScanContent<Nothing>

    /** No result in this process and the scan failed: "Couldn't check your apps." with "Try again". */
    data object Error : ScanContent<Nothing>

    /** A result, maybe from an earlier scan while [progress] says a new one is running or failed. */
    data class Result<T>(val value: T, val progress: ScanProgress) : ScanContent<T>
}

/** The list's sections that start collapsed (UI/UX spec §3d item 3); V0.9 step 8 adds "Still learning". */
internal enum class CollapsibleSection { LEARNING, NO_FINDINGS, REVIEWED, DISMISSED }

/** UI-SCR-030 list state. The card, sections, and dialog survive recreation and process death (TC-V05-021). */
internal data class AppSecurityListUiState(
    val content: ScanContent<AppSecuritySections> = ScanContent.Loading,
    val limitsExpanded: Boolean = true,
    val expanded: Set<CollapsibleSection> = emptySet(),
    val confirmingReset: Boolean = false,
)

/** The list's user events, grouped so the screen's signature stays short. */
internal data class AppSecurityListActions(
    val onNavigateUp: () -> Unit = {},
    val onCheckAgain: () -> Unit = {},
    val onToggleLimits: () -> Unit = {},
    val onToggleSection: (CollapsibleSection) -> Unit = {},
    val onOpenApp: (packageName: String) -> Unit = {},
    val onOpenFinding: (packageName: String, findingId: String) -> Unit = { _, _ -> },
    val onResetRequested: () -> Unit = {},
    val onResetCancelled: () -> Unit = {},
    val onResetConfirmed: () -> Unit = {},
)

/** One app in "Review recommended", "For your information", or "No findings"; [top] is the finding summarised. */
internal data class AppRowUi(val app: ScannedApp, val top: Finding?) {
    val packageName: String get() = app.app.packageName
}

/** One marked finding in "Reviewed" or "Dismissed". */
internal data class FindingRowUi(val app: ScannedApp, val finding: Finding)

/**
 * The list's sections (UI/UX spec §3d). Only Informational and Suspicious findings exist in V0.5. V0.9 step 8
 * (RISK-068): an app without findings that is still learning its baseline is in [learning], never in [noFindings].
 */
internal data class AppSecuritySections(
    val reviewRecommended: List<AppRowUi>,
    val forYourInformation: List<AppRowUi>,
    val noFindings: List<AppRowUi>,
    val reviewed: List<FindingRowUi>,
    val dismissed: List<FindingRowUi>,
    val incompleteApps: Int = 0,
    val learning: List<AppRowUi> = emptyList(),
) {
    /**
     * "No findings from the checks NetMeter can perform.": never for a scan that couldn't read every app (V0.7 step
     * 11c), which shows "Some apps couldn't be fully checked this time. …" instead.
     */
    val noFindingsAtAll: Boolean
        get() = incompleteApps == 0 && reviewRecommended.isEmpty() && forYourInformation.isEmpty() &&
            reviewed.isEmpty() && dismissed.isEmpty()

    val hasMarks: Boolean get() = reviewed.isNotEmpty() || dismissed.isNotEmpty()
}

/**
 * Sorts a scan into the list's sections. An app is in "Review recommended" or "For your information" by its most
 * serious **active** finding, summarised by that finding; an app without findings is in "No findings"; each marked
 * finding is in "Reviewed" or "Dismissed". Sorted by package name (stable; names are looked up on screen).
 */
internal fun AppScan.toSections(): AppSecuritySections {
    val apps = apps.sortedBy { it.app.packageName }
    fun active(classification: Classification) = apps.filter { it.highestActive == classification }
        .map { app -> AppRowUi(app, app.activeFindings().first { it.classification == classification }) }
    fun marked(status: FindingStatus) = apps.flatMap { app ->
        app.findings.filter { it.status == status }.map { FindingRowUi(app, it) }
    }
    val learningApps = baseline?.learningPackages.orEmpty()
    val (learning, none) = apps.filter { it.findings.isEmpty() }.partition { it.app.packageName in learningApps }
    return AppSecuritySections(
        reviewRecommended = active(Classification.SUSPICIOUS),
        forYourInformation = active(Classification.INFORMATIONAL),
        noFindings = none.map { AppRowUi(it, null) },
        reviewed = marked(FindingStatus.REVIEWED),
        dismissed = marked(FindingStatus.DISMISSED),
        incompleteApps = incompleteApps,
        learning = learning.map { AppRowUi(it, null) },
    )
}

/** Active findings, most serious first, then in rule order (R-01 first). */
internal fun ScannedApp.activeFindings(): List<Finding> = findings.filter { it.status == FindingStatus.ACTIVE }
    .sortedWith(compareByDescending<Finding> { it.classification }.thenBy { it.ruleId })

/** UI-SCR-030 app detail state; [confirmingBaselineReset] (V0.9) survives recreation and process death. */
internal data class AppDetailUiState(
    val content: ScanContent<AppDetail?> = ScanContent.Loading,
    val signerExpanded: Boolean = false,
    val confirmingBaselineReset: Boolean = false,
)

/** "Reset what NetMeter learned" (V0.9 step 8, FR-BASELINE-004): ask, cancel, or confirm. */
internal data class BaselineResetActions(
    val onRequested: () -> Unit = {},
    val onCancelled: () -> Unit = {},
    val onConfirmed: () -> Unit = {},
)

/** One line of "Access this app has". */
internal sealed interface AccessLine {
    /**
     * A special access that is on ("Accessibility: turned on"), including an app-op allowed through "default" with
     * the permission (DEFAULT_WITH_PERMISSION, OD-054: "Display over other apps: allowed").
     */
    data class On(val access: SpecialAccess) : AccessLine

    /** A special access NetMeter could not read: "{access}: Not available on this device". */
    data class NotAvailable(val access: SpecialAccess) : AccessLine

    /** A granted runtime-permission group ("Camera: allowed"). */
    data class Permission(val group: PermissionGroup) : AccessLine
}

/**
 * The app of the detail screen, or null in [ScanContent.Result] when the scan no longer shows it. V0.9 step 8:
 * [learning] (still learning its baseline: the learning line, never "No findings") and [hasBaseline] (in B-01's scope
 * with stored history: "Reset what NetMeter learned" is offered).
 */
internal data class AppDetail(
    val app: ScannedApp,
    val findings: List<Finding>,
    val access: List<AccessLine>,
    val learning: Boolean = false,
    val hasBaseline: Boolean = false,
)

/** Builds the detail of [packageName] from a scan: findings (active first) and the access lines. */
internal fun AppScan.detailOf(packageName: String): AppDetail? {
    val scanned = apps.firstOrNull { it.app.packageName == packageName } ?: return null
    val findings = scanned.activeFindings() + scanned.findings.filter { it.status != FindingStatus.ACTIVE }
    val special = SpecialAccess.entries.mapNotNull { access ->
        when (scanned.app.access(access)) {
            AccessState.ON, AccessState.DEFAULT_WITH_PERMISSION -> AccessLine.On(access)
            AccessState.NOT_AVAILABLE -> AccessLine.NotAvailable(access)
            AccessState.OFF -> null
        }
    }
    val permissions = PermissionGroup.entries
        .filter { group -> scanned.app.grantedPermissions.any { it in group.permissions } }
        .map { AccessLine.Permission(it) }
    return AppDetail(
        app = scanned,
        findings = findings,
        access = special + permissions,
        learning = baseline?.learningPackages.orEmpty().contains(packageName),
        hasBaseline = baseline?.evaluatedPackages.orEmpty().contains(packageName),
    )
}

/** UI-SCR-031 finding detail state; [confirmingBaselineReset] (V0.9, B-01's action) survives recreation. */
internal data class FindingDetailUiState(
    val content: ScanContent<FindingDetail?> = ScanContent.Loading,
    val confirmingBaselineReset: Boolean = false,
)

/**
 * One finding with its app; [markedOn] is the day of the user's mark that applies, null if none; [scannedAt] is
 * the time of the scan that found it (each evidence item's time).
 */
internal data class FindingDetail(
    val app: ScannedApp,
    val finding: Finding,
    val markedOn: LocalDate?,
    val scannedAt: Instant,
)

/** The finding [findingId] about [packageName] in a scan, or null if the scan no longer has it. */
internal fun AppScan.findingOf(packageName: String, findingId: String): FindingDetail? =
    apps.firstOrNull { it.app.packageName == packageName }?.let { scanned ->
        scanned.findings.firstOrNull { it.id == findingId }?.let { finding ->
            FindingDetail(scanned, finding, markedOn[findingId], scannedAt)
        }
    }
