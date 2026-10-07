package com.teckflame.netmeter.core.domain.time

import java.time.Instant
import java.time.ZoneId

/**
 * Time for the domain and data layers (Testing Strategy: deterministic time). Implemented in `:core:data`;
 * tests use a fake.
 */
interface Clock {
    /** Milliseconds since boot, including deep sleep. Monotonic: use it to measure intervals. */
    fun elapsedRealtimeMillis(): Long

    /** The current wall-clock time. Use it for calendar ranges such as "today". */
    fun now(): Instant

    /** The device's current time zone. */
    fun zone(): ZoneId
}
