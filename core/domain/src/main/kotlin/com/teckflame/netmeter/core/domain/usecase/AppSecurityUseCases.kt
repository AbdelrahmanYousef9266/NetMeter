package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.CapabilityView
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroupEntry
import com.teckflame.netmeter.core.domain.model.appsecurity.ScanTimings
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SignedFinding
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccessEntry
import com.teckflame.netmeter.core.domain.model.appsecurity.applyMarks
import com.teckflame.netmeter.core.domain.model.appsecurity.markAs
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationDisplay
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationOutcome
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationReport
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.BackgroundHistorySource
import com.teckflame.netmeter.core.domain.rules.CorrelationRules
import com.teckflame.netmeter.core.domain.rules.RejectionPolicy
import com.teckflame.netmeter.core.domain.rules.RuleRejection
import com.teckflame.netmeter.core.domain.time.Clock
import kotlinx.coroutines.CancellationException
import java.time.Instant
import javax.inject.Inject

/**
 * One app scan, on demand only (OD-047): the caller runs it while App Security or Privacy Monitor is visible;
 * nothing here schedules work or runs in the background (TC-V03-011).
 *
 * Logic (ADR-0002 amendment):
 * - Android's core components (UID below 10 000) are left out and only counted (2026-10-09); since step 13b the
 *   repository leaves them out before their per-package reads ([InstalledAppsRepository.inventory]).
 * - Each app's install source is classified (OD-053); the rule set runs for every app except NetMeter itself.
 * - V0.7 (step 8): the correlation rules run once over all apps and the stored background history of the last 7
 *   complete days (one history read, RISK-060). The scan shows the correlated findings ([CorrelationDisplay], true
 *   since step 10) and keeps the correlation's status and results in [AppScan.correlation].
 * - Anything the detection engine kept back goes to [RejectionPolicy] (debug builds: fail fast; release: dropped).
 * - Stored marks are applied (`applyMarks`: OD-046, OD-071): a mark applies while the signer and the evidence
 *   fingerprint are unchanged, or the classification dropped; a finding shown again keeps its mark (not applied) for
 *   "what changed since you marked it". **V0.7 step 11c:** a mark is removed only when its app's signer changed or
 *   the app is no longer in the package list (each rule id with each listed package gives the ids an installed app
 *   could have). A finding absent from one scan keeps its mark; an empty package list removes nothing (a failed one
 *   fails the scan before any mark is read). Apps NetMeter couldn't read fully are counted
 *   ([AppScan.incompleteApps]).
 * - A package list that cannot be read gives [DomainError.DataUnavailable].
 */
