package com.teckflame.netmeter.core.domain.model.appsecurity

import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.model.finding.sha256Hex
import java.time.LocalDate

/** The only two marks a user can set (OD-046). */
enum class MarkStatus(val findingStatus: FindingStatus) {
    REVIEWED(FindingStatus.REVIEWED),
    DISMISSED(FindingStatus.DISMISSED),
}

/**
 * A stored mark (OD-046): it applies to finding [findingId] only while the app's signer ([signerDigest]) **and** the
 * evidence the user saw ([evidenceFingerprint]) are unchanged, except that a lower classification never reopens it
 * ([applyMarks]). [classification] and [evidenceKinds] (schema 3, V0.7, OD-071) record what the user marked, so a
 * finding shown again can say what changed since; both are **null for a mark set before V0.7** (unknown).
 */
data class FindingMark(
    val findingId: String,
    val status: MarkStatus,
    val signerDigest: String,
    val evidenceFingerprint: String,
    val markedOn: LocalDate,
    val classification: Classification? = null,
    val evidenceKinds: Set<EvidenceKind>? = null,
)

/** The mark [status] for this finding, about an app signed by [signerDigest], set on [markedOn] (V0.7: all fields). */
fun Finding.markAs(status: MarkStatus, signerDigest: String, markedOn: LocalDate): FindingMark {
    require(subject is Subject.App) { "Only app findings can be marked; network findings are unmarkable (OD-059)" }
    return FindingMark(
        findingId = id,
        status = status,
        signerDigest = signerDigest,
        evidenceFingerprint = evidenceFingerprint(),
        markedOn = markedOn,
        classification = classification,
        evidenceKinds = evidence.map { it.kind }.toSet(),
    )
}

/**
 * "What changed since you marked it" (FR-ALERT-003 as amended, OD-071) for a finding shown again: the classification
 * the user marked, the day, and the evidence kinds added or gone since. Only for marks set since V0.7; for an older
 * mark it is unknown and the detail is omitted (the finding's own "what changed" explanation still shows).
 */
data class SinceMarked(
    val markedClassification: Classification,
    val markedOn: LocalDate,
    val kindsAdded: Set<EvidenceKind>,
    val kindsGone: Set<EvidenceKind>,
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

/**
 * The result of [applyMarks]: findings with their status, the marks to remove ([staleMarkIds]), and "what changed
 * since you marked it" for the findings shown again whose mark says so ([sinceMarked]).
 */
data class MarkedFindings(
    val findings: List<Finding>,
    val staleMarkIds: Set<String>,
    val sinceMarked: Map<String, SinceMarked> = emptyMap(),
)

/**
 * Applies the user's [marks] to [findings] (OD-046, OD-071, FR-ALERT-003 as amended). For a finding with a mark:
 * - **Another signer:** the finding is active and the mark is stale (removed): it was set for another publisher.
 *   Only when **both** signers are known (V0.7 step 11e): if Android didn't give the app's signing certificates in
 *   this scan, or the mark was set without them, the signer is unknown (empty); the mark is then kept and doesn't
 *   apply, and the inventory counts the app as not fully read.
 * - **Same fingerprint:** the mark applies (reviewed or dismissed). A mark set before V0.7 (no classification known)
 *   keeps applying in exactly this case, as in V0.5.
 * - **Lower classification** than the one marked (for example C-01's escalation of R-02 lapsed): the mark still
 *   applies. A drop never reopens a mark; when the classification comes back, so does the marked fingerprint.
 * - **Otherwise** (other evidence, a higher classification, a new rule version): the finding is shown again (active),
 *   with its own "what changed" explanation if it was escalated (invariant 8). An escalation always changes the
 *   fingerprint (the classification is part of it), so it always reopens. The mark is **kept** but does not apply:
 *   [MarkedFindings.sinceMarked] says what changed since it (when the mark knows), and the mark applies again if the
 *   marked evidence returns. Marking the finding again replaces it.
 *
 * A mark whose finding is **absent** from this scan is **kept** (V0.7 step 11c): it does not apply, and it applies
 * again when the finding returns with the marked evidence. A finding can be absent for a moment (Android didn't
 * report an access, or had no package information for the app during its update), and before step 11c such a gap
 * deleted the mark for good. The only absence that removes a mark is an **uninstalled app**: [installedFindingIds]
 * holds ids that the apps in the package list could have (each rule id with each listed package; since step 11g the
 * scan passes only those of the absent marks, which are the only ones looked at), and a mark whose id is not among
 * them belongs to an app that is no longer installed. Null when the package list cannot prove that (empty): then no
 * absent mark is removed.
 */
fun applyMarks(
    findings: List<SignedFinding>,
    marks: List<FindingMark>,
    installedFindingIds: Set<String>? = null,
): MarkedFindings {
    val byId = marks.associateBy { it.findingId }
    val shown = findings.map { it.finding.id }.toSet()
    val otherSigner = mutableSetOf<String>()
    val since = mutableMapOf<String, SinceMarked>()
    val result = findings.map { (finding, signer) ->
        val mark = byId[finding.id] ?: return@map finding.active()
        if (mark.signerDigest.isEmpty() || signer.isEmpty()) return@map finding.active() // unknown signer: kept
        if (mark.signerDigest != signer) {
            otherSigner += mark.findingId
            return@map finding.active()
        }
        val marked = mark.classification
        val applies = mark.evidenceFingerprint == finding.evidenceFingerprint() ||
            (marked != null && finding.classification < marked)
        if (applies) {
            finding.withStatus(mark.status.findingStatus)
        } else {
            mark.sinceMarked(finding)?.let { since[finding.id] = it }
            finding.active()
        }
    }
    val uninstalled = installedFindingIds?.let { installed -> byId.keys.filter { it !in shown && it !in installed } }
    return MarkedFindings(result, otherSigner + uninstalled.orEmpty(), since)
}

private fun Finding.active(): Finding = withStatus(FindingStatus.ACTIVE)

private fun FindingMark.sinceMarked(now: Finding): SinceMarked? {
    val marked = classification
    val kinds = evidenceKinds
    if (marked == null || kinds == null) return null
    val current = now.evidence.map { it.kind }.toSet()
    return SinceMarked(marked, markedOn, current - kinds, kinds - current)
}
