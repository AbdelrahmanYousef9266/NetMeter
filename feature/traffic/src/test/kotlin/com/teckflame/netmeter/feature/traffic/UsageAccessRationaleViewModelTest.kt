package com.teckflame.netmeter.feature.traffic

import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.usecase.CheckUsageAccessUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * TC-V03-006 (FR-APP-006, FR-TRAFFIC-005, UI-SCR-011): a grant is noticed on return from Android's settings, and the
 * restricted-settings help appears only after a failed attempt, never by default.
 */
class UsageAccessRationaleViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAppUsageRepository().apply { access = UsageAccess.NOT_GRANTED }
    private val viewModel by lazy { UsageAccessRationaleViewModel(CheckUsageAccessUseCase(repository)) }

    @Test
    fun helpIsHiddenWhenTheScreenOpens() = runTest {
        viewModel.onVisible()

        assertEquals(UsageAccessRationaleUiState(granted = false, showRestrictedHelp = false), viewModel.uiState.value)
    }

    @Test
    fun helpIsHiddenWhenComingBackWithoutHavingChosenContinue() = runTest {
        viewModel.onVisible()
        viewModel.onVisible() // back from the background, Continue never chosen

        assertEquals(false, viewModel.uiState.value.showRestrictedHelp)
    }

    @Test
    fun helpIsShownAfterAFailedAttempt() = runTest {
        viewModel.onVisible()
        viewModel.onContinue() // Android's settings open
        viewModel.onVisible() // back, still not granted

        assertEquals(UsageAccessRationaleUiState(granted = false, showRestrictedHelp = true), viewModel.uiState.value)
    }

    @Test
    fun helpStaysOnceShown() = runTest {
        viewModel.onVisible()
        viewModel.onContinue()
        viewModel.onVisible()
        viewModel.onVisible() // back from the background again

        assertEquals(true, viewModel.uiState.value.showRestrictedHelp)
    }

    @Test
    fun grantedOnReturnClosesTheScreenWithoutHelp() = runTest {
        viewModel.onVisible()
        viewModel.onContinue()
        repository.access = UsageAccess.GRANTED // turned on in Android's settings
        viewModel.onVisible()

        assertEquals(UsageAccessRationaleUiState(granted = true, showRestrictedHelp = false), viewModel.uiState.value)
    }

    @Test
    fun failedCheckAfterAnAttemptCountsAsNotGranted() = runTest {
        viewModel.onVisible()
        viewModel.onContinue()
        repository.accessFailure = SecurityException("app op service unavailable")
        viewModel.onVisible()

        assertEquals(UsageAccessRationaleUiState(granted = false, showRestrictedHelp = true), viewModel.uiState.value)
    }
}
