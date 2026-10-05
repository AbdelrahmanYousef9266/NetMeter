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
    private val viewModel = NetworkViewModel(ObserveNetworkStatusUseCase(repository))

    @Test
    fun emitsLoadingThenConnected() = runTest {
        viewModel.uiState.test {
            assertEquals(NetworkUiState.Loading, awaitItem())

            repository.send(NetworkTestData.network(Transport.WIFI), NetworkTestData.wifi())

            assertTrue(awaitItem() is NetworkUiState.Connected)
        }
    }

    @Test
    fun followsWifiToMobileToAirplaneModeAndBack() = runTest {
        viewModel.uiState.test {
            assertEquals(NetworkUiState.Loading, awaitItem())

            repository.send(NetworkTestData.network(Transport.WIFI), NetworkTestData.wifi())
            val wifi = awaitItem() as NetworkUiState.Connected
            assertTrue(wifi.sections.any { it.title == R.string.feature_network_section_wifi })

            repository.sendDefaultNetwork(NetworkTestData.network(Transport.CELLULAR, isMetered = true))
            val mobile = awaitItem() as NetworkUiState.Connected
            assertTrue(mobile.sections.none { it.title == R.string.feature_network_section_wifi })

            repository.sendAirplaneMode(true)
            repository.sendDefaultNetwork(null)
            assertEquals(NetworkUiState.Disconnected(airplaneModeOn = true), awaitItem())

            repository.sendDefaultNetwork(NetworkTestData.network(Transport.WIFI))
            assertTrue(awaitItem() is NetworkUiState.Connected)
        }
    }

    @Test
    fun showsErrorAndRecoversOnRetry() = runTest {
        repository.defaultNetworkFailure = IOException("platform error")
        viewModel.uiState.test {
            assertEquals(NetworkUiState.Loading, awaitItem())
            assertEquals(NetworkUiState.Error, awaitItem())

            repository.defaultNetworkFailure = null
            repository.send(NetworkTestData.network(Transport.WIFI), NetworkTestData.wifi())
            viewModel.onRetry()

            assertEquals(NetworkUiState.Loading, awaitItem())
            assertTrue(awaitItem() is NetworkUiState.Connected)
        }
    }
}
