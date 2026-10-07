package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.history.HistoryReport
import com.teckflame.netmeter.core.domain.model.history.HistoryRow
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageSplit
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/**
 * Stored history for one day, week, or month (FR-TRAFFIC-006, UI-SCR-022). Reads NetMeter's own table only.
 *
 * Logic: the period containing [anchor] is a calendar day, a week starting on [firstDayOfWeek] (from the locale),
 * or a calendar month. Days are summed per app (foreground / background × Wi-Fi / mobile); apps without usage are
 * left out; rows are sorted by total, largest first, then by key. Whole-device totals are summed per network.
 */
class GetUsageHistoryUseCase @Inject constructor(private val history: UsageHistoryRepository) {
    /**
     * The report, again after every change to the stored history (for example when the copy at app open has
     * written new days while the screen is shown), with [HistoryReport.firstStoredDay] filled in.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(period: HistoryPeriod, anchor: LocalDate, firstDayOfWeek: DayOfWeek): Flow<HistoryReport> =
        history.firstStoredDay().mapLatest { first ->
            invoke(period, anchor, firstDayOfWeek).copy(firstStoredDay = first)
        }

    suspend operator fun invoke(period: HistoryPeriod, anchor: LocalDate, firstDayOfWeek: DayOfWeek): HistoryReport {
        val from = when (period) {
            HistoryPeriod.DAY -> anchor
            HistoryPeriod.WEEK -> anchor.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
            HistoryPeriod.MONTH -> anchor.withDayOfMonth(1)
        }
        val toExclusive = when (period) {
            HistoryPeriod.DAY -> from.plusDays(1)
            HistoryPeriod.WEEK -> from.plusWeeks(1)
            HistoryPeriod.MONTH -> from.plusMonths(1)
        }
        val apps = history.appUsage(from, toExclusive)
        val device = history.deviceUsage(from, toExclusive)
        val rows = apps.groupBy { it.app }
            .map { (app, days) -> HistoryRow(app, days.fold(UsageSplit()) { split, day -> split + day.split() }) }
            .filter { it.usage.total.totalBytes > 0 }
            .sortedWith(compareByDescending<HistoryRow> { it.usage.total.totalBytes }.thenBy { it.app.sortKey() })
        return HistoryReport(
            period = period,
            from = from,
            toExclusive = toExclusive,
            rows = rows,
            wifi = device.filter { it.network == UsageNetwork.WIFI }.sumOfBytes(),
            mobile = device.filter { it.network == UsageNetwork.MOBILE }.sumOfBytes(),
            daysWithData = (apps.map { it.day } + device.map { it.day }).toSet().size,
        )
    }

    private fun List<DailyDeviceUsage>.sumOfBytes(): ByteCounts = fold(ByteCounts.ZERO) { sum, row -> sum + row.bytes }

    private fun DailyAppUsage.split(): UsageSplit = when (network) {
        UsageNetwork.WIFI -> UsageSplit(wifiForeground = foreground, wifiBackground = background)
        UsageNetwork.MOBILE -> UsageSplit(mobileForeground = foreground, mobileBackground = background)
    }

    private fun AppKey.sortKey(): String = when (this) {
        is AppKey.Package -> packageName
        is AppKey.Category -> "~${category.name}"
    }
}
