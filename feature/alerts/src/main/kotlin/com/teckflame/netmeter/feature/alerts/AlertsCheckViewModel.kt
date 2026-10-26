package com.teckflame.netmeter.feature.alerts

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Runs the checks while the screen is visible, and only then (OD-072, NFR-BATTERY-001): [onVisible] at every resume
 * starts an app scan through the **same** [AppScanSession] as App Security and Privacy Monitor (never two scans at
 * once) and collects the network checks through the **same** [NetworkSecuritySession] as Network Security; [onHidden]
 * at pause cancels both, so nothing runs in the background. The last result stays on screen while new checks run.
 */
internal abstract class AlertsCheckViewModel(
    protected val appScanSession: AppScanSession,
    private val networkSecuritySession: NetworkSecuritySession,
    private val display: AlertsDisplaySource,
) : ViewModel() {
    private val progressState = MutableStateFlow(CheckProgress())
    private var scanJob: Job? = null
    private var networkJob: Job? = null

    protected val progress: StateFlow<CheckProgress> = progressState.asStateFlow()

    fun onVisible() {
        if (networkJob?.isActive != true) {
            networkJob = viewModelScope.launch { networkSecuritySession.checks().catch { }.collect { } }
        }
        if (scanJob?.isActive == true) return
        progressState.value = CheckProgress(checking = true)
        scanJob = viewModelScope.launch {
            var failed = false
            try {
                failed = appScanSession.scan() !is DomainResult.Success
            } finally {
                progressState.value = CheckProgress(checking = false, failed = failed)
            }
            if (!failed) onScanSucceeded()
        }
    }

    /** V0.9 step 8: called after this screen's app scan succeeded (the list records the visit). */
    protected open suspend fun onScanSucceeded() = Unit

    fun onHidden() {
        scanJob?.cancel()
        scanJob = null
        networkJob?.cancel()
        networkJob = null
    }

    fun onCheckAgain() = onVisible()

    suspend fun label(packageName: String): String? = display.label(packageName)

    /** V0.96 UX-10: the app's icon for the detail's header, display only. */
    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = display.icon(packageName, sizePx)

    internal companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
