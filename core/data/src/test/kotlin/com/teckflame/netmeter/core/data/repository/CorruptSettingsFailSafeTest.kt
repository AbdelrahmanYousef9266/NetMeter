package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageState
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.DeleteAllDataUseCase
import com.teckflame.netmeter.core.domain.usecase.PurgeExpiredHistoryUseCase
import com.teckflame.netmeter.core.domain.usecase.SyncUsageHistoryUseCase
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * OD-037, fail-safe settings (TC-V04-009 with a corrupt settings file): delete all, then the settings file is
 * corrupted and the app restarts. The replaced settings carry a copy-only floor of now, so no day on or before the
 * original deletion date is ever copied back, and the history stored after the deletion is kept. Uses the real
 * DataStore file and the real use cases; Android's records are faked (every day has data).
 */
class CorruptSettingsFailSafeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File get() = File(folder.root, DefaultHistorySettingsRepository.FILE_NAME)
    private val clock = FakeClock(
        now = LocalDateTime.parse("2026-10-07T12:00").atZone(NEW_YORK).toInstant(),
        zone = NEW_YORK,
    )
    private val history = FakeUsageHistoryRepository()
    private val records = FakeAppUsageRepository().apply {
        uidUsageFor = {
            DomainResult.Success(listOf(UidUsage(10_123, UsageNetwork.WIFI, UsageState.FOREGROUND, ByteCounts(1, 1))))
        }
    }

    /** One app process: a DataStore on the file, and the use cases on top. */
    private inner class Process(scope: CoroutineScope) {
        val settings = DefaultHistorySettingsRepository(
            createHistorySettingsDataStore(scope, { clock.now() }) { file },
        )
        private val purge = PurgeExpiredHistoryUseCase(history, settings, clock)
        val sync = SyncUsageHistoryUseCase(records, history, settings, purge, clock)
        val deleteAll = DeleteAllDataUseCase(history, settings, FakeFindingMarkRepository(), clock)
    }

    private fun TestScope.processScope() = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))

    @Test
    fun corruptFileAfterDeleteAllNeverBringsBackDeletedDays() = runTest {
        val deletionDate = LocalDate.of(2026, 10, 7)
        val firstScope = processScope()
        val first = Process(firstScope)
        first.sync()
        assertEquals(90, history.storedDays.size)

        first.deleteAll()
        clock.now = clock.now.plus(Duration.ofDays(2)) // 10-09
        first.sync()
        assertEquals(listOf(LocalDate.of(2026, 10, 8)), history.storedDays) // after the deletion: kept

        // Restart with a corrupted settings file (the history-start cutoff is lost with it).
        firstScope.coroutineContext[Job]!!.cancelAndJoin()
        file.writeBytes(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x0F, 0x00, 0x7F))
        clock.now = clock.now.plus(Duration.ofDays(1)) // 10-10
        val second = Process(backgroundScope)

        assertEquals(HistorySettings(copyFloor = clock.now), second.settings.current())
        second.sync()
        assertEquals("stored history is not touched", listOf(LocalDate.of(2026, 10, 8)), history.storedDays)

        clock.now = clock.now.plus(Duration.ofDays(5)) // 10-15: copying resumes after the floor
        second.sync()

        assertTrue("nothing on or before $deletionDate came back", history.storedDays.all { it.isAfter(deletionDate) })
        assertEquals(LocalDate.of(2026, 10, 14), history.storedDays.last())
        assertTrue(LocalDate.of(2026, 10, 10) !in history.storedDays) // the floor's own date is never copied
    }

    private companion object {
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    }
}
