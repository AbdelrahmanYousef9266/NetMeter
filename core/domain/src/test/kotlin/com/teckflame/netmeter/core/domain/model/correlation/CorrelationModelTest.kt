package com.teckflame.netmeter.core.domain.model.correlation

import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * V0.7 step 8 (TC-V07-006, plan §3.3): "the last 7 complete stored days" is the 7 calendar days before today in the
 * phone's zone, with real day lengths; the stored history is reduced to background bytes sent per package and day,
 * Wi-Fi and mobile added, category rows and days outside the window left out.
 */
class CorrelationModelTest {
    private val zone = ZoneId.of("Europe/Berlin")

    @Test
    fun theWindowIsTheSevenDaysBeforeTodayWithRealDayLengths() {
        // 25 October 2026 has 25 hours in Berlin (summer time ends).
        val window = CorrelationWindow.before(LocalDate.of(2026, 10, 27), zone)
        assertEquals((20..26).map { LocalDate.of(2026, 10, it) }, window.days)
        assertEquals(LocalDate.of(2026, 10, 20), window.from)
        assertEquals(LocalDate.of(2026, 10, 27), window.toExclusive)
        assertEquals(Duration.ofHours(7 * 24 + 1), Duration.between(window.start, window.end))
        assertEquals(LocalDate.of(2026, 10, 27).atStartOfDay(zone).toInstant(), window.end)
    }

    @Test
    fun aWindowAlwaysHasSevenDays() {
        val window = CorrelationWindow.before(LocalDate.of(2026, 10, 12), zone)
        val refused = runCatching { window.copy(days = window.days.drop(1)) }.exceptionOrNull()
        assertTrue(refused is IllegalArgumentException)
    }

    @Test
    fun theHistoryIsReducedToBytesSentPerPackageAndStoredDay() {
        val window = CorrelationWindow.before(LocalDate.of(2026, 10, 12), zone)
        val first = window.from
        val rows = listOf(
            row(AppKey.Package("test.app.a"), first, UsageNetwork.WIFI, sent = 3, received = 100),
            row(AppKey.Package("test.app.a"), first, UsageNetwork.MOBILE, sent = 4, received = 100),
            row(AppKey.Category(AppCategory.SYSTEM_COMPONENT), first.plusDays(1), UsageNetwork.WIFI, sent = 99),
            row(AppKey.Category(AppCategory.NOT_VISIBLE), first.plusDays(2), UsageNetwork.WIFI, sent = 99),
            row(AppKey.Package("test.app.a"), window.toExclusive, UsageNetwork.WIFI, sent = 99),
            row(AppKey.Package("test.app.a"), first.minusDays(1), UsageNetwork.WIFI, sent = 99),
        )

        val days = BackgroundHistory.Days.of(window, rows)

        assertEquals(mapOf("test.app.a" to mapOf(first to 7L)), days.sent)
        val stored = setOf(first, first.plusDays(1), first.plusDays(2))
        assertEquals("days with category rows are stored days", stored, days.storedDays)
        assertEquals(window, days.window)
    }

    private fun row(key: AppKey, day: LocalDate, network: UsageNetwork, sent: Long, received: Long = 0) =
        DailyAppUsage(day, key, network, foreground = ByteCounts(1_000, 1_000), background = ByteCounts(received, sent))
}
