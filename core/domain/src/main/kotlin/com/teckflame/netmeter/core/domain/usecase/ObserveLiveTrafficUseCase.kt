package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate
import com.teckflame.netmeter.core.domain.model.traffic.LiveTraffic
import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters
import com.teckflame.netmeter.core.domain.model.traffic.TrafficRates
import com.teckflame.netmeter.core.domain.model.traffic.TrafficSession
import com.teckflame.netmeter.core.domain.repository.TrafficRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/**
 * Live device-wide rates and session totals (FR-TRAFFIC-001, -002, NFR-PERF-003 method a).
 *
 * Logic (ADR-0002 amendment):
 * - **Rate** = byte difference ÷ elapsed time between two consecutive readings, using the reading times (not the
 *   nominal interval). Identical readings give a rate of 0: with the 2 s interval they mean no traffic, because
 *   the Android 15+ `TrafficStats` cache expires after 1 s (RISK-025).
 * - **First reading** of a collection: [LiveTraffic.Measuring].
 * - **Unusable pairs** (time not moving forward, or a counter going down) give no rate, and the next reading is
 *   compared with this one. `TrafficStats` documents its counters as increasing monotonically, so this only
 *   guards against platform anomalies.
 * - **Session** = current reading − first reading of the [TrafficSession], so it stays right across pauses.
 * - **Mobile / other networks:** mobile from the mobile counters; other = total − mobile, never below 0. Both are
 *   unavailable when the device has no mobile counters.
 * - **No total counters:** [LiveTraffic.NotProvided].
 */
class ObserveLiveTrafficUseCase @Inject constructor(private val trafficRepository: TrafficRepository) {
    operator fun invoke(session: TrafficSession = TrafficSession()): Flow<LiveTraffic> = flow {
        var previous: TrafficCounters? = null
        trafficRepository.trafficCounters().collect { current ->
            val total = current.total.valueOrNull()
            if (total == null) {
                previous = null
                emit(LiveTraffic.NotProvided)
            } else {
                val start = session.start ?: total.also { session.start = it }
                val sessionTotals = nonNegative(total - start)
                val rates = previous?.let { rates(it, current) }
                val state = if (rates == null) {
                    LiveTraffic.Measuring(sessionTotals)
                } else {
                    LiveTraffic.Live(rates, sessionTotals)
                }
                emit(state)
                previous = current
            }
        }
    }

    private fun rates(previous: TrafficCounters, current: TrafficCounters): TrafficRates? {
        val elapsedMillis = current.elapsedRealtimeMillis - previous.elapsedRealtimeMillis
        val totalDelta = delta(previous.total, current.total)
        if (elapsedMillis <= 0 || totalDelta == null) return null

        val mobileDelta = delta(previous.mobile, current.mobile)
        val mobileRate: Fact<ByteRate> = mobileDelta?.let { Fact.Known(rate(it, elapsedMillis)) } ?: MOBILE_UNAVAILABLE
        val otherRate: Fact<ByteRate> =
            mobileDelta?.let { Fact.Known(rate(nonNegative(totalDelta - it), elapsedMillis)) } ?: MOBILE_UNAVAILABLE
        return TrafficRates(total = rate(totalDelta, elapsedMillis), mobile = mobileRate, otherNetworks = otherRate)
    }

    /** The increase between two readings, or null if either is missing or a counter went down. */
    private fun delta(previous: Fact<ByteCounts>, current: Fact<ByteCounts>): ByteCounts? {
        val before = previous.valueOrNull()
        val now = current.valueOrNull()
        if (before == null || now == null) return null
        return (now - before).takeIf { it.downloadBytes >= 0 && it.uploadBytes >= 0 }
    }

    private fun rate(bytes: ByteCounts, elapsedMillis: Long) = ByteRate(
        downloadBytesPerSecond = bytes.downloadBytes * MILLIS_PER_SECOND / elapsedMillis,
        uploadBytesPerSecond = bytes.uploadBytes * MILLIS_PER_SECOND / elapsedMillis,
    )

    private fun nonNegative(bytes: ByteCounts) =
        ByteCounts(bytes.downloadBytes.coerceAtLeast(0), bytes.uploadBytes.coerceAtLeast(0))

    private fun <T> Fact<T>.valueOrNull(): T? = (this as? Fact.Known)?.value

    private companion object {
        const val MILLIS_PER_SECOND = 1_000.0
        val MOBILE_UNAVAILABLE = Fact.Unavailable(UnavailableReason.NotProvided)
    }
}
