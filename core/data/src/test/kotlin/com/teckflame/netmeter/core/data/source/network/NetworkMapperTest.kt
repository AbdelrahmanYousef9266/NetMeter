package com.teckflame.netmeter.core.data.source.network

import android.net.NetworkCapabilities
import com.teckflame.netmeter.core.domain.model.network.AddressFamily
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.HttpProxy
import com.teckflame.netmeter.core.domain.model.network.NetworkAddress
import com.teckflame.netmeter.core.domain.model.network.PrivateDns
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-NET-001..003: mapping of the default network's capabilities and link properties. */
class NetworkMapperTest {
    private val notProvided = Fact.Unavailable(UnavailableReason.NotProvided)

    private fun link(
        interfaceName: String? = "wlan0",
        addresses: List<RawAddress> = emptyList(),
        dnsServers: List<String> = emptyList(),
        privateDnsActive: Boolean = false,
        privateDnsServerName: String? = null,
        mtu: Int = 1500,
        proxyHost: String? = null,
        proxyPort: Int = 0,
    ) = RawLinkProperties(
        interfaceName = interfaceName,
        addresses = addresses,
        dnsServers = dnsServers,
        privateDnsActive = privateDnsActive,
        privateDnsServerName = privateDnsServerName,
        mtu = mtu,
        proxyHost = proxyHost,
        proxyPort = proxyPort,
    )

    private fun network(
        transports: Set<Int> = setOf(NetworkCapabilities.TRANSPORT_WIFI),
        notMetered: Boolean = true,
        temporarilyNotMetered: Boolean? = false,
        validated: Boolean = true,
        notRoaming: Boolean = true,
    ) = RawDefaultNetwork(
        transports = transports,
        notMetered = notMetered,
        temporarilyNotMetered = temporarilyNotMetered,
        validated = validated,
        notRoaming = notRoaming,
        link = link(),
    )

    @Test
    fun mobileNetworkCapabilities() {
        val mobile = NetworkMapper.toDomain(
            network(
                transports = setOf(NetworkCapabilities.TRANSPORT_CELLULAR),
                notMetered = false,
                validated = false,
                notRoaming = false,
            ),
        )

        assertEquals(setOf(Transport.CELLULAR), mobile.transports)
        assertTrue(mobile.isMetered)
        assertFalse(mobile.isValidated)
        assertTrue(mobile.isRoaming)
    }

    @Test
    fun vpnOverWifiKeepsBothTransports() {
        val transports = setOf(NetworkCapabilities.TRANSPORT_VPN, NetworkCapabilities.TRANSPORT_WIFI)

        val vpn = NetworkMapper.toDomain(network(transports = transports))

        assertEquals(setOf(Transport.VPN, Transport.WIFI), vpn.transports)
        assertFalse(vpn.isMetered)
        assertTrue(vpn.isValidated)
        assertFalse(vpn.isRoaming)
    }

    @Test
    fun ethernetUnknownAndMissingTransports() {
        val ethernet = NetworkMapper.toDomain(network(transports = setOf(NetworkCapabilities.TRANSPORT_ETHERNET)))
        val bluetooth = NetworkMapper.toDomain(network(transports = setOf(NetworkCapabilities.TRANSPORT_BLUETOOTH)))
        val none = NetworkMapper.toDomain(network(transports = emptySet()))

        assertEquals(setOf(Transport.ETHERNET), ethernet.transports)
        assertEquals(setOf(Transport.OTHER), bluetooth.transports)
        assertEquals(setOf(Transport.OTHER), none.transports)
    }

    @Test
    fun temporarilyUnmeteredNeedsAndroid11() {
        val known = NetworkMapper.toDomain(network(temporarilyNotMetered = true))
        val old = NetworkMapper.toDomain(network(temporarilyNotMetered = null))

        assertEquals(Fact.Known(true), known.isTemporarilyUnmetered)
        assertEquals(Fact.Unavailable(UnavailableReason.RequiresAndroidApi(30)), old.isTemporarilyUnmetered)
    }

    @Test
    fun privateDnsModes() {
        val strict = link(privateDnsActive = true, privateDnsServerName = "dns.example")
        // A hostname without active Private DNS is not reported as in use.
        val inactiveWithName = link(privateDnsActive = false, privateDnsServerName = "dns.example")

        assertEquals(PrivateDns.Strict("dns.example"), NetworkMapper.toDomain(strict).privateDns)
        assertEquals(PrivateDns.Automatic, NetworkMapper.toDomain(link(privateDnsActive = true)).privateDns)
        assertEquals(PrivateDns.NotInUse, NetworkMapper.toDomain(link(privateDnsActive = false)).privateDns)
        assertEquals(PrivateDns.NotInUse, NetworkMapper.toDomain(inactiveWithName).privateDns)
    }

    @Test
    fun addressesIpv4FirstWithoutScope() {
        val raw = link(
            addresses = listOf(
                RawAddress("fe80::1%wlan0", prefixLength = 64, isIpv6 = true),
                RawAddress("192.0.2.20", prefixLength = 24, isIpv6 = false),
            ),
            dnsServers = listOf("fe80::53%wlan0", "192.0.2.1"),
        )

        val details = NetworkMapper.toDomain(raw)

        assertEquals(
            listOf(
                NetworkAddress("192.0.2.20", 24, AddressFamily.IPV4),
                NetworkAddress("fe80::1", 64, AddressFamily.IPV6),
            ),
            details.addresses,
        )
        assertEquals(listOf("fe80::53", "192.0.2.1"), details.dnsServers)
    }

    @Test
    fun linkValues() {
        val details = NetworkMapper.toDomain(link(proxyHost = "proxy.example", proxyPort = 8080))

        assertEquals(Fact.Known("wlan0"), details.interfaceName)
        assertEquals(Fact.Known(1500), details.mtu)
        assertEquals(HttpProxy("proxy.example", 8080), details.httpProxy)
    }

    @Test
    fun unknownLinkValuesAreNotProvided() {
        val details = NetworkMapper.toDomain(link(interfaceName = null, mtu = 0, proxyHost = ""))

        assertEquals(notProvided, details.interfaceName)
        assertEquals(notProvided, details.mtu)
        assertNull(details.httpProxy)
    }

    /** The literals in NetworkMapper must equal the SDK constants (inlined at compile time from android.jar). */
    @Test
    fun transportLiteralsMatchPlatformConstants() {
        assertEquals(
            mapOf(
                NetworkCapabilities.TRANSPORT_CELLULAR to Transport.CELLULAR,
                NetworkCapabilities.TRANSPORT_WIFI to Transport.WIFI,
                NetworkCapabilities.TRANSPORT_ETHERNET to Transport.ETHERNET,
                NetworkCapabilities.TRANSPORT_VPN to Transport.VPN,
            ),
            NetworkMapper.TRANSPORTS,
        )
    }
}
