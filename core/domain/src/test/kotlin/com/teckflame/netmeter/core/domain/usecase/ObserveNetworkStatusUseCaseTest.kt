package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import com.teckflame.netmeter.core.testing.repository.FakeNetworkRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** FR-NET-001, -002, -004, -007: how the use case combines the default network, Wi-Fi, and airplane mode. */
class ObserveNetworkStatusUseCaseTest {
    private val repository = FakeNetworkRepository()
    private val useCase = ObserveNetworkStatusUseCase(repository)

    private suspend fun status(): NetworkStatus = useCase().first()

    @Test
    fun wifiNetworkCarriesWifiDetails() = runTest {
        val wifi = NetworkTestData.wifi()
        repository.send(NetworkTestData.network(Transport.WIFI), wifi)

        val status = status() as NetworkStatus.Connected

        assertEquals(ConnectionType.WIFI, status.type)
        assertEquals(Fact.Known(wifi), status.wifi)
    }

    @Test
    fun mobileNetworkHasNoWifiSectionEvenIfWifiIsConnected() = runTest {
        // Wi-Fi without internet stays connected while Android uses mobile data.
        repository.send(NetworkTestData.network(Transport.CELLULAR, isMetered = true), NetworkTestData.wifi())

        val status = status() as NetworkStatus.Connected

        assertEquals(ConnectionType.CELLULAR, status.type)
        assertNull(status.wifi)
    }

    @Test
    fun ethernetAndOtherTransports() = runTest {
        repository.send(NetworkTestData.network(Transport.ETHERNET))
        assertEquals(ConnectionType.ETHERNET, (status() as NetworkStatus.Connected).type)

        repository.send(NetworkTestData.network(Transport.OTHER))
        assertEquals(ConnectionType.OTHER, (status() as NetworkStatus.Connected).type)
    }

    @Test
    fun vpnOverWifiIsShownAsVpnWithUnderlyingWifiDetails() = runTest {
        val wifi = NetworkTestData.wifi()
        repository.send(NetworkTestData.network(Transport.VPN, Transport.WIFI), wifi)

        val status = status() as NetworkStatus.Connected

        assertEquals(ConnectionType.VPN, status.type)
        assertEquals(Fact.Known(wifi), status.wifi)
    }

    @Test
    fun vpnOverWifiWithoutDetailsSaysNotProvided() = runTest {
        repository.send(NetworkTestData.network(Transport.VPN, Transport.WIFI), wifi = null)

        val status = status() as NetworkStatus.Connected

        assertEquals(Fact.Unavailable(UnavailableReason.NotProvided), status.wifi)
    }

    @Test
    fun vpnOverMobileHasNoWifiSection() = runTest {
        repository.send(NetworkTestData.network(Transport.VPN, Transport.CELLULAR))

        val status = status() as NetworkStatus.Connected

        assertEquals(ConnectionType.VPN, status.type)
        assertNull(status.wifi)
    }

    @Test
    fun noDefaultNetworkIsDisconnectedWithAirplaneState() = runTest {
        repository.send(network = null, airplaneModeOn = true)
        assertEquals(NetworkStatus.Disconnected(airplaneModeOn = true), status())

        repository.send(network = null, airplaneModeOn = false)
        assertEquals(NetworkStatus.Disconnected(airplaneModeOn = false), status())
    }

    @Test
    fun followsTransitionsAndSkipsUnchangedStates() = runTest {
        val wifiNetwork = NetworkTestData.network(Transport.WIFI)
        val wifi = NetworkTestData.wifi()
        val statuses = mutableListOf<NetworkStatus>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { useCase().take(4).toList(statuses) }

        repository.send(wifiNetwork, wifi) // 1: Wi-Fi
        repository.sendAirplaneMode(false) // Same state again: not emitted twice.
        repository.sendDefaultNetwork(NetworkTestData.network(Transport.CELLULAR)) // 2: mobile data
        repository.sendWifiConnection(null) // Wi-Fi off: no change while mobile data is the default.
        repository.sendAirplaneMode(true) // No change while still connected.
        repository.sendDefaultNetwork(null) // 3: airplane mode, no connection
        repository.sendWifiConnection(wifi) // Wi-Fi back on, not yet the default network: no change.
        repository.sendDefaultNetwork(wifiNetwork) // 4: Wi-Fi again
        job.join()

        assertEquals(
            listOf(ConnectionType.WIFI, ConnectionType.CELLULAR, null, ConnectionType.WIFI),
            statuses.map { (it as? NetworkStatus.Connected)?.type },
        )
        assertEquals(NetworkStatus.Disconnected(airplaneModeOn = true), statuses[2])
    }
}
