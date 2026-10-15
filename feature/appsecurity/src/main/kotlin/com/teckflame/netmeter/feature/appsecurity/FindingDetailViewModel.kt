package com.teckflame.netmeter.feature.appsecurity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.MarkChange
import com.teckflame.netmeter.core.domain.usecase.ResetBaselineUseCase
import com.teckflame.netmeter.feature.appsecurity.navigation.FindingDetailDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One finding (UI-SCR-031, FR-DETECT-001, FR-PRIVACY-007, -008). The finding is the route's `packageName` and
 * `findingId`, kept by navigation in [SavedStateHandle] (TC-V05-021). "Mark as reviewed", "Dismiss", and "Undo"
 * store or remove the mark (OD-046); a mark is tied to the app's signer and the finding's evidence.
 */
@HiltViewModel
internal class FindingDetailViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    session: AppScanSession,
    display: AppDisplaySource,
    private val resetBaseline: ResetBaselineUseCase,
) : AppScanViewModel(session, display) {
    val packageName: String = checkNotNull(savedState[FindingDetailDestination.PACKAGE_NAME])
    private val findingId: String = checkNotNull(savedState[FindingDetailDestination.FINDING_ID])
    private val confirmingReset = savedState.getStateFlow(KEY_CONFIRMING_BASELINE_RESET, false)

    val uiState: StateFlow<FindingDetailUiState> =
        combine(session.latest, progress, confirmingReset) { scan, progress, reset ->
            FindingDetailUiState(content(scan, progress) { it.findingOf(packageName, findingId) }, reset)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FindingDetailUiState(),
        )

    fun onMark(status: MarkStatus) {
        val detail = session.latest.value?.findingOf(packageName, findingId) ?: return
        viewModelScope.launch { session.update(MarkChange.Mark(detail.app, detail.finding, status)) }
    }

    fun onUndo() {
        viewModelScope.launch { session.update(MarkChange.Unmark(findingId)) }
    }

    /** V0.9 step 8: B-01's action "Reset what NetMeter learned" asks first. */
    fun onBaselineResetRequested() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = true
    }

    fun onBaselineResetCancelled() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = false
    }

    /** The anchor moves to today, then a new scan: B-01 goes away if the scan is complete (FR-BASELINE-004). */
    fun onBaselineResetConfirmed() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = false
        val app = session.latest.value?.findingOf(packageName, findingId)?.app?.app ?: return
        viewModelScope.launch {
            resetBaseline(app)
            onCheckAgain()
        }
    }

    private companion object {
        const val KEY_CONFIRMING_BASELINE_RESET = "confirmingBaselineReset"
    }
}
