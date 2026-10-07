package com.teckflame.netmeter.feature.traffic

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.core.domain.usecase.GetAppUsageUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveUsageAccessUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * Exposes the App usage screen as one [StateFlow] (UI-SCR-021, FR-TRAFFIC-003..005, -009).
 *
 * Android's records are queried when the screen opens, when the range changes, and on Refresh only (OD-027): no
 * timer, nothing in the background. Usage Access is checked each time the screen becomes visible ([onVisible]);
 * a query runs again only if the answer changed (for example, granted in Android's settings).
 */
@HiltViewModel
internal class AppUsageViewModel @Inject constructor(
    private val getAppUsage: GetAppUsageUseCase,
    observeUsageAccess: ObserveUsageAccessUseCase,
    private val appIcons: AppIconSource,
) : ViewModel() {
    private val range = MutableStateFlow(UsageRange.TODAY)
    private val refreshes = MutableStateFlow(0)
    private val visible = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AppUsageUiState> =
        combine(range, refreshes, observeUsageAccess(visible)) { range, _, access -> range to access }
            .flatMapLatest { (range, access) ->
                if (access == UsageAccess.NOT_GRANTED) {
                    flowOf(AppUsageUiState(range, AppUsageContent.NotGranted))
                } else {
                    load(range)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = AppUsageUiState(content = AppUsageContent.Loading),
            )

    fun onVisible() {
        visible.tryEmit(Unit)
    }

    fun onRangeSelected(selected: UsageRange) {
        range.value = selected
    }

    fun onRefresh() {
        refreshes.update { it + 1 }
    }

    /** The app's icon, or null if it cannot be loaded. Loaded off the main thread by [AppIconSource]. */
    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = appIcons.icon(packageName, sizePx)

    private fun load(range: UsageRange) = flow {
        emit(AppUsageUiState(range, AppUsageContent.Loading))
        emit(AppUsageUiState(range, getAppUsage(range).toContent()))
    }.catch { emit(AppUsageUiState(range, AppUsageContent.Error)) }

    internal companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
