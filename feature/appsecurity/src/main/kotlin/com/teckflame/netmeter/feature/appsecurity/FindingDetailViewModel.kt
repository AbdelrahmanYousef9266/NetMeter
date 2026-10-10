package com.teckflame.netmeter.feature.appsecurity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.MarkChange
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
    savedState: SavedStateHandle,
    session: AppScanSession,
    display: AppDisplaySource,
) : AppScanViewModel(session, display) {
    val packageName: String = checkNotNull(savedState[FindingDetailDestination.PACKAGE_NAME])
    private val findingId: String = checkNotNull(savedState[FindingDetailDestination.FINDING_ID])

    val uiState: StateFlow<FindingDetailUiState> =
        combine(session.latest, progress) { scan, progress ->
            FindingDetailUiState(content(scan, progress) { it.findingOf(packageName, findingId) })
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
}
