package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.history.HistoryReport
import com.teckflame.netmeter.core.domain.model.history.HistoryRow
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageSplit
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** TC-V04-006: day, week, and month aggregation of stored history (FR-TRAFFIC-006). */
class GetUsageHistoryUseCaseTest {
    private val history = FakeUsageHistoryRepository()
    private val useCase = GetUsageHistoryUseCase(history)

    private suspend fun store(day: LocalDate, browserWifiFg: Long, systemMobileBg: Long = 0, deviceWifi: Long = 0) {
        history.replaceDay(
            DayRecord(
                day,
                apps = listOfNotNull(
                    DailyAppUsage(day, BROWSER, UsageNetwork.WIFI, ByteCounts(browserWifiFg, 1), ByteCounts.ZERO),
                    DailyAppUsage(day, SYSTEM, UsageNetwork.MOBILE, ByteCounts.ZERO, ByteCounts(systemMobileBg, 0))
                        .takeIf { systemMobileBg > 0 },
                ),
                device = listOf(DailyDeviceUsage(day, UsageNetwork.WIFI, ByteCounts(deviceWifi, 0))),
            ),
        )
    }

    @Test
    fun dayReportsOneDay() = runTest {
        store(LocalDate.of(2026, 10, 5), browserWifiFg = 100, deviceWifi = 150)
        store(LocalDate.of(2026, 10, 6), browserWifiFg = 999)

        val report = useCase(HistoryPeriod.DAY, LocalDate.of(2026, 10, 5), DayOfWeek.MONDAY)

        assertEquals(LocalDate.of(2026, 10, 5), report.from)
        assertEquals(LocalDate.of(2026, 10, 6), report.toExclusive)
        assertEquals(listOf(HistoryRow(BROWSER, UsageSplit(wifiForeground = ByteCounts(100, 1)))), report.rows)
        assertEquals(ByteCounts(150, 0), report.wifi)
        assertEquals(1, report.daysWithData)
    }

    @Test
    fun weekStartsOnTheLocalesFirstDay() = runTest {
        val wednesday = LocalDate.of(2026, 10, 7)

        val monday = useCase(HistoryPeriod.WEEK, wednesday, DayOfWeek.MONDAY)
        val sunday = useCase(HistoryPeriod.WEEK, wednesday, DayOfWeek.SUNDAY)

        assertEquals(LocalDate.of(2026, 10, 5) to LocalDate.of(2026, 10, 12), monday.from to monday.toExclusive)
        assertEquals(LocalDate.of(2026, 10, 4) to LocalDate.of(2026, 10, 11), sunday.from to sunday.toExclusive)
    }

    @Test
    fun monthCoversTheCalendarMonth() = runTest {
        val report = useCase(HistoryPeriod.MONTH, LocalDate.of(2026, 2, 17), DayOfWeek.MONDAY)

        assertEquals(LocalDate.of(2026, 2, 1), report.from)
        assertEquals(LocalDate.of(2026, 3, 1), report.toExclusive)
    }

    @Test
    fun weekSumsDaysPerAppAndSortsLargestFirst() = runTest {
        store(LocalDate.of(2026, 10, 5), browserWifiFg = 100, systemMobileBg = 500, deviceWifi = 10)
        store(LocalDate.of(2026, 10, 6), browserWifiFg = 300, deviceWifi = 20)
        store(LocalDate.of(2026, 10, 12), browserWifiFg = 7_000) // next week

        val report = useCase(HistoryPeriod.WEEK, LocalDate.of(2026, 10, 6), DayOfWeek.MONDAY)

        assertEquals(
            listOf(
                HistoryRow(SYSTEM, UsageSplit(mobileBackground = ByteCounts(500, 0))),
                HistoryRow(BROWSER, UsageSplit(wifiForeground = ByteCounts(400, 2))),
            ),
            report.rows,
        )
        assertEquals(ByteCounts(30, 0), report.wifi)
        assertEquals(ByteCounts.ZERO, report.mobile)
        assertEquals(2, report.daysWithData)
    }

    @Test
    fun emptyPeriodHasNoRows() = runTest {
        val report = useCase(HistoryPeriod.DAY, LocalDate.of(2026, 10, 5), DayOfWeek.MONDAY)

        assertEquals(emptyList<HistoryRow>(), report.rows)
        assertEquals(0, report.daysWithData)
    }

    @Test
    fun rowsWithoutUsageAreLeftOutAndTiesSortByKey() = runTest {
        val day = LocalDate.of(2026, 10, 5)
        history.replaceDay(
            DayRecord(
                day,
                apps = listOf(
                    DailyAppUsage(day, AppKey.Package("b.app"), UsageNetwork.WIFI, ByteCounts(5, 0), ByteCounts.ZERO),
                    DailyAppUsage(day, AppKey.Package("a.app"), UsageNetwork.WIFI, ByteCounts(5, 0), ByteCounts.ZERO),
                    DailyAppUsage(day, SYSTEM, UsageNetwork.WIFI, ByteCounts(5, 0), ByteCounts.ZERO),
                    DailyAppUsage(day, AppKey.Package("zero"), UsageNetwork.WIFI, ByteCounts.ZERO, ByteCounts.ZERO),
                ),
                device = emptyList(),
            ),
        )

        val keys = useCase(HistoryPeriod.DAY, day, DayOfWeek.MONDAY).rows.map { it.app }

        assertEquals(listOf(AppKey.Package("a.app"), AppKey.Package("b.app"), SYSTEM), keys)
    }

    @Test
    fun observedReportRefreshesAfterEveryChangeAndKnowsTheFirstStoredDay() = runTest {
        store(LocalDate.of(2026, 10, 5), browserWifiFg = 100)
        val reports = mutableListOf<HistoryReport>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            useCase.observe(HistoryPeriod.DAY, LocalDate.of(2026, 10, 6), DayOfWeek.MONDAY).toList(reports)
        }

        store(LocalDate.of(2026, 10, 6), browserWifiFg = 700) // the copy writes the shown day

        assertEquals(listOf(0, 1), reports.map { it.rows.size })
        assertEquals(LocalDate.of(2026, 10, 5), reports.last().firstStoredDay)
        job.cancel()
    }

    private companion object {
        val BROWSER = AppKey.Package("com.example.browser")
        val SYSTEM = AppKey.Category(AppCategory.SYSTEM_COMPONENT)
    }
}
