package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.database.AppDailyUsageEntity
import com.teckflame.netmeter.core.database.DeviceDailyUsageEntity
import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Stored-row mapping for the history database (OD-038): keys, networks, days, and bytes round-trip exactly. */
class HistoryMappersTest {
    private val day = LocalDate.of(2026, 10, 6)

    @Test
    fun appKeysRoundTrip() {
        val keys = listOf(AppKey.Package("com.example.browser")) + AppCategory.entries.map(AppKey::Category)
        keys.forEach { key -> assertEquals(key, HistoryMappers.appKey(HistoryMappers.appKey(key))) }
        assertEquals("pkg:com.example.browser", HistoryMappers.appKey(AppKey.Package("com.example.browser")))
        assertEquals("cat:REMOVED_APP", HistoryMappers.appKey(AppKey.Category(AppCategory.REMOVED_APP)))
    }

    @Test
    fun unreadableKeysAndNetworksAreRejected() {
        assertNull(HistoryMappers.appKey("uid:10123"))
        assertNull(HistoryMappers.appKey("pkg:"))
        assertNull(HistoryMappers.appKey("cat:UNKNOWN"))
        assertNull(HistoryMappers.network(7))
        assertNull(HistoryMappers.toDomain(AppDailyUsageEntity(1, "bad", 0, 1, 1, 1, 1)))
        assertNull(HistoryMappers.toDomain(DeviceDailyUsageEntity(1, 9, 1, 1)))
    }

    @Test
    fun appRowRoundTrips() {
        val row = DailyAppUsage(
            day = day,
            app = AppKey.Package("com.example.browser"),
            network = UsageNetwork.MOBILE,
            foreground = ByteCounts(5_000_000_000, 12),
            background = ByteCounts(7, 8),
        )

        val entity = HistoryMappers.toEntity(row)

        val expected = AppDailyUsageEntity(day.toEpochDay(), "pkg:com.example.browser", 1, 5_000_000_000, 12, 7, 8)
        assertEquals(expected, entity)
        assertEquals(row, HistoryMappers.toDomain(entity))
    }

    @Test
    fun deviceRowRoundTrips() {
        val row = DailyDeviceUsage(day, UsageNetwork.WIFI, ByteCounts(100, 200))

        val entity = HistoryMappers.toEntity(row)

        assertEquals(DeviceDailyUsageEntity(day.toEpochDay(), 0, 100, 200), entity)
        assertEquals(row, HistoryMappers.toDomain(entity))
    }
}
