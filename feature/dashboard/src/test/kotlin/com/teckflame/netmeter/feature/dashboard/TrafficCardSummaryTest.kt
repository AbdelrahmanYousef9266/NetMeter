package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate
import com.teckflame.netmeter.core.domain.model.traffic.LiveTraffic
import com.teckflame.netmeter.core.domain.model.traffic.TrafficRates
import org.junit.Assert.assertEquals
import org.junit.Test

/** TC-V03-008 (FR-DASH-006): the Traffic card shows the total live rate, "Measuring…", or "Not provided". */
class TrafficCardSummaryTest {
    @Test
    fun liveTrafficMapsToTheCardSummary() {
        val rates = TrafficRates(
            total = ByteRate(1_200_000.0, 80_000.0),
            mobile = Fact.Known(ByteRate(0.0, 0.0)),
            otherNetworks = Fact.Known(ByteRate(1_200_000.0, 80_000.0)),
        )

        assertEquals(TrafficCardSummary.Measuring, LiveTraffic.Measuring(ByteCounts.ZERO).toCardSummary())
        assertEquals(
            TrafficCardSummary.Live(1_200_000.0, 80_000.0),
            LiveTraffic.Live(rates, ByteCounts.ZERO).toCardSummary(),
        )
        assertEquals(TrafficCardSummary.NotProvided, LiveTraffic.NotProvided.toCardSummary())
    }
}
