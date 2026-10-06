package com.teckflame.netmeter.feature.traffic

import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.LiveTraffic
import com.teckflame.netmeter.core.domain.model.traffic.TrafficRates
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess

/**
 * UI state of the Traffic screen (UI-SCR-020).
 *
 * @property vpnActive shows the VPN note (Android may count VPN traffic twice).
 * @property usageAccess `null` until checked; then the per-app section shows "App usage" or "Set up".
 */
internal data class TrafficUiState(
    val live: LiveSection = LiveSection.Measuring(ByteCounts.ZERO),
    val vpnActive: Boolean = false,
    val usageAccess: UsageAccess? = null,
)

/** The "Now" and "Since you opened this screen" sections. */
internal sealed interface LiveSection {
    /** Rates show "Measuring…" until the second reading; [session] is already known. */
    data class Measuring(val session: ByteCounts) : LiveSection

    data class Live(val rates: TrafficRates, val session: ByteCounts) : LiveSection

    /** "This device doesn't provide traffic counters." */
    data object NotProvided : LiveSection

    /** "Couldn't read traffic counters." with "Try again". */
    data object Error : LiveSection
}

internal fun LiveTraffic.toSection(): LiveSection = when (this) {
    is LiveTraffic.Measuring -> LiveSection.Measuring(session)
    is LiveTraffic.Live -> LiveSection.Live(rates, session)
    LiveTraffic.NotProvided -> LiveSection.NotProvided
}
