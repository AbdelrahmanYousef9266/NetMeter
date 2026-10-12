package com.teckflame.netmeter.core.detection.correlation

import com.teckflame.netmeter.core.detection.DetectionEngine
import com.teckflame.netmeter.core.detection.DetectionRule
import com.teckflame.netmeter.core.detection.EngineRejection
import com.teckflame.netmeter.core.detection.toRuleRejection
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationOutcome
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationStatus
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.Subject
import java.time.Instant

/** One correlation rule (FR-PRIVACY-004, OD-069): a capability of the app together with its background data. */
internal interface CorrelationRule : DetectionRule

/**
 * The correlation rules C-01 and C-02 (V0.7 Plan §3, OD-069, OD-077), pure: no clock, no I/O, no logging.
 *
 * - **Data:** background bytes **sent** per app and day (Wi-Fi and mobile together) from the stored history, over
 *   the last 7 complete stored days ([CorrelationWindow]: the 7 days before today; a day without stored data is a gap
 *   and cannot count).
 * - **Condition:** a day counts when the app sent **at least** [THRESHOLD_BYTES] (`>=`, as probe P25 measured); the
 *   condition holds on at least [MIN_DAYS] counting days.
 * - **Scope:** apps neither pre-installed nor from an app store, the probe's groups "installed from a file"
 *   (`SIDELOADED`) and "other source" (every other category of an app that is not pre-installed). Apps with a shared
 *   user ID are never matched (plan §3.3): they are counted in [CorrelationOutcome.sharedUidExcluded] and get no
 *   outcome. History rows match an app only by its exact package name; category rows never match.
 * - **Without data:** no Usage Access, an unreadable history, no stored day in the window, or fewer than [MIN_DAYS]
 *   stored days: nothing is emitted and the status says why.
 * - **Outcomes:** C-01 escalates R-02 through the engine (only through `Finding.escalate`, with "what changed"); C-02
 *   makes its own Informational finding. Both at evidence level 3, under the V0.7 ceiling (Suspicious). Explanation
 *   arguments are T, N, and the number of counting days only; never a byte value per day.
 *
 * T, N, and the window are fixed constants of both rules' version 1, never adaptive (OD-077).
 */
object CorrelationRuleSet {
    /** T: 5 MB (1 MB = 1,000,000 bytes) sent in the background on a day (OD-077). */
    const val THRESHOLD_BYTES = 5_000_000L

    /** N: the condition needs at least this many counting days in the window (OD-077). */
    const val MIN_DAYS = 3

    internal val all: List<CorrelationRule> = listOf(C01, C02)

    /** The rules' outcome for [apps] (their R-rule findings included) over [history], at [at]. */
    fun evaluate(apps: List<AppFindings>, history: BackgroundHistory, at: Instant): CorrelationOutcome {
        val days = history as? BackgroundHistory.Days
        val stored = days?.let { read -> read.window.days.count { it in read.storedDays } } ?: 0
        val status = when {
            history == BackgroundHistory.NoUsageAccess -> CorrelationStatus.NO_USAGE_ACCESS
            days == null -> CorrelationStatus.HISTORY_UNREADABLE
            stored == 0 -> CorrelationStatus.NO_HISTORY
            stored < MIN_DAYS -> CorrelationStatus.NOT_ENOUGH_HISTORY
            else -> CorrelationStatus.CHECKED
        }
        val outcome = if (days != null && status == CorrelationStatus.CHECKED) {
            correlate(apps, days, stored, at)
        } else {
            CorrelationOutcome(status = status, storedDays = stored, sharedUidExcluded = 0, apps = apps)
        }
        return outcome.copy(candidates = candidates(apps))
    }

    /**
     * The ids of the findings C-02 could make for [apps] whatever the history (in scope, microphone or camera, no
     * shared user ID); their marks survive a lapsed condition (V0.7 step 9). C-01's finding is R-02's, which exists
     * without the history, so it needs no entry.
     */
    private fun candidates(apps: List<AppFindings>): Set<String> = apps
        .filter { it.inScope() && !it.app.sharedUid && C02.capable(it) }
        .map { Finding.stableId(C02.id, Subject.App(it.app.packageName)) }
        .toSet()

    /** Both rules over every app in scope, on a history with enough stored days. */
    private fun correlate(
        apps: List<AppFindings>,
        days: BackgroundHistory.Days,
        stored: Int,
        at: Instant,
    ): CorrelationOutcome {
        var excluded = 0
        val rejected = mutableListOf<EngineRejection>()
        val result = apps.map { entry ->
            val candidate = entry.inScope() && (C01.capable(entry) || C02.capable(entry))
            when {
                !candidate -> entry

                entry.app.sharedUid -> entry.also { excluded++ }

                else -> {
                    val behaviour = Behaviour(qualifyingDays(days, entry.app.packageName), days.window, at)
                    if (behaviour.days < MIN_DAYS) {
                        entry
                    } else {
                        val created = listOfNotNull(C02.finding(entry, behaviour))
                        val escalations = listOfNotNull(C01.escalation(entry, behaviour))
                        val engine = DetectionEngine.escalate(entry.findings + created, escalations)
                        rejected += engine.rejected
                        entry.copy(findings = engine.findings)
                    }
                }
            }
        }
        return CorrelationOutcome(
            status = CorrelationStatus.CHECKED,
            storedDays = stored,
            sharedUidExcluded = excluded,
            apps = result,
            rejected = rejected.map { it.toRuleRejection() },
        )
    }

    /** The days of the window with stored data on which [packageName] sent at least [THRESHOLD_BYTES]. */
    internal fun qualifyingDays(history: BackgroundHistory.Days, packageName: String): Int {
        val sent = history.sent[packageName].orEmpty()
        return history.window.days.count { day ->
            day in history.storedDays && (sent[day] ?: 0L) >= THRESHOLD_BYTES
        }
    }

    /** Neither pre-installed nor from an app store (plan §3.2, the probe's groups "file" and "other source"). */
    private fun AppFindings.inScope(): Boolean = !app.preinstalled && source.category != InstallSourceCategory.APP_STORE
}

/** The observed behaviour of one app: its counting [days] in [window], seen at [at]. */
internal data class Behaviour(val days: Int, val window: CorrelationWindow, val at: Instant)
