package com.teckflame.netmeter.core.data.source.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The connected Wi-Fi network as Android reports it. An interface so the repository can be tested without Android. */
internal interface WifiDataSource {
    /** Emits the connected Wi-Fi network, or `null` when there is none. Listens only while collected. */
    fun wifiConnection(): Flow<RawWifiInfo?>
}

/**
 * [WifiDataSource] over a callback for the Wi-Fi transport (FR-NET-004, -006, -007). A Wi-Fi request, not the
 * default-network callback, so Wi-Fi details stay available when a VPN is the default network (RISK-022).
 *
 * API 31+: `WifiInfo` from `NetworkCapabilities.getTransportInfo()`. API 29–30: `WifiManager.getConnectionInfo()`
 * on each callback, which needs `ACCESS_WIFI_STATE`. SSID and BSSID are never read (OD-019); without location
 * access Android redacts them anyway.
 */
internal class AndroidWifiDataSource @Inject constructor(@param:ApplicationContext private val context: Context) :
    WifiDataSource {
    private val wifiManager: WifiManager by lazy { context.getSystemService(WifiManager::class.java) }

    override fun wifiConnection(): Flow<RawWifiInfo?> = callbackFlow {
        val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
        val connected = linkedMapOf<Network, RawWifiInfo?>()
        val guard = SilentSourceGuard<RawWifiInfo?> { trySend(it) }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                connected[network] = wifiInfo(networkCapabilities)
                guard.send(connected.values.lastOrNull())
            }

            override fun onLost(network: Network) {
                connected.remove(network)
                guard.send(connected.values.lastOrNull())
            }
        }
        // The callback is silent while no Wi-Fi network is connected. Report "none" up front, unless Wi-Fi carries
        // the default network, in which case its details arrive at once and an early "none" would only flicker.
        if (!defaultNetworkUsesWifi(connectivityManager)) guard.send(null)
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        connectivityManager.registerNetworkCallback(request, callback)
        // If Wi-Fi was the default network above but is torn down before Android processes the registration, the
        // callback gets nothing and this source would stay silent (RISK-032); see SilentSourceGuard.
        launch { guard.settle(none = null) { !defaultNetworkUsesWifi(connectivityManager) } }
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun defaultNetworkUsesWifi(connectivityManager: ConnectivityManager): Boolean =
        connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

    private fun wifiInfo(capabilities: NetworkCapabilities): RawWifiInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (capabilities.transportInfo as? WifiInfo)?.let(::snapshot)
        } else {
            legacyConnectionInfo()?.let(::snapshot)
        }

    // getConnectionInfo() is deprecated from API 31 and used only on API 29–30, where it is the only source.
    @Suppress("DEPRECATION")
    private fun legacyConnectionInfo(): WifiInfo? = wifiManager.connectionInfo

    private fun snapshot(info: WifiInfo): RawWifiInfo {
        val rssiKnown = info.rssi > INVALID_RSSI
        return RawWifiInfo(
            rssi = info.rssi,
            signalLevel = if (rssiKnown) signalLevel(info.rssi) else null,
            maxSignalLevel = maxSignalLevel(),
            frequencyMhz = info.frequency,
            linkSpeedMbps = info.linkSpeed,
            transmitLinkSpeedMbps = info.txLinkSpeedMbps,
            receiveLinkSpeedMbps = info.rxLinkSpeedMbps,
            wifiStandard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) info.wifiStandard else null,
            securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info.currentSecurityType else null,
        )
    }

    /** The device's own signal level for [rssi]; on API 29 the platform's fixed five-level scale. */
    private fun signalLevel(rssi: Int): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        wifiManager.calculateSignalLevel(rssi)
    } else {
        legacySignalLevel(rssi)
    }

    private fun maxSignalLevel(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        wifiManager.maxSignalLevel
    } else {
        LEGACY_LEVELS - 1
    }

    // The static calculateSignalLevel(int, int) is deprecated from API 30 and used only on API 29.
    @Suppress("DEPRECATION")
    private fun legacySignalLevel(rssi: Int): Int = WifiManager.calculateSignalLevel(rssi, LEGACY_LEVELS)

    private companion object {
        /** `INVALID_RSSI` in AOSP (not a public constant). */
        const val INVALID_RSSI = -127
        const val LEGACY_LEVELS = 5
    }
}
