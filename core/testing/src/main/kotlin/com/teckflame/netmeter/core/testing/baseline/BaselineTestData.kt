package com.teckflame.netmeter.core.testing.baseline

import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.rules.BaselineHistorySource
import com.teckflame.netmeter.core.domain.rules.CoveredRangeSource
import com.teckflame.netmeter.core.domain.time.Clock
import com.teckflame.netmeter.core.domain.usecase.BaselineScan
import com.teckflame.netmeter.core.testing.repository.FakeBaselineAnchorRepository
import com.teckflame.netmeter.core.testing.repository.FakeSeenFindingRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules

/**
 * The scan's baseline part for tests (V0.9 step 8): the real B-01 rule over a stored history made of three kinds of
 * apps, by package name. [unusual] apps send 2 MB a day and 60 MB on the last two days (B-01 fires); [steady] apps
 * send 2 MB a day (no finding); [learning] apps have only 10 stored days (learning). Every day of the 31-day window
 * before the clock's day is covered. The anchors and first-seen times are the given fakes.
 */
class BaselineTestData(
    var unusual: Set<String> = emptySet(),
    var steady: Set<String> = emptySet(),
    var learning: Set<String> = emptySet(),
) {
    val anchors = FakeBaselineAnchorRepository()
    val seen = FakeSeenFindingRepository()

    fun scanBaseline(clock: Clock): BaselineScan {
        val history = BaselineHistorySource { window ->
            val from = window.from.toEpochDay()
            val last = window.days - 1
            fun rows(names: Set<String>, days: IntRange, sent: (Int) -> Long) = names.flatMap { name ->
                days.map { AppDaySent(name, from + it, sent(it)) }
            }
            val rows = rows(unusual, 0..last) { if (it >= last - 1) UNUSUAL_BYTES else USUAL_BYTES } +
                rows(steady, 0..last) { USUAL_BYTES } +
                rows(learning, last - LEARNING_DAYS + 1..last) { USUAL_BYTES }
            val first = rows.groupBy { it.packageName }.mapValues { (_, days) -> days.minOf { it.epochDay } }
            BaselineHistory.Days.of(window, rows, first)
        }
        val covered = CoveredRangeSource {
            val today = clock.now().atZone(clock.zone()).toLocalDate().toEpochDay()
            CoveredRange(today - WINDOW_DAYS, today - 1, today - WINDOW_DAYS)
        }
        return BaselineScan(TestFindingRules.baseline, history, covered, anchors, seen, clock)
    }

    private companion object {
        const val USUAL_BYTES = 2_000_000L
        const val UNUSUAL_BYTES = 60_000_000L
        const val LEARNING_DAYS = 10
        const val WINDOW_DAYS = 31L
    }
}
