package com.teckflame.netmeter.core.domain.model.baseline

import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.rules.RuleRejection
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * V0.9 behavioral baseline (FR-BASELINE-001..003, FR-PRIVACY-006; V0.9 Plan §2, §3; OD-090 final, OD-092, OD-093).
 * The baseline is computed on demand from NetMeter's stored daily history while a screen is visible; nothing here is
 * stored, scheduled, or logged. Daily background volume only (time of day deferred, OD-091).
 */

/**
 * The days B-01 reads for a scan on `today`: the **evaluation day** is the last complete day (yesterday; today is never
 * stored and never evaluated), and the read range `[from, toExclusive)` is the 28-day learning window plus the last 3
 * days of the persistence rule: 31 days, `today − 31` … `today − 1`. [start] and [end] are the range's instants in the
 * scan's zone (the findings' observation window).
 */
data class BaselineWindow(
    val from: LocalDate,
    val toExclusive: LocalDate,
    val evaluationDay: LocalDate,
    val start: Instant,
    val end: Instant,
) {
    /** The number of days in `[from, toExclusive)`. */
    val days: Int get() = (toExclusive.toEpochDay() - from.toEpochDay()).toInt()

    companion object {
        /** The learning window, in days before the evaluated day (OD-090). */
        const val LEARNING_WINDOW_DAYS = 28

        /** The persistence rule looks at the last 3 covered days (OD-090). */
        const val PERSISTENCE_DAYS = 3

        /** The window for a scan on [today] in [zone]. */
        fun before(today: LocalDate, zone: ZoneId): BaselineWindow {
            val from = today.minusDays((LEARNING_WINDOW_DAYS + PERSISTENCE_DAYS).toLong())
            return BaselineWindow(
                from = from,
                toExclusive = today,
                evaluationDay = today.minusDays(1),
                start = from.atStartOfDay(zone).toInstant(),
                end = today.atStartOfDay(zone).toInstant(),
            )
        }
    }
}

/**
 * Fix 1 of the V0.9 Plan (§2): a day is **covered** when it lies inside the history copy's examined range
 * ([copiedFrom]..[copiedThrough], the history settings' `CopiedRange`) and on or after the first stored day
 * ([firstStoredDay], of either history table). On a covered day an app without a row sent 0 bytes; any other day is
 * **missing** and never counts. All three are epoch days; null means unknown, and then nothing is covered.
 */
data class CoveredRange(val copiedFrom: Long?, val copiedThrough: Long?, val firstStoredDay: Long?) {
    fun covers(epochDay: Long): Boolean = copiedFrom != null && copiedThrough != null && firstStoredDay != null &&
        epochDay in maxOf(copiedFrom, firstStoredDay)..copiedThrough

    companion object {
        val NOTHING = CoveredRange(null, null, null)
    }
}

/**
 * One app's background bytes sent per day of a [BaselineWindow], summed over all networks: `sent[i]` is day
 * `window.from + i` (0 where the app has no row). [firstStoredDay] is the app's first stored day in the whole history
 * (its anchor when no reset or signer change moved it, V0.9 Plan §2), as an epoch day.
 */
class AppDailySent(val packageName: String, val firstStoredDay: Long, val sent: LongArray)

/** One app's background bytes sent on one day, summed over all networks (one row of the grouped history query). */
data class AppDaySent(val packageName: String, val epochDay: Long, val sent: Long)

/** What B-01 reads from the stored history (V0.9 Plan §2), never throwing. */
sealed interface BaselineHistory {
    /** Usage Access is not granted (or could not be checked): B-01 does not run. */
    data object NoUsageAccess : BaselineHistory

    /** The stored history could not be read: B-01 does not run. */
    data object Unreadable : BaselineHistory

    /** The window's per-app daily sums; category rows are never in [apps] (they are never matched to an app). */
    data class Days(val window: BaselineWindow, val apps: Map<String, AppDailySent>) : BaselineHistory {
        companion object {
            /**
             * [rows] (package rows of the grouped query) and each app's first stored day, as [Days]. An app with a
             * stored row before the window but none inside it is in [apps] with only zeros, as in the probe (P34): its
             * covered days count as 0.
             */
            fun of(window: BaselineWindow, rows: List<AppDaySent>, firstStoredDays: Map<String, Long>): Days {
                val from = window.from.toEpochDay()
                val size = window.days
                val apps = HashMap<String, AppDailySent>()
                firstStoredDays.forEach { (name, first) ->
                    if (first < window.toExclusive.toEpochDay()) apps[name] = AppDailySent(name, first, LongArray(size))
                }
                rows.forEach { row ->
                    val index = (row.epochDay - from).toInt()
                    if (index !in 0 until size) return@forEach
                    val app = apps.getOrPut(row.packageName) {
                        AppDailySent(row.packageName, firstStoredDays[row.packageName] ?: row.epochDay, LongArray(size))
                    }
                    app.sent[index] += row.sent
                }
                return Days(window, apps)
            }
        }
    }
}

/** Whether B-01 ran: no Usage Access or an unreadable history emits nothing and says why. */
enum class BaselineStatus { NO_USAGE_ACCESS, HISTORY_UNREADABLE, CHECKED }

/** The statistic's answer for one app on the evaluation day (V0.9 step 7), before scope and suppression. */
enum class BaselineVerdict {
    /** Fewer than 14 covered days since the anchor (FR-BASELINE-002). */
    LEARNING,

    /** Eligible, and B-01's condition does not hold. */
    USUAL,

    /** Eligible, and B-01's condition holds (2 of the last 3 covered days unusual). */
    UNUSUAL,
}

/**
 * The first phase of B-01 (V0.9 step 7, RISK-070): the statistic for every app with stored history, which needs only
 * the history, the covered range, and the anchors, so it runs concurrently with the rest of the scan. Scope,
 * suppression, and the findings come after (`BaselineRules.evaluate`). [verdicts] are by package name; empty unless
 * [status] is [BaselineStatus.CHECKED].
 */
data class BaselineAssessment(
    val status: BaselineStatus,
    val window: BaselineWindow?,
    val verdicts: Map<String, BaselineVerdict> = emptyMap(),
)

/**
 * The outcome of B-01 over one scan's apps: [findings] are the new B-01 findings (one per app at most), [evaluated] the
 * apps in scope with history, [learning] those of them without 14 covered days yet, [suppressedByCorrelation] the apps
 * whose B-01 was not emitted because a C-01 or C-02 finding is active for them (OD-092). [learningPackages] (V0.9 step
 * 7) names the learning apps, for the screens' status line (step 8).
 */
data class BaselineOutcome(
    val status: BaselineStatus,
    val evaluated: Int,
    val learning: Int,
    val suppressedByCorrelation: Int,
    val findings: List<Finding>,
    val rejected: List<RuleRejection> = emptyList(),
    val learningPackages: Set<String> = emptySet(),
)
