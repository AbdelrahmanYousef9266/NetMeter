package com.teckflame.netmeter.core.domain.model.finding

import java.security.MessageDigest
import java.time.Instant

/** Why [Finding.create] or [Finding.escalate] refused to build a finding. */
enum class FindingViolation {
    /** The rule id is blank or the rule version is below 1. */
    INVALID_RULE,

    /** Invariant 1: a finding needs at least one evidence item. */
    NO_EVIDENCE,

    /** Invariant 4: a level-4 item must come from an admissible source; the list is empty (FR-DETECT-008). */
    INADMISSIBLE_LEVEL_FOUR_SOURCE,

    /** Invariant 3: the classification is above the ceiling of the evidence level. */
    ABOVE_CEILING,

    /** Invariant 3 at level 1: Suspicious needs a combination of at least two evidence items (OD-043, 2026-10-09). */
    SINGLE_CAPABILITY_ITEM,

    /** Invariant 4: Confirmed Threat needs a level-4 item from an admissible source. */
    CONFIRMED_THREAT_WITHOUT_ADMISSIBLE_EVIDENCE,

    /** Invariant 5: the summary or the reason for the classification is missing. */
    MISSING_EXPLANATION,

    /** Invariant 5: below Confirmed Threat, the explanation must say what the evidence does not prove. */
    MISSING_WHAT_THIS_DOES_NOT_PROVE,

    /** Design Principles: every finding gives at least one concrete next step. */
    NO_USER_ACTION,

    /** Invariant 6: an escalation must add at least one new evidence item (FR-DETECT-006). */
    NO_NEW_EVIDENCE,

    /** [Finding.escalate] was asked for a classification that is not higher than the current one. */
    NOT_AN_ESCALATION,

    /** Invariant 8 (V0.7, OD-067): an escalation must say what changed ([Explanation.whatChanged]). */
    MISSING_WHAT_CHANGED,
}

/** The outcome of building a finding: invariants are checked once, so a [Finding] that exists is valid. */
sealed interface FindingResult {
    data class Created(val finding: Finding) : FindingResult

    data class Rejected(val violation: FindingViolation) : FindingResult
}

/**
 * A finding (FR-DETECT-001..003, -008; Component Architecture § Finding model). Built only through [create] and
 * [escalate], which enforce the six invariants; [evidenceLevel] is the highest level among [evidence] by
 * construction. [id] is a stable SHA-256 of the rule id and the subject, so the same rule about the same app gives
 * the same id at every scan.
 */
@ConsistentCopyVisibility
data class Finding private constructor(
    val id: String,
    val ruleId: String,
    val ruleVersion: Int,
    val subject: Subject,
    val classification: Classification,
    val evidenceLevel: EvidenceLevel,
    val evidence: List<EvidenceItem>,
    val explanation: Explanation,
    val firstSeen: Instant,
    val lastSeen: Instant,
    val status: FindingStatus,
) {
    /**
     * Invariant 6 (FR-DETECT-006): a higher [classification] only with at least one evidence item not already in
     * [evidence]. Invariant 8 (V0.7): [explanation] must say what changed ([Explanation.whatChanged]). All other
     * invariants are checked again on the combined evidence; [id] and [firstSeen] are kept.
     */
    fun escalate(
        newEvidence: List<EvidenceItem>,
        classification: Classification,
        explanation: Explanation,
        seenAt: Instant,
    ): FindingResult = when {
        newEvidence.none { it !in evidence } -> FindingResult.Rejected(FindingViolation.NO_NEW_EVIDENCE)

        classification <= this.classification -> FindingResult.Rejected(FindingViolation.NOT_AN_ESCALATION)

        explanation.whatChanged?.key.isNullOrBlank() -> FindingResult.Rejected(FindingViolation.MISSING_WHAT_CHANGED)

        else -> build(
            Draft(ruleId, ruleVersion, subject, classification, (evidence + newEvidence).distinct(), explanation),
            firstSeen = firstSeen,
            lastSeen = seenAt,
            status = status,
        )
    }

    /** The same finding with the user's handling (OD-046); the evidence and classification do not change. */
    fun withStatus(status: FindingStatus): Finding = copy(status = status)

    /**
     * Deduplication (FR-DETECT-005, V0.7): this finding, also seen as [other] (the same id: the same rule and
     * subject). Keeps this finding's content and status; [firstSeen] becomes the earlier and [lastSeen] the later of
     * the two. Content and classification never change here, so no invariant is affected.
     */
    fun observedAlso(other: Finding): Finding {
        require(other.id == id) { "Only the same finding can be merged" }
        return copy(firstSeen = minOf(firstSeen, other.firstSeen), lastSeen = maxOf(lastSeen, other.lastSeen))
    }

    companion object {
        /** Builds a finding if, and only if, every invariant holds. */
        @Suppress("LongParameterList") // One parameter per field of the model; named arguments at every call.
        fun create(
            ruleId: String,
            ruleVersion: Int,
            subject: Subject,
            classification: Classification,
            evidence: List<EvidenceItem>,
            explanation: Explanation,
            seenAt: Instant,
            status: FindingStatus = FindingStatus.ACTIVE,
        ): FindingResult = build(
            Draft(ruleId, ruleVersion, subject, classification, evidence, explanation),
            firstSeen = seenAt,
            lastSeen = seenAt,
            status = status,
        )

        private fun build(draft: Draft, firstSeen: Instant, lastSeen: Instant, status: FindingStatus): FindingResult {
            val violation = draft.firstViolation()
            if (violation != null) return FindingResult.Rejected(violation)
            val finding = Finding(
                id = stableId(draft.ruleId, draft.subject),
                ruleId = draft.ruleId,
                ruleVersion = draft.ruleVersion,
                subject = draft.subject,
                classification = draft.classification,
                evidenceLevel = draft.evidence.maxBy { it.level.rank }.level,
                evidence = draft.evidence,
                explanation = draft.explanation,
                firstSeen = firstSeen,
                lastSeen = lastSeen,
                status = status,
            )
            return FindingResult.Created(finding)
        }

        /** SHA-256 of "ruleId|subject key", in lowercase hex. */
        fun stableId(ruleId: String, subject: Subject): String = sha256Hex("$ruleId|${subject.key}")
    }
}

