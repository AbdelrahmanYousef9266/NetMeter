package com.teckflame.netmeter.feature.traffic

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.usecase.GetUsageHistoryUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveHistoryCopyStatusUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveUsageAccessUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * TC-V04-012 (logic) and TC-V04-015 (FR-TRAFFIC-006, -010, UI-SCR-022): the Usage history screen starts at
 * yesterday's day, moves by period without going past yesterday or before the first stored day, follows the locale's
 * week start, reloads when the stored history changes, shows when copying stopped, survives process death through
 * the saved state, and recovers from an error.
 */
class UsageHistoryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone = ZoneId.of("America/New_York")
    private val clock = FakeClock(now = LocalDateTime.parse("2026-10-07T12:00").atZone(zone).toInstant(), zone = zone)
    private val history = FakeUsageHistoryRepository()
    private val settings = FakeHistorySettingsRepository()
    private val records = FakeAppUsageRepository()
    private var savedState = SavedStateHandle()
    private val viewModel by lazy {
        UsageHistoryViewModel(
            savedState = savedState,
            getUsageHistory = GetUsageHistoryUseCase(history),
            observeCopyStatus = ObserveHistoryCopyStatusUseCase(settings, ObserveUsageAccessUseCase(records)),
            clock = clock,
            appIcons = { _, _ -> null },
            appLabels = { null },
        )
    }

    private suspend fun store(day: LocalDate, bytes: Long = 1_000) {
        val app = DailyAppUsage(
            day,
            AppKey.Package("com.example.browser"),
            UsageNetwork.WIFI,
            ByteCounts(bytes, 0),
            ByteCounts.ZERO,
        )
        history.replaceDay(
            DayRecord(day, listOf(app), listOf(DailyDeviceUsage(day, UsageNetwork.WIFI, ByteCounts(bytes, 0)))),
        )
    }

    private suspend fun ReceiveTurbine<UsageHistoryUiState>.awaitReport(
        predicate: (UsageHistoryContent.Report) -> Boolean = { true },
    ): UsageHistoryContent.Report {
        while (true) {
            val content = awaitItem().content
            if (content is UsageHistoryContent.Report && predicate(content)) return content
        }
    }

    private suspend fun ReceiveTurbine<UsageHistoryUiState>.awaitContent(
        predicate: (UsageHistoryContent) -> Boolean,
    ): UsageHistoryContent {
        while (true) {
            val content = awaitItem().content
            if (predicate(content)) return content
        }
    }

    @Test
    fun startsAtYesterdaysDayAndCannotGoPastIt() = runTest {
        store(LocalDate.of(2026, 10, 5))
        store(LocalDate.of(2026, 10, 6), bytes = 7_000)

        viewModel.uiState.test {
            val report = awaitReport()

            assertEquals(LocalDate.of(2026, 10, 6), report.from)
            assertEquals(7_000L, report.rows.single().totalBytes)
            assertTrue(report.canGoBack)
            assertFalse("yesterday is the latest storable day", report.canGoForward)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noHistoryYetWhenNothingIsStored() = runTest {
        viewModel.uiState.test {
            assertEquals(UsageHistoryContent.NoHistoryYet, awaitContent { it == UsageHistoryContent.NoHistoryYet })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun previousStopsAtTheFirstStoredDayAndNextReturns() = runTest {
        store(LocalDate.of(2026, 10, 5))
        store(LocalDate.of(2026, 10, 6))

        viewModel.uiState.test {
            awaitReport { it.from == LocalDate.of(2026, 10, 6) }
            viewModel.onPrevious()
            val first = awaitReport { it.from == LocalDate.of(2026, 10, 5) }
            assertFalse("no stored day before the first one", first.canGoBack)
            assertTrue(first.canGoForward)

            viewModel.onNext()
            awaitReport { it.from == LocalDate.of(2026, 10, 6) }
            viewModel.onNext() // already at the latest period: stays
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(LocalDate.of(2026, 10, 6).toEpochDay(), savedState.get<Long>(UsageHistoryViewModel.KEY_ANCHOR))
    }

    @Test
    fun weekFollowsTheLocalesFirstDayAndMonthIsTheCalendarMonth() = runTest {
        store(LocalDate.of(2026, 10, 6))

        viewModel.uiState.test {
            viewModel.onFirstDayOfWeek(DayOfWeek.SUNDAY)
            viewModel.onPeriodSelected(HistoryPeriod.WEEK)
            val week = awaitReport { it.toExclusive.minusDays(7) == it.from && it.from == LocalDate.of(2026, 10, 4) }
            assertEquals(LocalDate.of(2026, 10, 11), week.toExclusive)

            viewModel.onPeriodSelected(HistoryPeriod.MONTH)
            val month = awaitReport { it.from == LocalDate.of(2026, 10, 1) }
            assertEquals(LocalDate.of(2026, 11, 1), month.toExclusive)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Days copied while the screen is shown appear without leaving it. */
    @Test
    fun reloadsWhenTheStoredHistoryChanges() = runTest {
        store(LocalDate.of(2026, 10, 5))

        viewModel.uiState.test {
            val before = awaitReport()
            assertFalse(before.hasData) // 10-06 not copied yet

            store(LocalDate.of(2026, 10, 6), bytes = 4_000)

            assertEquals(4_000L, awaitReport { it.hasData }.rows.single().totalBytes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun copyStoppedShowsTheFirstDayNotCopied() = runTest {
        store(LocalDate.of(2026, 10, 6))
        settings.update { HistorySettings(copied = CopiedRange(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 10, 6))) }
        records.access = UsageAccess.NOT_GRANTED

        viewModel.uiState.test {
            viewModel.onVisible()
            var state = awaitItem()
            while (state.copyStatus == null) state = awaitItem()
            assertEquals(HistoryCopyStatus.Stopped(LocalDate.of(2026, 10, 7)), state.copyStatus)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** TC-V04-015: period and anchor come back from the saved state after process death. */
    @Test
    fun periodAndAnchorSurviveProcessDeath() = runTest {
        store(LocalDate.of(2026, 9, 1))
        store(LocalDate.of(2026, 10, 6))
        savedState = SavedStateHandle(
            mapOf(
                UsageHistoryViewModel.KEY_PERIOD to HistoryPeriod.WEEK.name,
                UsageHistoryViewModel.KEY_ANCHOR to LocalDate.of(2026, 9, 17).toEpochDay(),
            ),
        )

        viewModel.uiState.test {
            val report = awaitReport()
            assertEquals(LocalDate.of(2026, 9, 14), report.from) // Monday of that week
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(HistoryPeriod.WEEK, viewModel.uiState.value.period)
    }

    @Test
    fun errorThenTryAgain() = runTest {
        store(LocalDate.of(2026, 10, 6))
        history.readFailure = IllegalStateException("database error")

        viewModel.uiState.test {
            awaitContent { it == UsageHistoryContent.Error }

            history.readFailure = null
            viewModel.onRetry()

            awaitReport()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
