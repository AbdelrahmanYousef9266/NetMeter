package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

/**
 * V0.9 step 5, B-01's data ports (V0.9 Plan §2, fix 1; RISK-070): Usage Access first, then the window's daily sums and
 * each app's first stored day; a failed check is "no Usage Access", a failed read is "unreadable"; the covered range
 * comes from the copied range and the first stored day, and covers nothing when it cannot be read. Neither throws.
 */
class DefaultBaselineSourcesTest {
    private val usage = FakeAppUsageRepository()
    private val history = FakeUsageHistoryRepository()
    private val window = BaselineWindow.before(LocalDate.of(2026, 10, 14), ZoneId.of("UTC"))
    private val source = DefaultBaselineHistorySource(usage, history)

    @Test
    fun withoutUsageAccessNothingIsRead() = runTest {
        store(window.from, 10)
        usage.access = UsageAccess.NOT_GRANTED
        assertEquals(BaselineHistory.NoUsageAccess, source.read(window))

        usage.access = UsageAccess.GRANTED
        usage.accessFailure = IllegalStateException("platform")
        assertEquals("a failed check counts as not granted", BaselineHistory.NoUsageAccess, source.read(window))
    }

    @Test
    fun theWindowIsReadAsDailySumsWithEachAppsFirstStoredDay() = runTest {
        store(window.from.minusDays(10), 99) // before the window: only its first stored day counts
        store(window.from, 10)
        store(window.evaluationDay, 20)
        store(window.toExclusive, 99) // today: not in the window

        val read = source.read(window) as BaselineHistory.Days

        val app = read.apps.getValue("test.app.a")
        assertEquals(window.from.minusDays(10).toEpochDay(), app.firstStoredDay)
        assertArrayEquals(LongArray(31) { mapOf(0 to 10L, 30 to 20L)[it] ?: 0 }, app.sent)
    }

    @Test
    fun aFailedReadIsUnreadable() = runTest {
        history.readFailure = IOException("disk")
        assertEquals(BaselineHistory.Unreadable, source.read(window))
    }

    @Test
    fun theCoveredRangeIsTheCopiedRangeAndTheFirstStoredDay() = runTest {
        val settings = FakeHistorySettingsRepository()
        val covered = DefaultCoveredRangeSource(settings, history)
        assertEquals(CoveredRange.NOTHING, covered.coveredRange())

        store(window.from, 10)
        settings.update { it.copy(copied = CopiedRange(window.from.minusDays(5), window.evaluationDay)) }
        assertEquals(
            CoveredRange(
                window.from.minusDays(5).toEpochDay(),
                window.evaluationDay.toEpochDay(),
                window.from.toEpochDay(),
            ),
            covered.coveredRange(),
        )
    }

    @Test
    fun anUnreadableSettingCoversNothing() = runTest {
        val failing = object : HistorySettingsRepository {
            override fun settings() = throw IOException("disk")

            override suspend fun current(): HistorySettings = throw IOException("disk")

            override suspend fun update(transform: (HistorySettings) -> HistorySettings) = Unit
        }
        assertEquals(CoveredRange.NOTHING, DefaultCoveredRangeSource(failing, history).coveredRange())
    }

    @Test
    fun theRoomRepositoryKeepsPackageKeysOnly() {
        // The Room override maps stored keys with HistoryMappers: packages kept, categories and unknown keys dropped.
        assertEquals("test.app.a", HistoryMappers.packageName("pkg:test.app.a"))
        assertEquals(null, HistoryMappers.packageName("cat:SYSTEM_COMPONENT"))
        assertEquals(null, HistoryMappers.packageName("pkg:"))
        assertEquals(null, HistoryMappers.packageName("other"))
    }

    private suspend fun store(day: LocalDate, sent: Long) {
        val key = AppKey.Package("test.app.a")
        val row = DailyAppUsage(day, key, UsageNetwork.WIFI, ByteCounts.ZERO, ByteCounts(0, sent))
        history.replaceDay(DayRecord(day, listOf(row), emptyList()))
    }
}
