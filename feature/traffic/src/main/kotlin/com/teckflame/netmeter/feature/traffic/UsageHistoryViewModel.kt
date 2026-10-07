package com.teckflame.netmeter.feature.traffic

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.time.Clock
import com.teckflame.netmeter.core.domain.usecase.GetUsageHistoryUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveHistoryCopyStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

/**
 * Exposes the Usage history screen as one [StateFlow] (UI-SCR-022, FR-TRAFFIC-006, -010).
 *
 * Reads NetMeter's own table only; the copy from Android's records runs at app open (OD-033). The report is
 * reloaded whenever the stored history changes (so days copied while the screen is open appear), when the period
 * or the anchor changes, and on Try again. The period and the anchor day are kept in [SavedStateHandle], so they
 * survive recreation and process death (TC-V04-015). The anchor starts at yesterday, the last day that can be
 * stored. Usage Access is checked each time the screen becomes visible ([onVisible]) for the "copying stopped" note.
 */
@HiltViewModel
internal class UsageHistoryViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val getUsageHistory: GetUsageHistoryUseCase,
    observeCopyStatus: ObserveHistoryCopyStatusUseCase,
    private val clock: Clock,
    private val appIcons: AppIconSource,
    private val appLabels: AppLabelSource,
) : ViewModel() {
    private val period = savedState.getStateFlow(KEY_PERIOD, HistoryPeriod.DAY.name)
    private val anchor = savedState.getStateFlow(KEY_ANCHOR, NO_ANCHOR)
    private val firstDayOfWeek = MutableStateFlow(DayOfWeek.MONDAY)
    private val retries = MutableStateFlow(0)
    private val visible = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    val uiState: StateFlow<UsageHistoryUiState> =
        combine(content(), observeCopyStatus(visible).onStart<HistoryCopyStatus?> { emit(null) }) { pair, status ->
            UsageHistoryUiState(period = pair.first, content = pair.second, copyStatus = status)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UsageHistoryUiState(period = currentPeriod),
        )

    fun onVisible() {
        visible.tryEmit(Unit)
    }

    fun onPeriodSelected(selected: HistoryPeriod) {
        savedState[KEY_PERIOD] = selected.name
    }

    fun onPrevious() = move(-1)

    fun onNext() = move(1)

    fun onRetry() {
        retries.update { it + 1 }
    }

    /** The locale's first day of the week (the screen passes it from the current configuration). */
    fun onFirstDayOfWeek(day: DayOfWeek) {
        firstDayOfWeek.value = day
    }

    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = appIcons.icon(packageName, sizePx)

    suspend fun label(packageName: String): String? = appLabels.label(packageName)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun content(): Flow<Pair<HistoryPeriod, UsageHistoryContent>> =
        combine(period, anchor, firstDayOfWeek, retries) { periodName, _, weekStart, _ ->
            Triple(HistoryPeriod.valueOf(periodName), anchorDay, weekStart)
        }.flatMapLatest { (selected, day, weekStart) ->
            getUsageHistory.observe(selected, day, weekStart)
                .map<_, UsageHistoryContent> { it.toContent(yesterday) }
                .onStart { emit(UsageHistoryContent.Loading) }
                .catch { emit(UsageHistoryContent.Error) }
                .map { selected to it }
        }

    /** Moves the anchor one period back or forward; never past yesterday. */
    private fun move(steps: Long) {
        val day = anchorDay
        val moved = when (currentPeriod) {
            HistoryPeriod.DAY -> day.plusDays(steps)
            HistoryPeriod.WEEK -> day.plusWeeks(steps)
            HistoryPeriod.MONTH -> day.plusMonths(steps)
        }
        savedState[KEY_ANCHOR] = minOf(moved, yesterday).toEpochDay()
    }

    private val currentPeriod: HistoryPeriod get() = HistoryPeriod.valueOf(period.value)

    private val anchorDay: LocalDate
        get() = anchor.value.takeIf { it != NO_ANCHOR }?.let(LocalDate::ofEpochDay) ?: yesterday

    /** The last day that can be stored (today never is), in the current zone. */
    private val yesterday: LocalDate get() = clock.now().atZone(clock.zone()).toLocalDate().minusDays(1)

    internal companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val KEY_PERIOD = "period"
        const val KEY_ANCHOR = "anchorEpochDay"
        const val NO_ANCHOR = Long.MIN_VALUE
    }
}
