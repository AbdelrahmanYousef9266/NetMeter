package com.teckflame.netmeter

import androidx.activity.ComponentActivity
import com.teckflame.netmeter.core.data.history.HistorySyncOnOpen

/** Release builds: no diagnostics and no logging (TC-V04-020). The debug source set logs copy timings. */
internal object HistorySyncDiagnostics {
    @Suppress("UnusedParameter") // same signature as the debug version
    fun watch(activity: ComponentActivity, sync: HistorySyncOnOpen) = Unit
}
