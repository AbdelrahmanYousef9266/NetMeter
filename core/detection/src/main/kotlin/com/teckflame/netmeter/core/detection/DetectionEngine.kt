package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.Explanation
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.FindingViolation
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.rules.RuleRejection
import java.time.Instant

/**
 * A request to raise the finding of rule [ofRule] about [subject] (FR-DETECT-006): [newEvidence] must contain at least
 * one item the finding does not have, and [explanation] must say what changed (invariant 8). Made by correlation
 * rules (C-01, V0.7 step 8); applied only through [Finding.escalate].
 */
data class Escalation(
    val ofRule: String,
    val subject: Subject,
    val newEvidence: List<EvidenceItem>,
    val to: Classification,
    val explanation: Explanation,
    val at: Instant,
)

/** Why the engine kept something back. Never shown to the user; tests and the review use it. */
sealed interface EngineRejection {
    /** A finding above the V0.7 ceiling ([DetectionEngine.MAX_CLASSIFICATION]); see [DetectionEngine]. */
    data class AboveCeiling(val ruleId: String, val classification: Classification) : EngineRejection

    /** An escalation whose finding does not exist in this pass. */
    data class NothingToEscalate(val ofRule: String) : EngineRejection

    /** An escalation the Finding model refused (no new evidence, not higher, no "what changed", ceiling, ...). */
    data class EscalationRefused(val ofRule: String, val violation: FindingViolation) : EngineRejection
}

/** The domain's form of a rejection (V0.7 step 8): the rule id and the reason, never the subject. */
internal fun EngineRejection.toRuleRejection(): RuleRejection = when (this) {
    is EngineRejection.AboveCeiling -> RuleRejection(ruleId, "ABOVE_CEILING:$classification")
    is EngineRejection.NothingToEscalate -> RuleRejection(ofRule, "NOTHING_TO_ESCALATE")
    is EngineRejection.EscalationRefused -> RuleRejection(ofRule, "ESCALATION_REFUSED:$violation")
}

/** What leaves the engine: [findings] (deduplicated, at most the ceiling) and what was kept back. */
data class EngineResult(val findings: List<Finding>, val rejected: List<EngineRejection> = emptyList())

/**
 * The detection engine's pass over the findings of one check (V0.7 Plan §2, OD-067, OD-068).
 *
 * 1. **Deduplication (FR-DETECT-005):** one finding per id (SHA-256 of rule id and subject). Of several findings with
 *    the same id, the one with the highest classification is kept (ties: more evidence, then the later `lastSeen`,
 *    then the smaller evidence fingerprint, then fixed tie-breakers), with the earliest `firstSeen` and latest
 *    `lastSeen` of all of them. The choice does not depend on the input order, and a classification never drops in
 *    deduplication. Output order is the order in which each id first appears, so the screens keep the rules' order.
 * 2. **Escalation (FR-DETECT-006):** each [Escalation] goes only through [Finding.escalate] (new evidence required,
 *    higher classification required, "what changed" required: invariants 6 and 8). A refused escalation leaves the
 *    finding unchanged and is reported in [EngineResult.rejected].
 * 3. **V0.7 ceiling (OD-068):** nothing above [MAX_CLASSIFICATION] (Suspicious) leaves the engine. Such a finding or
 *    escalation is **rejected, not capped**: its explanation (why classified, what changed) was written for the
 *    higher classification, so lowering only the label would show words that no longer match it. A rule or
 *    escalation that produces it is a bug the tests catch; the user never sees it. Confirmed Threat stays
 *    unconstructable by the Finding model itself (invariant 4, empty admissible-source list).
 *
 * Pure: no clock, no I/O, no logging (subject identifiers are never written anywhere).
 */
object DetectionEngine {
    val MAX_CLASSIFICATION: Classification = Classification.SUSPICIOUS

    /** Deduplicates [findings] and applies the ceiling. */
    fun finish(findings: List<Finding>): EngineResult = escalate(findings, emptyList())

    /** Deduplicates [findings], applies [escalations] in order, then the ceiling. */
    fun escalate(findings: List<Finding>, escalations: List<Escalation>): EngineResult {
        val rejected = mutableListOf<EngineRejection>()
        val byId = LinkedHashMap<String, Finding>()
        deduplicate(findings).forEach { byId[it.id] = it }
        escalations.forEach { escalation ->
            val id = Finding.stableId(escalation.ofRule, escalation.subject)
            val base = byId[id]
            if (base == null) {
                rejected += EngineRejection.NothingToEscalate(escalation.ofRule)
                return@forEach
            }
            if (escalation.to > MAX_CLASSIFICATION) {
                rejected += EngineRejection.AboveCeiling(escalation.ofRule, escalation.to)
                return@forEach
            }
            val result = base.escalate(escalation.newEvidence, escalation.to, escalation.explanation, escalation.at)
            when (result) {
                is FindingResult.Created -> byId[id] = result.finding

                is FindingResult.Rejected ->
                    rejected += EngineRejection.EscalationRefused(escalation.ofRule, result.violation)
            }
        }
        val (kept, aboveCeiling) = byId.values.partition { it.classification <= MAX_CLASSIFICATION }
        aboveCeiling.forEach { rejected += EngineRejection.AboveCeiling(it.ruleId, it.classification) }
        return EngineResult(kept, rejected)
    }

    /** One finding per id, in first-appearance order; see the class documentation for the choice. */
    fun deduplicate(findings: List<Finding>): List<Finding> = findings.groupBy { it.id }.values.map { same ->
        val kept = same.sortedWith(PREFERENCE).first()
        same.fold(kept) { merged, other -> merged.observedAlso(other) }
    }

    /**
     * Highest classification, then more evidence, then the later last-seen, then the smaller fingerprint; the last
     * keys (evidence order, explanation, status) only make the choice total, so it never depends on the input order.
     */
    private val PREFERENCE: Comparator<Finding> = compareByDescending<Finding> { it.classification }
        .thenByDescending { it.evidence.size }
        .thenByDescending { it.lastSeen }
        .thenBy { it.evidenceFingerprint() }
        .thenBy { it.evidence.toString() }
        .thenBy { it.explanation.toString() }
        .thenBy { it.status }
}
