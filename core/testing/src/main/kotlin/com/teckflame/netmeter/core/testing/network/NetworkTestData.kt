package com.teckflame.netmeter.core.testing.network

import com.teckflame.netmeter.core.domain.model.network.AddressFamily
import com.teckflame.netmeter.core.domain.model.network.DefaultNetwork
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.LinkDetails
import com.teckflame.netmeter.core.domain.model.network.NetworkAddress
import com.teckflame.netmeter.core.domain.model.network.PrivateDns
import com.teckflame.netmeter.core.domain.model.network.SignalQuality
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.WifiBand
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.network.WifiStandard

/** Realistic network values for tests in several modules. Addresses use documentation ranges (RFC 5737, 3849). */
object NetworkTestData {
    const val IPV4_ADDRESS = "192.0.2.20"
    const val IPV4_PREFIX = 24
    const val IPV6_ADDRESS = "2001:db8::20"
    const val IPV6_PREFIX = 64
    const val DNS_SERVER = "192.0.2.1"
    const val MTU = 1500
    const val RSSI_DBM = -58
    const val FREQUENCY_MHZ = 5180
    const val LINK_SPEED_MBPS = 866
    const val RECEIVE_LINK_SPEED_MBPS = 780

    fun link(interfaceName: String = "wlan0") = LinkDetails(
        interfaceName = Fact.Known(interfaceName),
        addresses = listOf(
            NetworkAddress(IPV4_ADDRESS, IPV4_PREFIX, AddressFamily.IPV4),
            NetworkAddress(IPV6_ADDRESS, IPV6_PREFIX, AddressFamily.IPV6),
        ),
        dnsServers = listOf(DNS_SERVER),
        privateDns = PrivateDns.Automatic,
        mtu = Fact.Known(MTU),
        httpProxy = null,
    )

    fun network(
        vararg transports: Transport,
        isMetered: Boolean = false,
        isValidated: Boolean = true,
        isRoaming: Boolean = false,
    ) = DefaultNetwork(
        transports = transports.toSet(),
        isMetered = isMetered,
        isTemporarilyUnmetered = Fact.Known(false),
        isValidated = isValidated,
        isRoaming = isRoaming,
        link = link(),
    )

    fun wifi(rssiDbm: Int = RSSI_DBM) = WifiConnection(
        rssiDbm = Fact.Known(rssiDbm),
        signalQuality = Fact.Known(SignalQuality.GOOD),
        frequencyMhz = Fact.Known(FREQUENCY_MHZ),
        band = Fact.Known(WifiBand.GHZ_5),
        linkSpeedMbps = Fact.Known(LINK_SPEED_MBPS),
        transmitLinkSpeedMbps = Fact.Known(LINK_SPEED_MBPS),
        receiveLinkSpeedMbps = Fact.Known(RECEIVE_LINK_SPEED_MBPS),
        standard = Fact.Known(WifiStandard.WIFI_6),
        security = Fact.Known(WifiSecurity.WPA3_PERSONAL),
    )
}
