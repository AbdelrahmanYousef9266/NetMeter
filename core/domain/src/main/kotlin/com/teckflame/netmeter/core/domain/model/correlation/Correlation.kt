package com.teckflame.netmeter.core.domain.model.correlation

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.rules.RuleRejection
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Correlation of what an app can do with the data it sent in the background (V0.7 Plan §3, FR-PRIVACY-004, OD-069,
 * OD-077). Computed from NetMeter's own stored history while a screen is visible; nothing here is stored or logged.
 */

/**
 * The **last 7 complete stored days**: the 7 local calendar days immediately before today (today − 7 … today − 1,
 * oldest first), in the device's zone at the time of the scan. Today is never included (it is not complete), and the
 * window never reaches further back to make up for a day without stored data: such a day is a gap, and it cannot
 * count (V0.7 step 8). Just after midnight the window moves by one day. [start] and [end] are the window's real
 * bounds in its zone (a day can have 23 or 25 hours).
 */
data class CorrelationWindow(val days: List<LocalDate>, val start: Instant, val end: Instant) {
    init {
        require(days.size == DAYS) { "The correlation window has $DAYS days" }
    }

    val from: LocalDate get() = days.first()

    val toExclusive: LocalDate get() = days.last().plusDays(1)

    companion object {
        /** The window's length in days: fixed, part of the C-rules' version (OD-077). */
        const val DAYS = 7

        /** The window for a scan on [today] in [zone]. */
        fun before(today: LocalDate, zone: ZoneId): CorrelationWindow {
            val days = (DAYS downTo 1).map { today.minusDays(it.toLong()) }
            val start = days.first().atStartOfDay(zone).toInstant()
            return CorrelationWindow(days, start, today.atStartOfDay(zone).toInstant())
        }
    }
}

/** What the history port ([com.teckflame.netmeter.core.domain.rules.BackgroundHistorySource]) gives for a window. */
sealed interface BackgroundHistory {
    /** Usage Access is not granted (or could not be checked): the correlation does not run. */
    data object NoUsageAccess : BackgroundHistory

    /** The stored history could not be read. */
    data object Unreadable : BackgroundHistory

    /**
     * The stored history of [window]. [storedDays]: the window's days with at least one stored per-app row.
     * [sent]: background bytes sent (Wi-Fi and mobile together) per **package name** and day. Category rows (system
     * component, removed app, tethering, not visible) are never in [sent]: they are never matched to an app (§3.3).
     */
    data class Days(
        val window: CorrelationWindow,
        val storedDays: Set<LocalDate>,
        val sent: Map<String, Map<LocalDate, Long>>,
    ) : BackgroundHistory {
        companion object {
            /** [rows] reduced to what the correlation reads; rows outside [window] are dropped. */
            fun of(window: CorrelationWindow, rows: List<DailyAppUsage>): Days {
                val inWindow = rows.filter { it.day in window.days }
                val sent = mutableMapOf<String, MutableMap<LocalDate, Long>>()
                inWindow.forEach { row ->
                    val key = row.app as? AppKey.Package ?: return@forEach
                    val perDay = sent.getOrPut(key.packageName) { mutableMapOf() }
                    perDay.merge(row.day, row.background.uploadBytes, Long::plus)
                }
                return Days(window, inWindow.map { it.day }.toSet(), sent)
            }
        }
    }
}

/** Why the correlation rules emitted what they did; the screens state every value except [CHECKED] (§3.4). */
enum class CorrelationStatus {
    /** No Usage Access: nothing emitted. */
    NO_USAGE_ACCESS,

    /** Usage Access, but no stored day in the window: nothing emitted. */
    NO_HISTORY,

    /** Fewer stored days in the window than the rules need (N): nothing emitted. */
    NOT_ENOUGH_HISTORY,

    /** The stored history could not be read: nothing emitted. */
    HISTORY_UNREADABLE,

    /** The rules ran over the window (they may still have found nothing). */
    CHECKED,
}

/** One app with its findings, before or after the correlation rules. */
data class AppFindings(val app: InstalledApp, val source: InstallSource, val findings: List<Finding>)

/**
 * What the correlation rules return: [apps] in the input order, each with its findings after correlation (C-01
 * escalates R-02 in place, C-02 adds its own finding), [storedDays] in the window, how many candidate apps a shared
 * user ID excluded, and anything the engine kept back (always a programming error). [candidates] (V0.7 step 9) are
 * the ids of the findings the rules could make for these apps whatever the history (in scope, capability, no shared
 * user ID): a mark of such a finding is kept while its condition has lapsed (step 8b), so it applies when it returns.
 */
data class CorrelationOutcome(
    val status: CorrelationStatus,
    val storedDays: Int,
    val sharedUidExcluded: Int,
    val apps: List<AppFindings>,
    val rejected: List<RuleRejection> = emptyList(),
    val candidates: Set<String> = emptySet(),
)

/**
 * The correlation part of an app scan: [status] for the screens to state, [storedDays], [sharedUidExcluded], the
 * findings C-01 escalated ([escalated]) and C-02 created ([created]). While [CorrelationDisplay] keeps correlation
 * findings out of the screens, these lists are the only place they appear.
 */
data class CorrelationReport(
    val status: CorrelationStatus,
    val storedDays: Int,
    val sharedUidExcluded: Int,
    val escalated: List<Finding>,
    val created: List<Finding>,
)

/**
 * **The single switch** that keeps correlation findings (C-01's escalation of R-02, C-02's findings) out of every
 * screen until V0.7 step 10 gives their keys words (`:core:findingui`). Today the feature mappers turn an unknown
 * explanation key into no text at all: a finding would show its label with an empty summary, why, and "what this
 * doesn't show". While false, the app scan shows the findings of R-01..R-09 exactly as before (and their marks apply
 * as before); the correlation runs and its results are only in [CorrelationReport]. Step 10 sets it to true.
 */
object CorrelationDisplay {
    const val IN_SCREENS: Boolean = false
}
