package com.teckflame.netmeter.feature.traffic

import com.teckflame.netmeter.core.domain.usecase.ObserveLiveTrafficUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveUsageAccessUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeNetworkRepository
import com.teckflame.netmeter.core.testing.repository.FakeTrafficRepository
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
 * TC-V03-011 (JVM part), NFR-BATTERY-001: the counters are sampled only while the screen collects, and sampling
 * stops 5 s after it stops collecting, not before (a rotation must not restart the session). Same pattern as the
 * V0.2 NetworkViewModelLifecycleTest.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrafficViewModelLifecycleTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val traffic = FakeTrafficRepository()

    @Test
    fun stopsSamplingFiveSecondsAfterTheLastCollectorLeaves() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = TrafficViewModel(
            ObserveLiveTrafficUseCase(traffic),
            ObserveNetworkStatusUseCase(FakeNetworkRepository()),
            ObserveUsageAccessUseCase(FakeAppUsageRepository()),
        )
        val collector = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals("Sampling while collected", 1, traffic.subscribers.value)

        collector.cancel()
        advanceTimeBy(TrafficViewModel.STOP_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertEquals("Still sampling within the timeout", 1, traffic.subscribers.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals("Stopped after the timeout", 0, traffic.subscribers.value)
    }
}
