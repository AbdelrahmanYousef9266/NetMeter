package com.teckflame.netmeter.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.GetDashboardModulesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** Exposes the dashboard as a single [StateFlow] of [DashboardUiState] (NFR-MAINT-004). */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val getDashboardModules: GetDashboardModulesUseCase,
) : ViewModel() {
    /** Incremented on every retry; each value restarts loading. */
    private val loadRequests = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DashboardUiState> = loadRequests
        .flatMapLatest {
            getDashboardModules()
                .map { result -> result.toUiState() }
                .onStart { emit(DashboardUiState.Loading) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DashboardUiState.Loading,
        )

    fun onRetry() {
        loadRequests.update { it + 1 }
    }

    private companion object {
        /** Keeps loading alive across short interruptions such as configuration changes. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

private fun DomainResult<List<ProductArea>>.toUiState(): DashboardUiState =
    when (this) {
        is DomainResult.Success -> DashboardUiState.Content(value)
        is DomainResult.Failure -> DashboardUiState.Error
    }
