package com.teckflame.netmeter.feature.privacy

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.ui.ChecksScreen
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.GetCapabilityViewUseCase
import com.teckflame.netmeter.core.findingui.app.learningStatus
import com.teckflame.netmeter.core.findingui.app.statusText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Privacy Monitor (UI-SCR-040, FR-PRIVACY-001, -002): which apps are allowed which special access and permission,
 * from the session's scan (the same one App Security shows). The "What NetLucid checks" card starts expanded on the
 * screen's first view, then collapsed unless the user opened it (V0.96 UX-06, [ChecksCardUseCase]); the state is
 * kept in [SavedStateHandle] (TC-V05-021).
 */
@HiltViewModel
internal class PrivacyViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    session: AppScanSession,
    getCapabilityView: GetCapabilityViewUseCase,
    sdkLevel: SdkLevel,
    display: PrivacyDisplaySource,
    private val checksCard: ChecksCardUseCase,
) : PrivacyScanViewModel(session, display) {
    /** V0.96 UX-06: restored after recreation; otherwise taken from the remembered state below. */
    private val limitsRestored = savedState.contains(KEY_LIMITS_EXPANDED)
    private val limitsExpanded = savedState.getStateFlow(KEY_LIMITS_EXPANDED, false)

    init {
        // Expanded on this screen's first view, then collapsed unless the user opened it (ChecksCardUseCase).
        if (!limitsRestored) viewModelScope.launch { savedState[KEY_LIMITS_EXPANDED] = checksCard.open(SCREEN) }
    }

    val uiState: StateFlow<PrivacyUiState> =
        combine(session.latest, progress, limitsExpanded) { scan, progress, limits ->
            PrivacyUiState(
                content(scan, progress) { result ->
                    getCapabilityView(result).toOverview(sdkLevel.get()).copy(
                        correlationStatus = result.correlation?.let { it.status.statusText(it.storedDays) },
                        learningStatus = learningStatus(result.baseline?.learningPackages?.size ?: 0),
                    )
                },
                limits,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = PrivacyUiState(),
        )

    fun onToggleLimits() {
        val next = !limitsExpanded.value
        savedState[KEY_LIMITS_EXPANDED] = next
        viewModelScope.launch { checksCard.choose(SCREEN, next) }
    }

    private companion object {
        const val KEY_LIMITS_EXPANDED = "limitsExpanded"
        val SCREEN = ChecksScreen.PRIVACY_MONITOR
    }
}