/** SHA-256 of [text] (UTF-8), in lowercase hex. Finding ids and evidence fingerprints use it. */
fun sha256Hex(text: String): String {
    val digest = SHA_256.get().digest(text.toByteArray(Charsets.UTF_8))
    val hex = CharArray(digest.size * 2)
    digest.forEachIndexed { index, byte ->
        val value = byte.toInt() and BYTE_MASK
        hex[index * 2] = HEX_DIGITS[value ushr NIBBLE_BITS]
        hex[index * 2 + 1] = HEX_DIGITS[value and NIBBLE_MASK]
    }
    return String(hex)
}

/*
 * V0.7 step 11g (RISK-060): the same output as before (lowercase hex of SHA-256 over UTF-8), faster. One
 * `MessageDigest` per thread (`digest()` resets it, and no instance is shared between threads), and a lookup table
 * instead of `String.format("%02x")` per byte, which made the 11c installed-ids computation take about 0.7 s on the
 * phone. `Sha256HexTest` compares it with the old implementation on 10,000 random inputs.
 */
private val SHA_256: ThreadLocal<MessageDigest> = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-256") }
private val HEX_DIGITS = "0123456789abcdef".toCharArray()
private const val BYTE_MASK = 0xff
private const val NIBBLE_MASK = 0x0f
private const val NIBBLE_BITS = 4

/** The fields the invariants are checked on, before a [Finding] exists. */
private class Draft(
    val ruleId: String,
    val ruleVersion: Int,
    val subject: Subject,
    val classification: Classification,
    val evidence: List<EvidenceItem>,
    val explanation: Explanation,
) {
    private val level: EvidenceLevel? get() = evidence.maxByOrNull { it.level.rank }?.level

    /** True if some item is level 4 from an admissible source; never true while [AdmissibleSources] is empty. */
    private val hasAdmissibleLevelFour: Boolean
        get() = evidence.any { item ->
            item.level == EvidenceLevel.MALICIOUS_EVIDENCE && item.source in AdmissibleSources.levelFour
        }

    /** The first broken invariant, in the order of [FindingViolation], or null if the draft is valid. */
    fun firstViolation(): FindingViolation? = checks.firstOrNull { (_, holds) -> !holds() }?.first

    private val checks: List<Pair<FindingViolation, () -> Boolean>> = listOf(
        FindingViolation.INVALID_RULE to { ruleId.isNotBlank() && ruleVersion >= 1 },
        FindingViolation.NO_EVIDENCE to { evidence.isNotEmpty() },
        FindingViolation.INADMISSIBLE_LEVEL_FOUR_SOURCE to {
            evidence.filter { it.level == EvidenceLevel.MALICIOUS_EVIDENCE }
                .all { it.source in AdmissibleSources.levelFour }
        },
        FindingViolation.ABOVE_CEILING to { classification <= requireNotNull(level).ceiling },
        FindingViolation.SINGLE_CAPABILITY_ITEM to {
            !(level == EvidenceLevel.CAPABILITY && classification >= Classification.SUSPICIOUS) ||
                evidence.distinct().size >= 2
        },
        FindingViolation.CONFIRMED_THREAT_WITHOUT_ADMISSIBLE_EVIDENCE to {
            classification != Classification.CONFIRMED_THREAT || hasAdmissibleLevelFour
        },
        FindingViolation.MISSING_EXPLANATION to {
            explanation.summary.key.isNotBlank() && explanation.whyClassified.key.isNotBlank()
        },
        FindingViolation.MISSING_WHAT_THIS_DOES_NOT_PROVE to {
            classification == Classification.CONFIRMED_THREAT ||
                !explanation.whatThisDoesNotProve?.key.isNullOrBlank()
        },
        FindingViolation.NO_USER_ACTION to { explanation.recommendedActions.isNotEmpty() },
    )
}
