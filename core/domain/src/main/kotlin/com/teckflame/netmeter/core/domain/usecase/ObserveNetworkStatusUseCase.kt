package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.DefaultNetwork
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import com.teckflame.netmeter.core.domain.repository.NetworkRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

/**
 * The device's network status for the Network screen and the dashboard card (FR-NET-001..007, FR-DASH-005).
 *
 * Logic (ADR-0002 amendment): combines the default network, the Wi-Fi connection, and airplane mode into one
 * [NetworkStatus]; chooses the connection type, with a VPN shown as the connection; attaches Wi-Fi details only
 * when Wi-Fi is part of the default network, so a connected Wi-Fi network that Android is not using (for example
 * one without internet while mobile data is used) is not shown as the connection.
 */
class ObserveNetworkStatusUseCase @Inject constructor(private val networkRepository: NetworkRepository) {
    operator fun invoke(): Flow<NetworkStatus> = combine(
        networkRepository.defaultNetwork(),
        networkRepository.wifiConnection(),
        networkRepository.airplaneMode(),
        ::networkStatus,
    ).distinctUntilChanged()

    private fun networkStatus(
        network: DefaultNetwork?,
        wifi: WifiConnection?,
        airplaneModeOn: Boolean,
    ): NetworkStatus {
        if (network == null) return NetworkStatus.Disconnected(airplaneModeOn)
        val wifiFact = when {
            Transport.WIFI !in network.transports -> null
            wifi == null -> Fact.Unavailable(UnavailableReason.NotProvided)
            else -> Fact.Known(wifi)
        }
        return NetworkStatus.Connected(connectionType(network.transports), network, wifiFact)
    }

    private fun connectionType(transports: Set<Transport>): ConnectionType = when {
        Transport.VPN in transports -> ConnectionType.VPN
        Transport.WIFI in transports -> ConnectionType.WIFI
        Transport.CELLULAR in transports -> ConnectionType.CELLULAR
        Transport.ETHERNET in transports -> ConnectionType.ETHERNET
        else -> ConnectionType.OTHER
    }
}
