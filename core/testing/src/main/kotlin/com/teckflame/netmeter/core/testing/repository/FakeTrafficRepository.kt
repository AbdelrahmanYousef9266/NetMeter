package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters
import com.teckflame.netmeter.core.domain.repository.TrafficRepository
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Test double for [TrafficRepository]. Emits nothing until a test sends a reading. [subscribers] lets lifecycle
 * tests check that collection has stopped, the way the real repository stops sampling.
 */
class FakeTrafficRepository : TrafficRepository {
    private val counters = MutableSharedFlow<TrafficCounters>(
        replay = 1,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Number of current collectors. */
    val subscribers: StateFlow<Int> = counters.subscriptionCount

    override fun trafficCounters(): Flow<TrafficCounters> = counters

    fun send(reading: TrafficCounters) {
        counters.tryEmit(reading)
    }
}
