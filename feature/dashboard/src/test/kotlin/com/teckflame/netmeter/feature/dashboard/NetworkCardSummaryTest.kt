package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import org.junit.Assert.assertEquals
import org.junit.Test

/** TC-V02-008: the Network card summary (FR-DASH-005, UI-SCR-001 V0.2). */
class NetworkCardSummaryTest {
    private fun summary(
        type: ConnectionType,
        vararg transports: Transport,
        isMetered: Boolean = false,
        isValidated: Boolean = true,
    ) = NetworkStatus.Connected(
        type = type,
        network = NetworkTestData.network(*transports, isMetered = isMetered, isValidated = isValidated),
        wifi = null,
    ).toCardSummary().parts

    @Test
    fun wifiEthernetAndOtherShowInternetAccess() {
        assertEquals(
            listOf(R.string.feature_dashboard_network_wifi, R.string.feature_dashboard_network_internet_verified),
            summary(ConnectionType.WIFI, Transport.WIFI),
        )
        assertEquals(
            listOf(R.string.feature_dashboard_network_wifi, R.string.feature_dashboard_network_internet_not_verified),
            summary(ConnectionType.WIFI, Transport.WIFI, isValidated = false),
        )
        assertEquals(
            listOf(R.string.feature_dashboard_network_ethernet, R.string.feature_dashboard_network_internet_verified),
            summary(ConnectionType.ETHERNET, Transport.ETHERNET),
        )
        assertEquals(
            listOf(R.string.feature_dashboard_network_other, R.string.feature_dashboard_network_internet_verified),
            summary(ConnectionType.OTHER, Transport.OTHER),
        )
    }

    @Test
    fun mobileShowsMetered() {
        assertEquals(
            listOf(R.string.feature_dashboard_network_mobile, R.string.feature_dashboard_network_metered),
            summary(ConnectionType.CELLULAR, Transport.CELLULAR, isMetered = true),
        )
        assertEquals(
            listOf(R.string.feature_dashboard_network_mobile, R.string.feature_dashboard_network_not_metered),
            summary(ConnectionType.CELLULAR, Transport.CELLULAR, isMetered = false),
        )
        val temporarilyUnmetered = NetworkStatus.Connected(
            type = ConnectionType.CELLULAR,
            network = NetworkTestData.network(Transport.CELLULAR, isMetered = true)
                .copy(isTemporarilyUnmetered = Fact.Known(true)),
            wifi = null,
        )
        assertEquals(
            listOf(
                R.string.feature_dashboard_network_mobile,
                R.string.feature_dashboard_network_not_metered_temporarily,
            ),
            temporarilyUnmetered.toCardSummary().parts,
        )
    }

    @Test
    fun vpnAndDisconnectedStates() {
        assertEquals(
            listOf(R.string.feature_dashboard_network_vpn_active),
            summary(ConnectionType.VPN, Transport.VPN, Transport.WIFI),
        )
        assertEquals(
            listOf(R.string.feature_dashboard_network_no_connection),
            NetworkStatus.Disconnected(airplaneModeOn = false).toCardSummary().parts,
        )
        assertEquals(
            listOf(R.string.feature_dashboard_network_airplane_mode),
            NetworkStatus.Disconnected(airplaneModeOn = true).toCardSummary().parts,
        )
    }
}
