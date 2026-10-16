package com.teckflame.netmeter.core.detection.baseline

import com.teckflame.netmeter.core.detection.DetectionEngine
import com.teckflame.netmeter.core.detection.DetectionRule
import com.teckflame.netmeter.core.detection.EngineRejection
import com.teckflame.netmeter.core.detection.toRuleRejection
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAssessment
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineOutcome
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.BaselineVerdict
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
import java.time.Instant

/**
 * B-01, "unusual background data for this app" (FR-PRIVACY-006, FR-BASELINE-001..003; V0.9 Plan §3, OD-090 final,
 * OD-092). Registered since V0.9 step 7 (`RuleRegistry`, `DetectionRules.baseline`, the app scan).
 *
 * - **Classification** For your information (Informational), evidence level 2 (Observed Behavior, from the stored
 *   history); never escalates (no `Finding.escalate`, invariant 8 untouched); under the V0.7 ceiling.
 * - **Evidence:** one item, kind `BACKGROUND_DATA` with `comparison=ownBaseline` (no new evidence kind before the text
 *   step); its details hold only the rule id, its version, the comparison, and that the condition is met, never a byte
 *   value, a day count, or a date, so the fingerprint is stable and a mark applies again when the condition returns.
 * - **Texts:** keys only (`base_b01_summary`, `base_b01_why`, `base_b01_does_not_prove`); their words come with the
 *   language step.
 */
internal object B01 : DetectionRule {
    override val id = "B-01"

    override val version = 1

    /** The only comparison value: the app against its own baseline. */
    const val OWN_BASELINE = "ownBaseline"

    private const val CONDITION_MET = "met"

    fun finding(packageName: String, window: BaselineWindow, at: Instant): Finding {
        val item = EvidenceItem(
            kind = EvidenceKind.BACKGROUND_DATA,
            level = EvidenceLevel.OBSERVED_BEHAVIOR,
            source = EvidenceSource.NETWORK_STATS_HISTORY,
            window = ObservationWindow(window.start, window.end),
            detail = mapOf(
                "rule" to id,
                "ruleVersion" to "$version",
                "comparison" to OWN_BASELINE,
                "condition" to CONDITION_MET,
                // NEGATIVE TEST (V0.9 step 10, TC-V09-014 case 06, must fail; never merge): a byte value.
                "thresholdBytes" to "${BaselineParameters.MIN_DAY_BYTES}",
            ),
        )
        val result = Finding.create(
            ruleId = id,
            ruleVersion = version,
            subject = Subject.App(packageName),
            classification = Classification.INFORMATIONAL,
            evidence = listOf(item),
            explanation = Explanation(
                summary = TextKey("base_b01_summary"),
                whyClassified = TextKey("base_b01_why"),
                whatThisDoesNotProve = TextKey("base_b01_does_not_prove"),
                // V0.9 step 8 (owner decision): App info, and "Reset what NetMeter learned" (FR-BASELINE-004).
                recommendedActions = listOf(UserAction.APP_INFO, UserAction.RESET_BASELINE),
            ),
            seenAt = at,
        )
        return when (result) {
            is FindingResult.Created -> result.finding
            is FindingResult.Rejected -> error("Rule $id broke a Finding invariant: ${result.violation}")
        }
    }
}

/**
 * B-01 over one scan's apps (V0.9 Plan §2, §3), pure: no clock, no I/O, no logging.
 *
 * - **Day evaluated:** the window's evaluation day, the last complete day (today is never evaluated).
 * - **Scope (OD-092):** apps not pre-installed and without a shared user ID, matched to history by exact package name;
 *   category rows never match. The caller leaves NetMeter itself out, as for the C rules.
 * - **Suppression (OD-092):** an app with an active C-01 (an escalated R-02, `whatChanged` set) or C-02 finding in the
 *   same evaluation gets no B-01; it is counted.
 * - **Anchor:** the app's first stored day, or a later reset or signer-change day from [evaluate]'s `anchors`
 *   (stored in V0.9 step 6); days before it are missing. A valid day is covered and on or after the anchor.
 * - **Read range (owner decision A):** only the 31 days before today are read. When valid days lie before them, a day
 *   whose 28-day window reaches before the range never counts as unusual (`BaselineScratch.windowCut`), so the cut
 *   can only remove a finding, never add one. It matters only when one of the last three valid days is not among the
 *   last three calendar days (the copy hasn't covered them yet).
 * - **Without data:** no Usage Access or an unreadable history: nothing is emitted and the status says why.
 */
object BaselineRuleSet {
    internal val all: List<DetectionRule> = listOf(B01)

    /** Both phases in one call: [assess], then [finish] (the single-call form the tests and the record use). */
    fun evaluate(
        apps: List<AppFindings>,
        history: BaselineHistory,
        covered: CoveredRange,
        at: Instant,
        anchors: Map<String, Long> = emptyMap(),
    ): BaselineOutcome = finish(apps, assess(history, covered, anchors), at)

