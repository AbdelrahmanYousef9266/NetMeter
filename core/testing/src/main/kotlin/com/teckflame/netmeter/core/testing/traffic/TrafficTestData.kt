package com.teckflame.netmeter.core.testing.traffic

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters

/** Builders for traffic test data. */
object TrafficTestData {
    /** A reading with known total and mobile counters (download, upload) at [atMillis] after boot. */
    fun counters(atMillis: Long, totalDown: Long, totalUp: Long, mobileDown: Long = 0, mobileUp: Long = 0) =
        TrafficCounters(
            total = Fact.Known(ByteCounts(totalDown, totalUp)),
            mobile = Fact.Known(ByteCounts(mobileDown, mobileUp)),
            elapsedRealtimeMillis = atMillis,
        )

    /** A reading from a device without mobile counters. */
    fun withoutMobile(atMillis: Long, totalDown: Long, totalUp: Long) = TrafficCounters(
        total = Fact.Known(ByteCounts(totalDown, totalUp)),
        mobile = Fact.Unavailable(UnavailableReason.NotProvided),
        elapsedRealtimeMillis = atMillis,
    )

    /** A reading from a device that provides no counters at all. */
    fun unsupported(atMillis: Long) = TrafficCounters(
        total = Fact.Unavailable(UnavailableReason.NotProvided),
        mobile = Fact.Unavailable(UnavailableReason.NotProvided),
        elapsedRealtimeMillis = atMillis,
    )
}
