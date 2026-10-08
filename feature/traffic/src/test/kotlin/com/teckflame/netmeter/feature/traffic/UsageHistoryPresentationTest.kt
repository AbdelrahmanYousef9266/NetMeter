package com.teckflame.netmeter.feature.traffic

import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.history.HistoryReport
import com.teckflame.netmeter.core.domain.model.history.HistoryRow
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageSplit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** UI-SCR-022 presentation: report to screen content (honest labels, navigation limits). */
class UsageHistoryPresentationTest {
    private val yesterday = LocalDate.of(2026, 10, 6)

    private fun report(
        from: LocalDate,
        toExclusive: LocalDate,
        first: LocalDate?,
        rows: List<HistoryRow> = emptyList(),
    ) = HistoryReport(
        period = HistoryPeriod.WEEK,
        from = from,
        toExclusive = toExclusive,
        rows = rows,
        wifi = ByteCounts(10, 1),
        mobile = ByteCounts.ZERO,
        daysWithData = if (rows.isEmpty()) 0 else 1,
        firstStoredDay = first,
    )

    @Test
    fun noStoredDayMeansNoHistoryYet() {
        assertEquals(
            UsageHistoryContent.NoHistoryYet,
            report(LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 12), first = null).toContent(yesterday),
        )
    }

    @Test
    fun navigationLimits() {
        val latest = report(LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 12), first = LocalDate.of(2026, 9, 1))
            .toContent(yesterday) as UsageHistoryContent.Report
        assertTrue(latest.canGoBack)
        assertFalse(latest.canGoForward)

        val earliest = report(LocalDate.of(2026, 8, 31), LocalDate.of(2026, 9, 7), first = LocalDate.of(2026, 9, 1))
            .toContent(yesterday) as UsageHistoryContent.Report
        assertFalse(earliest.canGoBack)
        assertTrue(earliest.canGoForward)
        assertFalse(earliest.hasData)
    }

    @Test
    fun packagesAreNamedLaterAndCategoriesGetHonestLabels() {
        val split = UsageSplit(wifiForeground = ByteCounts(100, 10), mobileBackground = ByteCounts(5, 0))
        val rows = listOf(
            HistoryRow(AppKey.Package("com.example.browser"), split),
            HistoryRow(AppKey.Category(AppCategory.TETHERING), split),
        )

        val content = report(LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 12), LocalDate.of(2026, 9, 1), rows)
            .toContent(yesterday) as UsageHistoryContent.Report

        val browser = content.rows[0]
        assertEquals(RowTitle.Package("com.example.browser"), browser.title)
        assertEquals("com.example.browser", browser.packageName)
        assertEquals(115L, browser.totalBytes)
        assertEquals(110L, browser.wifiBytes)
        assertEquals(5L, browser.backgroundBytes)
        assertEquals(RowTitle.Label(R.string.feature_traffic_identity_tethering), content.rows[1].title)
        assertEquals(null, content.rows[1].packageName)
        assertTrue(content.hasData)
    }
}
