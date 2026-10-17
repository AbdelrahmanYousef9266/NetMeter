package com.teckflame.netmeter.core.detection.baseline

import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.MB
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.coverage
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.coveredDaysWithoutAnyRow
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.isSporadic
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.series
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * TC-V09-002, TC-V09-003 (FR-BASELINE-001, -002; OD-090 final): the probe's 11 JVM tests (`BaselineProbeMathTest`,
 * branch `spike/v0.9-probe`) ported unchanged to the product statistic on primitive arrays, then table cases for the
 * final values. Day `n` of the probe is index `n` here; the probe's diagnostics (sporadic, covered days without any
 * row) are test helpers ([BaselineFixtures]), not product code.
 */
class BaselineMathTest {
    private val params = BaselineParameters.FINAL
    private val scratch = BaselineScratch(params.windowDays)

    private fun window(s: BaselineFixtures.Series, day: Int): List<Long> {
        val out = DoubleArray(params.windowDays)
        val count = BaselineMath.window(s.sent, s.valid, day, params, out)
        return (0 until count).map { out[it].toLong() }
    }

    private fun flagged(s: BaselineFixtures.Series, day: Int, p: BaselineParameters = params) =
        BaselineMath.isFlagged(s.sent, s.valid, day, p, BaselineScratch(p.windowDays))

    private fun eligible(s: BaselineFixtures.Series, day: Int) = BaselineMath.isEligible(s.valid, day, params)

    private fun unusual(s: BaselineFixtures.Series, day: Int, p: BaselineParameters = params) =
        BaselineMath.isUnusual(s.sent, s.valid, day, p, BaselineScratch(p.windowDays))

    private fun pairs(range: IntProgression, value: (Int) -> Long) = range.associateWith(value)

    // --- The probe's 11 tests ---

    @Test
    fun medianAndMad() {
        assertEquals(2.0, BaselineMath.median(doubleArrayOf(3.0, 1.0, 2.0), 3), 0.0)
        assertEquals(2.5, BaselineMath.median(doubleArrayOf(4.0, 1.0, 2.0, 3.0), 4), 0.0)
        // |x - 2| = 1, 1, 0, 2, 8 -> median 1
        val deviations = doubleArrayOf(1.0, 3.0, 2.0, 4.0, 10.0).map { abs(it - 2.0) }.toDoubleArray()
        assertEquals(1.0, BaselineMath.median(deviations, 5), 0.0)
    }

    @Test
    fun coveredDayWithoutRowIsZeroAndUncoveredDayIsMissing() {
        val s = series(60, coverage(from = 10, through = 40), mapOf(10 to 3 * MB, 20 to 4 * MB))
        assertEquals(0L, s.value(15)) // covered, no row
        assertEquals(4 * MB, s.value(20))
        assertNull(s.value(41)) // after the copied range
        assertNull(s.value(5)) // before the copied range and the anchor
    }

    @Test
    fun sumsAreAlreadyPerDayAndTheWindowSkipsMissingDays() {
        val s = series(41, CoveredRange(0, 40, 0), pairs(0..30) { 2 * MB })
        // window of day 30: days 2..29 -> 28 covered values
        assertEquals(28, window(s, 30).size)
    }

    @Test
    fun stableAppNeverFlags() {
        val s = series(60, coverage(0, 59), pairs(0..59) { 8 * MB + (it % 3) * MB })
        assertTrue((20..59).none { flagged(s, it) })
    }

    @Test
    fun stepChangeFlagsOnlyWithTwoOfThreeUnusualDays() {
        val quiet = pairs(0..35) { 2 * MB }
        val oneSpike = series(41, coverage(0, 40), quiet + (36 to 60 * MB))
        assertFalse(flagged(oneSpike, 36)) // 1 of 3
        val twoDays = series(41, coverage(0, 40), quiet + mapOf(36 to 60 * MB, 37 to 60 * MB))
        assertTrue(flagged(twoDays, 37)) // 2 of 3
    }

    @Test
    fun sporadicAppWithAWeeklySyncDoesNotFlag() {
        val cov = coverage(0, 59)
        // a row about once a week (20 MB sync), every other day covered and zero
        val s = series(60, cov, pairs(0..59 step 7) { 20 * MB })
        assertTrue(s.isSporadic(cov, 59))
        assertTrue((20..59).none { flagged(s, it) })
    }

    @Test
    fun silentAppThatStartsSendingFlags() {
        val cov = coverage(0, 40)
        // one row at day 0 (anchor), then silent (covered zeros) for 3 weeks+, then 10 MB on days 36 and 37
        val s = series(41, cov, mapOf(0 to 0L, 36 to 10 * MB, 37 to 10 * MB))
        assertTrue(s.isSporadic(cov, 37))
        assertTrue(flagged(s, 37))
    }

    @Test
    fun learningNeedsFourteenCoveredDays() {
        val s = series(41, coverage(0, 40), pairs(0..12) { 2 * MB } + (13 to 50 * MB))
        assertFalse(eligible(s, 13)) // 13 covered days before day 13
        assertTrue(eligible(s, 14))
    }

