package com.teckflame.netmeter.feature.network

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * Exposes the Network screen as a single [StateFlow] of [NetworkUiState] (NFR-MAINT-004, FR-NET-006).
 *
 * The network is observed only while the screen collects [uiState]: the screen collects with lifecycle awareness,
 * and [SharingStarted.WhileSubscribed] stops the upstream, and so every Android callback, 5 s after the last
 * collector leaves (NFR-BATTERY-001). The 5 s keep the callbacks across a rotation.
 */
@HiltViewModel
internal class NetworkViewModel @Inject constructor(private val observeNetworkStatus: ObserveNetworkStatusUseCase) :
    ViewModel() {
    /** Incremented on every retry; each value restarts observation. */
    private val loadRequests = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<NetworkUiState> = loadRequests
        .flatMapLatest {
            observeNetworkStatus()
                .map { it.toUiState() }
                .catch { emit(NetworkUiState.Error) }
                .onStart { emit(NetworkUiState.Loading) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = NetworkUiState.Loading,
        )

    fun onRetry() {
        loadRequests.update { it + 1 }
    }

    internal companion object {
        /** Keeps observing across short interruptions such as configuration changes. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
