package com.teckflame.netmeter.core.domain.model.network

/** A transport a network runs over. A VPN network also lists the transports underneath it. */
enum class Transport { WIFI, CELLULAR, ETHERNET, VPN, OTHER }

/**
 * The network Android currently uses for app traffic (FR-NET-001..003). DC-2 data: shown, never stored.
 *
 * @property isValidated Android has verified that this network provides internet access.
 * @property isTemporarilyUnmetered Android 11+ only.
 * @property isRoaming Only meaningful on mobile data.
 */
data class DefaultNetwork(
    val transports: Set<Transport>,
    val isMetered: Boolean,
    val isTemporarilyUnmetered: Fact<Boolean>,
    val isValidated: Boolean,
    val isRoaming: Boolean,
    val link: LinkDetails,
)

/** Link properties of a network that a normal app can read (FR-NET-003). */
data class LinkDetails(
    val interfaceName: Fact<String>,
    val addresses: List<NetworkAddress>,
    val dnsServers: List<String>,
    val privateDns: PrivateDns,
    val mtu: Fact<Int>,
    val httpProxy: HttpProxy?,
)

/** An IP address of the network with its prefix length, for example 192.168.1.20/24. */
data class NetworkAddress(val address: String, val prefixLength: Int, val family: AddressFamily)

enum class AddressFamily { IPV4, IPV6 }

/** Private DNS as Android reports it for the network. The user's setting itself is not readable. */
sealed interface PrivateDns {
    /** Strict mode: all DNS queries go encrypted to [hostname]. */
    data class Strict(val hostname: String) : PrivateDns

    /** Opportunistic mode: encrypted DNS to the network's DNS servers. */
    data object Automatic : PrivateDns

    data object NotInUse : PrivateDns
}

data class HttpProxy(val host: String, val port: Int)
