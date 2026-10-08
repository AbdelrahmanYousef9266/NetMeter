package com.teckflame.netmeter

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.teckflame.netmeter.core.data.history.HistorySyncOnOpen
import com.teckflame.netmeter.core.data.history.HistorySyncRun
import com.teckflame.netmeter.core.domain.usecase.HistorySyncResult
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Debug builds only (the release source set has a no-op twin, so release code has no `Log` call, TC-V04-020):
 * logs each finished history copy under the tag [TAG] with counts and the duration, for timing the first copy on
 * the phone (TC-V04-013). Never a package name, a day, or a byte value (OD-038).
 */
internal object HistorySyncDiagnostics {
    private const val TAG = "NetMeterHistory"
    private var lastLogged = 0

    fun watch(activity: ComponentActivity, sync: HistorySyncOnOpen) {
        activity.lifecycleScope.launch {
            sync.lastRun.filterNotNull().collect { run ->
                if (run.number > lastLogged) {
                    lastLogged = run.number
                    Log.i(TAG, describe(run))
                }
            }
        }
    }

    private fun describe(run: HistorySyncRun): String {
        val outcome = when (val result = run.result) {
            is HistorySyncResult.Done ->
                "done, stored ${result.stored.size} days, skipped ${result.skippedEarliest.size} earliest days"
            is HistorySyncResult.Interrupted -> "interrupted, stored ${result.stored.size} days"
            HistorySyncResult.NotGranted -> "Usage Access off, nothing copied"
            null -> "failed"
        }
        return "copy #${run.number}: $outcome, ${run.durationMillis} ms (purge and copy)"
    }
}
