package com.teckflame.netmeter.core.data.source.traffic

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters

/** Converts raw `TrafficStats` readings into domain counters (FR-TRAFFIC-001). Pure Kotlin, JVM-tested. */
internal object TrafficCountersMapper {
    fun toDomain(raw: RawTrafficCounters) = TrafficCounters(
        total = counts(raw.totalRxBytes, raw.totalTxBytes),
        mobile = counts(raw.mobileRxBytes, raw.mobileTxBytes),
        elapsedRealtimeMillis = raw.elapsedRealtimeMillis,
    )

    /**
     * Both directions must be supported. Android reports a missing counter as `TrafficStats.UNSUPPORTED` (-1);
     * any negative value is treated the same way. TrafficCountersMapperTest uses the SDK constant.
     */
    private fun counts(rx: Long, tx: Long): Fact<ByteCounts> = if (rx < 0 || tx < 0) {
        Fact.Unavailable(UnavailableReason.NotProvided)
    } else {
        Fact.Known(ByteCounts(downloadBytes = rx, uploadBytes = tx))
    }
}
