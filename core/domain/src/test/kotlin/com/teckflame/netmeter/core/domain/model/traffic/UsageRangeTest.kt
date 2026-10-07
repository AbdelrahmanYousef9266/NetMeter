package com.teckflame.netmeter.core.domain.model.traffic

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** TC-V03-002 (FR-TRAFFIC-003): "Today" and "Last 24 hours" in the device time zone, including DST changes. */
class UsageRangeTest {
    private val newYork = ZoneId.of("America/New_York")

    private fun length(interval: TimeInterval) = Duration.between(interval.start, interval.end)

    @Test
    fun todayStartsAtLocalMidnight() {
        val now = Instant.parse("2026-10-06T16:30:00Z") // 12:30 in New York (UTC−4)

        val interval = UsageRange.TODAY.interval(now, newYork)

        assertEquals(Instant.parse("2026-10-06T04:00:00Z"), interval.start)
        assertEquals(now, interval.end)
    }

    @Test
    fun todayDependsOnTheTimeZone() {
        val now = Instant.parse("2026-10-06T02:00:00Z")

        // Still 5 October in New York, already 6 October in Tokyo.
        assertEquals(Instant.parse("2026-10-05T04:00:00Z"), UsageRange.TODAY.interval(now, newYork).start)
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals(Instant.parse("2026-10-05T15:00:00Z"), UsageRange.TODAY.interval(now, tokyo).start)
    }

    @Test
    fun todayIsShorterOnTheDayClocksGoForward() {
        // 8 March 2026: New York moves from UTC−5 to UTC−4 at 02:00. Noon local time is 16:00 UTC.
        val interval = UsageRange.TODAY.interval(Instant.parse("2026-03-08T16:00:00Z"), newYork)

        assertEquals(Instant.parse("2026-03-08T05:00:00Z"), interval.start)
        assertEquals(Duration.ofHours(11), length(interval))
    }

    @Test
    fun todayIsLongerOnTheDayClocksGoBack() {
        // 1 November 2026: New York moves from UTC−4 to UTC−5 at 02:00. Noon local time is 17:00 UTC.
        val interval = UsageRange.TODAY.interval(Instant.parse("2026-11-01T17:00:00Z"), newYork)

        assertEquals(Instant.parse("2026-11-01T04:00:00Z"), interval.start)
        assertEquals(Duration.ofHours(13), length(interval))
    }

    @Test
    fun last24HoursIsAlwaysExactly24Hours() {
        listOf("2026-03-08T16:00:00Z", "2026-11-01T17:00:00Z", "2026-10-06T00:00:00Z").forEach {
            val interval = UsageRange.LAST_24_HOURS.interval(Instant.parse(it), newYork)

            assertEquals(it, Duration.ofHours(24), length(interval))
            assertEquals(it, Instant.parse(it), interval.end)
        }
    }
}
