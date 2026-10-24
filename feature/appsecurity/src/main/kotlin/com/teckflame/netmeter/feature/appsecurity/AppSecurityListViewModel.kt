package com.teckflame.netmeter.feature.appsecurity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.ui.ChecksScreen
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.MarkChange
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The App Security list (UI-SCR-030, FR-APPSEC-001..005). Scans while visible ([AppScanViewModel]). The
 * "What NetLucid checks" card starts expanded on the screen's first view, then collapsed unless the user opened it
 * (V0.96 UX-06, [ChecksCardUseCase]); that state, the expanded sections, and the reset dialog are kept in
 * [SavedStateHandle], so they survive recreation and process death (TC-V05-021).
 */
@HiltViewModel
internal class AppSecurityListViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    session: AppScanSession,
    display: AppDisplaySource,
    private val checksCard: ChecksCardUseCase,
) : AppScanViewModel(session, display) {
    /** V0.96 UX-06: restored after recreation; otherwise taken from the remembered state below. */
    private val limitsRestored = savedState.contains(KEY_LIMITS_EXPANDED)
    private val limitsExpanded = savedState.getStateFlow(KEY_LIMITS_EXPANDED, false)

    init {
        // Expanded on this screen's first view, then collapsed unless the user opened it (ChecksCardUseCase).
        if (!limitsRestored) viewModelScope.launch { savedState[KEY_LIMITS_EXPANDED] = checksCard.open(SCREEN) }
    }
    private val expanded = savedState.getStateFlow(KEY_EXPANDED, arrayListOf<String>())
    private val confirmingReset = savedState.getStateFlow(KEY_CONFIRMING_RESET, false)

    val uiState: StateFlow<AppSecurityListUiState> =
        combine(
            session.latest,
            progress,
            limitsExpanded,
            expanded,
            confirmingReset,
        ) { scan, progress, limits, open, reset ->
            AppSecurityListUiState(
                content = content(scan, progress) { it.toSections() },
                limitsExpanded = limits,
                expanded = CollapsibleSection.entries.filter { it.name in open }.toSet(),
                confirmingReset = reset,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppSecurityListUiState(),
        )

    fun onToggleLimits() {
        val next = !limitsExpanded.value
        savedState[KEY_LIMITS_EXPANDED] = next
        viewModelScope.launch { checksCard.choose(SCREEN, next) }
    }

    fun onToggleSection(section: CollapsibleSection) {
        val now = expanded.value
        savedState[KEY_EXPANDED] = ArrayList(if (section.name in now) now - section.name else now + section.name)
    }

    fun onResetRequested() {
        savedState[KEY_CONFIRMING_RESET] = true
    }

    fun onResetCancelled() {
        savedState[KEY_CONFIRMING_RESET] = false
    }

    /** "Reset": every mark is removed (OD-046); the findings show again at once. */
    fun onResetConfirmed() {
        savedState[KEY_CONFIRMING_RESET] = false
        viewModelScope.launch { session.update(MarkChange.ResetAll) }
    }

    private companion object {
        const val KEY_LIMITS_EXPANDED = "limitsExpanded"
        val SCREEN = ChecksScreen.APP_SECURITY
        const val KEY_EXPANDED = "expandedSections"
        const val KEY_CONFIRMING_RESET = "confirmingReset"
    }
}
