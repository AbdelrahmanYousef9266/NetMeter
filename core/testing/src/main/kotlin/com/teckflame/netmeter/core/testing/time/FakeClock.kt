package com.teckflame.netmeter.core.testing.time

import com.teckflame.netmeter.core.domain.time.Clock
import java.time.Instant
import java.time.ZoneId

/** A [Clock] that tests set by hand. Starts at 2026-10-06 12:00 UTC, 1 000 000 ms after boot. */
class FakeClock(
    var now: Instant = Instant.parse("2026-10-06T12:00:00Z"),
    var zone: ZoneId = ZoneId.of("UTC"),
    var elapsedRealtimeMillis: Long = 1_000_000,
) : Clock {
    override fun elapsedRealtimeMillis(): Long = elapsedRealtimeMillis

    override fun now(): Instant = now

    override fun zone(): ZoneId = zone
}
