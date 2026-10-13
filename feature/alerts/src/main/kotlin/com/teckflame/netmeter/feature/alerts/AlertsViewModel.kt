package com.teckflame.netmeter.feature.alerts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.usecase.AlertSession
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The alert center list (UI-SCR-060, FR-ALERT-001 as amended, OD-073): the last checks' alerts in sections, filtered
 * by area and classification. The filters, the expanded sections, and the limits card are kept in [SavedStateHandle]
 * (TC-V07-014: they survive recreation and process death).
 */
@HiltViewModel
internal class AlertsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    alertSession: AlertSession,
    appScanSession: AppScanSession,
    networkSecuritySession: NetworkSecuritySession,
    display: AlertsDisplaySource,
) : AlertsCheckViewModel(appScanSession, networkSecuritySession, display) {
    private val area = savedState.getStateFlow(KEY_AREA, AreaFilter.ALL.name)
    private val classification = savedState.getStateFlow(KEY_CLASSIFICATION, ClassificationFilter.ALL.name)
    private val expanded = savedState.getStateFlow(KEY_EXPANDED, ArrayList(DefaultExpandedSections.map { it.name }))
    private val limitsExpanded = savedState.getStateFlow(KEY_LIMITS_EXPANDED, true)

    private val filters = combine(area, classification, expanded, limitsExpanded) { area, classes, open, limits ->
        Filters(
            area = AreaFilter.valueOf(area),
            classification = ClassificationFilter.valueOf(classes),
            expanded = open.mapNotNull { name -> AlertSection.entries.firstOrNull { it.name == name } }.toSet(),
            limitsExpanded = limits,
        )
    }

    val uiState: StateFlow<AlertsUiState> =
        combine(alertSession.latest, progress, filters) { alerts, progress, filters ->
            AlertsUiState(
                content = content(alerts, progress, filters),
                area = filters.area,
                classification = filters.classification,
                limitsExpanded = filters.limitsExpanded,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AlertsUiState(),
        )

    fun onAreaFilter(filter: AreaFilter) {
        savedState[KEY_AREA] = filter.name
    }

    fun onClassificationFilter(filter: ClassificationFilter) {
        savedState[KEY_CLASSIFICATION] = filter.name
    }

    fun onToggleSection(section: AlertSection) {
        val now = expanded.value
        savedState[KEY_EXPANDED] = ArrayList(if (section.name in now) now - section.name else now + section.name)
    }

    fun onToggleLimits() {
        savedState[KEY_LIMITS_EXPANDED] = !limitsExpanded.value
    }

    private data class Filters(
        val area: AreaFilter,
        val classification: ClassificationFilter,
        val expanded: Set<AlertSection>,
        val limitsExpanded: Boolean,
    )

    private fun content(alerts: SecurityAlerts?, progress: CheckProgress, filters: Filters): AlertsContent =
        alertsContent(alerts, progress, filters.area, filters.classification, filters.expanded)

    internal companion object {
        const val KEY_AREA = "areaFilter"
        const val KEY_CLASSIFICATION = "classificationFilter"
        const val KEY_EXPANDED = "expandedSections"
        const val KEY_LIMITS_EXPANDED = "limitsExpanded"
    }
}
