package com.teckflame.netmeter.core.domain.model.traffic

/**
 * Where a viewing session started (FR-TRAFFIC-002: totals since the screen opened). A ViewModel keeps one for as
 * long as its screen lives, so the totals stay right when sampling pauses while the screen is hidden: the
 * counters keep counting from boot, so the session total is the current reading minus the first one.
 */
class TrafficSession {
    internal var start: ByteCounts? = null
}
