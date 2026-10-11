package com.teckflame.netmeter.feature.network

import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.HttpProxy
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.PrivateDns
import com.teckflame.netmeter.core.domain.model.network.SignalQuality
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** TC-V02-004: the Network screen's sections and rows built from a network status (UI-SCR-010). */
class NetworkPresentationTest {
    private val notProvided = Fact.Unavailable(UnavailableReason.NotProvided)

    private fun connected(
        type: ConnectionType,
        vararg transports: Transport,
        wifi: Fact<com.teckflame.netmeter.core.domain.model.network.WifiConnection>? = null,
        isMetered: Boolean = false,
        isRoaming: Boolean = false,
    ) = NetworkStatus.Connected(
        type = type,
        network = NetworkTestData.network(*transports, isMetered = isMetered, isRoaming = isRoaming),
        wifi = wifi,
    ).toUiState() as NetworkUiState.Connected

    private fun NetworkUiState.Connected.section(title: Int) = sections.single { it.title == title }

    private fun NetworkSection.value(label: Int): UiText = rows.single { it.label == label }.values.single()

    @Test
    fun disconnectedKeepsAirplaneMode() {
        assertEquals(NetworkUiState.Disconnected(true), NetworkStatus.Disconnected(true).toUiState())
        assertEquals(NetworkUiState.Disconnected(false), NetworkStatus.Disconnected(false).toUiState())
    }

    @Test
    fun wifiShowsFiveSectionsInOrderWithNetworkNameExplanation() {
        val state = connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(NetworkTestData.wifi()))

