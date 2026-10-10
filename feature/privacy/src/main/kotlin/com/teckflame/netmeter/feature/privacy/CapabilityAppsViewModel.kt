package com.teckflame.netmeter.feature.privacy

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.GetCapabilityViewUseCase
import com.teckflame.netmeter.feature.privacy.navigation.CapabilityAppsDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The apps allowed one capability (UI-SCR-040 list). The capability is the route's `capability` key, kept by
 * navigation in [SavedStateHandle] with the pre-installed section's state (TC-V05-021). Scans while visible.
 */
@HiltViewModel
internal class CapabilityAppsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    session: AppScanSession,
    getCapabilityView: GetCapabilityViewUseCase,
    display: PrivacyDisplaySource,
) : PrivacyScanViewModel(session, display) {
    val capability: Capability =
        checkNotNull(Capability.fromKey(checkNotNull(savedState[CapabilityAppsDestination.CAPABILITY])))

    private val preinstalledExpanded = savedState.getStateFlow(KEY_PREINSTALLED_EXPANDED, false)

    val uiState: StateFlow<CapabilityAppsUiState> =
        combine(session.latest, progress, preinstalledExpanded) { scan, progress, expanded ->
            CapabilityAppsUiState(content(scan, progress) { getCapabilityView(it).appsOf(capability) }, expanded)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CapabilityAppsUiState(),
        )

    fun onTogglePreinstalled() {
        savedState[KEY_PREINSTALLED_EXPANDED] = !preinstalledExpanded.value
    }

    private companion object {
        const val KEY_PREINSTALLED_EXPANDED = "preinstalledExpanded"
    }
}
