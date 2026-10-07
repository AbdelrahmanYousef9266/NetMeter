package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.traffic.RawTrafficCounters
import com.teckflame.netmeter.core.data.source.traffic.TrafficStatsDataSource
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters
import com.teckflame.netmeter.core.domain.model.traffic.TrafficSampling
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V03-005 (NFR-BATTERY-001, FR-DASH-006): one 2 s sampling loop shared by all collectors, started by the first
 * and stopped as soon as the last one leaves; errors reach the collector.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DefaultTrafficRepositoryTest {
    /** Counts reads, the way each read is a binder call to Android. Each read returns 1 000 more bytes. */
    private class CountingSource(private val failure: Throwable? = null) : TrafficStatsDataSource {
        var reads = 0

        override fun read(): RawTrafficCounters {
            failure?.let { throw it }
            reads++
            val bytes = reads * 1_000L
            return RawTrafficCounters(bytes, bytes, 0, 0, elapsedRealtimeMillis = reads.toLong())
        }
    }

    private fun TestScope.repository(source: TrafficStatsDataSource) = DefaultTrafficRepository(
        dataSource = source,
        ioDispatcher = StandardTestDispatcher(testScheduler),
        applicationScope = backgroundScope,
    )

    @Test
    fun readsEveryTwoSecondsWhileCollected() = runTest {
        val source = CountingSource()
        val readings = mutableListOf<TrafficCounters>()
        val collector = backgroundScope.launch { repository(source).trafficCounters().collect { readings += it } }
        runCurrent()
        assertEquals("Read at once", 1, source.reads)

        advanceTimeBy(TrafficSampling.INTERVAL_MILLIS - 1)
        runCurrent()
        assertEquals("Not before 2 s", 1, source.reads)

        advanceTimeBy(1)
        runCurrent()
        assertEquals("Again at 2 s", 2, source.reads)
        assertEquals(Fact.Known(ByteCounts(2_000, 2_000)), readings.last().total)
        collector.cancel()
    }

    @Test
    fun twoCollectorsShareOneSamplingLoop() = runTest {
        val source = CountingSource()
        val repository = repository(source)

        val dashboard = backgroundScope.launch { repository.trafficCounters().collect {} }
        val trafficScreen = backgroundScope.launch { repository.trafficCounters().collect {} }
        runCurrent()
        advanceTimeBy(3 * TrafficSampling.INTERVAL_MILLIS)
        runCurrent()

        assertEquals("One read per interval for two collectors", 4, source.reads)

        dashboard.cancel()
        trafficScreen.cancel()
    }

    @Test
    fun samplingStopsWhenTheLastCollectorLeaves() = runTest {
        val source = CountingSource()
        val repository = repository(source)
        val dashboard = backgroundScope.launch { repository.trafficCounters().collect {} }
        val trafficScreen = backgroundScope.launch { repository.trafficCounters().collect {} }
        runCurrent()

        dashboard.cancel()
        advanceTimeBy(TrafficSampling.INTERVAL_MILLIS)
        runCurrent()
        assertEquals("Still sampling for the remaining collector", 2, source.reads)

        trafficScreen.cancel()
        runCurrent()
        val readsWhenStopped = source.reads
        advanceTimeBy(10 * TrafficSampling.INTERVAL_MILLIS)
        runCurrent()

        assertEquals("No read after the last collector left", readsWhenStopped, source.reads)
    }

    @Test
    fun newSessionReadsAgainAndGetsNoStaleValue() = runTest {
        val source = CountingSource()
        val repository = repository(source)

        val first = repository.trafficCounters().first()
        runCurrent()
        val second = repository.trafficCounters().first()

        assertEquals(Fact.Known(ByteCounts(1_000, 1_000)), first.total)
        assertEquals("A fresh read, not the replayed one", Fact.Known(ByteCounts(2_000, 2_000)), second.total)
    }

    @Test
    fun platformErrorReachesTheCollector() = runTest {
        val repository = repository(CountingSource(failure = SecurityException("denied")))

        val error = runCatching { repository.trafficCounters().first() }.exceptionOrNull()

        assertTrue("Error delivered to the collector: $error", error is SecurityException)
    }
}