        assertEquals(
            listOf(
                R.string.feature_network_section_connection,
                R.string.feature_network_section_wifi,
                R.string.feature_network_section_addresses,
                R.string.feature_network_section_dns,
                R.string.feature_network_section_link,
            ),
            state.sections.map { it.title },
        )
        val wifi = state.section(R.string.feature_network_section_wifi)
        assertTrue(wifi.showNetworkNameExplanation)
        assertTrue("V0.6: link to Network Security", wifi.showNetworkSecurityLink)
        assertEquals(text(R.string.feature_network_not_shown), wifi.value(R.string.feature_network_label_network_name))
    }

    @Test
    fun connectionRows() {
        val connection = connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(NetworkTestData.wifi()))
            .section(R.string.feature_network_section_connection)

        assertEquals(
            text(R.string.feature_network_type_wifi),
            connection.value(R.string.feature_network_label_connection),
        )
        assertEquals(
            text(R.string.feature_network_internet_verified),
            connection.value(R.string.feature_network_label_internet_access),
        )
        assertEquals(text(R.string.feature_network_no), connection.value(R.string.feature_network_label_metered))
        assertEquals(
            text(R.string.feature_network_vpn_not_active),
            connection.value(R.string.feature_network_label_vpn),
        )
        // Roaming only on mobile data.
        assertTrue(connection.rows.none { it.label == R.string.feature_network_label_roaming })
    }

    @Test
    fun mobileDataShowsMeteredAndRoamingWithoutWifiSection() {
        val state = connected(ConnectionType.CELLULAR, Transport.CELLULAR, isMetered = true, isRoaming = true)
        val connection = state.section(R.string.feature_network_section_connection)

        assertEquals(
            text(R.string.feature_network_type_mobile),
            connection.value(R.string.feature_network_label_connection),
        )
        assertEquals(text(R.string.feature_network_yes), connection.value(R.string.feature_network_label_metered))
        assertEquals(text(R.string.feature_network_yes), connection.value(R.string.feature_network_label_roaming))
        assertTrue(state.sections.none { it.title == R.string.feature_network_section_wifi })
    }

    @Test
    fun temporarilyUnmeteredReadsNoTemporarily() {
        val status = NetworkStatus.Connected(
            type = ConnectionType.CELLULAR,
            network = NetworkTestData.network(Transport.CELLULAR, isMetered = true)
                .copy(isTemporarilyUnmetered = Fact.Known(true)),
            wifi = null,
        )
        val state = status.toUiState() as NetworkUiState.Connected

        assertEquals(
            text(R.string.feature_network_no_temporarily),
            state.section(R.string.feature_network_section_connection).value(R.string.feature_network_label_metered),
        )
    }

    @Test
    fun vpnShowsNoteOnAddressesAndUnderlyingWifi() {
        val state = connected(
            ConnectionType.VPN,
            Transport.VPN,
            Transport.WIFI,
            wifi = Fact.Known(NetworkTestData.wifi()),
        )

        assertEquals(
            text(R.string.feature_network_vpn_active),
            state.section(R.string.feature_network_section_connection).value(R.string.feature_network_label_vpn),
        )
        assertEquals(
            text(R.string.feature_network_vpn_note),
            state.section(R.string.feature_network_section_addresses).note,
        )
        assertTrue(state.section(R.string.feature_network_section_wifi).showNetworkNameExplanation)
    }

    @Test
    fun wifiDetailsMissingUnderVpnSaySo() {
        val state = connected(ConnectionType.VPN, Transport.VPN, Transport.WIFI, wifi = notProvided)
        val wifi = state.section(R.string.feature_network_section_wifi)

        assertEquals(
            text(R.string.feature_network_wifi_details_vpn),
            wifi.value(R.string.feature_network_label_wifi_details),
        )
        assertFalse(wifi.showNetworkNameExplanation)
        assertTrue("V0.6: link to Network Security", wifi.showNetworkSecurityLink)
    }

    @Test
    fun wifiDetailsMissingWithoutVpnAreNotProvided() {
        val wifi = connected(
            ConnectionType.WIFI,
            Transport.WIFI,
            wifi = notProvided,
        ).section(R.string.feature_network_section_wifi)

        assertEquals(
            text(R.string.feature_network_not_provided),
            wifi.value(R.string.feature_network_label_wifi_details),
        )
    }

    @Test
    fun wifiValues() {
        val wifi = connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(NetworkTestData.wifi()))
            .section(R.string.feature_network_section_wifi)

        assertEquals(
            text(R.string.feature_network_signal_quality_dbm, text(R.string.feature_network_signal_good), 58),
            wifi.value(R.string.feature_network_label_signal),
        )
        assertEquals(
            text(R.string.feature_network_frequency_band_mhz, text(R.string.feature_network_band_5), 5180),
            wifi.value(R.string.feature_network_label_frequency),
        )
        assertEquals(
            text(R.string.feature_network_link_speed_send_receive, 866, 780),
            wifi.value(R.string.feature_network_label_link_speed),
        )
        assertEquals(
            text(R.string.feature_network_standard_wifi_6),
            wifi.value(R.string.feature_network_label_wifi_standard),
        )
        assertEquals(
            text(R.string.feature_network_security_wpa3_personal),
            wifi.value(R.string.feature_network_label_security),
        )
    }

    @Test
    fun wifiPartialAndUnavailableValues() {
        val partial = NetworkTestData.wifi().copy(
            signalQuality = notProvided,
            band = notProvided,
            transmitLinkSpeedMbps = notProvided,
            standard = Fact.Unavailable(UnavailableReason.RequiresAndroidApi(30)),
            security = Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31)),
        )
        val wifi = connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(partial))
            .section(R.string.feature_network_section_wifi)

        assertEquals(text(R.string.feature_network_signal_dbm, 58), wifi.value(R.string.feature_network_label_signal))
        assertEquals(
            text(R.string.feature_network_frequency_mhz, 5180),
            wifi.value(R.string.feature_network_label_frequency),
        )
        assertEquals(
            text(R.string.feature_network_link_speed_mbps, 866),
            wifi.value(R.string.feature_network_label_link_speed),
        )
        assertEquals(
            text(R.string.feature_network_requires_android_one, "10"),
            wifi.value(R.string.feature_network_label_wifi_standard),
        )
        assertEquals(
            text(R.string.feature_network_requires_android_two, "10", "11"),
            wifi.value(R.string.feature_network_label_security),
        )
    }

    @Test
    fun signalWithOnlyQualityOrNothing() {
        fun signal(wifi: com.teckflame.netmeter.core.domain.model.network.WifiConnection) =
            connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(wifi))
                .section(R.string.feature_network_section_wifi)
                .value(R.string.feature_network_label_signal)

        val qualityOnly = NetworkTestData.wifi().copy(
            rssiDbm = notProvided,
            signalQuality = Fact.Known(SignalQuality.WEAK),
        )
        val nothing = NetworkTestData.wifi().copy(rssiDbm = notProvided, signalQuality = notProvided)

        assertEquals(text(R.string.feature_network_signal_weak), signal(qualityOnly))
        assertEquals(text(R.string.feature_network_not_provided), signal(nothing))
    }

    @Test
    fun everySecurityTypeHasText() {
        WifiSecurity.entries.forEach { security ->
            assertTrue(security.name, (security.toText() as UiText.Resource).args.isEmpty())
        }
        assertEquals(
            WifiSecurity.entries.size,
            WifiSecurity.entries.map { (it.toText() as UiText.Resource).id }.toSet().size,
        )
    }

    @Test
    fun addressesDnsAndLink() {
        val state = connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(NetworkTestData.wifi()))
        val addresses = state.section(R.string.feature_network_section_addresses)
        val dns = state.section(R.string.feature_network_section_dns)
        val link = state.section(R.string.feature_network_section_link)

        assertNull(addresses.note)
        assertEquals(
            listOf(
                text(
                    R.string.feature_network_address_prefix,
                    NetworkTestData.IPV4_ADDRESS,
                    NetworkTestData.IPV4_PREFIX,
                ),
                text(
                    R.string.feature_network_address_prefix,
                    NetworkTestData.IPV6_ADDRESS,
                    NetworkTestData.IPV6_PREFIX,
                ),
            ),
            addresses.rows.map { it.values.single() },
        )
        assertTrue(addresses.rows.all { it.label == R.string.feature_network_label_ip_address })
        assertEquals(listOf(UiText.Plain(NetworkTestData.DNS_SERVER)), dns.rows.first().values)
        assertEquals(
            text(R.string.feature_network_private_dns_automatic),
            dns.value(R.string.feature_network_label_private_dns),
        )
        assertEquals(UiText.Plain("wlan0"), link.value(R.string.feature_network_label_interface))
        assertEquals(UiText.Plain("1500"), link.value(R.string.feature_network_label_mtu))
        assertEquals(text(R.string.feature_network_none), link.value(R.string.feature_network_label_proxy))
    }

    @Test
    fun emptyAndUnknownLinkValues() {
        val link = NetworkTestData.link().copy(
            addresses = emptyList(),
            dnsServers = emptyList(),
            privateDns = PrivateDns.Strict("dns.example"),
            mtu = notProvided,
            httpProxy = HttpProxy("proxy.example", 8080),
        )
        val status = NetworkStatus.Connected(
            type = ConnectionType.ETHERNET,
            network = NetworkTestData.network(Transport.ETHERNET).copy(link = link),
            wifi = null,
        )
        val state = status.toUiState() as NetworkUiState.Connected

        assertEquals(
            text(R.string.feature_network_none),
            state.section(R.string.feature_network_section_addresses).value(R.string.feature_network_label_ip_address),
        )
        val dns = state.section(R.string.feature_network_section_dns)
        assertEquals(listOf(text(R.string.feature_network_none)), dns.rows.first().values)
        assertEquals(
            text(R.string.feature_network_private_dns_strict, "dns.example"),
            dns.value(R.string.feature_network_label_private_dns),
        )
        val linkSection = state.section(R.string.feature_network_section_link)
        assertEquals(text(R.string.feature_network_not_provided), linkSection.value(R.string.feature_network_label_mtu))
        assertEquals(
            text(R.string.feature_network_proxy_host_port, "proxy.example", 8080),
            linkSection.value(R.string.feature_network_label_proxy),
        )
    }
}
