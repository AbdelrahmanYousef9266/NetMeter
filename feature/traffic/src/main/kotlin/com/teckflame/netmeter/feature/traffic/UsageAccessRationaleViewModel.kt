package com.teckflame.netmeter.feature.traffic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.usecase.ObserveUsageAccessUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The Usage Access rationale (UI-SCR-011, FR-APP-006). When the user comes back from Android's settings
 * ([onVisible]), Usage Access is checked again; [granted] becomes true if it was turned on, and the screen then
 * shows App usage. Nothing is requested by NetMeter itself: the user decides in Android's settings.
 */
@HiltViewModel
internal class UsageAccessRationaleViewModel @Inject constructor(observeUsageAccess: ObserveUsageAccessUseCase) :
    ViewModel() {
    private val visible = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    val granted: StateFlow<Boolean> = observeUsageAccess(visible)
        .map { it == UsageAccess.GRANTED }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue = false)

    fun onVisible() {
        visible.tryEmit(Unit)
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
