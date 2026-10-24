package com.teckflame.netmeter.feature.alerts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.ui.ChecksScreen
import com.teckflame.netmeter.core.domain.repository.AlertsVisitRepository
import com.teckflame.netmeter.core.domain.time.Clock
import com.teckflame.netmeter.core.domain.usecase.AlertSession
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import javax.inject.Inject

/**
 * The alert center list (UI-SCR-060, FR-ALERT-001 as amended, OD-073): the last checks' alerts in sections, filtered
 * by area and classification. The filters, the expanded sections, and the limits card are kept in [SavedStateHandle]
 * (TC-V07-014: they survive recreation and process death).
 *
 * **The visit (V0.9 step 8, OD-096; owner decision: on open, the previous value kept):** when the list first shows a
 * completed scan's result, the previous last visit is kept for this visit (in [SavedStateHandle], so recreation keeps
 * the "New" labels) and "now" is written at once; it is written again when this screen's own scan has finished, so a
 * finding that scan found first is not "new" again at the next visit. Alerts first seen after the previous visit
 * carry "New" during this visit. With no last visit recorded (after the upgrade or Delete all) nothing is new.
 */
@HiltViewModel
internal class AlertsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    alertSession: AlertSession,
    appScanSession: AppScanSession,
    networkSecuritySession: NetworkSecuritySession,
    display: AlertsDisplaySource,
    private val visits: AlertsVisitRepository,
    private val clock: Clock,
    private val checksCard: ChecksCardUseCase,
) : AlertsCheckViewModel(appScanSession, networkSecuritySession, display) {
    /** The previous visit of this visit: not read yet, or read (null: none recorded). */
    private val previousVisit = MutableStateFlow<Visit>(restoredVisit())
    private val visitMutex = Mutex()

    private val area = savedState.getStateFlow(KEY_AREA, AreaFilter.ALL.name)
    private val classification = savedState.getStateFlow(KEY_CLASSIFICATION, ClassificationFilter.ALL.name)
    private val expanded = savedState.getStateFlow(KEY_EXPANDED, ArrayList(DefaultExpandedSections.map { it.name }))

    /** V0.96 UX-06: restored after recreation; otherwise taken from the remembered state below. */
    private val limitsRestored = savedState.contains(KEY_LIMITS_EXPANDED)
    private val limitsExpanded = savedState.getStateFlow(KEY_LIMITS_EXPANDED, false)

    init {
        // Expanded on this screen's first view, then collapsed unless the user opened it (ChecksCardUseCase).
        if (!limitsRestored) viewModelScope.launch { savedState[KEY_LIMITS_EXPANDED] = checksCard.open(SCREEN) }
    }

    private val filters = combine(area, classification, expanded, limitsExpanded) { area, classes, open, limits ->
        Filters(
            area = AreaFilter.valueOf(area),
            classification = ClassificationFilter.valueOf(classes),
            expanded = open.mapNotNull { name -> AlertSection.entries.firstOrNull { it.name == name } }.toSet(),
            limitsExpanded = limits,
        )
    }

    val uiState: StateFlow<AlertsUiState> =
        combine(alertSession.latest, progress, filters, previousVisit) { alerts, progress, filters, visit ->
            val newIds = (visit as? Visit.Read)?.let { alerts?.newSince(it.at) }.orEmpty()
            AlertsUiState(
                content = content(alerts, progress, filters, newIds),
                area = filters.area,
                classification = filters.classification,
                limitsExpanded = filters.limitsExpanded,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AlertsUiState(),
        )

    init {
        // The list shows a completed scan's result: record the visit (once on open; again after this screen's scan).
        viewModelScope.launch {
            alertSession.latest.first { it != null && it.appsChecked }
            if (savedState.get<Boolean>(KEY_VISIT_RECORDED) != true) recordVisit()
        }
    }

    override suspend fun onScanSucceeded() = recordVisit()

    /** Keeps the previous last visit for this visit (once), then writes "now". */
    private suspend fun recordVisit() = visitMutex.withLock {
        if (previousVisit.value == Visit.NotRead) {
            val previous = visits.lastVisit()
            savedState[KEY_PREVIOUS_VISIT] = previous?.toEpochMilli() ?: NO_VISIT
            previousVisit.value = Visit.Read(previous)
        }
        visits.setLastVisit(clock.now())
        savedState[KEY_VISIT_RECORDED] = true
    }

    private fun restoredVisit(): Visit = when (val millis = savedState.get<Long>(KEY_PREVIOUS_VISIT)) {
        null -> Visit.NotRead
        NO_VISIT -> Visit.Read(null)
        else -> Visit.Read(Instant.ofEpochMilli(millis))
    }

    private sealed interface Visit {
        data object NotRead : Visit

        data class Read(val at: Instant?) : Visit
    }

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
        val next = !limitsExpanded.value
        savedState[KEY_LIMITS_EXPANDED] = next
        viewModelScope.launch { checksCard.choose(SCREEN, next) }
    }

    private data class Filters(
        val area: AreaFilter,
        val classification: ClassificationFilter,
        val expanded: Set<AlertSection>,
        val limitsExpanded: Boolean,
    )

    private fun content(
        alerts: SecurityAlerts?,
        progress: CheckProgress,
        filters: Filters,
        newIds: Set<String>,
    ): AlertsContent = alertsContent(alerts, progress, filters.area, filters.classification, filters.expanded, newIds)

    internal companion object {
        const val KEY_AREA = "areaFilter"
        const val KEY_CLASSIFICATION = "classificationFilter"
        const val KEY_EXPANDED = "expandedSections"
        const val KEY_LIMITS_EXPANDED = "limitsExpanded"
        val SCREEN = ChecksScreen.SECURITY_ALERTS
        const val KEY_PREVIOUS_VISIT = "previousVisit"
        const val KEY_VISIT_RECORDED = "visitRecorded"

        /** No last visit was recorded before this visit. */
        const val NO_VISIT = -1L
    }
}