class ScanAppsUseCase @Inject constructor(
    private val installedApps: InstalledAppsRepository,
    private val marks: FindingMarkRepository,
    private val clock: Clock,
    private val rules: AppFindingRules,
    private val correlationRules: CorrelationRules,
    private val history: BackgroundHistorySource,
    private val rejections: RejectionPolicy = RejectionPolicy.FailFast,
) {
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // any read failure is shown; nothing is logged
    suspend operator fun invoke(): DomainResult<AppScan> {
        val laps = Laps(clock)
        val inventory = try {
            installedApps.inventory()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            return DomainResult.Failure(DomainError.DataUnavailable)
        }
        laps.lap() // inventory
        val scannedAt = clock.now()
        // Defensive: a repository's inventory never lists core components, but they must never be evaluated.
        val (core, visible) = inventory.apps.partition { it.isCoreComponent }
        val rejected = mutableListOf<RuleRejection>()
        val classified = evaluate(visible, scannedAt, rejected)
        laps.lap() // rules
        val window = CorrelationWindow.before(scannedAt.atZone(clock.zone()).toLocalDate(), clock.zone())
        val read = history.read(window)
        laps.lap() // history read
        val candidates = classified.filter { it.app.packageName != installedApps.ownPackageName }
        val outcome = correlationRules.evaluate(candidates, read, scannedAt)
        laps.lap() // correlation
        val (correlated, report) = correlate(classified, outcome)
        rejected += correlated.rejected
        rejections.onRejected(rejected)
        val shown = shownFindings(classified, correlated.apps, CorrelationDisplay.IN_SCREENS)
        val signed = shown.flatMap { entry -> entry.findings.map { SignedFinding(it, entry.app.signerDigest) } }
        laps.lap() // report
        val stored = marks.marks()
        laps.lap() // marks read
        val installedIds = installedAbsentIds(inventory.listedPackages, stored, signed)
        laps.lap() // installed ids
        val marked = applyMarks(signed, stored, installedIds)
        laps.lap() // apply marks
        if (marked.staleMarkIds.isNotEmpty()) marks.remove(marked.staleMarkIds)
        laps.lap() // remove marks
        val byId = marked.findings.associateBy { it.id }
        val apps = shown.map { entry ->
            ScannedApp(entry.app, entry.source, entry.findings.map { byId.getValue(it.id) })
        }
        val applied = marked.findings.filter { it.status.toMarkStatus() != null }.map { it.id }.toSet()
        val markedOn = stored.filter { it.findingId in applied }.associate { it.findingId to it.markedOn }
        val scan = AppScan(
            scannedAt = scannedAt,
            apps = apps,
            coreComponentsLeftOut = inventory.coreComponentsLeftOut + core.size,
            markedOn = markedOn,
            correlation = report,
            sinceMarked = marked.sinceMarked,
            incompleteApps = inventory.incompletePackages.size,
        )
        laps.lap() // assemble
        return DomainResult.Success(scan.copy(timings = laps.timings()))
    }

    /** Install-source classification and the R rules for every app except NetMeter itself. */
    private fun evaluate(
        visible: List<InstalledApp>,
        scannedAt: Instant,
        rejected: MutableList<RuleRejection>,
    ): List<AppFindings> = visible.map { app ->
        val source = InstallSourceClassifier.classify(app)
        val findings = if (app.packageName == installedApps.ownPackageName) {
            emptyList()
        } else {
            rules.check(app, source, scannedAt).also { rejected += it.rejected }.findings
        }
        AppFindings(app, source, findings)
    }

    /**
     * The correlation [outcome] merged into every app (in the input order) and its report: the findings C-01
     * escalated and C-02 created.
     */
    private fun correlate(
        classified: List<AppFindings>,
        outcome: CorrelationOutcome,
    ): Pair<CorrelationOutcome, CorrelationReport> {
        val byPackage = outcome.apps.associateBy { it.app.packageName }
        val apps = classified.map { byPackage[it.app.packageName] ?: it }
        val before = classified.flatMap { it.findings }.associateBy { it.id }
        val after = apps.flatMap { it.findings }
        val report = CorrelationReport(
            status = outcome.status,
            storedDays = outcome.storedDays,
            sharedUidExcluded = outcome.sharedUidExcluded,
            escalated = after.filter { it.id in before && it != before[it.id] },
            created = after.filter { it.id !in before },
        )
        return outcome.copy(apps = apps) to report
    }

    /**
     * For the stored marks whose finding is **absent** from this scan, the ones that an app in the package list could
     * have (V0.7 steps 11c, 11g): what [applyMarks] needs to tell "absent" (kept) from "app uninstalled" (removed).
     * Null for an empty list, which proves nothing about what is installed. [applyMarks] looks only at absent marks,
     * so nothing is computed when there is none (no marks, or every marked finding shown), and the search stops as soon
     * as every absent mark is found among the listed packages. A mark stores only a hash of its rule id and package
     * (no schema change), so neither can be read back: each rule id is tried with each listed package.
     */
    private fun installedAbsentIds(
        listed: Set<String>,
        stored: List<FindingMark>,
        shown: List<SignedFinding>,
    ): Set<String>? {
        if (listed.isEmpty()) return null
        val shownIds = shown.mapTo(HashSet()) { it.finding.id }
        val absent = stored.map { it.findingId }.filterTo(HashSet()) { it !in shownIds }
        return if (absent.isEmpty()) emptySet() else listedAmong(absent, listed)
    }

    /** The ids of [absent] that some package of [listed] could have, stopping when all are found. */
    private fun listedAmong(absent: Set<String>, listed: Set<String>): Set<String> {
        val ruleIds = rules.ruleIds + correlationRules.ruleIds
        val found = HashSet<String>()
        for (packageName in listed) {
            ruleIds.forEach { ruleId ->
                val id = Finding.stableId(ruleId, Subject.App(packageName))
                if (id in absent) found += id
            }
            if (found.size == absent.size) break
        }
        return found
    }
}

