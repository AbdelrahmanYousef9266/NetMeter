package com.teckflame.netmeter.core.data.source.networksecurity

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * The Android side of Network Security (V0.6 step 6): two network callbacks and two reads. An interface so the
 * registration lifecycle and the snapshot logic are JVM-tested without a device.
 */
internal interface NetworkSecurityPlatform {
    /** Android has a default network now. */
    fun hasDefaultNetwork(): Boolean

    /** Android's default proxy is set: the global proxy if one is set, otherwise the default network's own. */
    fun defaultProxySet(): Boolean

    /**
     * Registers a default-network callback and a callback for the Wi-Fi transport, forwarding to [events]; returns
     * the action that unregisters both. No other registration is made.
     */
    fun register(events: NetworkSecurityEvents): () -> Unit
}

/**
 * [NetworkSecurityPlatform] over `ConnectivityManager`, with `ACCESS_NETWORK_STATE` only: no location permission,
 * no `FLAG_INCLUDE_LOCATION_INFO` (OD-057; probe P18: not needed, and SSID/BSSID stay redacted anyway), no hidden
 * settings (OD-065), no `INTERNET`.
 *
 * The security type comes from the Wi-Fi-transport callback's `WifiInfo` (probe path B), not from the active
 * network's capabilities (path A): P18 read the same value on both, and only the callback also describes a Wi-Fi
 * network that is not the default network, such as one that asks to sign in (RISK-055). Below API 31 Android has no
 * security type without location, so none is read (shown as "Not available on this device"). The proxy host is read
 * nowhere: only whether a proxy is set.
 */
internal class AndroidNetworkSecurityPlatform @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : NetworkSecurityPlatform {
    private val connectivityManager: ConnectivityManager by lazy {
        context.getSystemService(ConnectivityManager::class.java)
    }

    override fun hasDefaultNetwork(): Boolean = connectivityManager.activeNetwork != null

    override fun defaultProxySet(): Boolean = connectivityManager.defaultProxy != null

    override fun register(events: NetworkSecurityEvents): () -> Unit {
        val defaultCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
                events.onDefaultNetwork(network, networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))

            override fun onLost(network: Network) = events.onDefaultNetworkLost(network)
        }
        val wifiCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
                events.onWifiCapabilities(network, capabilities(networkCapabilities))

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
                events.onWifiLinkProperties(network, link(linkProperties))

            override fun onLost(network: Network) = events.onWifiLost(network)
        }
        connectivityManager.registerDefaultNetworkCallback(defaultCallback)
        var bothRegistered = false
        try {
            connectivityManager.registerNetworkCallback(WIFI_REQUEST, wifiCallback)
            bothRegistered = true
        } finally {
            // If the second registration throws (for example too many requests), never leave the first behind.
            if (!bothRegistered) connectivityManager.unregisterNetworkCallback(defaultCallback)
        }
        return {
            connectivityManager.unregisterNetworkCallback(defaultCallback)
            connectivityManager.unregisterNetworkCallback(wifiCallback)
        }
    }

    private companion object {
        val WIFI_REQUEST: NetworkRequest =
            NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()

        /** `WifiInfo.SECURITY_TYPE_UNKNOWN`, a literal because the constant exists only from API 31. */
        const val SECURITY_TYPE_UNKNOWN = -1

        fun capabilities(capabilities: NetworkCapabilities) = RawWifiCapabilities(
            securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (capabilities.transportInfo as? WifiInfo)?.currentSecurityType ?: SECURITY_TYPE_UNKNOWN
            } else {
                null
            },
            validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            captivePortal = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
        )

        fun link(linkProperties: LinkProperties) = RawWifiLink(
            privateDnsActive = linkProperties.isPrivateDnsActive,
            privateDnsServerNameSet = linkProperties.privateDnsServerName != null,
            proxySet = linkProperties.httpProxy != null,
        )
    }
}
