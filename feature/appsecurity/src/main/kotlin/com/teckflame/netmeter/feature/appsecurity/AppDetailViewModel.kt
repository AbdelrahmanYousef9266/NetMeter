package com.teckflame.netmeter.feature.appsecurity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.feature.appsecurity.navigation.AppDetailDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * One app's detail (UI-SCR-030 app detail, FR-APPSEC-001, -002, -005). The app is the route's `packageName`, kept by
 * navigation in [SavedStateHandle] (TC-V05-021); like the list, the screen scans while visible, so returning from
 * Android's settings shows the change at once. Whether the full signing-certificate digest is shown is kept too.
 */
@HiltViewModel
internal class AppDetailViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    session: AppScanSession,
    display: AppDisplaySource,
) : AppScanViewModel(session, display) {
    val packageName: String = checkNotNull(savedState[AppDetailDestination.PACKAGE_NAME])

    private val signerExpanded = savedState.getStateFlow(KEY_SIGNER_EXPANDED, false)

    val uiState: StateFlow<AppDetailUiState> =
        combine(session.latest, progress, signerExpanded) { scan, progress, signer ->
            AppDetailUiState(content(scan, progress) { it.detailOf(packageName) }, signer)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppDetailUiState(),
        )

    fun onToggleSigner() {
        savedState[KEY_SIGNER_EXPANDED] = !signerExpanded.value
    }

    private companion object {
        const val KEY_SIGNER_EXPANDED = "signerExpanded"
    }
}
