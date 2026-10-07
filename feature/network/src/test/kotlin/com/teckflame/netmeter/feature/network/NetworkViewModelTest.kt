package com.teckflame.netmeter.feature.network

import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import com.teckflame.netmeter.core.testing.repository.FakeNetworkRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** TC-V02-005: Network screen states, transitions, error and retry. Lifecycle: NetworkViewModelLifecycleTest. */
class NetworkViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeNetworkRepository()

    // Built on first use inside the test, after MainDispatcherRule has set Main (see its KDoc).
    private val viewModel by lazy { NetworkViewModel(ObserveNetworkStatusUseCase(repository)) }

    @Test
    fun emitsLoadingThenConnected() = runTest {
        viewModel.uiState.test {
            assertEquals(NetworkUiState.Loading, awaitItem())

            repository.send(NetworkTestData.network(Transport.WIFI), NetworkTestData.wifi())

            val connected = awaitItem()
            assertTrue("Expected Connected, got $connected", connected is NetworkUiState.Connected)
        }
    }

    @Test
    fun followsWifiToMobileToAirplaneModeAndBack() = runTest {
        viewModel.uiState.test {
            assertEquals(NetworkUiState.Loading, awaitItem())

            repository.send(NetworkTestData.network(Transport.WIFI), NetworkTestData.wifi())
            val wifi = awaitItem()
            assertTrue("Expected Connected with a Wi-Fi section, got $wifi", wifi.hasWifiSection())

            repository.sendDefaultNetwork(NetworkTestData.network(Transport.CELLULAR, isMetered = true))
            val mobile = awaitItem()
            assertTrue("Expected Connected without Wi-Fi, got $mobile", mobile.isConnectedWithoutWifiSection())

            repository.sendAirplaneMode(true)
            repository.sendDefaultNetwork(null)
            assertEquals(NetworkUiState.Disconnected(airplaneModeOn = true), awaitItem())

            repository.sendDefaultNetwork(NetworkTestData.network(Transport.WIFI))
            val back = awaitItem()
            assertTrue("Expected Connected, got $back", back is NetworkUiState.Connected)
        }
    }

    @Test
    fun showsErrorAndRecoversOnRetry() = runTest {
        repository.defaultNetworkFailure = IOException("platform error")
        assertEquals(NetworkUiState.Loading, viewModel.uiState.value) // before anything collects
        viewModel.uiState.test {
            // The failure happens as soon as collection starts, so the state is already Error when Turbine reads it
            // (a StateFlow keeps only the latest state).
            assertEquals(NetworkUiState.Error, awaitItem())

            repository.defaultNetworkFailure = null
            viewModel.onRetry()
            assertEquals(NetworkUiState.Loading, awaitItem()) // no network values yet

            repository.send(NetworkTestData.network(Transport.WIFI), NetworkTestData.wifi())
            val recovered = awaitItem()
            assertTrue("Expected Connected, got $recovered", recovered is NetworkUiState.Connected)
        }
    }

    private fun NetworkUiState.hasWifiSection(): Boolean =
        this is NetworkUiState.Connected && sections.any { it.title == R.string.feature_network_section_wifi }

    private fun NetworkUiState.isConnectedWithoutWifiSection(): Boolean =
        this is NetworkUiState.Connected && sections.none { it.title == R.string.feature_network_section_wifi }
}
