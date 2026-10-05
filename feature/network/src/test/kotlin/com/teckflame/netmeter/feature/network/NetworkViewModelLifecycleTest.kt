package com.teckflame.netmeter.feature.network

import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeNetworkRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * TC-V02-005, NFR-BATTERY-001: the repository, and so every Android callback behind it, is released 5 s after the
 * screen stops collecting, and not before (a rotation must not re-register callbacks).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NetworkViewModelLifecycleTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val repository = FakeNetworkRepository()

    @Test
    fun stopsObservingFiveSecondsAfterTheLastCollectorLeaves() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = NetworkViewModel(ObserveNetworkStatusUseCase(repository))
        val collector = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals("Observing while collected", 1, repository.defaultNetworkSubscribers.value)

        collector.cancel()
        advanceTimeBy(NetworkViewModel.STOP_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertEquals("Still observing within the timeout", 1, repository.defaultNetworkSubscribers.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals("Stopped after the timeout", 0, repository.defaultNetworkSubscribers.value)
    }
}
