package com.teckflame.netmeter.core.domain.model.history

import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageSplit
import com.teckflame.netmeter.core.domain.model.ui.UiHints
import java.time.Instant
import java.time.LocalDate

/*
 * Usage history (FR-TRAFFIC-006..008, ADR-0014, OD-038). A stored day is keyed by its **local calendar date in the
 * device's time zone at the time it was copied**; its range runs from that zone's start of day to the next day's
 * start (23, 24, or 25 hours), never a fixed 24 hours. No UID, app name, icon, or anything finer than a day.
 */

/** Who a stored row belongs to: a package NetMeter could see, or one of the honest categories (FR-TRAFFIC-009). */
sealed interface AppKey {
    data class Package(val packageName: String) : AppKey

    data class Category(val category: AppCategory) : AppKey
}

enum class AppCategory { SYSTEM_COMPONENT, REMOVED_APP, TETHERING, NOT_VISIBLE }

/** The stored key for an identity: the package name for a visible app, otherwise its category. */
fun AppIdentity.toAppKey(): AppKey = when (this) {
    is AppIdentity.App -> AppKey.Package(packageName)
    AppIdentity.SystemComponent -> AppKey.Category(AppCategory.SYSTEM_COMPONENT)
    AppIdentity.RemovedApp -> AppKey.Category(AppCategory.REMOVED_APP)
    AppIdentity.Tethering -> AppKey.Category(AppCategory.TETHERING)
    AppIdentity.NotVisible -> AppKey.Category(AppCategory.NOT_VISIBLE)
}

/** One stored per-app row: one day, one app key, one network, foreground and background bytes. */
data class DailyAppUsage(
    val day: LocalDate,
    val app: AppKey,
    val network: UsageNetwork,
    val foreground: ByteCounts,
    val background: ByteCounts,
) {
    val total: ByteCounts get() = foreground + background
}

/** One stored whole-device row: one day, one network. */
data class DailyDeviceUsage(val day: LocalDate, val network: UsageNetwork, val bytes: ByteCounts)

/** Everything stored for one day; written and replaced as a unit. */
data class DayRecord(val day: LocalDate, val apps: List<DailyAppUsage>, val device: List<DailyDeviceUsage>) {
    val hasData: Boolean get() = apps.isNotEmpty() || device.isNotEmpty()
}

/** How long history is kept (OD-014). The day counts are the decided options themselves. */
@Suppress("MagicNumber")
enum class RetentionPeriod(val days: Long) {
    DAYS_30(30),
    DAYS_90(90),
    DAYS_365(365),
    ;

    companion object {
        val DEFAULT = DAYS_90
    }
}

/**
 * The days already examined by the history copy, `from` to `through` inclusive: each was stored, found empty, or
 * skipped as Android's possibly incomplete earliest day. Never examined again unless retention is lengthened.
 */
data class CopiedRange(val from: LocalDate, val through: LocalDate)

/**
 * History settings (FR-APP-004, DataStore).
 *
 * @property historyStart set by delete all (OD-037): stored days on or before its local date are deleted, and no such
 *   day is ever copied again. It survives delete all by design.
 * @property copyFloor set when the settings file was corrupt and replaced (fail-safe, OD-037): no day on or before its
 *   local date is copied, but stored history is kept. Needed because a corrupt file also loses [historyStart], and
 *   a lost cutoff must never let deleted days come back.
 * @property copied the days already examined by the copy, or null before the first copy.
 * @property alertsLastVisit V0.9 (OD-096): when the Security Alerts list was last shown after a completed scan, or
 *   null when never (Delete all writes defaults, so it clears this value in the same write as the cutoff).
 */
data class HistorySettings(
    val retention: RetentionPeriod = RetentionPeriod.DEFAULT,
    val historyStart: Instant? = null,
    val copied: CopiedRange? = null,
    val copyFloor: Instant? = null,
    val alertsLastVisit: Instant? = null,
    /** V0.96 (UX-06, UX-07): UI-only values; a fresh [HistorySettings] (Delete all data) resets them. */
    val ui: UiHints = UiHints(),
)

/** The periods the history screen shows (FR-TRAFFIC-006). */
enum class HistoryPeriod { DAY, WEEK, MONTH }

/** One app in a history report: usage summed over the period. */
data class HistoryRow(val app: AppKey, val usage: UsageSplit)

/**
 * Stored history for one period, `from` inclusive to `toExclusive`.
 *
 * @property rows apps with usage, largest total first.
 * @property device whole-device totals over the period.
 * @property daysWithData how many days of the period have stored data.
 * @property firstStoredDay the first day stored at all, or null when there is no history yet.
 */
data class HistoryReport(
    val period: HistoryPeriod,
    val from: LocalDate,
    val toExclusive: LocalDate,
    val rows: List<HistoryRow>,
    val wifi: ByteCounts,
    val mobile: ByteCounts,
    val daysWithData: Int,
    val firstStoredDay: LocalDate? = null,
)

/** Whether the history copy runs (OD-039). */
sealed interface HistoryCopyStatus {
    data object Copying : HistoryCopyStatus

    /**
     * Usage Access is off, so the copy has stopped; stored days stay. [since] is the first day not copied, or null if
     * nothing was ever copied.
     */
    data class Stopped(val since: LocalDate?) : HistoryCopyStatus
}
