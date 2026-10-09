package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * OD-037: one change to the stored history at a time ([HistoryWriteLock]). Delete all and a retention change wait
 * for a running copy, so a copy that read the settings before delete all cannot store days after it.
 */
class HistoryWriteLockTest {
    private val clock = FakeClock()
    private val history = FakeUsageHistoryRepository()
    private val settings = FakeHistorySettingsRepository()
    private val records = FakeAppUsageRepository()
    private val lock = HistoryWriteLock()
    private val purge = PurgeExpiredHistoryUseCase(history, settings, clock)
    private val sync = SyncUsageHistoryUseCase(records, history, settings, purge, clock, lock)

    /** Starts a copy and holds it inside the lock (at its Usage Access check) until the returned gate completes. */
    private fun TestScope.runningCopy(): CompletableDeferred<Unit> {
        val gate = CompletableDeferred<Unit>()
        records.accessGate = gate
        launch { sync() }
        advanceUntilIdle()
        assertEquals("the copy is waiting inside the lock", 1, records.accessChecks)
        return gate
    }

    @Test
    fun deleteAllWaitsForARunningCopy() = runTest {
        val gate = runningCopy()

        launch { DeleteAllDataUseCase(history, settings, FakeFindingMarkRepository(), clock, lock)() }
        advanceUntilIdle()
        assertNull("delete all must not start while the copy runs", settings.value.historyStart)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(clock.now, settings.value.historyStart)
    }

    /**
     * PRIV-CTRL-005, OD-037: delete all writes the cutoff first and deletes the history (rows, then the files' deleted
     * data in the Room repository) second, both while holding the lock.
     */
    @Test
    fun deleteAllHoldsTheLockAndWritesTheCutoffFirst() = runTest {
        var seenAtDelete: Pair<Instant?, Boolean>? = null
        val observing = object : UsageHistoryRepository by history {
            override suspend fun deleteAll() {
                seenAtDelete = settings.value.historyStart to lock.isLocked
                history.deleteAll()
            }
        }

        DeleteAllDataUseCase(observing, settings, FakeFindingMarkRepository(), clock, lock)()

        assertEquals("cutoff already written, lock held", clock.now to true, seenAtDelete)
        assertFalse("released afterwards", lock.isLocked)
    }

    @Test
    fun retentionChangeWaitsForARunningCopy() = runTest {
        val gate = runningCopy()

        launch { SetRetentionUseCase(settings, purge, lock)(RetentionPeriod.DAYS_30) }
        advanceUntilIdle()
        assertEquals(RetentionPeriod.DEFAULT, settings.value.retention)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(RetentionPeriod.DAYS_30, settings.value.retention)
    }

    @Test
    fun observeRetentionEmitsTheStoredPeriodAndChangesOnly() = runTest {
        val observed = mutableListOf<RetentionPeriod>()
        val collecting = launch { ObserveRetentionUseCase(settings)().take(2).toList(observed) }
        advanceUntilIdle()

        settings.update { it.copy(historyStart = clock.now) } // not a retention change: no emission
        settings.update { HistorySettings(retention = RetentionPeriod.DAYS_365, historyStart = it.historyStart) }
        advanceUntilIdle()

        assertEquals(listOf(RetentionPeriod.DAYS_90, RetentionPeriod.DAYS_365), observed)
        assertNotNull(settings.value.historyStart)
        collecting.cancel()
    }
}
