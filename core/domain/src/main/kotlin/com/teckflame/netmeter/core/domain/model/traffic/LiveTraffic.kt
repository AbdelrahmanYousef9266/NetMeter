package com.teckflame.netmeter.core.domain.model.traffic

import com.teckflame.netmeter.core.domain.model.network.Fact

/** Bytes received (download) and sent (upload). */
data class ByteCounts(val downloadBytes: Long, val uploadBytes: Long) {
    val totalBytes: Long get() = downloadBytes + uploadBytes

    operator fun plus(other: ByteCounts) =
        ByteCounts(downloadBytes + other.downloadBytes, uploadBytes + other.uploadBytes)

    operator fun minus(other: ByteCounts) =
        ByteCounts(downloadBytes - other.downloadBytes, uploadBytes - other.uploadBytes)

    companion object {
        val ZERO = ByteCounts(0, 0)
    }
}

/** A transfer rate in bytes per second. Kept as `Double` so rate × interval gives back the bytes exactly. */
data class ByteRate(val downloadBytesPerSecond: Double, val uploadBytesPerSecond: Double)

/**
 * One reading of the device-wide byte counters since boot (`TrafficStats`, FR-TRAFFIC-001).
 *
 * @property total all interfaces, or unavailable if the device provides no counters.
 * @property mobile mobile-data interfaces only.
 * @property elapsedRealtimeMillis when the reading was taken (`Clock.elapsedRealtimeMillis`).
 */
data class TrafficCounters(val total: Fact<ByteCounts>, val mobile: Fact<ByteCounts>, val elapsedRealtimeMillis: Long)

/** Live rates, device-wide. Other networks (Wi-Fi, Ethernet, VPN, and others) = total − mobile. */
data class TrafficRates(val total: ByteRate, val mobile: Fact<ByteRate>, val otherNetworks: Fact<ByteRate>)

/** What the Traffic screen and the dashboard card show (FR-TRAFFIC-001, -002, FR-DASH-006). */
sealed interface LiveTraffic {
    /** Only one usable reading so far: no rate yet. [session] is already known. */
    data class Measuring(val session: ByteCounts) : LiveTraffic

    data class Live(val rates: TrafficRates, val session: ByteCounts) : LiveTraffic

    /** The device provides no traffic counters (`TrafficStats.UNSUPPORTED`). */
    data object NotProvided : LiveTraffic
}

/** Sampling settings for live traffic (OD-024). */
object TrafficSampling {
    /** Time between counter readings while a screen shows live traffic. */
    const val INTERVAL_MILLIS: Long = 2_000
}
