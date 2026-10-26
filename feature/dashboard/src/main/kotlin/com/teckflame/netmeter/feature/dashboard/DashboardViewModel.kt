package com.teckflame.netmeter.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.repository.AlertsVisitRepository
import com.teckflame.netmeter.core.domain.repository.UiHintsRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.AlertSession
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.GetDashboardModulesUseCase
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import com.teckflame.netmeter.core.domain.usecase.ObserveLiveTrafficUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/**
 * Exposes the dashboard as a single [StateFlow] of [DashboardUiState] (NFR-MAINT-004).
 *
 * The Network card's summary comes from the live network status (FR-DASH-005) and the Traffic card's from the live
 * device-wide rate (FR-DASH-006, OD-026). Both are observed only while the dashboard collects:
 * [SharingStarted.WhileSubscribed] releases the network callbacks and stops the shared 2 s sampler 5 s after the
 * dashboard stops being visible (NFR-BATTERY-001). The Traffic screen shares the same sampler.
 *
 * V0.5: the App Security card's summary comes from [AppScanSession.latest], the last scan of this process. The
 * dashboard **never starts a scan** (OD-047); before App Security or Privacy Monitor has been opened, the card says
 * "Check the access your apps have".
 *
 * V0.6: the Network Security card's summary comes from [NetworkSecuritySession.latest], the last check the Network
 * Security screen showed in this process. The dashboard **never reads the network for it** (no callback); before the
 * screen was opened, the card says "Check the Wi-Fi network you're connected to".
 *
 * V0.7: the Security Alerts card's counts come from [AlertSession.latest] (the same two last results combined); the
 * dashboard never starts a check for it either (OD-072). Counts only, no badge.
 *
 * V0.96 UX-07: the privacy card is shown in full when the dashboard opens for the first time (and after Delete all
 * data), then as a one-line row; decided once per dashboard, so it never changes while it is shown.
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val getDashboardModules: GetDashboardModulesUseCase,
    private val observeNetworkStatus: ObserveNetworkStatusUseCase,
    private val observeLiveTraffic: ObserveLiveTrafficUseCase,
    private val appScanSession: AppScanSession,
    private val networkSecuritySession: NetworkSecuritySession,
    private val alertSession: AlertSession,
    private val visits: AlertsVisitRepository,
    private val uiHints: UiHintsRepository,
) : ViewModel() {
    /** Incremented on every retry; each value restarts loading. */
    private val loadRequests = MutableStateFlow(0)

    /** Whether this dashboard shows the full privacy card; null until read. */
    private val privacyCardFull = MutableStateFlow<Boolean?>(null)

    init {
        viewModelScope.launch {
            val seen = uiHints.hints().first().privacyCardSeen
            privacyCardFull.value = !seen
            if (!seen) uiHints.update { it.afterPrivacyCardShown() }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DashboardUiState> = loadRequests
        .flatMapLatest {
            combine(
                getDashboardModules(),
                networkSummaries(),
                trafficSummaries(),
                combine(
                    appScanSession.latest,
                    networkSecuritySession.latest,
                    alertSession.latest,
                    visits.lastVisits(),
                    ::Last,
                ),
                privacyCardFull.filterNotNull(),
            ) { result, network, traffic, last, fullPrivacyCard ->
                result.toUiState(
                    networkSummary = network,
                    trafficSummary = traffic,
                    appSecuritySummary = AppSecurityCardSummary.of(last.scan),
                    networkSecuritySummary = NetworkSecurityCardSummary.of(last.networkSecurity),
                    securityAlertsSummary = SecurityAlertsCardSummary.of(last.alerts, last.lastVisit),
                ).let { state ->
                    (state as? DashboardUiState.Content)?.copy(privacyCardFull = fullPrivacyCard) ?: state
                }
            }
                .onStart { emit(DashboardUiState.Loading) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DashboardUiState.Loading,
        )

    /** The card summary; `null` until the network status arrives, or if it cannot be read (no summary is shown). */
    private fun networkSummaries() = observeNetworkStatus()
        .map<_, NetworkCardSummary?> { it.toCardSummary() }
        .onStart { emit(null) }
        .catch { emit(null) }

    /** The Traffic card summary; `null` until sampling starts, or if the counters cannot be read (no summary). */
    private fun trafficSummaries() = observeLiveTraffic()
        .map<_, TrafficCardSummary?> { it.toCardSummary() }
        .onStart { emit(null) }
        .catch { emit(null) }

    fun onRetry() {
        loadRequests.update { it + 1 }
    }

    private companion object {
        /** Keeps loading alive across short interruptions such as configuration changes. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/** The last results of this process the cards read. */
private data class Last(
    val scan: AppScan?,
    val networkSecurity: NetworkSecurityCheck?,
    val alerts: SecurityAlerts?,
    val lastVisit: Instant?,
)

private fun DomainResult<List<ProductArea>>.toUiState(
    networkSummary: NetworkCardSummary?,
    trafficSummary: TrafficCardSummary?,
    appSecuritySummary: AppSecurityCardSummary,
    networkSecuritySummary: NetworkSecurityCardSummary,
    securityAlertsSummary: SecurityAlertsCardSummary,
): DashboardUiState = when (this) {
    is DomainResult.Success -> DashboardUiState.Content(
        productAreas = value,
        networkSummary = networkSummary,
        trafficSummary = trafficSummary,
        appSecuritySummary = appSecuritySummary,
        networkSecuritySummary = networkSecuritySummary,
        securityAlertsSummary = securityAlertsSummary,
    )

    is DomainResult.Failure -> DashboardUiState.Error
}