    @Test
    fun gapLongerThanTheCoveredRangeIsNotCountedAsZero() {
        // Rows exist from day 0, but the copy covers only days 50..59 (10 days): the 50 days before are missing,
        // not zero, so the app never has 14 covered days and is never flagged.
        val s = series(60, CoveredRange(50, 59, 0), pairs(0..59) { 2 * MB } + mapOf(58 to 90 * MB, 59 to 90 * MB))
        assertEquals(9, window(s, 59).size)
        assertFalse(eligible(s, 59))
        assertFalse(flagged(s, 59))
    }

    @Test
    fun coveredDaysWithoutAnyRowAreCounted() {
        assertEquals(7, coveredDaysWithoutAnyRow(coverage(0, 9), setOf(0, 1, 5), 0, 9))
    }

    @Test
    fun minimumDayAndKMatter() {
        val s = series(41, coverage(0, 40), pairs(0..35) { 0L } + mapOf(36 to 4 * MB, 37 to 4 * MB))
        assertFalse(flagged(s, 37)) // below 5 MB
        assertTrue(flagged(s, 37, params.copy(minDayBytes = 3 * MB, k = 2.0)))
    }

    // --- Table cases for the final values (TC-V09-002) ---

    @Test
    fun theFinalValuesAreOd090() {
        assertEquals(BaselineParameters(28, 6.0, 5_000_000, 1_000_000, 0.25, 2, 3, 14), BaselineParameters.FINAL)
        assertEquals(1.4826, BaselineMath.MAD_SCALE, 0.0)
    }

    @Test
    fun thresholdIsMedianPlusKTimesTheLargerOfSigmaAndFloor() {
        // Window 28 × 2 MB: m 2 MB, MAD 0, floor max(0.5 MB, 1 MB) = 1 MB, threshold 2 + 6 × 1 = 8 MB.
        val quiet = pairs(0..27) { 2 * MB }
        fun at(x: Long) = unusual(series(29, coverage(0, 28), quiet + (28 to x)), 28)
        assertFalse(at(8 * MB - 1))
        assertTrue(at(8 * MB))
        assertTrue(at(9 * MB))
    }

    @Test
    fun theFloorIsAQuarterOfTheMedianForLargeMedians() {
        // Window 28 × 40 MB: floor 10 MB, threshold 40 + 6 × 10 = 100 MB.
        val quiet = pairs(0..27) { 40 * MB }
        fun at(x: Long) = unusual(series(29, coverage(0, 28), quiet + (28 to x)), 28)
        assertFalse(at(100 * MB - 1))
        assertTrue(at(100 * MB))
    }

    @Test
    fun sigmaWinsWhenTheMadIsLarge() {
        // 14 × 0 and 14 × 20 MB: m 10 MB, MAD 10 MB, σ 14.826 MB > floor 2.5 MB; threshold 98.956 MB.
        val values = pairs(0..27) { if (it % 2 == 0) 0L else 20 * MB }
        fun at(x: Long) = unusual(series(29, coverage(0, 28), values + (28 to x)), 28)
        assertFalse(at(98_955_000))
        assertTrue(at(98_957_000))
    }

    @Test
    fun theMinimumDayBindsWhenTheThresholdIsLower() {
        // Zeros with k 1: the threshold is 1 MB, so only the 5 MB minimum keeps 4.99 MB from being unusual.
        val loose = params.copy(k = 1.0)
        assertFalse(unusual(series(29, coverage(0, 28), pairs(0..27) { 0L } + (28 to 4_999_999L)), 28, loose))
        assertTrue(unusual(series(29, coverage(0, 28), pairs(0..27) { 0L } + (28 to 5 * MB)), 28, loose))
    }

    @Test
    fun aMissingDayIsNeverUnusual() {
        val s = series(29, coverage(0, 27), pairs(0..28) { if (it == 28) 90 * MB else 0L })
        assertFalse(unusual(s, 28))
    }

    @Test
    fun persistenceCountsTheLastThreeCoveredDaysSkippingMissingOnes() {
        // Days 37 and 39 unusual, day 38 missing: the last three covered days are 39, 37, 36 → 2 of 3.
        val s = series(40, coverage(0, 39), pairs(0..39) { if (it == 37 || it == 39) 60 * MB else 2 * MB })
        val withoutDay38 = BooleanArray(40) { s.valid[it] && it != 38 }
        assertTrue(BaselineMath.isFlagged(s.sent, withoutDay38, 39, params, scratch))
        // Day 38 covered and quiet: the last three are 39, 38, 37 → still 2 of 3.
        assertTrue(BaselineMath.isFlagged(s.sent, s.valid, 39, params, scratch))
        // Only day 39 unusual → 1 of 3.
        val one = series(40, coverage(0, 39), pairs(0..39) { if (it == 39) 60 * MB else 2 * MB })
        assertFalse(BaselineMath.isFlagged(one.sent, one.valid, 39, params, scratch))
    }

    @Test
    fun aMissingEvaluationDayUsesTheLastCoveredDays() {
        // Day 40 not covered; days 38 and 39 unusual: eligible (28 covered days before 40) and 2 of 3 → flagged.
        val s = series(41, coverage(0, 39), pairs(0..40) { if (it == 38 || it == 39) 60 * MB else 2 * MB })
        assertNull(s.value(40))
        assertTrue(flagged(s, 40))
    }

    @Test
    fun theMedianOfAnEmptyWindowIsRefused() {
        assertTrue(runCatching { BaselineMath.median(DoubleArray(1), 0) }.isFailure)
    }
}
