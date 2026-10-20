package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppInventory
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.BaselineReport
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
import com.teckflame.netmeter.core.domain.time.ScanSections
import com.teckflame.netmeter.core.domain.time.ScanTrace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.LocalDate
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
 * - **V0.9 step 7 (B-01, RISK-070):** the baseline's history read and statistic ([ScanBaseline.read]) start first and
 *   run **concurrently** with the inventory, the R rules, and the correlation (the scan runs on the I/O dispatcher,
 *   [AppScanSession]; the statistic is pure and cheap). After the correlation the scan waits for it if needed, then
 *   [ScanBaseline.finish] applies the anchors and B-01's scope and suppression (an active C-01 or C-02 finding of
 *   this scan); B-01's findings join the app's other findings, so marks apply to them as to every finding. After the
 *   report, the first-seen rows are updated ([ScanBaseline.updateSeen]: a complete scan removes absent rows, a partial
 *   one removes nothing). The last visit is not written here (step 8).
 */
class ScanAppsUseCase @Inject constructor(
    private val installedApps: InstalledAppsRepository,
    private val marks: FindingMarkRepository,
    private val clock: Clock,
    private val rules: AppFindingRules,
    private val correlationRules: CorrelationRules,
    private val history: BackgroundHistorySource,
    private val rejections: RejectionPolicy = RejectionPolicy.FailFast,
    private val baseline: ScanBaseline = ScanBaseline.None,
    private val trace: ScanTrace = ScanTrace.None,
) {
    suspend operator fun invoke(): DomainResult<AppScan> = coroutineScope {
        val laps = Laps(clock, trace)
        try {
            val today = clock.now().atZone(clock.zone()).toLocalDate()
            val baselineRead = async { baseline.read(today, clock.zone()) }
            val inventory = inventory()
            if (inventory == null) {
                baselineRead.cancel()
                return@coroutineScope DomainResult.Failure(DomainError.DataUnavailable)
            }
            DomainResult.Success(scan(inventory, laps, today, baselineRead))
        } finally {
            laps.close()
        }
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException") // any read failure is shown; nothing is logged
    private suspend fun inventory(): AppInventory? = try {
        installedApps.inventory()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        null
    }

    private suspend fun scan(
        inventory: AppInventory,
        laps: Laps,
        today: LocalDate,
        baselineRead: Deferred<BaselineRead?>,
    ): AppScan {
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
        val baselineDone = baselineRead.await()
        val baselineStep = baselineDone?.let { finishBaseline(it, correlated.apps, inventory, today, scannedAt) }
        val withBaseline = withBaselineFindings(correlated.apps, baselineStep?.outcome?.findings.orEmpty())
        laps.lap() // baseline
        rejected += correlated.rejected
        baselineStep?.let { rejected += it.outcome.rejected }
        rejections.onRejected(rejected)
        val shown = shownFindings(classified, withBaseline, CorrelationDisplay.IN_SCREENS)
        val signed = shown.flatMap { entry -> entry.findings.map { SignedFinding(it, entry.app.signerDigest) } }
        laps.lap() // report
        val complete = inventory.incompletePackages.isEmpty()
        val firstSeen = baselineDone?.let { done ->
            baseline.updateSeen(done, signed.map(SignedFinding::finding), complete, scannedAt)
        }
        laps.lap() // seen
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
            baseline = baselineStep?.report(firstSeen),
        )
        laps.lap() // assemble
        val timings = laps.timings().copy(
            baselineReadMs = baselineDone?.readMs ?: 0,
            baselineStatMs = baselineDone?.statMs ?: 0,
        )
        return scan.copy(timings = timings)
    }

    /** B-01 after the correlation: anchors, scope, suppression (every app but NetMeter itself). */
    private suspend fun finishBaseline(
        read: BaselineRead,
        correlated: List<AppFindings>,
        inventory: AppInventory,
        today: LocalDate,
        at: Instant,
    ): BaselineScanResult {
        val apps = correlated.filter { it.app.packageName != installedApps.ownPackageName }
        return baseline.finish(read, apps, inventory.listedPackages, today, at)
    }

    private fun BaselineScanResult.report(firstSeen: Map<String, Instant>?) = BaselineReport(
        status = outcome.status,
        evaluated = outcome.evaluated,
        learningPackages = outcome.learningPackages,
        suppressedByCorrelation = outcome.suppressedByCorrelation,
        created = outcome.findings,
        anchorsWritten = anchorsWritten,
        anchorsRemoved = anchorsRemoved,
        seenRows = firstSeen?.size,
        evaluatedPackages = evaluatedPackages,
        firstSeen = firstSeen.orEmpty(),
    )

    /** [apps] with each B-01 finding added to its app's findings (B-01's subject is the app). */
    private fun withBaselineFindings(apps: List<AppFindings>, findings: List<Finding>): List<AppFindings> {
        if (findings.isEmpty()) return apps
        val byPackage = findings.groupBy { (it.subject as Subject.App).packageName }
        return apps.map { entry ->
            byPackage[entry.app.packageName]?.let { entry.copy(findings = entry.findings + it) } ?: entry
        }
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
        val ruleIds = rules.ruleIds + correlationRules.ruleIds + baseline.ruleIds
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
 *
 * V0.95 step 4 (OD-105): the whole scan and each lap are also a trace section ([ScanSections]); [lap] ends the current
 * part's section and starts the next one, the last lap ends the scan's. [close] ends whatever is still open when the
 * scan stops early. The sections never change the laps.
 */
private class Laps(private val clock: Clock, private val trace: ScanTrace) {
    private val startedAt: Long = clock.elapsedRealtimeMillis()
    private var last: Long = startedAt
    private val laps = mutableListOf<Long>()
    private val scanCookie = trace.begin(ScanSections.SCAN)
    private var partCookie = trace.begin(ScanSections.PARTS[0])
    private var open = true

    fun lap() {
        val now = clock.elapsedRealtimeMillis()
        laps += now - last
        last = now
        trace.end(ScanSections.PARTS[laps.size - 1], partCookie)
        if (laps.size < PARTS) {
            partCookie = trace.begin(ScanSections.PARTS[laps.size])
        } else {
            trace.end(ScanSections.SCAN, scanCookie)
            open = false
        }
    }

    /** Ends the open sections of a scan that stopped before its last lap (no inventory, cancellation, an error). */
    fun close() {
        if (!open) return
        trace.end(ScanSections.PARTS[laps.size], partCookie)
        trace.end(ScanSections.SCAN, scanCookie)
        open = false
    }

    fun timings(): ScanTimings {
        check(laps.size == PARTS) { "a scan takes $PARTS laps" }
        return ScanTimings(
            startedAt = startedAt,
            inventoryMs = laps[0],
            rulesMs = laps[1],
            historyReadMs = laps[2],
            correlationMs = laps[3],
            baselineMs = laps[4],
            reportMs = laps[5],
            seenMs = laps[6],
            marksReadMs = laps[7],
            installedIdsMs = laps[8],
            applyMarksMs = laps[9],
            removeMarksMs = laps[10],
            assembleMs = laps[11],
            finishedAt = last,
        )
    }

    private companion object {
        const val PARTS = 12
    }
}
