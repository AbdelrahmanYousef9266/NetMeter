package com.teckflame.netmeter.core.testing.correlation

import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import java.time.LocalDate
import java.time.ZoneId

/**
 * Deterministic correlation fixtures (V0.7 step 8): the window of a fixed day and stored histories built from a
 * per-day list of background bytes sent. Synthetic package names only.
 */
object CorrelationTestData {
    val zone: ZoneId = ZoneId.of("Europe/Berlin")
    val today: LocalDate = LocalDate.of(2026, 10, 12)
    val window: CorrelationWindow = CorrelationWindow.before(today, zone)

    /** T and N of OD-077, as the tests state them (the rules' own constants are checked against these). */
    const val T = 5_000_000L
    const val N = 3

    /**
     * A stored history over [window]: [sent] gives, per package, the bytes sent on each window day (oldest first, 7
     * values; null = no row for that app on that day). [gaps] are window indexes (0..6) of days with no stored row at
     * all; every other day is stored (it has at least the row of [filler]).
     */
    fun history(
        sent: Map<String, List<Long?>>,
        gaps: Set<Int> = emptySet(),
        window: CorrelationWindow = CorrelationTestData.window,
    ): BackgroundHistory.Days {
        val stored = window.days.filterIndexed { index, _ -> index !in gaps }.toSet()
        val perPackage = sent.mapValues { (_, days) ->
            require(days.size == CorrelationWindow.DAYS) { "one value per window day" }
            window.days.zip(days).mapNotNull { (day, bytes) -> bytes?.takeIf { day in stored }?.let { day to it } }
                .toMap()
        }
        return BackgroundHistory.Days(window, stored, perPackage + (FILLER to stored.associateWith { 0L }))
    }

    /** [counting] days at exactly T, the others at 0. */
    fun days(counting: Int, bytes: Long = T): List<Long?> =
        List(CorrelationWindow.DAYS) { if (it < counting) bytes else 0L }

    /** A package that only makes its days "stored" (a row of 0 bytes), never in scope of a rule. */
    const val FILLER = "test.filler"
}
