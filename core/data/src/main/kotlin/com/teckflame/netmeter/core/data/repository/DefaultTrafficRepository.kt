package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.di.ApplicationScope
import com.teckflame.netmeter.core.data.source.traffic.TrafficCountersMapper
import com.teckflame.netmeter.core.data.source.traffic.TrafficStatsDataSource
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters
import com.teckflame.netmeter.core.domain.model.traffic.TrafficSampling
import com.teckflame.netmeter.core.domain.repository.TrafficRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [TrafficRepository] over `TrafficStats` (FR-TRAFFIC-001, -002, FR-DASH-006). Nothing is stored or logged (DC-2).
 *
 * **One sampling loop for all collectors.** The loop reads the counters, then waits
 * [TrafficSampling.INTERVAL_MILLIS] (2 s, OD-024), and is shared with [sharedWhileCollected]: it starts when the
 * dashboard card or the Traffic screen starts collecting and stops as soon as neither does, so nothing is read
 * while no screen shows live traffic (NFR-BATTERY-001). No alarm, job, service, or callback is involved.
 */
@Singleton
internal class DefaultTrafficRepository @Inject constructor(
    dataSource: TrafficStatsDataSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) : TrafficRepository {
    private val counters: Flow<TrafficCounters> = flow {
        while (true) {
            emit(TrafficCountersMapper.toDomain(dataSource.read()))
            delay(TrafficSampling.INTERVAL_MILLIS)
        }
    }.sharedWhileCollected(applicationScope, ioDispatcher)

    override fun trafficCounters(): Flow<TrafficCounters> = counters
}
