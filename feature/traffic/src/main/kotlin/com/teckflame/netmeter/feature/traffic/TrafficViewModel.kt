package com.teckflame.netmeter.feature.traffic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.TrafficSession
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.usecase.ObserveLiveTrafficUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveUsageAccessUseCase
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
import javax.inject.Inject

/**
 * Exposes the Traffic screen as one [StateFlow] (UI-SCR-020, FR-TRAFFIC-001, -002, -005).
 *
 * Counters are sampled only while the screen collects [uiState]: [SharingStarted.WhileSubscribed] stops the
 * upstream, and so the shared 2 s sampler, 5 s after the screen stops being visible (NFR-BATTERY-001). The
 * [TrafficSession] lives as long as this ViewModel, so the session totals stay right across pauses. Usage Access
 * is checked each time the screen becomes visible ([onVisible]); no listener runs in between.
 */
@HiltViewModel
internal class TrafficViewModel @Inject constructor(
    private val observeLiveTraffic: ObserveLiveTrafficUseCase,
    private val observeNetworkStatus: ObserveNetworkStatusUseCase,
    private val observeUsageAccess: ObserveUsageAccessUseCase,
) : ViewModel() {
    private val session = TrafficSession()
    private val retries = MutableStateFlow(0)
    private val visible = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    val uiState: StateFlow<TrafficUiState> = combine(liveSection(), vpnActive(), usageAccess(), ::TrafficUiState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = TrafficUiState(),
        )

    /** The screen became visible (first display, or back from Android's settings or from the background). */
    fun onVisible() {
        visible.tryEmit(Unit)
    }

    fun onRetry() {
        retries.update { it + 1 }
    }

    /** Starts as "Measuring…", so the VPN note and the per-app section never wait for the first reading. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun liveSection(): Flow<LiveSection> = retries.flatMapLatest {
        observeLiveTraffic(session)
            .map { it.toSection() }
            .onStart { emit(LiveSection.Measuring(ByteCounts.ZERO)) }
            .catch { emit(LiveSection.Error) }
    }

    /** The VPN note is a fact about the current connection; if it cannot be read, no note is shown. */
    private fun vpnActive(): Flow<Boolean> = observeNetworkStatus()
        .map { it is NetworkStatus.Connected && it.type == ConnectionType.VPN }
        .onStart { emit(false) }
        .catch { emit(false) }

    private fun usageAccess(): Flow<UsageAccess?> = observeUsageAccess(visible)
        .map<UsageAccess, UsageAccess?> { it }
        .onStart { emit(null) }

    internal companion object {
        /** Keeps sampling across short interruptions such as configuration changes. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
