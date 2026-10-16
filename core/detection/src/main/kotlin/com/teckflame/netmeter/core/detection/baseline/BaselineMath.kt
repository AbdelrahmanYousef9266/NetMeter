package com.teckflame.netmeter.core.detection.baseline

import kotlin.math.abs
import kotlin.math.max

/**
 * The OD-090 statistic, **final** (V0.9 step 3, from probe P34), on primitive arrays: no boxing and no `java.time` in
 * the per-app loop. It is the probe's statistic (`BaselineProbeMath`, branch `spike/v0.9-probe`) ported unchanged; only
 * the data layout differs. Thresholds are fixed constants of B-01's version 1, never adaptive.
 *
 * One app's series covers a read range of `size` consecutive days (index 0 = the range's first day):
 * - `sent[i]`: background bytes sent on day `i`, summed over all networks (0 when the app has no row that day);
 * - `valid[i]`: day `i` is **covered** (fix 1) **and** on or after the app's anchor. Only valid days have a value;
 *   any other day is missing and never counts.
 *
 * The rule evaluates one day `d` (index): the last complete day of a scan.
 */
internal data class BaselineParameters(
    val windowDays: Int = WINDOW_DAYS,
    val k: Double = K,
    val minDayBytes: Long = MIN_DAY_BYTES,
    val floorBytes: Long = FLOOR_BYTES,
    val floorShare: Double = FLOOR_SHARE,
    val persistNeeded: Int = PERSIST_NEEDED,
    val persistOf: Int = PERSIST_OF,
    val learningDays: Int = LEARNING_DAYS,
) {
    companion object {
        /** The learning window: the 28 days before the evaluated day. */
        const val WINDOW_DAYS = 28

        /** An unusual day is at least `m + 6 × max(σ, floor)`. */
        // NEGATIVE TEST (V0.9 step 10, TC-V09-014 case 04, must fail; never merge).
        const val K = 5.0

        /** An unusual day sent at least 5 MB (1 MB = 1,000,000 bytes), the same minimum as OD-077. */
        const val MIN_DAY_BYTES = 5_000_000L

        /** The floor is at least 1 MB, so a flat or usually silent baseline doesn't flag at small values. */
        const val FLOOR_BYTES = 1_000_000L

        /** The floor is at least a quarter of the median. */
        const val FLOOR_SHARE = 0.25

        /** B-01 needs 2 unusual days … */
        const val PERSIST_NEEDED = 2

        /** … among the last 3 covered days. */
        const val PERSIST_OF = 3

        /** At least 14 covered days in the learning window (FR-BASELINE-002). */
        const val LEARNING_DAYS = 14

        val FINAL = BaselineParameters()
    }
}

/**
 * Scratch space of one evaluation (the window's values and their deviations), reused across days and apps, and the
 * current app's [windowCut].
 */
internal class BaselineScratch(windowDays: Int) {
    val window = DoubleArray(windowDays)
    val deviations = DoubleArray(windowDays)

    /**
     * Owner decision A (2026-10-14): the current app has valid days **before** the series (before the read range), so
     * a day whose 28-day window would reach before index 0 sees only part of it. Such a day **never counts as
     * unusual**: the cut can then only remove a finding the full history would give, never add one. False (the
     * default) when nothing valid lies before the series, as in the probe, where days before index 0 were missing.
     */
    var windowCut: Boolean = false
}

internal object BaselineMath {
    /** Scales the MAD to a standard deviation for normal data. */
    const val MAD_SCALE = 1.4826

    /**
     * The median of `values[0 until count]`, sorting that part **in place**. Odd count: the middle value; even count:
     * the mean of the two middle values.
     */
    fun median(values: DoubleArray, count: Int): Double {
        require(count > 0) { "median of nothing" }
        values.sort(0, count)
        val half = count / 2
        return if (count % 2 == 1) values[half] else (values[half - 1] + values[half]) / 2.0
    }

    /**
     * Writes the learning window of [day] (the valid days in `[day − windowDays, day)` that are inside the series) into
     * [out], oldest first, and returns how many there are.
     */
    fun window(sent: LongArray, valid: BooleanArray, day: Int, params: BaselineParameters, out: DoubleArray): Int {
        var count = 0
        for (i in max(0, day - params.windowDays) until day) {
            if (valid[i]) out[count++] = sent[i].toDouble()
        }
        return count
    }

    /** Eligible (FR-BASELINE-002): at least `learningDays` valid days in the learning window of [day]. */
    fun isEligible(valid: BooleanArray, day: Int, params: BaselineParameters): Boolean {
        var count = 0
        for (i in max(0, day - params.windowDays) until day) if (valid[i]) count++
        return count >= params.learningDays
    }

    /**
     * Unusual: [day] is valid, its window is not cut by the read range (`scratch.windowCut` and the window reaching
     * before index 0), its window has at least `learningDays` values, and
     * `x ≥ minDayBytes` and `x ≥ m + k × max(σ, floor)`, with m the window's median, σ = 1.4826 × MAD, and
     * floor = max(floorShare × m, floorBytes).
     */
    fun isUnusual(
        sent: LongArray,
        valid: BooleanArray,
        day: Int,
        params: BaselineParameters,
        scratch: BaselineScratch,
    ): Boolean {
        if (!valid[day] || (scratch.windowCut && day < params.windowDays)) return false
        val count = window(sent, valid, day, params, scratch.window)
        return count >= params.learningDays && exceeds(sent[day], count, params, scratch)
    }

    /** `x ≥ minDayBytes` and `x ≥ m + k × max(σ, floor)` over the first [count] values of `scratch.window`. */
    private fun exceeds(x: Long, count: Int, params: BaselineParameters, scratch: BaselineScratch): Boolean {
        val m = median(scratch.window, count)
        for (i in 0 until count) scratch.deviations[i] = abs(scratch.window[i] - m)
        val sigma = MAD_SCALE * median(scratch.deviations, count)
        val floor = max(params.floorShare * m, params.floorBytes.toDouble())
        return x >= params.minDayBytes && x >= m + params.k * max(sigma, floor)
    }

    /**
     * B-01's condition on [day]: eligible, and at least `persistNeeded` of the last `persistOf` valid days on or before
     * [day] are unusual, looking back at most `windowDays` days (and never before the series' first day).
     */
    fun isFlagged(
        sent: LongArray,
        valid: BooleanArray,
        day: Int,
        params: BaselineParameters,
        scratch: BaselineScratch,
    ): Boolean {
        if (!isEligible(valid, day, params)) return false
        var seen = 0
        var unusual = 0
        var i = day
        while (i >= 0 && i > day - params.windowDays && seen < params.persistOf) {
            if (valid[i]) {
                seen++
                if (isUnusual(sent, valid, i, params, scratch)) unusual++
            }
            i--
        }
        return unusual >= params.persistNeeded
    }
}
