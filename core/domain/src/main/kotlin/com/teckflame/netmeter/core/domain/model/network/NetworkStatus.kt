package com.teckflame.netmeter.core.domain.model.network

/** What the user sees as the connection type. A VPN is shown as the connection even over Wi-Fi or mobile data. */
enum class ConnectionType { WIFI, CELLULAR, ETHERNET, VPN, OTHER }

/** The device's current network state, as rendered by the Network screen and the dashboard card. */
sealed interface NetworkStatus {
    /** No default network. [airplaneModeOn] lets the UI explain why (FR-NET-001). */
    data class Disconnected(val airplaneModeOn: Boolean) : NetworkStatus

    /**
     * @property wifi `null` when Wi-Fi is not part of the default network. [Fact.Unavailable] when Wi-Fi is part
     * of it but Android provided no Wi-Fi details, for example under some VPNs (FR-NET-007).
     */
    data class Connected(val type: ConnectionType, val network: DefaultNetwork, val wifi: Fact<WifiConnection>?) :
        NetworkStatus
}
