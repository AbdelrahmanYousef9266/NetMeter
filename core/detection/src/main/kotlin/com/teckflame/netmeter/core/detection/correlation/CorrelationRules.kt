package com.teckflame.netmeter.core.detection.correlation

import com.teckflame.netmeter.core.detection.Escalation
import com.teckflame.netmeter.core.detection.appsecurity.AppEvidence
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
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

/*
 * C-01 and C-02 (V0.7 Plan §3.2). Explanations are text keys only (FR-DETECT-007); their words come in step 10
 * (`:core:findingui`). Key arguments: `thresholdBytes` (T), `minDays` (N), `days` (counting days); nothing else.
 */

/**
 * C-01: R-02's trigger (accessibility turned on, installed from a file, not pre-installed, without R-01's
 * combination) **and** the background-data condition. Escalates the existing R-02 finding to Suspicious ("Review
 * recommended") with two new evidence items and "what changed"; it never builds a second finding. R-01 is not
 * escalated (already Suspicious, the V0.7 ceiling).
 */
internal object C01 : CorrelationRule {
    override val id = "C-01"

    override val version = 1

    /** The rule whose finding C-01 escalates. */
    const val ESCALATES = "R-02"

    /** Whether the app has R-02's finding, which is R-02's trigger. */
    fun capable(entry: AppFindings): Boolean = entry.findings.any { it.ruleId == ESCALATES }

    fun escalation(entry: AppFindings, behaviour: Behaviour): Escalation? {
        val base = entry.findings.firstOrNull { it.ruleId == ESCALATES } ?: return null
        return Escalation(
            ofRule = ESCALATES,
            subject = base.subject,
            newEvidence = behaviourEvidence(this, behaviour, capability = "accessibility"),
            to = Classification.SUSPICIOUS,
            explanation = Explanation(
                summary = TextKey("corr_c01_summary", behaviour.args()),
                whyClassified = TextKey("corr_c01_why"),
                whatThisDoesNotProve = TextKey("corr_c01_does_not_prove"),
                recommendedActions = listOf(UserAction.ACCESSIBILITY_SETTINGS, UserAction.APP_INFO),
                whatChanged = TextKey("corr_c01_what_changed", behaviour.args()),
            ),
            at = behaviour.at,
        )
    }
}

/**
 * C-02: microphone or camera permission granted **and** the background-data condition. A new Informational finding
 * ("For your information") of its own id, at evidence level 3. The summary key names the capability
 * (`corr_c02_summary_microphone`, `_camera`, `_both`) so that no argument other than T, N, and the days is needed.
 */
internal object C02 : CorrelationRule {
    override val id = "C-02"

    override val version = 1

    private val GROUPS = listOf(PermissionGroup.MICROPHONE, PermissionGroup.CAMERA)

    private fun groups(entry: AppFindings): List<PermissionGroup> =
        GROUPS.filter { group -> group.permissions.any { it in entry.app.grantedPermissions } }

    fun capable(entry: AppFindings): Boolean = groups(entry).isNotEmpty()

    fun finding(entry: AppFindings, behaviour: Behaviour): Finding? {
        val groups = groups(entry).ifEmpty { return null }
        val capability = when {
            groups.size > 1 -> "both"
            groups.single() == PermissionGroup.MICROPHONE -> "microphone"
            else -> "camera"
        }
        val at = ObservationWindow.at(behaviour.at)
        val permissions = groups.map {
            EvidenceItem(
                kind = EvidenceKind.PERMISSION_GRANTED,
                level = EvidenceLevel.CAPABILITY,
                source = EvidenceSource.PACKAGE_MANAGER,
                window = at,
                detail = mapOf("group" to it.name),
            )
        }
        val installSource = AppEvidence(entry.app, entry.source, behaviour.at).installSource
        val evidence = permissions + installSource +
            behaviourEvidence(this, behaviour, capability = capability)
        val text = Explanation(
            summary = TextKey("corr_c02_summary_$capability", behaviour.args()),
            whyClassified = TextKey("corr_c02_why"),
            whatThisDoesNotProve = TextKey("corr_c02_does_not_prove"),
            recommendedActions = listOf(UserAction.APP_INFO),
        )
        val result = Finding.create(
            ruleId = id,
            ruleVersion = version,
            subject = Subject.App(entry.app.packageName),
            classification = Classification.INFORMATIONAL,
            evidence = evidence,
            explanation = text,
            seenAt = behaviour.at,
        )
        return when (result) {
            is FindingResult.Created -> result.finding
            is FindingResult.Rejected -> error("Rule $id broke a Finding invariant: ${result.violation}")
        }
    }
}

/**
 * The two behaviour items both rules add: the background data (level 2, from the stored history) and the correlation
 * itself (level 3). Both are observed over the whole window (the window's dates are in the item's observation window,
 * which the evidence fingerprint leaves out).
 *
 * **Stable fingerprint (V0.7 step 8b, FR-ALERT-003):** the details hold only the rule id, its version, the capability
 * (`accessibility`, `microphone`, `camera`, `both`), and that the condition is met. Never the number of counting
 * days, T, N, or a date: a mark must not reopen because a steady app had 4 counting days instead of 3. The day count
 * is an explanation argument (`days`) for the text only. So the fingerprint changes only when the capability or the
 * rule version changes; a condition that lapses and returns gives the same finding id and the same fingerprint.
 */
internal fun behaviourEvidence(rule: CorrelationRule, behaviour: Behaviour, capability: String): List<EvidenceItem> {
    val window = ObservationWindow(behaviour.window.start, behaviour.window.end)
    return listOf(
        EvidenceItem(
            kind = EvidenceKind.BACKGROUND_DATA,
            level = EvidenceLevel.OBSERVED_BEHAVIOR,
            source = EvidenceSource.NETWORK_STATS_HISTORY,
            window = window,
            detail = mapOf("condition" to CONDITION_MET),
        ),
        EvidenceItem(
            kind = EvidenceKind.CAPABILITY_BEHAVIOUR_CORRELATION,
            level = EvidenceLevel.SUSPICIOUS_CORRELATION,
            source = EvidenceSource.NETWORK_STATS_HISTORY,
            window = window,
            detail = mapOf(
                "rule" to rule.id,
                "ruleVersion" to "${rule.version}",
                "capability" to capability,
                "behaviour" to EvidenceKind.BACKGROUND_DATA.name,
                "condition" to CONDITION_MET,
            ),
        ),
    )
}

/** The only condition value an item carries: the rule's condition holds (an item exists only then). */
internal const val CONDITION_MET = "met"

/** The explanation arguments: T, N, and the counting days; never a byte value per day. */
internal fun Behaviour.args(): Map<String, String> = mapOf(
    "thresholdBytes" to "${CorrelationRuleSet.THRESHOLD_BYTES}",
    "minDays" to "${CorrelationRuleSet.MIN_DAYS}",
    "days" to "$days",
)
