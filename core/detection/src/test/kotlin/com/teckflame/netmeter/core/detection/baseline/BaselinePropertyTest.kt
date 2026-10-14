package com.teckflame.netmeter.core.detection.baseline

import com.teckflame.netmeter.core.detection.EngineProperties.forAll
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.MB
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/**
 * TC-V09-002 properties (seeded, no library; a failure names the seed and case): the product statistic on primitive
 * arrays equals the probe's boxed form ([Reference], `BaselineProbeMath` with its days as indices) on every day of
 * generated series; the threshold is never below the median; adding a spike moves the median at most one rank; the
 * order of the window's days doesn't matter.
 */
class BaselinePropertyTest {
    private val params = BaselineParameters.FINAL

    @Test
    fun theArrayStatisticEqualsTheProbesBoxedForm() = forAll("probe equivalence") { random, case ->
        val s = generated(random)
        val reference = Reference(s, params)
        val scratch = BaselineScratch(params.windowDays)
        for (day in s.sent.indices) {
            val label = "case $case day $day"
            assertEquals("eligible, $label", reference.isEligible(day), BaselineMath.isEligible(s.valid, day, params))
            val unusual = BaselineMath.isUnusual(s.sent, s.valid, day, params, scratch)
            assertEquals("unusual, $label", reference.isUnusual(day), unusual)
            val flagged = BaselineMath.isFlagged(s.sent, s.valid, day, params, scratch)
            assertEquals("flagged, $label", reference.isFlagged(day), flagged)
        }
    }

    @Test
    fun theThresholdIsNeverBelowTheMedian() = forAll("threshold above median") { random, _ ->
        val s = generated(random)
        val reference = Reference(s, params)
        val scratch = BaselineScratch(params.windowDays)
        for (day in s.sent.indices) {
            if (!BaselineMath.isUnusual(s.sent, s.valid, day, params, scratch)) continue
            val window = reference.window(day).map(Long::toDouble)
            assertTrue(s.sent[day] >= params.minDayBytes)
            assertTrue(s.sent[day] >= Reference.median(window) + params.floorBytes * params.k)
        }
    }

    @Test
    fun aSpikeMovesTheMedianAtMostOneRank() = forAll("median rank") { random, _ ->
        val n = random.nextInt(2, 29)
        val values = DoubleArray(n) { random.nextLong(0, 30 * MB).toDouble() }
        val sorted = values.sorted()
        val before = BaselineMath.median(values.copyOf(), n)
        val spiked = values.copyOf(n + 1).also { it[n] = 1_000.0 * MB }
        val after = BaselineMath.median(spiked, n + 1)
        assertTrue("$after >= $before", after >= before)
        assertTrue("$after <= ${sorted[(n + 1) / 2]}", after <= sorted[(n + 1) / 2])
    }

    @Test
    fun theOrderOfTheWindowDaysDoesNotMatter() = forAll("order") { random, _ ->
        val s = generated(random)
        val day = s.sent.size - 1
        val start = max(0, day - params.windowDays)
        val shuffled = s.sent.copyOf()
        val valid = s.valid.copyOf()
        val indices = (start until day).shuffled(random)
        (start until day).forEachIndexed { position, index ->
            shuffled[index] = s.sent[indices[position]]
            valid[index] = s.valid[indices[position]]
        }
        val scratch = BaselineScratch(params.windowDays)
        assertEquals(
            BaselineMath.isUnusual(s.sent, s.valid, day, params, scratch),
            BaselineMath.isUnusual(shuffled, valid, day, params, scratch),
        )
    }

    /** A series of 31 to 60 days: a usual level, now and then a spike, a gap, zero days, or a missing stretch. */
    private fun generated(random: Random): BaselineFixtures.Series {
        val size = random.nextInt(31, 61)
        val level = listOf(0L, 300_000L, 2 * MB, 8 * MB, 40 * MB).random(random)
        val rows = (0 until size).filter { random.nextInt(10) < 8 }.associateWith { day ->
            when (random.nextInt(12)) {
                0 -> random.nextLong(5 * MB, 200 * MB)
                1 -> 0L
                else -> max(0L, level + random.nextLong(-level / 2 - 1, level / 2 + 1))
            }
        }
        val first = random.nextInt(0, size / 3)
        val through = random.nextInt(size - 5, size + 2).toLong()
        val covered = CoveredRange(first.toLong(), through, random.nextInt(0, 5).toLong())
        return BaselineFixtures.series(size, covered, rows)
    }

    /** The probe's `BaselineProbeMath`, boxed, with indices for days (a missing day is null). */
    private class Reference(private val s: BaselineFixtures.Series, private val params: BaselineParameters) {
        private fun value(day: Int): Long? = if (day < 0) null else s.value(day)

        fun window(day: Int): List<Long> = (1..params.windowDays).mapNotNull { value(day - it) }

        fun isEligible(day: Int): Boolean = window(day).size >= params.learningDays

        fun isUnusual(day: Int): Boolean {
            val x = value(day)
            val window = window(day).map { it.toDouble() }
            if (x == null || window.size < params.learningDays) return false
            val m = median(window)
            val sigma = BaselineMath.MAD_SCALE * median(window.map { abs(it - m) })
            val floor = max(params.floorShare * m, params.floorBytes.toDouble())
            return x >= params.minDayBytes && x >= m + params.k * max(sigma, floor)
        }

        fun isFlagged(day: Int): Boolean {
            if (!isEligible(day)) return false
            return (0 until params.windowDays).map { day - it }.filter { value(it) != null }.take(params.persistOf)
                .count(::isUnusual) >= params.persistNeeded
        }

        companion object {
            fun median(values: List<Double>): Double {
                val sorted = values.sorted()
                val n = sorted.size
                return if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
            }
        }
    }
}
