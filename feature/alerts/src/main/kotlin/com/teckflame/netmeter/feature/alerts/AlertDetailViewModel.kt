package com.teckflame.netmeter.feature.alerts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.usecase.AlertSession
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.MarkChange
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import com.teckflame.netmeter.core.domain.usecase.ResetBaselineUseCase
import com.teckflame.netmeter.feature.alerts.navigation.AlertDetailDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** UI-SCR-060's detail state: the alert of the route, or null when the checks no longer have it. */
internal sealed interface AlertDetailContent {
    data object Loading : AlertDetailContent

    data object Error : AlertDetailContent

    data class Result(val alert: Alert?, val progress: CheckProgress) : AlertDetailContent
}

/**
 * One alert (FR-ALERT-002): the finding of the route's `findingId` (kept by navigation in [SavedStateHandle]). App
 * findings can be marked reviewed or dismissed, and the mark undone (OD-046); network findings cannot (OD-059).
 */
@HiltViewModel
internal class AlertDetailViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val alertSession: AlertSession,
    appScanSession: AppScanSession,
    networkSecuritySession: NetworkSecuritySession,
    display: AlertsDisplaySource,
    private val resetBaseline: ResetBaselineUseCase,
) : AlertsCheckViewModel(appScanSession, networkSecuritySession, display) {
    val findingId: String = checkNotNull(savedState[AlertDetailDestination.FINDING_ID])

    /** V0.9 step 8: the Reset dialog of B-01's action; survives recreation and process death. */
    val confirmingBaselineReset: StateFlow<Boolean> = savedState.getStateFlow(KEY_CONFIRMING_BASELINE_RESET, false)

    val uiState: StateFlow<AlertDetailContent> =
        combine(alertSession.latest, progress) { alerts, progress ->
            when {
                // As the list: nothing before the app scan has a result (a network check alone comes first).
                alerts != null && alerts.appsChecked -> AlertDetailContent.Result(
                    alert = alerts.alerts.firstOrNull { it.finding.id == findingId },
                    progress = progress,
                )

                progress.failed -> AlertDetailContent.Error

                else -> AlertDetailContent.Loading
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AlertDetailContent.Loading,
        )

    fun onMark(status: MarkStatus) {
        viewModelScope.launch {
            val alert = alertSession.latest.first()?.alerts?.firstOrNull { it.finding.id == findingId }
            if (alert is Alert.AppAlert) appScanSession.update(MarkChange.Mark(alert.app, alert.finding, status))
        }
    }

    fun onUndo() {
        viewModelScope.launch { appScanSession.update(MarkChange.Unmark(findingId)) }
    }

    fun onBaselineResetRequested() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = true
    }

    fun onBaselineResetCancelled() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = false
    }

    /** The anchor moves to today, then a new scan: B-01 goes away if the scan is complete (FR-BASELINE-004). */
    fun onBaselineResetConfirmed() {
        savedState[KEY_CONFIRMING_BASELINE_RESET] = false
        viewModelScope.launch {
            val alert = alertSession.latest.first()?.alerts?.firstOrNull { it.finding.id == findingId }
            if (alert is Alert.AppAlert) {
                resetBaseline(alert.app.app)
                onCheckAgain()
            }
        }
    }

    private companion object {
        const val KEY_CONFIRMING_BASELINE_RESET = "confirmingBaselineReset"
    }
}
