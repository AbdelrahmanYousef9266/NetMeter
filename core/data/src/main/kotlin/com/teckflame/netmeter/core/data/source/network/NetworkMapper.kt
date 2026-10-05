package com.teckflame.netmeter.core.data.source.network

import com.teckflame.netmeter.core.domain.model.network.AddressFamily
import com.teckflame.netmeter.core.domain.model.network.DefaultNetwork
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.HttpProxy
import com.teckflame.netmeter.core.domain.model.network.LinkDetails
import com.teckflame.netmeter.core.domain.model.network.NetworkAddress
import com.teckflame.netmeter.core.domain.model.network.PrivateDns
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason

/**
 * Converts the default network's capabilities and link properties into domain facts (FR-NET-001..003).
 * Pure Kotlin, so every rule is JVM-tested. Wi-Fi details: [WifiInfoMapper].
 */
internal object NetworkMapper {
    fun toDomain(raw: RawDefaultNetwork): DefaultNetwork = DefaultNetwork(
        transports = transports(raw.transports),
        isMetered = !raw.notMetered,
        isTemporarilyUnmetered = raw.temporarilyNotMetered?.let { Fact.Known(it) }
            ?: Fact.Unavailable(UnavailableReason.RequiresAndroidApi(API_30)),
        isValidated = raw.validated,
        isRoaming = !raw.notRoaming,
        link = toDomain(raw.link),
    )

    fun toDomain(raw: RawLinkProperties): LinkDetails = LinkDetails(
        interfaceName = raw.interfaceName?.takeIf { it.isNotBlank() }?.let { Fact.Known(it) } ?: NOT_PROVIDED,
        addresses = raw.addresses
            .map { NetworkAddress(withoutScope(it.hostAddress), it.prefixLength, family(it.isIpv6)) }
            .sortedBy { it.family },
        dnsServers = raw.dnsServers.map(::withoutScope),
        privateDns = privateDns(raw.privateDnsActive, raw.privateDnsServerName),
        mtu = raw.mtu.takeIf { it > 0 }?.let { Fact.Known(it) } ?: NOT_PROVIDED,
        httpProxy = raw.proxyHost?.takeIf { it.isNotBlank() }?.let { HttpProxy(it, raw.proxyPort) },
    )

    /** Known transports; a network with none of them (for example satellite or Thread) is [Transport.OTHER]. */
    private fun transports(raw: Set<Int>): Set<Transport> =
        raw.map { TRANSPORTS[it] ?: Transport.OTHER }.toSet().ifEmpty { setOf(Transport.OTHER) }

    /** Strict when a hostname is set, automatic when active without one, as documented on `LinkProperties`. */
    private fun privateDns(active: Boolean, serverName: String?): PrivateDns = when {
        !active -> PrivateDns.NotInUse
        serverName.isNullOrBlank() -> PrivateDns.Automatic
        else -> PrivateDns.Strict(serverName)
    }

    private fun family(isIpv6: Boolean) = if (isIpv6) AddressFamily.IPV6 else AddressFamily.IPV4

    /** Drops an IPv6 scope suffix such as "%wlan0"; the interface is shown separately. */
    private fun withoutScope(hostAddress: String) = hostAddress.substringBefore('%')

    private const val API_30 = 30
    private val NOT_PROVIDED = Fact.Unavailable(UnavailableReason.NotProvided)

    /** `NetworkCapabilities.TRANSPORT_*` (API 21). NetworkMapperTest checks each value against the SDK. */
    internal val TRANSPORTS: Map<Int, Transport> = mapOf(
        0 to Transport.CELLULAR, // TRANSPORT_CELLULAR
        1 to Transport.WIFI, // TRANSPORT_WIFI
        3 to Transport.ETHERNET, // TRANSPORT_ETHERNET
        4 to Transport.VPN, // TRANSPORT_VPN
    )
}
