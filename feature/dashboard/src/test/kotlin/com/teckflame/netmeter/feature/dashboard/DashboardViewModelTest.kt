package com.teckflame.netmeter.feature.dashboard

import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.GetDashboardModulesUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeDashboardRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DashboardViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeDashboardRepository()
    private val viewModel = DashboardViewModel(GetDashboardModulesUseCase(repository))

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

    @Test
    fun initialValueIsLoadingBeforeAnyCollector() {
        assertEquals(DashboardUiState.Loading, viewModel.uiState.value)
    }
}
