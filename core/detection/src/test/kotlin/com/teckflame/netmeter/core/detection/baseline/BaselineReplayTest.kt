package com.teckflame.netmeter.core.detection.baseline

import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.MB
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.entry
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.pow

/**
 * TC-V09-007 (NFR-TRUST-002 a, OD-094; V0.9 Plan §4.1): 90-day synthetic series, one per pattern, each labelled
 * "should flag" or "should not". Every day from day 30 on is replayed as a scan the next morning through the product
 * path (31-day window, [BaselineHistory.Days.of], [BaselineRuleSet.evaluate]). **Pass:** a "should not" series never
 * gives a B-01 finding; a "should flag" series gives none before its change and one within 3 days of it.
 */
class BaselineReplayTest {
    private val day0 = LocalDate.of(2026, 6, 1)
    private val name = "test.base.replay"

    private data class Pattern(
        val label: String,
        val rows: Map<Int, Long>,
        val shouldFlagFrom: Int? = null,
        val coveredFrom: Int = 0,
        val anchor: Int? = null,
    )

    private fun every(value: (Int) -> Long?): Map<Int, Long> =
        (0 until DAYS).mapNotNull { day -> value(day)?.let { day to it } }.toMap()

    private val patterns = listOf(
        Pattern("stable", every { 8 * MB + (it % 3) * MB }),
        Pattern("weekly rhythm", every { if (it % 7 >= 5) 7 * MB else 4 * MB }),
        Pattern("slow growth", every { (2 * MB * 1.02.pow(it)).toLong() }),
        Pattern("one-day spike", every { if (it == 60) 80 * MB else 3 * MB }),
        Pattern("new app (learning)", every { if (it >= 80) 50 * MB else null }),
        Pattern("long gap", every { if (it in 30..64) null else 4 * MB }),
        Pattern("reinstall, same signer", every { if (it in 50..51) null else 3 * MB }),
        Pattern("signer change (learning again)", every { if (it >= 60) 30 * MB else 3 * MB }, anchor = 60),
        Pattern("sporadic, about 1 day in 7", every { if (it % 7 == 3) 4 * MB else null }),
        Pattern("sporadic, weekly 20 MB sync", every { if (it % 7 == 3) 20 * MB else null }),
        Pattern("missing days outside the copied range", silentThenTen(), coveredFrom = 50),
        Pattern("two-day spike after quiet use", every { if (it in 60..61) 80 * MB else 3 * MB }, shouldFlagFrom = 60),
        Pattern("step change", every { if (it >= 60) 30 * MB else 3 * MB }, shouldFlagFrom = 60),
        Pattern("silent 3 weeks, then 10 MB on 2 of 3 days", silentThenTen(), shouldFlagFrom = 60),
        Pattern("zero days inside the copied range", silentThenTen(), shouldFlagFrom = 60),
    )

    /** A row on day 0 only, silent (covered zeros) until day 60, then 10 MB on days 60 and 62. */
    private fun silentThenTen() = mapOf(0 to 0L, 60 to 10 * MB, 62 to 10 * MB)

    @Test
    fun everyPatternMeetsItsLabel() {
        val flagged = patterns.associate { it.label to flaggedDays(it) }
        patterns.forEach { pattern ->
            val days = flagged.getValue(pattern.label)
            val change = pattern.shouldFlagFrom
            if (change == null) {
                assertEquals("${pattern.label} must not flag", emptyList<Int>(), days)
            } else {
                assertTrue("${pattern.label} flagged before its change: $days", days.none { it < change })
                assertTrue("${pattern.label} not flagged within 3 days: $days", days.any { it in change..change + 2 })
            }
        }
        println("[replay] " + patterns.joinToString { "${it.label}=${flagged.getValue(it.label).size}" })
    }

    @Test
    fun zeroDaysLowerTheMedianMissingDaysDoNotCount() {
        // 6 MB on even days, no row on odd days: covered odd days are zeros (median 3 MB); missing ones don't count.
        val sent = LongArray(29) { if (it % 2 == 0) 6 * MB else 0L }
        val zeros = BooleanArray(29) { true }
        val missing = BooleanArray(29) { it % 2 == 0 }
        val params = BaselineParameters.FINAL
        fun median(valid: BooleanArray): Double {
            val out = DoubleArray(params.windowDays)
            return BaselineMath.median(out, BaselineMath.window(sent, valid, 28, params, out))
        }
        assertEquals(3.0 * MB, median(zeros), 0.0)
        assertEquals(6.0 * MB, median(missing), 0.0)
    }

    /** The evaluation days (indices) on which a scan the next morning gives B-01. */
    private fun flaggedDays(pattern: Pattern): List<Int> {
        val firstRow = pattern.rows.keys.min().toLong()
        val covered = CoveredRange(epoch(pattern.coveredFrom), epoch(DAYS - 1), epoch(0) + firstRow)
        return (30 until DAYS).filter { evaluation ->
            val window = BaselineWindow.before(day0.plusDays(evaluation + 1L), ZoneId.of("UTC"))
            val rows = pattern.rows.filterKeys { it in evaluation - 30..evaluation }
                .map { (day, sent) -> AppDaySent(name, epoch(day), sent) }
            val history = BaselineHistory.Days.of(window, rows, mapOf(name to epoch(0) + firstRow))
            val anchors = pattern.anchor?.let { mapOf(name to epoch(it)) }.orEmpty()
            BaselineRuleSet.evaluate(listOf(entry(name)), history, covered, BaselineFixtures.at, anchors)
                .findings.isNotEmpty()
        }
    }

    private fun epoch(day: Int): Long = day0.toEpochDay() + day

    private companion object {
        const val DAYS = 90
    }
}
