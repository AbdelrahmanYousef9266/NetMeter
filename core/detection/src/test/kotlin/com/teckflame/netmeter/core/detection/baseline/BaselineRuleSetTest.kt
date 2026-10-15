package com.teckflame.netmeter.core.detection.baseline

import com.teckflame.netmeter.core.detection.DetectionRules
import com.teckflame.netmeter.core.detection.RuleRegistry
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.MB
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.allCovered
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.at
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.entry
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.escalatedR02
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.from
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.history
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.otherFinding
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.steady
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.window
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineOutcome
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.BaselineVerdict
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Explanation
import com.teckflame.netmeter.core.domain.model.finding.ObservationWindow
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * TC-V09-003, TC-V09-004 (FR-PRIVACY-006, FR-BASELINE-002, OD-090 final, OD-092): B-01 over a scan's apps on the
 * 31-day window (index 30 = yesterday, the evaluation day). A steady app at 2 MB a day has the threshold 8 MB.
 */
class BaselineRuleSetTest {
    private val app = "test.base.a"

    private fun evaluate(
        rows: List<AppDaySent>,
        apps: List<AppFindings> = listOf(entry(app)),
        covered: CoveredRange = allCovered,
        anchors: Map<String, Long> = emptyMap(),
        firstStored: Map<String, Long> = emptyMap(),
    ): BaselineOutcome = BaselineRuleSet.evaluate(apps, history(rows, firstStored), covered, at, anchors)

    /** One app evaluated and learning (V0.9 step 7: named in `learningPackages`). */
    private val learning =
        BaselineOutcome(BaselineStatus.CHECKED, 1, 1, 0, emptyList(), learningPackages = setOf("test.base.a"))

    /** 2 MB a day, with [x] on the evaluation day and the day before. */
    private fun twoDays(x: Long) = steady(app, 2 * MB, mapOf(29 to x, 30 to x))

    @Test
    fun withoutDataNothingIsEmittedAndTheStatusSaysWhy() {
        val apps = listOf(entry(app))
        val none = BaselineRuleSet.evaluate(apps, BaselineHistory.NoUsageAccess, allCovered, at)
        assertEquals(BaselineOutcome(BaselineStatus.NO_USAGE_ACCESS, 0, 0, 0, emptyList()), none)
        val unreadable = BaselineRuleSet.evaluate(apps, BaselineHistory.Unreadable, allCovered, at)
        assertEquals(BaselineOutcome(BaselineStatus.HISTORY_UNREADABLE, 0, 0, 0, emptyList()), unreadable)
    }

    @Test
    fun thresholdsAtBelowAndAbove() {
        assertEquals(0, evaluate(twoDays(8 * MB - 1)).findings.size)
        assertEquals(1, evaluate(twoDays(8 * MB)).findings.size)
        assertEquals(1, evaluate(twoDays(9 * MB)).findings.size)
        val quiet = evaluate(steady(app, 2 * MB))
        assertEquals(BaselineOutcome(BaselineStatus.CHECKED, 1, 0, 0, emptyList()), quiet)
    }

    @Test
    fun persistenceNeedsTwoOfTheLastThreeCoveredDays() {
        assertEquals(0, evaluate(steady(app, 2 * MB, mapOf(30 to 60 * MB))).findings.size)
        assertEquals(1, evaluate(steady(app, 2 * MB, mapOf(28 to 60 * MB, 30 to 60 * MB))).findings.size)
        assertEquals(0, evaluate(steady(app, 2 * MB, mapOf(27 to 60 * MB, 30 to 60 * MB))).findings.size)
    }

    @Test
    fun todayIsNeverEvaluated() {
        val today = AppDaySent(app, window.toExclusive.toEpochDay(), 90 * MB)
        val yesterday = steady(app, 2 * MB, mapOf(30 to 60 * MB))
        assertEquals(0, evaluate(yesterday + today).findings.size)
    }

    @Test
    fun scopeLeavesOutPreinstalledAndSharedUidAppsAndAppsWithoutHistory() {
        val rows = twoDays(60 * MB) + steady("test.base.pre", 2 * MB, mapOf(29 to 60 * MB, 30 to 60 * MB)) +
            steady("test.base.shared", 2 * MB, mapOf(29 to 60 * MB, 30 to 60 * MB))
        val apps = listOf(
            entry(app),
            entry("test.base.pre", preinstalled = true),
            entry("test.base.shared", sharedUid = true),
            entry("test.base.nohistory"),
        )
        val outcome = evaluate(rows, apps)
        assertEquals(1, outcome.evaluated)
        assertEquals(listOf(Subject.App(app)), outcome.findings.map { it.subject })
    }

