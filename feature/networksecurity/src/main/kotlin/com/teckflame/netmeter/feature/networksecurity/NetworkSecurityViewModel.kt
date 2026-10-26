package com.teckflame.netmeter.feature.networksecurity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.ui.ChecksScreen
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Network Security (UI-SCR-050, FR-NETSEC-001, -002, -004) as one [StateFlow].
 *
 * The connected Wi-Fi network is read only while the screen collects [uiState] (lifecycle-aware collection, then
 * [SharingStarted.WhileSubscribed]): it follows network changes live while visible, and 5 s after the screen stops
 * every Android callback is released (NFR-BATTERY-001, TC-V06-012). Nothing is scheduled or stored (OD-059); the
 * last check stays in memory for the dashboard card ([NetworkSecuritySession]). The expanded findings and the "What
 * NetMeter checks" card's state are kept in [SavedStateHandle] (TC-V06-008).
 */
@HiltViewModel
internal class NetworkSecurityViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val session: NetworkSecuritySession,
    private val checksCard: ChecksCardUseCase,
) : ViewModel() {
    /** Incremented on every retry; each value restarts observation. */
    private val loadRequests = MutableStateFlow(0)

    /** V0.96 UX-06: restored after recreation; otherwise taken from the remembered state below. */
    private val limitsRestored = savedState.contains(KEY_LIMITS_EXPANDED)
    private val limitsExpanded = savedState.getStateFlow(KEY_LIMITS_EXPANDED, false)

    init {
        // Expanded on this screen's first view, then collapsed unless the user opened it (ChecksCardUseCase).
        if (!limitsRestored) viewModelScope.launch { savedState[KEY_LIMITS_EXPANDED] = checksCard.open(SCREEN) }
    }
    private val expanded = savedState.getStateFlow(KEY_EXPANDED, arrayListOf<String>())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val content = loadRequests.flatMapLatest {
        session.checks()
            .map<_, NetworkSecurityContent> { it.toContent() }
            .catch { emit(NetworkSecurityContent.Error) }
            .onStart { emit(NetworkSecurityContent.Loading) }
    }

    val uiState: StateFlow<NetworkSecurityUiState> =
        combine(content, expanded, limitsExpanded) { content, open, limits ->
            NetworkSecurityUiState(content = content, expandedFindings = open.toSet(), limitsExpanded = limits)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = NetworkSecurityUiState(),
        )

    fun onRetry() {
        loadRequests.update { it + 1 }
    }

    fun onToggleLimits() {
        val next = !limitsExpanded.value
        savedState[KEY_LIMITS_EXPANDED] = next
        viewModelScope.launch { checksCard.choose(SCREEN, next) }
    }

    /** Expands or collapses the finding of rule [ruleId]. */
    fun onToggleFinding(ruleId: String) {
        val now = expanded.value
        savedState[KEY_EXPANDED] = ArrayList(if (ruleId in now) now - ruleId else now + ruleId)
    }

    internal companion object {
        /** Keeps observing across short interruptions such as configuration changes. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val KEY_LIMITS_EXPANDED = "limitsExpanded"
        val SCREEN = ChecksScreen.NETWORK_SECURITY
        const val KEY_EXPANDED = "expandedFindings"
    }
}
