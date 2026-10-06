package com.teckflame.netmeter.feature.traffic

import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.usecase.ObserveUsageAccessUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** TC-V03-006 (FR-APP-006, FR-TRAFFIC-005): back from Android's settings, a grant is noticed. */
class UsageAccessRationaleViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAppUsageRepository().apply { access = UsageAccess.NOT_GRANTED }
    private val viewModel = UsageAccessRationaleViewModel(ObserveUsageAccessUseCase(repository))

    @Test
    fun grantedOnlyAfterTheUserTurnsItOnAndComesBack() = runTest {
        viewModel.granted.test {
            assertEquals(false, awaitItem())
            viewModel.onVisible()
            expectNoEvents() // still not granted

            repository.access = UsageAccess.GRANTED
            viewModel.onVisible()

            assertEquals(true, awaitItem())
        }
    }
}
