package com.teckflame.netmeter.core.domain.model.baseline

import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * V0.9 step 5 (TC-V09-003; V0.9 Plan §2, fix 1): B-01's read range is the 28-day learning window plus the 3 days of
 * the persistence rule before today; a day is covered inside the copied range and on or after the first stored day;
 * the history is background bytes sent per package and day, summed over networks, category rows left out.
 */
class BaselineModelTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 10, 27)

    @Test
    fun theWindowIsTheThirtyOneDaysBeforeTodayAndYesterdayIsEvaluated() {
        // 25 October 2026 has 25 hours in Berlin (summer time ends).
        val window = BaselineWindow.before(today, zone)
        assertEquals(today.minusDays(31), window.from)
        assertEquals(today, window.toExclusive)
        assertEquals(today.minusDays(1), window.evaluationDay)
        assertEquals(31, window.days)
        assertEquals(Duration.ofHours(31 * 24 + 1), Duration.between(window.start, window.end))
        assertEquals(today.atStartOfDay(zone).toInstant(), window.end)
    }

    @Test
    fun aDayIsCoveredInsideTheCopiedRangeAndOnOrAfterTheFirstStoredDay() {
        val covered = CoveredRange(copiedFrom = 10, copiedThrough = 40, firstStoredDay = 15)
        assertFalse(covered.covers(14)) // copied, but before the first stored day
        assertTrue(covered.covers(15))
        assertTrue(covered.covers(40))
        assertFalse(covered.covers(41)) // not copied yet
        assertTrue(CoveredRange(20, 40, 5).covers(20))
        assertFalse(CoveredRange(20, 40, 5).covers(19)) // stored, but outside the copied range
        listOf(CoveredRange(null, 40, 5), CoveredRange(10, null, 5), CoveredRange(10, 40, null), CoveredRange.NOTHING)
            .forEach { assertFalse("$it covers nothing", it.covers(20)) }
    }

    @Test
    fun theDaysAreArraysFromTheWindowStartWithZerosWhereNoRowExists() {
        val window = BaselineWindow.before(today, zone)
        val from = window.from.toEpochDay()
        val rows = listOf(
            AppDaySent("test.app.a", from, 3),
            AppDaySent("test.app.a", from + 30, 7),
            AppDaySent("test.app.a", from + 31, 99), // today: outside the window
            AppDaySent("test.app.a", from - 1, 99), // before the window
        )
        val days = BaselineHistory.Days.of(window, rows, mapOf("test.app.a" to from - 5, "test.app.old" to from - 50))
        val a = days.apps.getValue("test.app.a")
        assertEquals(from - 5, a.firstStoredDay)
        assertArrayEquals(LongArray(31) { mapOf(0 to 3L, 30 to 7L)[it] ?: 0 }, a.sent)
        // An app with rows only before the window is there, with zeros.
        assertArrayEquals(LongArray(31), days.apps.getValue("test.app.old").sent)
        // A first stored day of today or later (cannot happen) adds nothing; a row without one uses its own day.
        val rowB = listOf(AppDaySent("test.app.b", from + 2, 1))
        val late = BaselineHistory.Days.of(window, rowB, mapOf("x" to from + 31))
        assertEquals(setOf("test.app.b"), late.apps.keys)
        assertEquals(from + 2, late.apps.getValue("test.app.b").firstStoredDay)
    }

    @Test
    fun theDefaultReadsSumNetworksAndLeaveOutCategoryRows() = runTest {
        val history = FakeUsageHistoryRepository()
        val day = today.minusDays(3)
        history.replaceDay(
            DayRecord(
                day,
                listOf(
                    row(AppKey.Package("test.app.a"), day, UsageNetwork.WIFI, sent = 3),
                    row(AppKey.Package("test.app.a"), day, UsageNetwork.MOBILE, sent = 4),
                    row(AppKey.Package("test.app.b"), day, UsageNetwork.WIFI, sent = 0),
                    row(AppKey.Category(AppCategory.SYSTEM_COMPONENT), day, UsageNetwork.WIFI, sent = 99),
                ),
                emptyList(),
            ),
        )
        val old = day.minusDays(40)
        history.replaceDay(DayRecord(old, listOf(row(AppKey.Package("test.app.a"), old)), emptyList()))

        assertEquals(
            listOf(AppDaySent("test.app.a", day.toEpochDay(), 7), AppDaySent("test.app.b", day.toEpochDay(), 0)),
            history.backgroundSentPerDay(today.minusDays(31), today),
        )
        assertEquals(
            mapOf("test.app.a" to day.minusDays(40).toEpochDay(), "test.app.b" to day.toEpochDay()),
            history.firstStoredDayPerApp(today),
        )
        assertEquals(mapOf("test.app.a" to day.minusDays(40).toEpochDay()), history.firstStoredDayPerApp(day))
    }

    private fun row(key: AppKey, day: LocalDate, network: UsageNetwork = UsageNetwork.WIFI, sent: Long = 1) =
        DailyAppUsage(day, key, network, ByteCounts(5, 5), ByteCounts(100, sent))
}
