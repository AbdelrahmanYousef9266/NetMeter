package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.detection.EngineProperties.forAll
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingViolation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * TC-V07-005 (FR-DETECT-006, invariants 6 and 8, OD-068): escalation goes only through `Finding.escalate`; it needs
 * new evidence and "what changed"; a classification never drops; nothing above Suspicious leaves the engine. 3 seeds
 * × 500 cases, each a sequence of 1-4 escalation attempts on one finding.
 */
class EscalationPropertyTest {
    @Test
    fun escalationNeedsNewEvidenceAndWhatChangedAndNeverLowers() = forAll("escalation") { random, case ->
        var current = EngineProperties.finding(random)
        repeat(random.nextInt(1, 5)) {
            val attempt = escalation(random, current, case)
            val result = DetectionEngine.escalate(listOf(current), listOf(attempt))
            val after = result.findings.single()

            assertEquals("same finding", current.id, after.id)
            assertTrue("never above Suspicious", after.classification <= DetectionEngine.MAX_CLASSIFICATION)
            assertTrue("never lower", after.classification >= current.classification)
            val hasNew = attempt.newEvidence.any { it !in current.evidence }
            val hasWhatChanged = !attempt.explanation.whatChanged?.key.isNullOrBlank()
            if (after.classification > current.classification) {
                assertTrue("raised only with new evidence", hasNew)
                assertTrue("raised only with what changed", hasWhatChanged)
                assertEquals(attempt.to, after.classification)
                assertEquals(attempt.explanation.whatChanged, after.explanation.whatChanged)
                assertTrue("evidence only grows", after.evidence.containsAll(current.evidence))
                assertEquals("first seen kept", current.firstSeen, after.firstSeen)
                assertTrue(result.rejected.isEmpty())
            } else {
                assertEquals("a refused escalation changes nothing", current, after)
                assertEquals(1, result.rejected.size)
                assertTrue("an escalation without new evidence is refused", hasNew || refusedFor(result, NO_NEW))
            }
            current = after
        }
    }

    @Test
    fun missingWhatChangedIsRefusedByTheModel() {
        val random = Random(EngineProperties.SEEDS.first())
        val base = generateSequence { EngineProperties.finding(random) }
            .first { it.classification == Classification.INFORMATIONAL }
        val attempt = Escalation(
            ofRule = base.ruleId,
            subject = base.subject,
            newEvidence = listOf(EngineProperties.item(random, EvidenceLevel.OBSERVED_BEHAVIOR)),
            to = Classification.SUSPICIOUS,
            explanation = EngineProperties.explanation(whatChanged = false),
            at = EngineProperties.start,
        )
        val result = DetectionEngine.escalate(listOf(base), listOf(attempt))
        assertEquals(base, result.findings.single())
        assertEquals(
            listOf(EngineRejection.EscalationRefused(base.ruleId, FindingViolation.MISSING_WHAT_CHANGED)),
            result.rejected,
        )
        val fixed = attempt.copy(explanation = EngineProperties.explanation(whatChanged = true))
        val withIt = DetectionEngine.escalate(listOf(base), listOf(fixed))
        assertEquals(Classification.SUSPICIOUS, withIt.findings.single().classification)
    }

    @Test
    fun escalationOfAMissingFindingIsReportedNotInvented() {
        val random = Random(EngineProperties.SEEDS.last())
        val base = EngineProperties.finding(random, "T-01")
        val elsewhere = escalation(random, base, 0).copy(ofRule = "T-07")
        val result = DetectionEngine.escalate(listOf(base), listOf(elsewhere))
        assertEquals(listOf(base), result.findings)
        assertEquals(listOf(EngineRejection.NothingToEscalate("T-07")), result.rejected)
        assertFalse(result.findings.any { it.ruleId == "T-07" })
    }

    /** A random attempt: new or repeated evidence (levels 1-3), any target, with or without "what changed". */
    private fun escalation(random: Random, base: Finding, case: Int): Escalation {
        val fresh = List(random.nextInt(0, 3)) {
            val detail = mapOf("case" to "$case-${random.nextInt()}")
            EngineProperties.item(random, LEVELS.random(random)).copy(detail = detail)
        }
        val repeated = base.evidence.shuffled(random).take(random.nextInt(0, base.evidence.size + 1))
        return Escalation(
            ofRule = base.ruleId,
            subject = base.subject,
            newEvidence = (fresh + repeated).shuffled(random),
            to = Classification.entries.random(random),
            explanation = EngineProperties.explanation(whatChanged = random.nextInt(4) != 0),
            at = EngineProperties.start.plusSeconds(random.nextLong(0, 86_400)),
        )
    }

    private fun refusedFor(result: EngineResult, violation: FindingViolation) = result.rejected.any {
        (it is EngineRejection.EscalationRefused && it.violation == violation) || it is EngineRejection.AboveCeiling
    }

    private companion object {
        val NO_NEW = FindingViolation.NO_NEW_EVIDENCE
        val LEVELS = listOf(
            EvidenceLevel.CAPABILITY,
            EvidenceLevel.OBSERVED_BEHAVIOR,
            EvidenceLevel.SUSPICIOUS_CORRELATION,
        )
    }
}
