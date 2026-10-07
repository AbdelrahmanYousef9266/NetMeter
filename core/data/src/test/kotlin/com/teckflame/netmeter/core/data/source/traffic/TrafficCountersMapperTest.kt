package com.teckflame.netmeter.core.data.source.traffic

import android.net.TrafficStats
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-TRAFFIC-001: raw `TrafficStats` values become domain counters; the SDK's "unsupported" marker is respected. */
class TrafficCountersMapperTest {
    private val unsupported = TrafficStats.UNSUPPORTED.toLong()
    private val notProvided = Fact.Unavailable(UnavailableReason.NotProvided)

    @Test
    fun supportedCountersAreKnown() {
        val counters = TrafficCountersMapper.toDomain(
            RawTrafficCounters(1_000, 200, 300, 40, elapsedRealtimeMillis = 77),
        )

        assertEquals(Fact.Known(ByteCounts(1_000, 200)), counters.total)
        assertEquals(Fact.Known(ByteCounts(300, 40)), counters.mobile)
        assertEquals(77L, counters.elapsedRealtimeMillis)
    }

    @Test
    fun sdkUnsupportedMarkerMeansNotProvided() {
        val counters = TrafficCountersMapper.toDomain(
            RawTrafficCounters(unsupported, unsupported, unsupported, unsupported, elapsedRealtimeMillis = 0),
        )

        assertEquals(notProvided, counters.total)
        assertEquals(notProvided, counters.mobile)
    }

    @Test
    fun oneUnsupportedDirectionMakesTheWholeCounterUnavailable() {
        val counters = TrafficCountersMapper.toDomain(RawTrafficCounters(1_000, 200, 300, unsupported, 0))

        assertEquals(Fact.Known(ByteCounts(1_000, 200)), counters.total)
        assertEquals(notProvided, counters.mobile)
    }

    @Test
    fun sdkUnsupportedValueIsMinusOne() {
        // The mapper treats every negative value as unsupported; this pins the SDK value it was written for.
        assertEquals(-1L, unsupported)
    }
}
