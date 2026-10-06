package com.teckflame.netmeter.core.data.source.traffic

import android.net.TrafficStats
import com.teckflame.netmeter.core.domain.time.Clock
import javax.inject.Inject

/**
 * The device-wide byte counters as Android reports them, including its "not supported" marker (-1). Plain Kotlin,
 * so [TrafficCountersMapper] can be tested on the JVM.
 */
internal data class RawTrafficCounters(
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val mobileRxBytes: Long,
    val mobileTxBytes: Long,
    val elapsedRealtimeMillis: Long,
)

/** Reads the device-wide counters once. An interface so the repository can be tested without Android. */
internal interface TrafficStatsDataSource {
    /** Blocking: on Android 12+ each counter is a binder call. Call it on the I/O dispatcher. */
    fun read(): RawTrafficCounters
}

/**
 * [TrafficStatsDataSource] over `android.net.TrafficStats` (FR-TRAFFIC-001). Counts since boot, all interfaces and
 * mobile interfaces; no permission is needed. Other apps' counters are not readable (`getUidRxBytes` returns
 * `UNSUPPORTED` for other UIDs since Android 7) and are not used. Nothing is stored or logged.
 */
internal class AndroidTrafficStatsDataSource @Inject constructor(private val clock: Clock) : TrafficStatsDataSource {
    override fun read(): RawTrafficCounters = RawTrafficCounters(
        totalRxBytes = TrafficStats.getTotalRxBytes(),
        totalTxBytes = TrafficStats.getTotalTxBytes(),
        mobileRxBytes = TrafficStats.getMobileRxBytes(),
        mobileTxBytes = TrafficStats.getMobileTxBytes(),
        elapsedRealtimeMillis = clock.elapsedRealtimeMillis(),
    )
}
