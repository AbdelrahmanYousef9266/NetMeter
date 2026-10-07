package com.teckflame.netmeter.feature.traffic

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate
import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.repository.TrafficRepository
import com.teckflame.netmeter.core.domain.usecase.ObserveLiveTrafficUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveUsageAccessUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeNetworkRepository
import com.teckflame.netmeter.core.testing.repository.FakeTrafficRepository
import com.teckflame.netmeter.core.testing.traffic.TrafficTestData.counters
import com.teckflame.netmeter.core.testing.traffic.TrafficTestData.unsupported
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * TC-V03-006 (FR-TRAFFIC-001, -002, -005): Traffic screen states and the Usage Access re-check. The 5 s stop is in
 * TrafficViewModelLifecycleTest. Values that settle in several steps are awaited until they arrive (V0.2 practice).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrafficViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val traffic = FakeTrafficRepository()
    private val network = FakeNetworkRepository()
    private val usage = FakeAppUsageRepository()
    private val viewModel by lazy { viewModel(traffic) }

    private fun viewModel(trafficRepository: TrafficRepository) = TrafficViewModel(
        ObserveLiveTrafficUseCase(trafficRepository),
        ObserveNetworkStatusUseCase(network),
        ObserveUsageAccessUseCase(usage),
    )

    /**
     * Sends readings one at a time, letting the ViewModel take each one (the fake replays only the latest reading,
     * like a sampler that never repeats an old one).
     */
    private fun TestScope.sendAll(vararg readings: TrafficCounters) {
        runCurrent()
        readings.forEach {
            traffic.send(it)
            runCurrent()
        }
    }

    private suspend fun ReceiveTurbine<TrafficUiState>.awaitUntil(
        predicate: (TrafficUiState) -> Boolean,
    ): TrafficUiState {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    @Test
    fun startsMeasuringThenShowsLiveRatesAndSessionTotals() = runTest {
        viewModel.uiState.test {
            assertEquals(TrafficUiState(live = LiveSection.Measuring(ByteCounts.ZERO)), awaitItem())

            sendAll(
                counters(atMillis = 0, totalDown = 1_000, totalUp = 100),
                counters(atMillis = 2_000, totalDown = 5_000, totalUp = 500),
            )

            val live = awaitUntil { it.live is LiveSection.Live }.live as LiveSection.Live
            assertEquals(ByteRate(2_000.0, 200.0), live.rates.total)
            assertEquals(ByteCounts(4_000, 400), live.session)
        }
    }

    @Test
    fun mobileAndOtherNetworkRatesComeThroughAsFacts() = runTest {
        viewModel.uiState.test {
            sendAll(
                counters(0, 0, 0, mobileDown = 0, mobileUp = 0),
                counters(1_000, 3_000, 0, mobileDown = 1_000, mobileUp = 0),
            )

            val rates = (awaitUntil { it.live is LiveSection.Live }.live as LiveSection.Live).rates
            assertEquals(Fact.Known(ByteRate(1_000.0, 0.0)), rates.mobile)
            assertEquals(Fact.Known(ByteRate(2_000.0, 0.0)), rates.otherNetworks)
        }
    }

    @Test
    fun deviceWithoutCountersIsNotProvided() = runTest {
        viewModel.uiState.test {
            traffic.send(unsupported(atMillis = 0))

            assertEquals(LiveSection.NotProvided, awaitUntil { it.live == LiveSection.NotProvided }.live)
        }
    }

    @Test
    fun usageAccessIsCheckedEachTimeTheScreenBecomesVisible() = runTest {
        usage.access = UsageAccess.NOT_GRANTED
        viewModel.uiState.test {
            assertEquals(null, awaitItem().usageAccess)

            viewModel.onVisible()
            awaitUntil { it.usageAccess == UsageAccess.NOT_GRANTED }

            usage.access = UsageAccess.GRANTED // granted in Android's settings
            viewModel.onVisible()
            awaitUntil { it.usageAccess == UsageAccess.GRANTED }
            assertEquals(2, usage.accessChecks)
        }
    }

    @Test
    fun vpnNoteFollowsTheConnectionWithoutWaitingForCounters() = runTest {
        viewModel.uiState.test {
            assertEquals(false, awaitItem().vpnActive)

            network.send(NetworkTestData.network(Transport.VPN, Transport.WIFI))

            awaitUntil { it.vpnActive }
        }
    }

    @Test
    fun errorThenRetryRestartsSampling() = runTest {
        val failing = FailingOnceRepository()
        val viewModel = viewModel(failing)
        viewModel.uiState.test {
            awaitUntil { it.live == LiveSection.Error }

            viewModel.onRetry()
            failing.working.send(counters(atMillis = 0, totalDown = 0, totalUp = 0))

            awaitUntil { it.live is LiveSection.Measuring }
        }
    }

    /** Fails on the first collection, the way a platform error would, and works after a retry. */
    private class FailingOnceRepository : TrafficRepository {
        val working = FakeTrafficRepository()
        private var collections = 0

        override fun trafficCounters() = if (collections++ == 0) {
            flow { throw IllegalStateException("counters unavailable") }
        } else {
            working.trafficCounters()
        }
    }
}
