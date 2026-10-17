package com.teckflame.netmeter.feature.privacy

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.GetCapabilityViewUseCase
import com.teckflame.netmeter.core.findingui.app.learningStatus
import com.teckflame.netmeter.core.findingui.app.statusText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Privacy Monitor (UI-SCR-040, FR-PRIVACY-001, -002): which apps are allowed which special access and permission,
 * from the session's scan (the same one App Security shows). The "What NetMeter checks" card starts expanded; the
 * choice is kept in [SavedStateHandle] (TC-V05-021).
 */
@HiltViewModel
internal class PrivacyViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    session: AppScanSession,
    getCapabilityView: GetCapabilityViewUseCase,
    sdkLevel: SdkLevel,
    display: PrivacyDisplaySource,
) : PrivacyScanViewModel(session, display) {
    private val limitsExpanded = savedState.getStateFlow(KEY_LIMITS_EXPANDED, true)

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
        savedState[KEY_LIMITS_EXPANDED] = !limitsExpanded.value
    }

    private companion object {
        const val KEY_LIMITS_EXPANDED = "limitsExpanded"
    }
}
