package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.traffic.TrafficCounters
import kotlinx.coroutines.flow.Flow

/**
 * Device-wide traffic counters. Implemented in `:core:data`. Android is read only while the flow is collected,
 * every `TrafficSampling.INTERVAL_MILLIS`, and reading stops when collection stops (NFR-BATTERY-001).
 */
interface TrafficRepository {
    fun trafficCounters(): Flow<TrafficCounters>
}
