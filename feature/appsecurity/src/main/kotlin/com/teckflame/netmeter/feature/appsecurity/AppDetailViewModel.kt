package com.teckflame.netmeter.feature.appsecurity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ResetBaselineUseCase
import com.teckflame.netmeter.feature.appsecurity.navigation.AppDetailDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    private val resetBaseline: ResetBaselineUseCase,
) : AppScanViewModel(session, display) {
    val packageName: String = checkNotNull(savedState[AppDetailDestination.PACKAGE_NAME])

    private val signerExpanded = savedState.getStateFlow(KEY_SIGNER_EXPANDED, false)
    private val confirmingReset = savedState.getStateFlow(KEY_CONFIRMING_BASELINE_RESET, false)

    val uiState: StateFlow<AppDetailUiState> =
        combine(session.latest, progress, signerExpanded, confirmingReset) { scan, progress, signer, reset ->
            AppDetailUiState(content(scan, progress) { it.detailOf(packageName) }, signer, reset)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppDetailUiState(),
        )

    fun onToggleSigner() {
        savedState[KEY_SIGNER_EXPANDED] = !signerExpanded.value
    }

    fun onBaselineResetRequested() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = true
    }

    fun onBaselineResetCancelled() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = false
    }

    /** V0.9 step 8 (FR-BASELINE-004): the anchor moves to today, then a new scan (the app shows as learning). */
    fun onBaselineResetConfirmed() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = false
        val app = session.latest.value?.apps?.firstOrNull { it.app.packageName == packageName }?.app ?: return
        viewModelScope.launch {
            resetBaseline(app)
            onCheckAgain()
        }
    }

    private companion object {
        const val KEY_SIGNER_EXPANDED = "signerExpanded"
        const val KEY_CONFIRMING_BASELINE_RESET = "confirmingBaselineReset"
    }
}
