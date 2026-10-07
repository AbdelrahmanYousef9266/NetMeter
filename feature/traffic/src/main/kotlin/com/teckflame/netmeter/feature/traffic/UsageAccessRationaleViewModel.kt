package com.teckflame.netmeter.feature.traffic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.usecase.CheckUsageAccessUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UI state of the Usage Access rationale (UI-SCR-011).
 *
 * @property granted Usage Access is on: the screen closes and App usage is shown.
 * @property showRestrictedHelp the "Couldn't turn on Usage Access?" help and "Open App info". Shown only after a
 *   failed attempt (the user chose Continue, came back, and access is still off), never by default: telling people
 *   to allow restricted settings is a pattern Android warns about, and USB and app-store installs do not need it.
 */
internal data class UsageAccessRationaleUiState(val granted: Boolean = false, val showRestrictedHelp: Boolean = false)

/**
 * The Usage Access rationale (UI-SCR-011, FR-APP-006). Each time the screen becomes visible ([onVisible]) Usage
 * Access is checked once. If the user had chosen Continue ([onContinue]) and access is still off on return, the
 * restricted-settings help is shown, and it stays until the screen closes. Nothing is requested by NetMeter itself:
 * the user decides in Android's settings. Whether Android restricts the setting is not read: the app-op behind it
 * has no public API constant (checked against the API 37 SDK), so it is not guessed.
 */
@HiltViewModel
internal class UsageAccessRationaleViewModel @Inject constructor(
    private val checkUsageAccess: CheckUsageAccessUseCase,
) : ViewModel() {
    private val state = MutableStateFlow(UsageAccessRationaleUiState())
    val uiState: StateFlow<UsageAccessRationaleUiState> = state.asStateFlow()

    /** Set when the user chooses Continue; the next visible check is the result of that attempt. */
    private var awaitingReturnFromSettings = false

    fun onContinue() {
        awaitingReturnFromSettings = true
    }

    fun onVisible() {
        val returnedFromAttempt = awaitingReturnFromSettings
        awaitingReturnFromSettings = false
        viewModelScope.launch {
            val access = checkUsageAccess()
            state.update {
                UsageAccessRationaleUiState(
                    granted = access == UsageAccess.GRANTED,
                    showRestrictedHelp = it.showRestrictedHelp ||
                        (returnedFromAttempt && access == UsageAccess.NOT_GRANTED),
                )
            }
        }
    }
}
