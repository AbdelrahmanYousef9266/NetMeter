package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

/**
 * V0.7 step 8, the history port (plan §3.3, §3.4; RISK-060): Usage Access first, then one read of the window's stored
 * rows for all apps; a failed check is "no Usage Access", a failed read is "unreadable"; it never throws.
 */
class DefaultBackgroundHistorySourceTest {
    private val usage = FakeAppUsageRepository()
    private val history = FakeUsageHistoryRepository()
    private val source = DefaultBackgroundHistorySource(usage, history)
    private val window = CorrelationWindow.before(LocalDate.of(2026, 10, 12), ZoneId.of("UTC"))

    @Test
    fun withoutUsageAccessNothingIsRead() = runTest {
        store(window.from, 10)
        usage.access = UsageAccess.NOT_GRANTED
        assertEquals(BackgroundHistory.NoUsageAccess, source.read(window))

        usage.access = UsageAccess.GRANTED
        usage.accessFailure = IllegalStateException("platform")
        assertEquals("a failed check counts as not granted", BackgroundHistory.NoUsageAccess, source.read(window))
    }

    @Test
    fun theWindowIsReadOnceForAllApps() = runTest {
        store(window.from, 10)
        store(window.days.last(), 20)
        store(window.toExclusive, 99) // today: not in the window

        val read = source.read(window) as BackgroundHistory.Days

        assertEquals(setOf(window.from, window.days.last()), read.storedDays)
        assertEquals(mapOf(window.from to 10L, window.days.last() to 20L), read.sent.getValue("test.app.a"))
    }

    @Test
    fun aFailedReadIsUnreadable() = runTest {
        history.readFailure = IOException("disk")
        assertEquals(BackgroundHistory.Unreadable, source.read(window))
    }

    private suspend fun store(day: LocalDate, sent: Long) {
        val key = AppKey.Package("test.app.a")
        val row = DailyAppUsage(day, key, UsageNetwork.WIFI, ByteCounts.ZERO, ByteCounts(0, sent))
        history.replaceDay(DayRecord(day, listOf(row), emptyList()))
    }
}
