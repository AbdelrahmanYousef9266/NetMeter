package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.traffic.LiveTraffic

/**
 * The Traffic card's summary (FR-DASH-006, OD-026, UI-SCR-001 V0.3): the live device-wide rate from real data,
 * shown as "↓ 1.2 MB/s · ↑ 80 kB/s". No score, colour, or judgement of the amount.
 */
sealed interface TrafficCardSummary {
    /** Before the second reading: "Measuring…". */
    data object Measuring : TrafficCardSummary

    data class Live(val downloadBytesPerSecond: Double, val uploadBytesPerSecond: Double) : TrafficCardSummary

    /** "Not provided by this device". */
    data object NotProvided : TrafficCardSummary
}

internal fun LiveTraffic.toCardSummary(): TrafficCardSummary = when (this) {
    is LiveTraffic.Measuring -> TrafficCardSummary.Measuring
    is LiveTraffic.Live -> TrafficCardSummary.Live(rates.total.downloadBytesPerSecond, rates.total.uploadBytesPerSecond)
    LiveTraffic.NotProvided -> TrafficCardSummary.NotProvided
}