    @Test
    fun anActiveCorrelationFindingSuppressesB01AndIsCounted() {
        val c02 = entry("test.base.c02", findings = listOf(otherFinding("C-02", "test.base.c02")))
        val c01 = entry("test.base.c01", findings = listOf(escalatedR02("test.base.c01")))
        val r02 = entry("test.base.r02", findings = listOf(otherFinding("R-02", "test.base.r02")))
        val rows = listOf(c02, c01, r02).flatMap {
            steady(it.app.packageName, 2 * MB, mapOf(29 to 60 * MB, 30 to 60 * MB))
        }
        val outcome = evaluate(rows, listOf(c02, c01, r02))
        assertEquals(3, outcome.evaluated)
        assertEquals(2, outcome.suppressedByCorrelation)
        assertEquals(listOf(Subject.App("test.base.r02")), outcome.findings.map { it.subject })
    }

    @Test
    fun learningNeedsFourteenCoveredDays() {
        // First stored day at index 17: days 17..29 = 13 covered days before the evaluation day.
        val late = steady(app, 2 * MB, (0..16).associateWith { null } + mapOf(29 to 60 * MB, 30 to 60 * MB))
        assertEquals(learning, evaluate(late))
        // Index 15: day 29 has 14 covered days before it and day 30 has 15 → both can be unusual → flagged.
        val enough = steady(app, 2 * MB, (0..14).associateWith { null } + mapOf(29 to 60 * MB, 30 to 60 * MB))
        assertEquals(1, evaluate(enough).findings.size)
    }

    @Test
    fun aCoveredDayWithoutARowIsZeroAndAnUncoveredDayIsMissing() {
        // Silent (no rows) except a row on day 0, then 10 MB on the last two days: the silent days are covered zeros.
        val silent = steady(app, 0L, (1..28).associateWith { null } + mapOf(0 to 0L, 29 to 10 * MB, 30 to 10 * MB))
        assertEquals(1, evaluate(silent).findings.size)
        // The same rows with the copy covering only the last 10 days: missing, not zero → learning.
        val lastTen = CoveredRange(from + 21, from + 30, from)
        assertEquals(learning, evaluate(silent, covered = lastTen))
        // Before the first stored day nothing is covered.
        val firstLate = CoveredRange(from, from + 30, from + 21)
        assertEquals(1, evaluate(silent, covered = firstLate).learning)
        assertEquals(1, evaluate(silent, covered = CoveredRange.NOTHING).learning)
    }

    /**
     * Owner decision A (2026-10-14), pinned: the copy covers only up to the day before yesterday (index 28), so the
     * last three valid days are 28, 27, 26, and day 26's 28-day window would reach two days before the read range,
     * where valid days exist. Read in full, those two days would make day 26 not unusual; cut, its window (12 days at
     * 10 MB, 14 at 0) would make it unusual and add a finding. With A, a cut window never counts: day 26 is not
     * unusual, so only day 28 is (1 of 3) and there is no finding.
     */
    @Test
    fun aDayWhoseWindowIsCutByTheReadRangeIsNeverUnusual() {
        val values = (0..11).associateWith { 10 * MB } + (12..25).associateWith { 0L } +
            mapOf(26 to 20 * MB, 27 to 0L, 28 to 500 * MB)
        val rows = BaselineFixtures.rows(app) { values[it] }
        val covered = CoveredRange(from - 10, from + 28, from - 10)
        val firstStored = mapOf(app to from - 10)

        val outcome = evaluate(rows, covered = covered, firstStored = firstStored)
        assertEquals(BaselineOutcome(BaselineStatus.CHECKED, 1, 0, 0, emptyList()), outcome)

        val series = history(rows, firstStored).apps.getValue(app)
        val valid = BooleanArray(window.days) { it <= 28 }
        val params = BaselineParameters.FINAL
        val cut = BaselineScratch(params.windowDays).apply { windowCut = true }
        val uncut = BaselineScratch(params.windowDays)
        assertEquals(false, BaselineMath.isUnusual(series.sent, valid, 26, params, cut))
        val withoutA = BaselineMath.isUnusual(series.sent, valid, 26, params, uncut)
        assertEquals("the cut window alone would add the finding", true, withoutA)
        assertEquals(true, BaselineMath.isUnusual(series.sent, valid, 28, params, cut)) // its window is not cut
        assertEquals(false, BaselineMath.isFlagged(series.sent, valid, 30, params, cut))
        // Nothing valid before the range (the copy starts there): the window is exact, not cut.
        val fromStart = CoveredRange(from, from + 28, from)
        assertEquals(1, evaluate(rows, covered = fromStart, firstStored = mapOf(app to from)).findings.size)
    }