/**
 * The findings the scan shows (V0.7 step 8): with [inScreens] false (steps 8 and 9, [CorrelationDisplay]) each app's
 * findings without correlation, exactly as before V0.7; with it true, the correlated findings.
 */
internal fun shownFindings(
    plain: List<AppFindings>,
    correlated: List<AppFindings>,
    inScreens: Boolean,
): List<AppFindings> = if (inScreens) correlated else plain

/**
 * The Privacy Monitor capability view (FR-PRIVACY-001, OD-048) from a finished [AppScan]: for each special access
 * and each runtime-permission group, the apps allowed it, by package name. A special access is unreadable when no
 * app's state could be read (shown as "Not available on this device"). Being allowed is not using (FR-PRIVACY-002).
 */
class GetCapabilityViewUseCase @Inject constructor() {
    operator fun invoke(scan: AppScan): CapabilityView {
        val apps = scan.apps.sortedBy { it.app.packageName }
        val special = SpecialAccess.entries.map { access ->
            SpecialAccessEntry(
                access = access,
                apps = apps.filter { it.app.isOn(access) },
                readable = apps.isEmpty() || apps.any { it.app.access(access) != AccessState.NOT_AVAILABLE },
            )
        }
        val permissions = PermissionGroup.entries.map { group ->
            val granted = apps.filter { app -> app.app.grantedPermissions.any { it in group.permissions } }
            PermissionGroupEntry(group, granted)
        }
        return CapabilityView(special, permissions)
    }
}

/** A change to the user's finding marks (OD-046). */
sealed interface MarkChange {
    /** Marks [finding] about [app] as reviewed or dismissed, tied to the app's signer and the finding's evidence. */
    data class Mark(val app: ScannedApp, val finding: Finding, val status: MarkStatus) : MarkChange

    /** Removes the mark of one finding ("Undo"). */
    data class Unmark(val findingId: String) : MarkChange

    /** "Reset reviewed findings": every mark is removed. */
    data object ResetAll : MarkChange
}

/**
 * Applies a [MarkChange] (OD-046). A mark stores the app's signer digest, the finding's evidence fingerprint, and
 * the local day it was set; if the signer or the evidence later changes, the mark no longer applies. Since V0.7
 * (schema 3, OD-071) it also stores the marked classification and evidence kinds, for "what changed since you marked
 * it". Only app findings can be marked; a network finding is refused (OD-059).
 */
class UpdateFindingMarksUseCase @Inject constructor(
    private val marks: FindingMarkRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(change: MarkChange) {
        when (change) {
            is MarkChange.Mark -> marks.save(
                change.finding.markAs(
                    status = change.status,
                    signerDigest = change.app.app.signerDigest,
                    markedOn = clock.now().atZone(clock.zone()).toLocalDate(),
                ),
            )

            is MarkChange.Unmark -> marks.remove(listOf(change.findingId))

            MarkChange.ResetAll -> marks.removeAll()
        }
    }
}

/**
 * Consecutive laps on the elapsed-real-time clock (V0.7 step 11f): each [lap] is the time since the previous one; the
 * scan takes them in the order of [ScanTimings]' parts, so [timings] maps them by position.
 */
private class Laps(private val clock: Clock) {
    private val startedAt: Long = clock.elapsedRealtimeMillis()
    private var last: Long = startedAt
    private val laps = mutableListOf<Long>()

    fun lap() {
        val now = clock.elapsedRealtimeMillis()
        laps += now - last
        last = now
    }

    fun timings(): ScanTimings {
        check(laps.size == PARTS) { "a scan takes $PARTS laps" }
        return ScanTimings(
            startedAt = startedAt,
            inventoryMs = laps[0],
            rulesMs = laps[1],
            historyReadMs = laps[2],
            correlationMs = laps[3],
            reportMs = laps[4],
            marksReadMs = laps[5],
            installedIdsMs = laps[6],
            applyMarksMs = laps[7],
            removeMarksMs = laps[8],
            assembleMs = laps[9],
            finishedAt = last,
        )
    }

    private companion object {
        const val PARTS = 10
    }
}
