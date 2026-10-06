package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate
import com.teckflame.netmeter.core.domain.model.traffic.LiveTraffic
import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters
import com.teckflame.netmeter.core.domain.model.traffic.TrafficSession
import com.teckflame.netmeter.core.testing.repository.FakeTrafficRepository
import com.teckflame.netmeter.core.testing.traffic.TrafficTestData.counters
import com.teckflame.netmeter.core.testing.traffic.TrafficTestData.unsupported
import com.teckflame.netmeter.core.testing.traffic.TrafficTestData.withoutMobile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** TC-V03-001 (FR-TRAFFIC-001, -002, NFR-PERF-003 method a): rates and session totals from counter readings. */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveLiveTrafficUseCaseTest {
    /**
     * Collects the use case while [readings] are sent one by one, and returns every emitted state. Each call uses a
     * new repository: the real repository replays nothing from an earlier sampling session.
     */
    private fun TestScope.run(
        vararg readings: TrafficCounters,
        session: TrafficSession = TrafficSession(),
    ): List<LiveTraffic> {
        val repository = FakeTrafficRepository()
        val results = mutableListOf<LiveTraffic>()
        val job: Job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            ObserveLiveTrafficUseCase(repository)(session).toList(results)
        }
        readings.forEach(repository::send)
        job.cancel()
        return results
    }

    private fun live(state: LiveTraffic) = state as LiveTraffic.Live

    @Test
    fun firstReadingIsMeasuringWithAnEmptySession() = runTest {
        val states = run(counters(atMillis = 0, totalDown = 5_000, totalUp = 1_000))

        assertEquals(listOf(LiveTraffic.Measuring(ByteCounts.ZERO)), states)
    }

    @Test
    fun rateIsBytesDividedByElapsedTime() = runTest {
        val states = run(
            counters(atMillis = 0, totalDown = 1_000, totalUp = 500),
            counters(atMillis = 2_000, totalDown = 3_000, totalUp = 900),
        )

        assertEquals(ByteRate(1_000.0, 200.0), live(states[1]).rates.total)
        assertEquals(ByteCounts(2_000, 400), live(states[1]).session)
    }

    @Test
    fun rateUsesTheMeasuredIntervalNotTheNominalOne() = runTest {
        val states = run(
            counters(atMillis = 10_000, totalDown = 0, totalUp = 0),
            counters(atMillis = 12_500, totalDown = 5_000, totalUp = 0),
        )

        assertEquals(2_000.0, live(states[1]).rates.total.downloadBytesPerSecond, 0.0)
    }

    @Test
    fun identicalReadingsMeanNoTraffic() = runTest {
        val states = run(
            counters(atMillis = 0, totalDown = 7_000, totalUp = 7_000),
            counters(atMillis = 2_000, totalDown = 7_000, totalUp = 7_000),
        )

        assertEquals(ByteRate(0.0, 0.0), live(states[1]).rates.total)
    }

    @Test
    fun otherNetworksAreTotalMinusMobile() = runTest {
        val states = run(
            counters(atMillis = 0, totalDown = 0, totalUp = 0, mobileDown = 0, mobileUp = 0),
            counters(atMillis = 1_000, totalDown = 10_000, totalUp = 2_000, mobileDown = 4_000, mobileUp = 500),
        )

        val rates = live(states[1]).rates
        assertEquals(Fact.Known(ByteRate(4_000.0, 500.0)), rates.mobile)
        assertEquals(Fact.Known(ByteRate(6_000.0, 1_500.0)), rates.otherNetworks)
    }

    @Test
    fun otherNetworksNeverGoBelowZero() = runTest {
        // Counters are read one after another, so mobile can be slightly ahead of total in one reading.
        val states = run(
            counters(atMillis = 0, totalDown = 0, totalUp = 0),
            counters(atMillis = 1_000, totalDown = 100, totalUp = 100, mobileDown = 150, mobileUp = 100),
        )

        assertEquals(Fact.Known(ByteRate(0.0, 0.0)), live(states[1]).rates.otherNetworks)
    }

    @Test
    fun withoutMobileCountersMobileAndOtherAreUnavailable() = runTest {
        val states = run(
            withoutMobile(atMillis = 0, totalDown = 0, totalUp = 0),
            withoutMobile(atMillis = 2_000, totalDown = 2_000, totalUp = 0),
        )

        val rates = live(states[1]).rates
        val unavailable = Fact.Unavailable(UnavailableReason.NotProvided)
        assertEquals(ByteRate(1_000.0, 0.0), rates.total)
        assertEquals(unavailable, rates.mobile)
        assertEquals(unavailable, rates.otherNetworks)
    }

    @Test
    fun deviceWithoutCountersIsNotProvidedUntilCountersAppear() = runTest {
        val states = run(unsupported(atMillis = 0), counters(atMillis = 2_000, totalDown = 10, totalUp = 10))

        assertEquals(listOf(LiveTraffic.NotProvided, LiveTraffic.Measuring(ByteCounts.ZERO)), states)
    }

    @Test
    fun counterGoingDownGivesNoRateAndTheNextReadingIsComparedWithIt() = runTest {
        val states = run(
            counters(atMillis = 0, totalDown = 5_000, totalUp = 5_000),
            counters(atMillis = 2_000, totalDown = 4_000, totalUp = 5_000),
            counters(atMillis = 4_000, totalDown = 6_000, totalUp = 5_000),
        )

        assertTrue("No rate for a decreasing counter: ${states[1]}", states[1] is LiveTraffic.Measuring)
        assertEquals(ByteRate(1_000.0, 0.0), live(states[2]).rates.total)
    }

    @Test
    fun timeNotMovingForwardGivesNoRate() = runTest {
        val states = run(
            counters(atMillis = 2_000, totalDown = 0, totalUp = 0),
            counters(atMillis = 2_000, totalDown = 100, totalUp = 0),
        )

        assertEquals(LiveTraffic.Measuring(ByteCounts(100, 0)), states[1])
    }

    @Test
    fun sessionTotalsSurviveAPauseInSampling() = runTest {
        val session = TrafficSession()
        run(counters(atMillis = 0, totalDown = 1_000, totalUp = 1_000), session = session)

        // Screen hidden: sampling stopped. Counters kept counting. The screen becomes visible again.
        val afterPause = run(counters(atMillis = 60_000, totalDown = 51_000, totalUp = 3_000), session = session)

        assertEquals(listOf(LiveTraffic.Measuring(ByteCounts(50_000, 2_000))), afterPause)
    }

    /** NFR-PERF-003 method (a): the sum of rate × interval equals the session total. */
    @Test
    fun ratesTimesIntervalsAddUpToTheSessionTotal() = runTest {
        val times = listOf(0L, 2_001, 3_998, 6_003, 8_000, 10_250)
        val down = listOf(0L, 123_457, 123_457, 900_001, 900_002, 4_000_000)
        val up = listOf(0L, 7, 9_999, 10_000, 55_555, 56_000)
        val states = run(*times.indices.map { counters(times[it], down[it], up[it]) }.toTypedArray())

        var downloaded = 0.0
        var uploaded = 0.0
        for (i in 1 until times.size) {
            val rate = live(states[i]).rates.total
            val seconds = (times[i] - times[i - 1]) / 1_000.0
            downloaded += rate.downloadBytesPerSecond * seconds
            uploaded += rate.uploadBytesPerSecond * seconds
        }
        val session = live(states.last()).session
        assertEquals(session.downloadBytes.toDouble(), downloaded, 1e-6)
        assertEquals(session.uploadBytes.toDouble(), uploaded, 1e-6)
    }
}
