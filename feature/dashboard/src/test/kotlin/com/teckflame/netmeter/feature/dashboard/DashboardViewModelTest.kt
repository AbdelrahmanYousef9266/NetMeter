package com.teckflame.netmeter.feature.dashboard

import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.GetDashboardModulesUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import com.teckflame.netmeter.core.testing.repository.FakeDashboardRepository
import com.teckflame.netmeter.core.testing.repository.FakeNetworkRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DashboardViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeDashboardRepository()
    private val networkRepository = FakeNetworkRepository()
    private val viewModel = DashboardViewModel(
        GetDashboardModulesUseCase(repository),
        ObserveNetworkStatusUseCase(networkRepository),
    )

    private val productAreas = ProductAreaId.entries.map { id ->
        ProductArea(id, Availability.Planned(ReleaseVersion(0, 2)))
    }

    /** TC-V01-003: Loading, then Content with the product areas. */
    @Test
    fun emitsLoadingThenContent() = runTest {
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())

            repository.emit(DomainResult.Success(productAreas))

            assertEquals(DashboardUiState.Content(productAreas), awaitItem())
        }
    }

    /** TC-V01-004: Error on repository failure, then Content after retry. */
    @Test
    fun emitsErrorOnFailureAndRecoversOnRetry() = runTest {
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())

            repository.emit(DomainResult.Failure(DomainError.DataUnavailable))
            assertEquals(DashboardUiState.Error, awaitItem())

            repository.reset()
            viewModel.onRetry()
            assertEquals(DashboardUiState.Loading, awaitItem())

            repository.emit(DomainResult.Success(productAreas))
            assertEquals(DashboardUiState.Content(productAreas), awaitItem())
        }
    }

    /** TC-V02-008: the Network card summary follows the live network status. */
    @Test
    fun networkSummaryFollowsTheNetworkStatus() = runTest {
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            assertEquals(DashboardUiState.Content(productAreas, networkSummary = null), awaitItem())

            networkRepository.send(NetworkTestData.network(Transport.WIFI), NetworkTestData.wifi())
            assertEquals(
                NetworkCardSummary(
                    listOf(
                        R.string.feature_dashboard_network_wifi,
                        R.string.feature_dashboard_network_internet_verified,
                    ),
                ),
                (awaitItem() as DashboardUiState.Content).networkSummary,
            )

            // Airplane mode and the lost network arrive as separate updates, so "No connection" may show briefly
            // first, as it can on a device. Wait for the settled summary; Turbine fails the test if it never comes.
            networkRepository.sendAirplaneMode(true)
            networkRepository.sendDefaultNetwork(null)
            val airplane = NetworkCardSummary(listOf(R.string.feature_dashboard_network_airplane_mode))
            while ((awaitItem() as DashboardUiState.Content).networkSummary != airplane) {
                // Skip intermediate states.
            }
        }
    }

    /** A network error never hides the dashboard: the card just shows no summary. */
    @Test
    fun networkErrorLeavesTheSummaryEmpty() = runTest {
        networkRepository.defaultNetworkFailure = IllegalStateException("platform error")
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            assertEquals(DashboardUiState.Content(productAreas, networkSummary = null), awaitItem())
        }
    }

    @Test
    fun initialValueIsLoadingBeforeAnyCollector() {
        assertEquals(DashboardUiState.Loading, viewModel.uiState.value)
    }
}
