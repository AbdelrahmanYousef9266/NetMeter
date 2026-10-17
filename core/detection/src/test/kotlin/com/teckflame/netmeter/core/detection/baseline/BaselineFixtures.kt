package com.teckflame.netmeter.core.detection.baseline

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Explanation
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.ObservationWindow
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Synthetic baseline inputs for the B-01 tests (package names `test.base.*` only). */
internal object BaselineFixtures {
    const val MB = 1_000_000L

    val today: LocalDate = LocalDate.of(2026, 10, 14)
    val window: BaselineWindow = BaselineWindow.before(today, ZoneId.of("UTC"))
    val from: Long = window.from.toEpochDay()

    /** The window's index of the evaluation day (30: the window has 31 days). */
    val evaluation: Int = (window.evaluationDay.toEpochDay() - from).toInt()
    val at: Instant = window.end.plusSeconds(43_200)

    /** Every day of the window covered. */
    val allCovered = CoveredRange(from, from + window.days - 1, from)

    /**
     * One app's series in the probe's form, over days `0 until size` (index = day): the days with a row (a row may
     * carry 0 bytes sent), the anchor is the first row's day (the probe's rule), and a day is valid when the coverage
     * covers it and it is on or after the anchor.
     */
    class Series(val sent: LongArray, val valid: BooleanArray, val rowDays: Set<Int>) {
        /** The probe's x_d: null when missing, else the bytes (0 on a covered day without a row). */
        fun value(day: Int): Long? = if (valid[day]) sent[day] else null
    }

    fun series(size: Int, covered: CoveredRange, rows: Map<Int, Long>): Series {
        val anchor = rows.keys.minOrNull() ?: Int.MAX_VALUE
        val sent = LongArray(size) { rows[it] ?: 0L }
        val valid = BooleanArray(size) { covered.covers(it.toLong()) && it >= anchor }
        return Series(sent, valid, rows.keys)
    }

    /** Covered from [from] to [through], first stored day [from] (the probe tests' `coverage`). */
    fun coverage(from: Int, through: Int) = CoveredRange(from.toLong(), through.toLong(), from.toLong())

    /** The probe's diagnostic: rows on fewer than half of the covered days from the anchor through [through]. */
    fun Series.isSporadic(covered: CoveredRange, through: Int): Boolean {
        val anchor = rowDays.minOrNull() ?: return false
        val days = (anchor..through).filter { covered.covers(it.toLong()) }
        return days.isNotEmpty() && days.count { it in rowDays } * 2 < days.size
    }

    /** The probe's diagnostic: covered days in `[from, toInclusive]` with no row for any app. */
    fun coveredDaysWithoutAnyRow(covered: CoveredRange, anyRowDays: Set<Int>, from: Int, toInclusive: Int): Int =
        (from..toInclusive).count { covered.covers(it.toLong()) && it !in anyRowDays }

    /** [AppFindings] for a B-01 candidate (not pre-installed, own user ID, no findings unless given). */
    fun entry(
        name: String,
        preinstalled: Boolean = false,
        sharedUid: Boolean = false,
        findings: List<Finding> = emptyList(),
    ) = AppFindings(
        AppSecurityTestData.app(packageName = name, preinstalled = preinstalled, sharedUid = sharedUid),
        InstallSource(InstallSourceCategory.APP_STORE, null),
        findings,
    )

    /** Rows for [name] on window indices: the bytes per index (null: no row that day). */
    fun rows(name: String, sent: (Int) -> Long?): List<AppDaySent> =
        (0 until window.days).mapNotNull { index -> sent(index)?.let { AppDaySent(name, from + index, it) } }

    /** A history of the given rows; each app's first stored day is its first row unless [firstStored] says. */
    fun history(rows: List<AppDaySent>, firstStored: Map<String, Long> = emptyMap()): BaselineHistory.Days {
        val first = rows.groupBy { it.packageName }.mapValues { (_, days) -> days.minOf { it.epochDay } } + firstStored
        return BaselineHistory.Days.of(window, rows, first)
    }

    /** An app at [quiet] bytes a day on every window day, with [overrides] on some indices (null: no row). */
    fun steady(name: String, quiet: Long, overrides: Map<Int, Long?> = emptyMap()): List<AppDaySent> =
        rows(name) { index -> if (index in overrides) overrides[index] else quiet }

    /** A finding of [ruleId] about [name] (Informational), as a C rule or an R rule would leave it. */
    fun otherFinding(ruleId: String, name: String): Finding = created(
        Finding.create(
            ruleId = ruleId,
            ruleVersion = 1,
            subject = Subject.App(name),
            classification = Classification.INFORMATIONAL,
            evidence = listOf(item("a")),
            explanation = explanation(whatChanged = null),
            seenAt = at,
        ),
    )

    /** An R-02 finding about [name] escalated by C-01 (the only kind of finding with "what changed"). */
    fun escalatedR02(name: String): Finding = created(
        otherFinding("R-02", name).escalate(
            newEvidence = listOf(item("b")),
            classification = Classification.SUSPICIOUS,
            explanation = explanation(whatChanged = TextKey("test_what_changed")),
            seenAt = at,
        ),
    )

    private fun explanation(whatChanged: TextKey?) = Explanation(
        summary = TextKey("test_summary"),
        whyClassified = TextKey("test_why"),
        whatThisDoesNotProve = TextKey("test_does_not_prove"),
        recommendedActions = listOf(UserAction.APP_INFO),
        whatChanged = whatChanged,
    )

    private fun item(value: String) = EvidenceItem(
        kind = EvidenceKind.BACKGROUND_DATA,
        level = EvidenceLevel.OBSERVED_BEHAVIOR,
        source = EvidenceSource.NETWORK_STATS_HISTORY,
        window = ObservationWindow(window.start, window.end),
        detail = mapOf("value" to value),
    )

    private fun created(result: FindingResult) = (result as FindingResult.Created).finding
}
