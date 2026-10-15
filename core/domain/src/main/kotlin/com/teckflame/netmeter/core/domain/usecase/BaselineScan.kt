package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.baseline.AnchorReason
import com.teckflame.netmeter.core.domain.model.baseline.AnchorRules
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAssessment
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineOutcome
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.BaselineVerdict
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.SeenRules
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.repository.BaselineAnchorRepository
import com.teckflame.netmeter.core.domain.repository.SeenFindingRepository
import com.teckflame.netmeter.core.domain.rules.BaselineHistorySource
import com.teckflame.netmeter.core.domain.rules.BaselineRules
import com.teckflame.netmeter.core.domain.rules.CoveredRangeSource
import com.teckflame.netmeter.core.domain.time.Clock
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * What the concurrent part of the baseline read and computed (V0.9 step 7): the [assessment] (the statistic), each
 * app's first stored day (epoch day), the stored anchors, and the stored first-seen times by finding id (null when
 * they could not be read: the seen rows are then left alone). [readMs] is the history, covered-range, anchor, and
 * first-seen reads;
 * [statMs] the statistic.
 */
data class BaselineRead(
    val assessment: BaselineAssessment,
    val firstStoredDays: Map<String, Long>,
    val anchors: List<BaselineAnchor>,
    val seen: Map<String, Instant>?,
    val readMs: Long,
    val statMs: Long,
)

/** The baseline's part of an app scan (V0.9 step 7), reported in the scan's `AppScan.baseline`. */
data class BaselineScanResult(
    val outcome: BaselineOutcome,
    val anchorsWritten: Int,
    val anchorsRemoved: Int,
    val evaluatedPackages: Set<String> = emptySet(),
)

/**
 * B-01 inside the app scan (V0.9 step 7). [ScanAppsUseCase] calls [read] concurrently with its own work at the start
 * (RISK-070: the history read doesn't wait for the inventory), then [finish] after the correlation, then [updateSeen]
 * with the findings it shows. Each call never throws except for cancellation: a failure is a status, never a failed
 * scan. [None] (the default, for scans without a baseline: tests of earlier versions) does nothing.
 */
interface ScanBaseline {
    /** The rule ids this part can report (B-01), for the scan's "could an installed app have this mark" search. */
    val ruleIds: Set<String>

    suspend fun read(today: LocalDate, zone: ZoneId): BaselineRead?

    suspend fun finish(
        read: BaselineRead,
        apps: List<AppFindings>,
        listedPackages: Set<String>,
        today: LocalDate,
        at: Instant,
    ): BaselineScanResult

    /**
     * Applies the first-seen rules to [shown] (every app finding of the scan); returns the first-seen time of each
     * app finding shown (step 8: "New since your last visit"), or null when the rows could not be read or written.
     */
    suspend fun updateSeen(
        read: BaselineRead,
        shown: Collection<Finding>,
        complete: Boolean,
        at: Instant,
    ): Map<String, Instant>?

    object None : ScanBaseline {
        override val ruleIds: Set<String> = emptySet()

        override suspend fun read(today: LocalDate, zone: ZoneId): BaselineRead? = null

        override suspend fun finish(
            read: BaselineRead,
            apps: List<AppFindings>,
            listedPackages: Set<String>,
            today: LocalDate,
            at: Instant,
        ): BaselineScanResult = error("No baseline: read() returned null")

        override suspend fun updateSeen(
            read: BaselineRead,
            shown: Collection<Finding>,
            complete: Boolean,
            at: Instant,
        ): Map<String, Instant>? = null
    }
}

/**
 * The production [ScanBaseline] (V0.9 Plan §2, §6; OD-090, OD-092, OD-093, OD-096).
 *
 * - **Read** (concurrent with the scan): the 31-day window's daily sums and each app's first stored day (one grouped
 *   query, step 5), the covered range, the stored anchors, and the stored first-seen ids; then the statistic for every
 *   app with history. A failed anchor read counts as an unreadable history (a reset must never be ignored).
 * - **Finish:** for each app in scope (not pre-installed, own user ID) the anchor rules (`AnchorRules`): a first anchor
 *   on first sight, a move to today on a signer change with both signers known (that app is then learning in this
 *   scan already); anchors of apps missing from a read, non-empty package list are removed; a partial scan or a
 *   transient absence removes nothing. Then scope, suppression by an active C-01/C-02, and the B-01 findings.
 * - **First-seen rows** (`SeenRules`): added for new app findings, removed only after a complete scan.
 *
 * Nothing is logged; the last visit is not touched (step 8).
 */
