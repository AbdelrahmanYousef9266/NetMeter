package com.teckflame.netmeter.feature.dashboard

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport

/**
 * The Network Security card's summary (UI-SCR-001 V0.6, FR-DASH-005), from the **last check the Network Security
 * screen showed in this process** only: the dashboard never reads the network for it (no callback, NFR-BATTERY-001).
 * Before the screen was first opened, the card says what Network Security checks.
 */
sealed interface NetworkSecurityCardSummary {
    /** Network Security not opened in this process yet: "Check the Wi-Fi network you're connected to". */
    data object NotChecked : NetworkSecurityCardSummary

    /** The last check: whether a Wi-Fi network was connected and how many findings it had. */
    data class LastCheck(val onWifi: Boolean, val findings: Int) : NetworkSecurityCardSummary

    /** One summary text with its count (null for a text without one). */
    data class Part(@param:StringRes val text: Int, val count: Int? = null)

    companion object {
        fun of(check: NetworkSecurityCheck?): NetworkSecurityCardSummary = if (check == null) {
            NotChecked
        } else {
            LastCheck(check.snapshot.transport == NetworkSecurityTransport.WIFI, check.findings.size)
        }
    }
}

/**
 * The card's lines: "Last check: Wi-Fi" with "No findings from NetMeter's checks" or "For your information ({n})"
 * (every network finding is For your information, plan §4); "Last check: not on Wi-Fi"; or, before the first
 * check, "Check the Wi-Fi network you're connected to". Counts only, no colour, no warning words.
 */
internal fun NetworkSecurityCardSummary.parts(): List<NetworkSecurityCardSummary.Part> = when (this) {
    NetworkSecurityCardSummary.NotChecked ->
        listOf(NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_not_checked))

    is NetworkSecurityCardSummary.LastCheck -> when {
        !onWifi -> listOf(NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_last_not_wifi))

        findings == 0 -> listOf(
            NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_last_wifi),
            NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_no_findings),
        )

        else -> listOf(
            NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_last_wifi),
            NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_info, findings),
        )
    }
}
