package com.teckflame.netmeter.feature.settings

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.usecase.DeleteAllDataUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveRetentionUseCase
import com.teckflame.netmeter.core.domain.usecase.PurgeExpiredHistoryUseCase
import com.teckflame.netmeter.core.domain.usecase.SetRetentionUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/**
 * TC-V04-009 (UI logic) and TC-V04-004 (UI-SCR-023, FR-APP-004, FR-APP-005, FR-TRAFFIC-007): a longer period is saved
 * at once, a shorter one only after confirmation (then older days go now); delete all only after its dialog, then
 * the history is empty, the settings are back at defaults and the cutoff is set; failures are shown; the dialogs
 * survive process death.
 */
class DataManagementViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = FakeClock() // 2026-10-06T12:00Z, UTC
    private val history = FakeUsageHistoryRepository()
    private val settings = FakeHistorySettingsRepository()
    private var savedState = SavedStateHandle()
    private val viewModel by lazy {
        val purge = PurgeExpiredHistoryUseCase(history, settings, clock)
        DataManagementViewModel(
            savedState = savedState,
            observeRetention = ObserveRetentionUseCase(settings),
            setRetention = SetRetentionUseCase(settings, purge),
            deleteAllData = DeleteAllDataUseCase(history, settings, FakeFindingMarkRepository(), clock),
        )
    }

    private suspend fun store(daysAgo: Long) {
        val day = LocalDate.of(2026, 10, 6).minusDays(daysAgo)
        val app = DailyAppUsage(day, AppKey.Package("a"), UsageNetwork.WIFI, ByteCounts(1, 1), ByteCounts.ZERO)
        history.replaceDay(DayRecord(day, listOf(app), emptyList()))
    }

    private suspend fun ReceiveTurbine<DataManagementUiState>.awaitState(
        predicate: (DataManagementUiState) -> Boolean,
    ): DataManagementUiState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }

    @Test
    fun showsTheStoredPeriod() = runTest {
        viewModel.uiState.test {
            assertEquals(RetentionPeriod.DAYS_90, awaitState { it.retention != null }.retention)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun longerPeriodIsSavedAtOnce() = runTest {
        viewModel.uiState.test {
            awaitState { it.retention != null }
            viewModel.onRetentionSelected(RetentionPeriod.DAYS_365)

            val state = awaitState { it.retention == RetentionPeriod.DAYS_365 && !it.working }
            assertNull("no confirmation for a longer period", state.pendingRetention)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(RetentionPeriod.DAYS_365, settings.value.retention)
    }

    @Test
    fun shorterPeriodAsksFirstAndCancelKeepsEverything() = runTest {
        store(daysAgo = 60)
        viewModel.uiState.test {
            awaitState { it.retention != null }
            viewModel.onRetentionSelected(RetentionPeriod.DAYS_30)
            assertEquals(RetentionPeriod.DAYS_30, awaitState { it.pendingRetention != null }.pendingRetention)

            viewModel.onRetentionDismissed()
            awaitState { it.pendingRetention == null }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(RetentionPeriod.DAYS_90, settings.value.retention)
        assertEquals(1, history.storedDays.size)
    }

    @Test
    fun confirmedShorterPeriodDeletesOlderDaysNow() = runTest {
        store(daysAgo = 60)
        store(daysAgo = 5)
        viewModel.uiState.test {
            awaitState { it.retention != null }
            viewModel.onRetentionSelected(RetentionPeriod.DAYS_30)
            awaitState { it.pendingRetention != null }
            viewModel.onRetentionConfirmed()

            awaitState { it.retention == RetentionPeriod.DAYS_30 && !it.working && it.pendingRetention == null }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(LocalDate.of(2026, 10, 1)), history.storedDays)
    }

    @Test
    fun deleteAllAsksFirstThenDeletesEverythingAndSetsTheCutoff() = runTest {
        store(daysAgo = 5)
        settings.update { HistorySettings(retention = RetentionPeriod.DAYS_365) }
        viewModel.uiState.test {
            awaitState { it.retention != null }
            viewModel.onDeleteAll()
            assertTrue(awaitState { it.confirmingDeleteAll }.confirmingDeleteAll)
            assertEquals("nothing is deleted before confirming", 1, history.storedDays.size)

            viewModel.onDeleteAllConfirmed()
            val done = awaitState { it.message != null }
            assertEquals(DataMessage.DELETED, done.message)
            assertFalse(done.confirmingDeleteAll)

            viewModel.onMessageShown()
            assertNull(awaitState { it.message == null }.message)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(history.storedDays.isEmpty())
        assertEquals(HistorySettings(historyStart = clock.now), settings.value)
    }

    @Test
    fun deleteAllCancelDeletesNothing() = runTest {
        store(daysAgo = 5)
        viewModel.uiState.test {
            awaitState { it.retention != null }
            viewModel.onDeleteAll()
            awaitState { it.confirmingDeleteAll }
            viewModel.onDeleteAllDismissed()
            awaitState { !it.confirmingDeleteAll }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, history.storedDays.size)
        assertNull(settings.value.historyStart)
    }

    @Test
    fun failuresAreShown() = runTest {
        viewModel.uiState.test {
            awaitState { it.retention != null }
            history.failNextDeleteAll = IOException("disk error")
            viewModel.onDeleteAll()
            viewModel.onDeleteAllConfirmed()
            assertEquals(DataMessage.DELETE_FAILED, awaitState { it.message != null }.message)
            viewModel.onMessageShown()
            awaitState { it.message == null }

            settings.failNextUpdate = IOException("disk error")
            viewModel.onRetentionSelected(RetentionPeriod.DAYS_365)
            assertEquals(DataMessage.RETENTION_FAILED, awaitState { it.message != null }.message)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The open dialogs come back after process death. */
    @Test
    fun dialogsSurviveProcessDeath() = runTest {
        savedState = SavedStateHandle(
            mapOf(
                DataManagementViewModel.KEY_PENDING_RETENTION to RetentionPeriod.DAYS_30.name,
                DataManagementViewModel.KEY_CONFIRMING_DELETE_ALL to true,
            ),
        )
        viewModel.uiState.test {
            val state = awaitState { it.retention != null }
            assertEquals(RetentionPeriod.DAYS_30, state.pendingRetention)
            assertTrue(state.confirmingDeleteAll)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
