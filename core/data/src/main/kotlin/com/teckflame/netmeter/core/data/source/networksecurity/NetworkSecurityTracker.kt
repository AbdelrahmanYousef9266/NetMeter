package com.teckflame.netmeter.core.data.source.networksecurity

import com.teckflame.netmeter.core.data.source.network.WifiInfoMapper
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus

/*
 * Network Security's data logic without Android types (V0.6 build step 6), so every combination is JVM-tested. The
 * Android callbacks (AndroidNetworkSecurityPlatform) copy what they need into these plain values at once: booleans and
 * the security-type number only. No SSID, BSSID, address, DNS host name, or proxy host is ever copied.
 */

/** What the Wi-Fi-transport callback reports for one Wi-Fi network's capabilities. */
internal data class RawWifiCapabilities(
    /** `WifiInfo.SECURITY_TYPE_*`; `null` below API 31; -1 (unknown) when Android attached no `WifiInfo`. */
    val securityType: Int?,
    val validated: Boolean,
    val captivePortal: Boolean,
)

/** What the Wi-Fi-transport callback reports for one Wi-Fi network's link properties: flags only. */
internal data class RawWifiLink(
    val privateDnsActive: Boolean,
    val privateDnsServerNameSet: Boolean,
    /** `LinkProperties.getHttpProxy() != null`: a proxy set for this Wi-Fi network. */
    val proxySet: Boolean,
)

/** Events from the two network callbacks. Networks are opaque keys (`android.net.Network` on a device). */
internal interface NetworkSecurityEvents {
    fun onDefaultNetwork(network: Any, isWifi: Boolean)

    fun onDefaultNetworkLost(network: Any)

    fun onWifiCapabilities(network: Any, capabilities: RawWifiCapabilities)

    fun onWifiLinkProperties(network: Any, link: RawWifiLink)

    fun onWifiLost(network: Any)
}

/**
 * Keeps the default network and every connected Wi-Fi network, and [publish]es a [NetworkSecuritySnapshot] after
 * each event, once there is enough to say something true (V0.6 Plan §3, §6):
 * - a Wi-Fi network whose capabilities and link properties are both known: [NetworkSecurityTransport.WIFI], about
 *   the default network if it is Wi-Fi, otherwise the last Wi-Fi network connected (for example one that asks to sign
 *   in while mobile data stays the default);
 * - no Wi-Fi network: [NetworkSecurityTransport.OTHER] if there is a default network, [NetworkSecurityTransport.NONE]
 *   if there is none;
 * - nothing while a Wi-Fi network is still being described, so the screen never flickers through "not on Wi-Fi".
 *
 * [defaultProxySet] is asked only when the Wi-Fi network is the default network: a global proxy (set by a device
 * administrator or `adb`) is not in any network's link properties, only in Android's default proxy (V0.6 step 6).
 * Callbacks arrive on Android's connectivity thread; the state is guarded so the first value can come from another.
 */
internal class NetworkSecurityTracker(
    private val defaultProxySet: () -> Boolean,
    private val publish: (NetworkSecuritySnapshot) -> Unit,
) : NetworkSecurityEvents {
    private class WifiNetwork(var capabilities: RawWifiCapabilities? = null, var link: RawWifiLink? = null)

    private val lock = Any()
    private var defaultKnown = false
    private var defaultNetwork: Any? = null
    private var defaultIsWifi = false
    private val wifiNetworks = linkedMapOf<Any, WifiNetwork>()

    /** Android has no default network when the source starts: say so at once (the callback stays silent then). */
    fun noDefaultNetwork() = update {
        defaultKnown = true
        defaultNetwork = null
        defaultIsWifi = false
    }

    override fun onDefaultNetwork(network: Any, isWifi: Boolean) = update {
        defaultKnown = true
        defaultNetwork = network
        defaultIsWifi = isWifi
    }

    override fun onDefaultNetworkLost(network: Any) = update {
        if (network == defaultNetwork) {
            defaultNetwork = null
            defaultIsWifi = false
        }
    }

    override fun onWifiCapabilities(network: Any, capabilities: RawWifiCapabilities) = update {
        wifiNetworks.getOrPut(network) { WifiNetwork() }.capabilities = capabilities
    }

    override fun onWifiLinkProperties(network: Any, link: RawWifiLink) = update {
        wifiNetworks.getOrPut(network) { WifiNetwork() }.link = link
    }

    override fun onWifiLost(network: Any) = update { wifiNetworks.remove(network) }

    private fun update(change: () -> Unit) {
        synchronized(lock) {
            change()
            current()?.let(publish)
        }
    }

    private fun current(): NetworkSecuritySnapshot? {
        val described = wifiNetworks.filterValues { it.capabilities != null && it.link != null }
        val chosen = described.entries.firstOrNull { it.key == defaultNetwork } ?: described.entries.lastOrNull()
        if (chosen != null) {
            val isDefault = chosen.key == defaultNetwork
            return NetworkSecurityMapper.wifi(
                capabilities = requireNotNull(chosen.value.capabilities),
                link = requireNotNull(chosen.value.link),
                defaultProxySet = isDefault && defaultProxySet(),
            )
        }
        return when {
            wifiNetworks.isNotEmpty() || !defaultKnown -> null
            defaultNetwork == null -> NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.NONE)
            defaultIsWifi -> null
            else -> NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.OTHER)
        }
    }
}

/** The pure mapping from one Wi-Fi network's plain values to the domain snapshot (OD-057, OD-064, OD-065). */
internal object NetworkSecurityMapper {
    /**
     * @param defaultProxySet Android's default proxy is set and applies to this Wi-Fi network (it is the default
     *   network): this covers a global proxy, which link properties do not show.
     */
    fun wifi(capabilities: RawWifiCapabilities, link: RawWifiLink, defaultProxySet: Boolean) = NetworkSecuritySnapshot(
        transport = NetworkSecurityTransport.WIFI,
        securityType = WifiInfoMapper.security(capabilities.securityType),
        validated = capabilities.validated,
        captivePortal = capabilities.captivePortal,
        privateDns = PrivateDnsStatus.fromSignals(link.privateDnsActive, link.privateDnsServerNameSet),
        proxySet = link.proxySet || defaultProxySet,
    )
}