    /** [evaluate] with explicit [params] (the final values in production; varied only by tests). */
    internal fun evaluate(
        apps: List<AppFindings>,
        history: BaselineHistory.Days,
        covered: CoveredRange,
        at: Instant,
        anchors: Map<String, Long>,
        params: BaselineParameters,
    ): BaselineOutcome = finish(apps, assess(history, covered, anchors, params), at)

    /**
     * Phase 1 (V0.9 step 7): the verdict for every app with stored history, from the history, the covered range, and
     * the anchors alone. Pure and cheap (primitive arrays); the scan runs it concurrently with its other work.
     */
    fun assess(history: BaselineHistory, covered: CoveredRange, anchors: Map<String, Long>): BaselineAssessment =
        assess(history, covered, anchors, BaselineParameters.FINAL)

    /** [assess] with explicit [params] (the final values in production; varied only by tests). */
    internal fun assess(
        history: BaselineHistory,
        covered: CoveredRange,
        anchors: Map<String, Long>,
        params: BaselineParameters,
    ): BaselineAssessment = when (history) {
        BaselineHistory.NoUsageAccess -> BaselineAssessment(BaselineStatus.NO_USAGE_ACCESS, null)
        BaselineHistory.Unreadable -> BaselineAssessment(BaselineStatus.HISTORY_UNREADABLE, null)
        is BaselineHistory.Days -> assessDays(history, covered, anchors, params)
    }

    private fun assessDays(
        history: BaselineHistory.Days,
        covered: CoveredRange,
        anchors: Map<String, Long>,
        params: BaselineParameters,
    ): BaselineAssessment {
        val window = history.window
        val from = window.from.toEpochDay()
        val day = (window.evaluationDay.toEpochDay() - from).toInt()
        val coveredDays = BooleanArray(window.days) { covered.covers(from + it) }
        val scratch = BaselineScratch(params.windowDays)
        val verdicts = HashMap<String, BaselineVerdict>(history.apps.size * 2)
        history.apps.forEach { (packageName, series) ->
            val start = maxOf(series.firstStoredDay, anchors[packageName] ?: Long.MIN_VALUE)
            val valid = BooleanArray(window.days) { coveredDays[it] && from + it >= start }
            // Decision A: the day before the read range is valid, so earlier windows are cut (valid days form one run).
            scratch.windowCut = covered.covers(from - 1) && from - 1 >= start
            verdicts[packageName] = when {
                !BaselineMath.isEligible(valid, day, params) -> BaselineVerdict.LEARNING
                BaselineMath.isFlagged(series.sent, valid, day, params, scratch) -> BaselineVerdict.UNUSUAL
                else -> BaselineVerdict.USUAL
            }
        }
        return BaselineAssessment(BaselineStatus.CHECKED, window, verdicts)
    }

    /**
     * Phase 2: the scope (not pre-installed, own user ID; apps without history are not evaluated), the suppression by
     * an active C-01 or C-02 finding (counted), and one finding per unusual app, through the engine (deduplication,
     * ceiling).
     */
    fun finish(apps: List<AppFindings>, assessment: BaselineAssessment, at: Instant): BaselineOutcome {
        val window = assessment.window
        if (assessment.status != BaselineStatus.CHECKED || window == null) return empty(assessment.status)
        var evaluated = 0
        var suppressed = 0
        val learning = LinkedHashSet<String>()
        val created = mutableListOf<Finding>()
        apps.filter { it.inScope() }.forEach { entry ->
            val verdict = assessment.verdicts[entry.app.packageName] ?: return@forEach
            evaluated++
            when {
                verdict == BaselineVerdict.LEARNING -> learning += entry.app.packageName
                verdict == BaselineVerdict.USUAL -> Unit
                entry.correlated() -> suppressed++
                else -> created += B01.finding(entry.app.packageName, window, at)
            }
        }
        val engine = DetectionEngine.finish(created)
        return BaselineOutcome(
            status = BaselineStatus.CHECKED,
            evaluated = evaluated,
            learning = learning.size,
            suppressedByCorrelation = suppressed,
            findings = engine.findings,
            rejected = engine.rejected.map(EngineRejection::toRuleRejection),
            learningPackages = learning,
        )
    }

    private fun AppFindings.inScope(): Boolean = !app.preinstalled && !app.sharedUid

    /** An active C-01 (R-02 escalated with "what changed") or C-02 finding. */
    private fun AppFindings.correlated(): Boolean =
        findings.any { it.ruleId == C02_ID || (it.ruleId == C01_ESCALATES && it.explanation.whatChanged != null) }

    private fun empty(status: BaselineStatus) = BaselineOutcome(
        status = status,
        evaluated = 0,
        learning = 0,
        suppressedByCorrelation = 0,
        findings = emptyList(),
    )

    private const val C02_ID = "C-02"
    private const val C01_ESCALATES = "R-02"
}
