package com.teckflame.netmeter.feature.traffic

import androidx.compose.ui.graphics.ImageBitmap
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.core.domain.model.traffic.UsageState
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.GetAppUsageUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveUsageAccessUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * TC-V03-006 (FR-TRAFFIC-003..005, OD-027): App usage loads when the screen opens, when the range changes, and on
 * Refresh only; a visible event re-checks Usage Access and loads again only if the answer changed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppUsageViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAppUsageRepository().apply {
        identities = mapOf(10_100 to AppIdentity.App("com.example.browser", "Browser"))
        uidUsage = DomainResult.Success(
            listOf(UidUsage(10_100, UsageNetwork.WIFI, UsageState.FOREGROUND, ByteCounts(1_000, 0))),
        )
    }
    private val requestedIcons = mutableListOf<String>()
    private val viewModel by lazy { viewModel(repository) }

    private fun viewModel(usageRepository: AppUsageRepository) = AppUsageViewModel(
        GetAppUsageUseCase(usageRepository, FakeClock()),
        ObserveUsageAccessUseCase(repository),
        AppIconSource { packageName, _ ->
            requestedIcons += packageName
            null as ImageBitmap?
        },
    )

    private suspend fun ReceiveTurbine<AppUsageUiState>.awaitUntil(
        predicate: (AppUsageUiState) -> Boolean,
    ): AppUsageUiState {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    private fun AppUsageUiState.isContent() = content is AppUsageContent.Content

    @Test
    fun loadingUntilTheScreenIsVisibleThenContent() = runTest {
        viewModel.uiState.test {
            assertEquals(AppUsageUiState(content = AppUsageContent.Loading), awaitItem())

            viewModel.onVisible()

            val content = awaitUntil { it.isContent() }.content as AppUsageContent.Content
            assertEquals(RowTitle.Name("Browser"), content.rows.single().title)
            assertEquals("Per-app and whole-device queries", 2, repository.queries)
        }
    }

    @Test
    fun notGrantedShowsSetUpAndQueriesNothing() = runTest {
        repository.access = UsageAccess.NOT_GRANTED
        viewModel.uiState.test {
            viewModel.onVisible()

            awaitUntil { it.content == AppUsageContent.NotGranted }
            assertEquals(0, repository.queries)
        }
    }

    @Test
    fun visibleAgainWithTheSameAccessDoesNotQueryAgain() = runTest {
        viewModel.uiState.test {
            viewModel.onVisible()
            awaitUntil { it.isContent() }

            viewModel.onVisible() // back from the background, nothing changed

            expectNoEvents()
            assertEquals(2, repository.queries)
        }
    }

    @Test
    fun grantedInSettingsLoadsOnReturn() = runTest {
        repository.access = UsageAccess.NOT_GRANTED
        viewModel.uiState.test {
            viewModel.onVisible()
            awaitUntil { it.content == AppUsageContent.NotGranted }

            repository.access = UsageAccess.GRANTED
            viewModel.onVisible()

            awaitUntil { it.isContent() }
        }
    }

    @Test
    fun rangeChangeAndRefreshQueryAgain() = runTest {
        viewModel.uiState.test {
            viewModel.onVisible()
            awaitUntil { it.isContent() }

            viewModel.onRangeSelected(UsageRange.LAST_24_HOURS)
            awaitUntil { it.range == UsageRange.LAST_24_HOURS && it.isContent() }

            // Same data after Refresh: the final state is equal, so the query count is the evidence.
            viewModel.onRefresh()
            runCurrent()

            assertEquals("Three loads of two queries each", 6, repository.queries)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun androidErrorShowsError() = runTest {
        repository.uidUsage = DomainResult.Failure(DomainError.DataUnavailable)
        viewModel.uiState.test {
            viewModel.onVisible()

            awaitUntil { it.content == AppUsageContent.Error }
        }
    }

    @Test
    fun unexpectedFailureShowsError() = runTest {
        val failing = viewModel(ThrowingRepository())
        failing.uiState.test {
            failing.onVisible()

            awaitUntil { it.content == AppUsageContent.Error }
        }
    }

    @Test
    fun iconsComeFromTheIconSource() = runTest {
        assertNull(viewModel.icon("com.example.browser", 96))
        assertEquals(listOf("com.example.browser"), requestedIcons)
    }

    /** Usage Access granted, but the query itself throws (not a mapped platform error). */
    private class ThrowingRepository : AppUsageRepository by FakeAppUsageRepository() {
        override suspend fun uidUsage(interval: TimeInterval) = throw IllegalStateException("unexpected")
    }
}