class BaselineScan @Inject constructor(
    private val rules: BaselineRules,
    private val history: BaselineHistorySource,
    private val covered: CoveredRangeSource,
    private val anchors: BaselineAnchorRepository,
    private val seen: SeenFindingRepository,
    private val clock: Clock,
) : ScanBaseline {
    override val ruleIds: Set<String> get() = rules.ruleIds

    override suspend fun read(today: LocalDate, zone: ZoneId): BaselineRead {
        val started = clock.elapsedRealtimeMillis()
        val window = BaselineWindow.before(today, zone)
        val stored = attempt { anchors.anchors() }
        val seenTimes = attempt { seen.firstSeen() }
        val range = covered.coveredRange()
        val read = if (stored == null) BaselineHistory.Unreadable else history.read(window)
        val readDone = clock.elapsedRealtimeMillis()
        val assessment = rules.assess(read, range, AnchorRules.anchorDays(stored.orEmpty()))
        val firstStored = (read as? BaselineHistory.Days)?.apps?.mapValues { it.value.firstStoredDay }.orEmpty()
        return BaselineRead(
            assessment = assessment,
            firstStoredDays = firstStored,
            anchors = stored.orEmpty(),
            seen = seenTimes,
            readMs = readDone - started,
            statMs = clock.elapsedRealtimeMillis() - readDone,
        )
    }

    override suspend fun finish(
        read: BaselineRead,
        apps: List<AppFindings>,
        listedPackages: Set<String>,
        today: LocalDate,
        at: Instant,
    ): BaselineScanResult {
        val assessment = read.assessment
        if (assessment.status != BaselineStatus.CHECKED) {
            return BaselineScanResult(rules.evaluate(apps, assessment, at), anchorsWritten = 0, anchorsRemoved = 0)
        }
        val inScope = apps.filter { !it.app.preinstalled && !it.app.sharedUid }
        val stored = read.anchors.associateBy { it.packageName }
        val updates = inScope.mapNotNull { entry ->
            val name = entry.app.packageName
            val firstStored = read.firstStoredDays[name]?.let(LocalDate::ofEpochDay)
            AnchorRules.onScan(stored[name], name, entry.app.signerDigest, firstStored, today)
        }
        val stale = AnchorRules.staleAnchors(read.anchors, listedPackages)
        val written = attempt {
            if (updates.isNotEmpty()) anchors.save(updates)
            if (stale.isNotEmpty()) anchors.remove(stale)
        } != null
        // A signer change starts learning now: its new anchor is today, so no covered day is on or after it yet.
        val moved = updates.filter { it.reason == AnchorReason.SIGNER }.map { it.packageName }
        val verdicts = assessment.verdicts + moved.filter { it in assessment.verdicts }
            .associateWith { BaselineVerdict.LEARNING }
        val outcome = rules.evaluate(apps, assessment.copy(verdicts = verdicts), at)
        return BaselineScanResult(
            outcome = outcome,
            anchorsWritten = if (written) updates.size else 0,
            anchorsRemoved = if (written) stale.size else 0,
            evaluatedPackages = inScope.map { it.app.packageName }.filter { it in assessment.verdicts }.toSet(),
        )
    }

    override suspend fun updateSeen(
        read: BaselineRead,
        shown: Collection<Finding>,
        complete: Boolean,
        at: Instant,
    ): Map<String, Instant>? {
        val stored = read.seen ?: return null
        val update = SeenRules.onScan(stored.keys, shown, complete, at)
        val times = stored + update.added
        return attempt {
            if (update.added.isNotEmpty()) seen.add(update.added)
            if (update.removed.isNotEmpty()) seen.remove(update.removed)
            shown.filter { it.subject is Subject.App }.associate { it.id to times.getValue(it.id) }
        }
    }

    /** [block]'s result, or null when it failed (a status, never a failed scan; nothing is logged). */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        null
    }
}
