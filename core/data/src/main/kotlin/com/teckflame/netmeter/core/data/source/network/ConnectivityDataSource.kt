package com.teckflame.netmeter.core.data.source.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.net.Inet6Address
import javax.inject.Inject

/** The default network as Android reports it. An interface so the repository can be tested without Android. */
internal interface ConnectivityDataSource {
    /** Emits the default network, or `null` when there is none. Listens only while collected. */
    fun defaultNetwork(): Flow<RawDefaultNetwork?>
}

/**
 * [ConnectivityDataSource] over `registerDefaultNetworkCallback` (FR-NET-001..003, -006). The callback is
 * registered when collection starts and unregistered when it stops (NFR-BATTERY-001). Values are copied into
 * [RawDefaultNetwork] at once, so no Android object leaves this class.
 */
internal class AndroidConnectivityDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ConnectivityDataSource {
    override fun defaultNetwork(): Flow<RawDefaultNetwork?> = callbackFlow {
        val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
        val guard = SilentSourceGuard<RawDefaultNetwork?> { trySend(it) }
        val callback = DefaultNetworkCallback(guard::send)
        // A default-network callback is silent while there is no network, so report "none" up front.
        if (connectivityManager.activeNetwork == null) guard.send(null)
        connectivityManager.registerDefaultNetworkCallback(callback)
        // If the network seen above is torn down before Android processes the registration, the callback gets
        // nothing and this source would stay silent (RISK-032); see SilentSourceGuard.
        launch { guard.settle(none = null) { connectivityManager.activeNetwork == null } }
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    /**
     * Keeps the latest capabilities and link properties of the current default network, and publishes a snapshot
     * once both are known. All callbacks arrive on the same connectivity thread.
     */
    private class DefaultNetworkCallback(private val publish: (RawDefaultNetwork?) -> Unit) :
        ConnectivityManager.NetworkCallback() {
        private var network: Network? = null
        private var capabilities: NetworkCapabilities? = null
        private var linkProperties: LinkProperties? = null

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            select(network)
            capabilities = networkCapabilities
            publishIfComplete()
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            select(network)
            this.linkProperties = linkProperties
            publishIfComplete()
        }

        override fun onLost(network: Network) {
            if (network == this.network) {
                select(null)
                publish(null)
            }
        }

        private fun select(newNetwork: Network?) {
            if (newNetwork != network) {
                network = newNetwork
                capabilities = null
                linkProperties = null
            }
        }

        private fun publishIfComplete() {
            val currentCapabilities = capabilities
            val currentLinkProperties = linkProperties
            if (currentCapabilities != null && currentLinkProperties != null) {
                publish(snapshot(currentCapabilities, currentLinkProperties))
            }
        }
    }

    private companion object {
        /** Transports checked on the network; anything else is reported as "other" by the mapper. */
        val TRANSPORTS = listOf(
            NetworkCapabilities.TRANSPORT_CELLULAR,
            NetworkCapabilities.TRANSPORT_WIFI,
            NetworkCapabilities.TRANSPORT_BLUETOOTH,
            NetworkCapabilities.TRANSPORT_ETHERNET,
            NetworkCapabilities.TRANSPORT_VPN,
            NetworkCapabilities.TRANSPORT_WIFI_AWARE,
            NetworkCapabilities.TRANSPORT_LOWPAN,
        )

        fun snapshot(capabilities: NetworkCapabilities, linkProperties: LinkProperties) = RawDefaultNetwork(
            transports = TRANSPORTS.filter(capabilities::hasTransport).toSet(),
            notMetered = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            temporarilyNotMetered = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED)
            } else {
                null
            },
            validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            notRoaming = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING),
            link = RawLinkProperties(
                interfaceName = linkProperties.interfaceName,
                addresses = linkProperties.linkAddresses.mapNotNull { linkAddress ->
                    linkAddress.address.hostAddress?.let {
                        RawAddress(it, linkAddress.prefixLength, isIpv6 = linkAddress.address is Inet6Address)
                    }
                },
                dnsServers = linkProperties.dnsServers.mapNotNull { it.hostAddress },
                privateDnsActive = linkProperties.isPrivateDnsActive,
                privateDnsServerName = linkProperties.privateDnsServerName,
                mtu = linkProperties.mtu,
                proxyHost = linkProperties.httpProxy?.host,
                proxyPort = linkProperties.httpProxy?.port ?: 0,
            ),
        )
    }
}