    @Test
    fun anAppWithRowsOnlyBeforeTheWindowIsEvaluatedOnZeros() {
        val outcome = evaluate(emptyList(), firstStored = mapOf(app to from - 40))
        assertEquals(BaselineOutcome(BaselineStatus.CHECKED, 1, 0, 0, emptyList()), outcome)
    }

    @Test
    fun aResetOrSignerAnchorStartsLearningAgainAndAnEarlierOneChangesNothing() {
        val rows = twoDays(60 * MB)
        assertEquals(1, evaluate(rows, anchors = mapOf(app to from + 20)).learning)
        assertEquals(1, evaluate(rows, anchors = mapOf(app to from - 100)).findings.size)
        // A reinstall with the same signer writes no anchor: the history continues.
        assertEquals(1, evaluate(rows, anchors = mapOf("test.base.other" to from + 20)).findings.size)
    }

    @Test
    fun theFindingIsInformationalAtLevelTwoWithKeysOnly() {
        val finding = evaluate(twoDays(60 * MB)).findings.single()
        assertEquals("B-01", finding.ruleId)
        assertEquals(1, finding.ruleVersion)
        assertEquals(Subject.App(app), finding.subject)
        assertEquals(Classification.INFORMATIONAL, finding.classification)
        assertEquals(EvidenceLevel.OBSERVED_BEHAVIOR, finding.evidenceLevel)
        assertEquals(
            Explanation(
                summary = TextKey("base_b01_summary"),
                whyClassified = TextKey("base_b01_why"),
                whatThisDoesNotProve = TextKey("base_b01_does_not_prove"),
                recommendedActions = listOf(UserAction.APP_INFO, UserAction.RESET_BASELINE),
            ),
            finding.explanation,
        )
        assertNull(finding.explanation.whatChanged)
        val item = finding.evidence.single()
        assertEquals(EvidenceKind.BACKGROUND_DATA, item.kind)
        assertEquals(EvidenceSource.NETWORK_STATS_HISTORY, item.source)
        assertEquals(ObservationWindow(window.start, window.end), item.window)
        val detail = mapOf("rule" to "B-01", "ruleVersion" to "1", "comparison" to "ownBaseline", "condition" to "met")
        assertEquals(detail, item.detail)
    }

    @Test
    fun theFingerprintHoldsNoByteValueOrDayCount() {
        val a = evaluate(twoDays(60 * MB)).findings.single()
        val b = evaluate(steady(app, 3 * MB, mapOf(28 to 900 * MB, 30 to 70 * MB))).findings.single()
        assertEquals(a.id, b.id)
        assertEquals(a.evidenceFingerprint(), b.evidenceFingerprint())
        assertEquals(setOf("rule", "ruleVersion", "comparison", "condition"), a.evidence.single().detail.keys)
    }

    @Test
    fun oneFindingPerAppEvenWhenTheAppIsListedTwice() {
        val outcome = evaluate(twoDays(60 * MB), apps = listOf(entry(app), entry(app)))
        assertEquals(1, outcome.findings.size)
        assertEquals(emptyList<Any>(), outcome.rejected)
    }

    @Test
    fun b01IsRegisteredSinceTheScanStep() {
        assertEquals(1, RuleRegistry.all.count { it.id == "B-01" })
        assertEquals(listOf("B-01"), BaselineRuleSet.all.map { it.id })
        assertEquals(setOf("B-01"), DetectionRules.baseline.ruleIds)
    }

    /** V0.9 step 7: the two phases give exactly the one-call result (the record's route), per app and in order. */
    @Test
    fun theTwoPhasesGiveTheOneCallResult() {
        val rows = twoDays(60 * MB) + steady("test.base.quiet", 2 * MB) +
            steady("test.base.new", 2 * MB, (0..20).associateWith { null })
        val apps = listOf(entry(app), entry("test.base.quiet"), entry("test.base.new"))
        val history = history(rows)
        val oneCall = BaselineRuleSet.evaluate(apps, history, allCovered, at)
        val assessment = DetectionRules.baseline.assess(history, allCovered, emptyMap())
        assertEquals(
            mapOf(
                app to BaselineVerdict.UNUSUAL,
                "test.base.quiet" to BaselineVerdict.USUAL,
                "test.base.new" to BaselineVerdict.LEARNING,
            ),
            assessment.verdicts,
        )
        assertEquals(oneCall, DetectionRules.baseline.evaluate(apps, assessment, at))
        assertEquals(setOf("test.base.new"), oneCall.learningPackages)
        val noAccess = BaselineRuleSet.assess(BaselineHistory.NoUsageAccess, allCovered, emptyMap())
        assertEquals(
            BaselineOutcome(BaselineStatus.NO_USAGE_ACCESS, 0, 0, 0, emptyList()),
            DetectionRules.baseline.evaluate(apps, noAccess, at),
        )
    }
}
