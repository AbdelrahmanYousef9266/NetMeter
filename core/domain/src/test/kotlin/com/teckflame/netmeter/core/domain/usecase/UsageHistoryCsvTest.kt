package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

/** TC-V04-010: CSV content, RFC 4180 quoting, formula-injection guard, UTF-8 (FR-TRAFFIC-008, OD-035). */
class UsageHistoryCsvTest {
    private val day = LocalDate.of(2026, 10, 6)

    private fun app(key: AppKey, network: UsageNetwork = UsageNetwork.WIFI) =
        DailyAppUsage(day, key, network, foreground = ByteCounts(1_234_567, 89), background = ByteCounts(10, 2))

    private fun csv(
        apps: List<DailyAppUsage>,
        device: List<DailyDeviceUsage> = emptyList(),
        names: Map<AppKey, String>,
    ): String = UsageHistoryCsv.build(apps, device) { names.getValue(it) }

    private fun lines(text: String) = text.split("\r\n").dropLast(1)

    @Test
    fun headerAndPlainIntegerRows() {
        val browser = AppKey.Package("com.example.browser")
        val text = csv(
            apps = listOf(app(browser)),
            device = listOf(DailyDeviceUsage(day, UsageNetwork.MOBILE, ByteCounts(5_000_000_000, 7))),
            names = mapOf(browser to "Browser"),
        )

        assertEquals(
            listOf(
                "date,app,package,network,received_bytes,sent_bytes,foreground_received_bytes,foreground_sent_bytes," +
                    "background_received_bytes,background_sent_bytes",
                "2026-10-06,Whole device,,mobile,5000000000,7,,,,",
                "2026-10-06,Browser,com.example.browser,wifi,1234577,91,1234567,89,10,2",
            ),
            lines(text),
        )
        assertFalse("CRLF line endings only", text.replace("\r\n", "").contains('\n'))
    }

    @Test
    fun categoriesHaveNoPackageAndNoUid() {
        val system = AppKey.Category(AppCategory.SYSTEM_COMPONENT)

        val row = lines(csv(listOf(app(system)), names = mapOf(system to "System component")))[1]

        assertEquals("2026-10-06,System component,,wifi,1234577,91,1234567,89,10,2", row)
        assertEquals(UsageHistoryCsv.HEADER.size, row.split(",").size)
    }

    @Test
    fun rfc4180QuotesCommasQuotesAndNewlines() {
        assertEquals("\"Maps, offline\"", UsageHistoryCsv.quoted("Maps, offline"))
        assertEquals("\"The \"\"Best\"\" app\"", UsageHistoryCsv.quoted("The \"Best\" app"))
        assertEquals("\"Line one\nline two\"", UsageHistoryCsv.quoted("Line one\nline two"))
        assertEquals("\"Carriage\rreturn\"", UsageHistoryCsv.quoted("Carriage\rreturn"))
        assertEquals("Plain", UsageHistoryCsv.quoted("Plain"))
    }

    @Test
    fun formulaInjectionGuardForEveryDangerousStart() {
        listOf("=SUM(A1)", "+1", "-1", "@cmd", "\tTab", "\rReturn").forEach { value ->
            assertEquals(value, "'$value", UsageHistoryCsv.text(value))
        }
        assertEquals("Normal app", UsageHistoryCsv.text("Normal app"))
        assertEquals("", UsageHistoryCsv.text(""))
    }

    @Test
    fun guardedAndQuotedTogetherInARow() {
        val evil = AppKey.Package("com.example.evil")

        val row = lines(csv(listOf(app(evil)), names = mapOf(evil to "=HYPERLINK(\"http://x\",\"a\")")))[1]

        assertEquals(
            "2026-10-06,\"'=HYPERLINK(\"\"http://x\"\",\"\"a\"\")\",com.example.evil,wifi,1234577,91,1234567,89,10,2",
            row,
        )
    }

    @Test
    fun unicodeNamesSurviveUtf8() {
        val app = AppKey.Package("com.example.cafe")
        val name = "Café ✓ 日本語"

        val text = csv(listOf(app(app)), names = mapOf(app to name))

        val roundTrip = String(text.toByteArray(Charsets.UTF_8), Charsets.UTF_8)
        assertEquals(text, roundTrip)
        assertEquals(name, lines(roundTrip)[1].split(",")[1])
    }

    @Test
    fun rowsAreOrderedByDayWithTheWholeDeviceFirst() {
        val a = AppKey.Package("a")
        val next = day.plusDays(1)
        val text = csv(
            apps = listOf(app(a).copy(day = next), app(a)),
            device = listOf(DailyDeviceUsage(next, UsageNetwork.WIFI, ByteCounts(1, 1))),
            names = mapOf(a to "A"),
        )

        assertEquals(
            listOf("2026-10-06,A", "2026-10-07,Whole device", "2026-10-07,A"),
            lines(text).drop(1).map { it.split(",").take(2).joinToString(",") },
        )
    }

    @Test
    fun exportUseCaseWritesEveryStoredDay() = runTest {
        val history = FakeUsageHistoryRepository()
        val a = AppKey.Package("a")
        history.replaceDay(DayRecord(day, listOf(app(a)), emptyList()))
        history.replaceDay(DayRecord(day.minusDays(40), listOf(app(a).copy(day = day.minusDays(40))), emptyList()))

        val export = ExportUsageHistoryUseCase(history)
        val text = export { "A" }

        assertEquals(listOf("2026-08-27", "2026-10-06"), lines(text).drop(1).map { it.substringBefore(",") })
    }

    /** Names are looked up once per app (a label lookup per row would be slow), then used for every row. */
    @Test
    fun exportUseCaseLooksUpEachNameOnce() = runTest {
        val history = FakeUsageHistoryRepository()
        val a = AppKey.Package("a")
        val removed = AppKey.Category(AppCategory.REMOVED_APP)
        history.replaceDay(DayRecord(day, listOf(app(a), app(removed)), emptyList()))
        history.replaceDay(DayRecord(day.minusDays(1), listOf(app(a).copy(day = day.minusDays(1))), emptyList()))
        val lookups = mutableListOf<AppKey>()

        val text = ExportUsageHistoryUseCase(history).invoke { key ->
            lookups += key
            if (key == a) "Browser" else "Removed app"
        }

        assertEquals(2, lookups.size)
        assertEquals(setOf(a, removed), lookups.toSet())
        assertEquals(listOf("Browser", "Browser", "Removed app"), lines(text).drop(1).map { it.split(",")[1] })
    }
}
