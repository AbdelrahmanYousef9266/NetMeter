package com.teckflame.netmeter.feature.appsecurity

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
 * Scans while the screen is visible, and only then (OD-047, NFR-BATTERY-001): [onVisible] at every resume (first
 * display, back from Android's settings, back from the background) starts a scan, and [onHidden] at pause cancels
 * it. The session keeps the last result of this process, so a screen shows it while the new scan runs (RISK-050).
 * App names, icons, and versions are looked up on demand for display and never kept.
 */
internal abstract class AppScanViewModel(
    protected val session: AppScanSession,
    private val display: AppDisplaySource,
) : ViewModel() {
    private val progressState = MutableStateFlow(ScanProgress())
    private var scanJob: Job? = null

    /** Whether a scan runs now and whether the last one failed. */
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

    /** The screen left (paused): the running scan is cancelled; nothing runs until it is visible again. */
    fun onHidden() {
        scanJob?.cancel()
        scanJob = null
    }

    /** "Check again" and "Try again". */
    fun onCheckAgain() = onVisible()

    suspend fun label(packageName: String): String? = display.label(packageName)

    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = display.icon(packageName, sizePx)

    suspend fun version(packageName: String): String? = display.version(packageName)

    internal companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L

        /** The screen content for the session's [scan] (null before the first) and the scan's [progress]. */
        fun <T> content(scan: AppScan?, progress: ScanProgress, value: (AppScan) -> T): ScanContent<T> = when {
            scan != null -> ScanContent.Result(value(scan), progress)
            progress.failed -> ScanContent.Error
            else -> ScanContent.Loading
        }
    }
}
