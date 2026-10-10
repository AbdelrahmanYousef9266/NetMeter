package com.teckflame.netmeter.feature.privacy

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Scans while the screen is visible, and only then (OD-047, NFR-BATTERY-001), with the **same** process-wide
 * [AppScanSession] as App Security: one result shared by both, never two scans at once. [onVisible] at every resume
 * starts a scan, [onHidden] at pause cancels it; the last result stays on screen while a new scan runs (RISK-050).
 */
internal abstract class PrivacyScanViewModel(
    protected val session: AppScanSession,
    private val display: PrivacyDisplaySource,
) : ViewModel() {
    private val progressState = MutableStateFlow(ScanProgress())
    private var scanJob: Job? = null

    protected val progress: StateFlow<ScanProgress> = progressState.asStateFlow()

    fun onVisible() {
        if (scanJob?.isActive == true) return
        progressState.value = ScanProgress(checking = true)
        scanJob = viewModelScope.launch {
            var failed = false
            try {
                failed = session.scan() !is DomainResult.Success
            } finally {
                progressState.value = ScanProgress(checking = false, failed = failed)
            }
        }
    }

    fun onHidden() {
        scanJob?.cancel()
        scanJob = null
    }

    fun onCheckAgain() = onVisible()

    suspend fun label(packageName: String): String? = display.label(packageName)

    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = display.icon(packageName, sizePx)

    internal companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L

        fun <T> content(scan: AppScan?, progress: ScanProgress, value: (AppScan) -> T): ScanContent<T> = when {
            scan != null -> ScanContent.Result(value(scan), progress)
            progress.failed -> ScanContent.Error
            else -> ScanContent.Loading
        }
    }
}
