package com.teckflame.netmeter.feature.dashboard

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.DefaultNetwork
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus

/**
 * The Network card's one-line summary (FR-DASH-005, UI-SCR-001 V0.2): the connection and at most one fact,
 * derived only from real data. Shown as "Wi-Fi · Internet access verified"; read by TalkBack as sentences.
 * No score, status colour, or "safe"/"protected" wording.
 */
data class NetworkCardSummary(@param:StringRes val parts: List<Int>)

internal fun NetworkStatus.toCardSummary(): NetworkCardSummary = NetworkCardSummary(
    when (this) {
        is NetworkStatus.Disconnected -> listOf(
            if (airplaneModeOn) {
                R.string.feature_dashboard_network_airplane_mode
            } else {
                R.string.feature_dashboard_network_no_connection
            },
        )

        is NetworkStatus.Connected -> connectedParts(type, network)
    },
)

private fun connectedParts(type: ConnectionType, network: DefaultNetwork): List<Int> = when (type) {
    ConnectionType.VPN -> listOf(R.string.feature_dashboard_network_vpn_active)
    ConnectionType.CELLULAR -> listOf(R.string.feature_dashboard_network_mobile, meteredPart(network))
    ConnectionType.WIFI -> listOf(R.string.feature_dashboard_network_wifi, internetPart(network))
    ConnectionType.ETHERNET -> listOf(R.string.feature_dashboard_network_ethernet, internetPart(network))
    ConnectionType.OTHER -> listOf(R.string.feature_dashboard_network_other, internetPart(network))
}

private fun internetPart(network: DefaultNetwork): Int = if (network.isValidated) {
    R.string.feature_dashboard_network_internet_verified
} else {
    R.string.feature_dashboard_network_internet_not_verified
}

private fun meteredPart(network: DefaultNetwork): Int = when {
    network.isTemporarilyUnmetered == Fact.Known(true) -> R.string.feature_dashboard_network_not_metered_temporarily
    network.isMetered -> R.string.feature_dashboard_network_metered
    else -> R.string.feature_dashboard_network_not_metered
}
