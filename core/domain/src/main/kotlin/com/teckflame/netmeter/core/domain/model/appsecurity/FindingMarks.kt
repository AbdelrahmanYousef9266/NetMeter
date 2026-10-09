package com.teckflame.netmeter.core.domain.model.appsecurity

import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.sha256Hex
import java.time.LocalDate

/** The only two marks a user can set (OD-046). */
enum class MarkStatus(val findingStatus: FindingStatus) {
    REVIEWED(FindingStatus.REVIEWED),
    DISMISSED(FindingStatus.DISMISSED),
}

/**
 * A stored mark (OD-046): it applies to finding [findingId] only while the app's signer ([signerDigest]) **and** the
 * evidence the user saw ([evidenceFingerprint]) are unchanged.
 */
data class FindingMark(
    val findingId: String,
    val status: MarkStatus,
    val signerDigest: String,
    val evidenceFingerprint: String,
    val markedOn: LocalDate,
)

/**
 * What a mark is tied to besides the signer: the rule version, the classification, and every evidence item's kind,
 * level, source, and details, independent of order. The observation time is left out, so the same evidence at the
 * next scan gives the same fingerprint.
 */
fun Finding.evidenceFingerprint(): String {
    val items = evidence.map { item ->
        val detail = item.detail.toSortedMap().entries.joinToString(",") { "${it.key}=${it.value}" }
        "${item.kind}|${item.level}|${item.source}|$detail"
    }.sorted()
    return sha256Hex("$ruleId|$ruleVersion|$classification|${items.joinToString(";")}")
}

/** A finding together with the signer of the app it is about, which is what a mark is checked against. */
data class SignedFinding(val finding: Finding, val signerDigest: String)

/** The result of [applyMarks]: findings with their status, and the marks that no longer apply (to be removed). */
data class MarkedFindings(val findings: List<Finding>, val staleMarkIds: Set<String>)

/**
 * Applies the user's [marks] to [findings] (OD-046): a mark sets its finding's status only if the signer and the
 * evidence fingerprint both still match. Otherwise the finding stays active and the mark is stale. A mark for a
 * finding that no longer exists (app removed, rule no longer triggers) is stale too.
 */
fun applyMarks(findings: List<SignedFinding>, marks: List<FindingMark>): MarkedFindings {
    val byId = marks.associateBy { it.findingId }
    val applied = mutableSetOf<String>()
    val result = findings.map { (finding, signer) ->
        val mark = byId[finding.id]
        if (mark != null && mark.signerDigest == signer && mark.evidenceFingerprint == finding.evidenceFingerprint()) {
            applied += mark.findingId
            finding.withStatus(mark.status.findingStatus)
        } else {
            finding.withStatus(FindingStatus.ACTIVE)
        }
    }
    return MarkedFindings(result, byId.keys - applied)
}
