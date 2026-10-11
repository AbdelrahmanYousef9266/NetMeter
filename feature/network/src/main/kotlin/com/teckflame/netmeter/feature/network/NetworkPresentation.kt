package com.teckflame.netmeter.feature.network

import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.DefaultNetwork
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.LinkDetails
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import kotlin.math.abs

/*
 * Builds the Network screen's sections from a NetworkStatus (UI-SCR-010, FR-NET-001..007). Pure mapping, no
 * Android dependency, so every rule is JVM-tested (NetworkPresentationTest). The composables only render it.
 */

internal fun NetworkStatus.toUiState(): NetworkUiState = when (this) {
    is NetworkStatus.Disconnected -> NetworkUiState.Disconnected(airplaneModeOn)

    is NetworkStatus.Connected -> NetworkUiState.Connected(
        listOfNotNull(
            connectionSection(type, network),
            wifi?.let { wifiSection(it, type) },
            addressesSection(network.link, isVpn = type == ConnectionType.VPN),
            dnsSection(network.link),
            linkSection(network.link),
        ),
    )
}

private fun connectionSection(type: ConnectionType, network: DefaultNetwork): NetworkSection {
    val rows = mutableListOf(
        NetworkRow(R.string.feature_network_label_connection, type.toText()),
        NetworkRow(
            R.string.feature_network_label_internet_access,
            text(
                if (network.isValidated) {
                    R.string.feature_network_internet_verified
                } else {
                    R.string.feature_network_internet_not_verified
                },
            ),
        ),
        NetworkRow(R.string.feature_network_label_metered, meteredText(network)),
        NetworkRow(
            R.string.feature_network_label_vpn,
            text(
                if (Transport.VPN in network.transports) {
                    R.string.feature_network_vpn_active
                } else {
                    R.string.feature_network_vpn_not_active
                },
            ),
        ),
    )
    if (Transport.CELLULAR in network.transports) {
        rows += NetworkRow(R.string.feature_network_label_roaming, yesNo(network.isRoaming))
    }
    return NetworkSection(R.string.feature_network_section_connection, rows)
}

/** "No (temporarily)" when Android reports the network as temporarily unmetered (Android 11+). */
private fun meteredText(network: DefaultNetwork): UiText = if (network.isTemporarilyUnmetered == Fact.Known(true)) {
    text(R.string.feature_network_no_temporarily)
} else {
    yesNo(network.isMetered)
}

private fun wifiSection(wifi: Fact<WifiConnection>, type: ConnectionType): NetworkSection = when (wifi) {
    is Fact.Known -> NetworkSection(
        title = R.string.feature_network_section_wifi,
        rows = wifiRows(wifi.value),
        showNetworkNameExplanation = true,
        showNetworkSecurityLink = true,
    )

    // FR-NET-007: under a VPN some devices give no details for the Wi-Fi network underneath.
    is Fact.Unavailable -> NetworkSection(
        title = R.string.feature_network_section_wifi,
        rows = listOf(
            NetworkRow(
                R.string.feature_network_label_wifi_details,
                if (type == ConnectionType.VPN) {
                    text(R.string.feature_network_wifi_details_vpn)
                } else {
                    wifi.reason.toText()
                },
            ),
        ),
        showNetworkSecurityLink = true,
    )
}

private fun wifiRows(wifi: WifiConnection): List<NetworkRow> = listOf(
    NetworkRow(R.string.feature_network_label_signal, signalText(wifi)),
    NetworkRow(R.string.feature_network_label_frequency, frequencyText(wifi)),
    NetworkRow(R.string.feature_network_label_link_speed, linkSpeedText(wifi)),
    NetworkRow(R.string.feature_network_label_wifi_standard, wifi.standard.toText { it.toText() }),
    NetworkRow(R.string.feature_network_label_security, wifi.security.toText { it.toText() }),
    // OD-019 option A: never shown in V0.2; the section explains why and links to Android's Wi-Fi settings.
    NetworkRow(R.string.feature_network_label_network_name, text(R.string.feature_network_not_shown)),
)

/** "Good (−58 dBm)"; falls back to whichever part Android provided. RSSI is negative, shown with a minus sign. */
private fun signalText(wifi: WifiConnection): UiText {
    val rssi = (wifi.rssiDbm as? Fact.Known)?.value
    val quality = (wifi.signalQuality as? Fact.Known)?.value
    return when {
        rssi != null && quality != null -> text(
            R.string.feature_network_signal_quality_dbm,
            quality.toText(),
            abs(rssi),
        )

        rssi != null -> text(R.string.feature_network_signal_dbm, abs(rssi))

        quality != null -> quality.toText()

        // Neither is known, so rssiDbm is Unavailable and carries the reason.
        else -> (wifi.rssiDbm as Fact.Unavailable).reason.toText()
    }
}

/** "5 GHz (5180 MHz)", or only the frequency when the band is not one NetMeter names. */
private fun frequencyText(wifi: WifiConnection): UiText {
    val band = (wifi.band as? Fact.Known)?.value
    return wifi.frequencyMhz.toText { mhz ->
        if (band != null) {
            text(R.string.feature_network_frequency_band_mhz, band.toText(), mhz)
        } else {
            text(R.string.feature_network_frequency_mhz, mhz)
        }
    }
}

/** "Send 866 Mbps, receive 780 Mbps" when both are known, otherwise the single link speed. */
private fun linkSpeedText(wifi: WifiConnection): UiText {
    val send = (wifi.transmitLinkSpeedMbps as? Fact.Known)?.value
    val receive = (wifi.receiveLinkSpeedMbps as? Fact.Known)?.value
    return if (send != null && receive != null) {
        text(R.string.feature_network_link_speed_send_receive, send, receive)
    } else {
        wifi.linkSpeedMbps.toText { text(R.string.feature_network_link_speed_mbps, it) }
    }
}

private fun addressesSection(link: LinkDetails, isVpn: Boolean): NetworkSection {
    val rows = link.addresses
        .map {
            NetworkRow(
                R.string.feature_network_label_ip_address,
                text(R.string.feature_network_address_prefix, it.address, it.prefixLength),
            )
        }
        .ifEmpty { listOf(NetworkRow(R.string.feature_network_label_ip_address, text(R.string.feature_network_none))) }
    return NetworkSection(
        title = R.string.feature_network_section_addresses,
        rows = rows,
        note = if (isVpn) text(R.string.feature_network_vpn_note) else null,
    )
}

private fun dnsSection(link: LinkDetails) = NetworkSection(
    title = R.string.feature_network_section_dns,
    rows = listOf(
        NetworkRow(
            R.string.feature_network_label_dns_servers,
            link.dnsServers.map { UiText.Plain(it) }.ifEmpty { listOf(text(R.string.feature_network_none)) },
        ),
        NetworkRow(R.string.feature_network_label_private_dns, link.privateDns.toText()),
    ),
)

private fun linkSection(link: LinkDetails) = NetworkSection(
    title = R.string.feature_network_section_link,
    rows = listOf(
        NetworkRow(R.string.feature_network_label_interface, link.interfaceName.toText { UiText.Plain(it) }),
        NetworkRow(R.string.feature_network_label_mtu, link.mtu.toText { UiText.Plain(it.toString()) }),
        NetworkRow(
            R.string.feature_network_label_proxy,
            link.httpProxy?.let { text(R.string.feature_network_proxy_host_port, it.host, it.port) }
                ?: text(R.string.feature_network_none),
        ),
    ),
)
