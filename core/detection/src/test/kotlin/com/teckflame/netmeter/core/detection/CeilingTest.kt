package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.detection.EngineProperties.KEY
import com.teckflame.netmeter.core.detection.EngineProperties.forAll
import com.teckflame.netmeter.core.domain.model.finding.AdmissibleSources
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V07-005 ceiling part (OD-068, FR-DETECT-008): nothing above Suspicious leaves the engine, over every registered
 * rule (on generated apps and all 1,440 network snapshots) and over generated findings; a finding above it is
 * rejected, not capped; Confirmed Threat cannot be constructed from any source. Explanations are keys (FR-DETECT-007).
 */
class CeilingTest {
    @Test
    fun registeredRulesNeverLeaveTheEngineAboveSuspicious() {
        val seen = mutableSetOf<String>()
        forAll("registered rules") { random, case ->
            val (app, source) = EngineProperties.app(random, case)
            DetectionRules.app.evaluate(app, source, EngineProperties.start).forEach { finding ->
                check(finding)
                seen += finding.ruleId
            }
        }
        NetworkSecurityTestData.allSnapshots.forEach { snapshot ->
            DetectionRules.network.evaluate(snapshot, EngineProperties.start).forEach { finding ->
                check(finding)
                seen += finding.ruleId
            }
        }
        assertEquals("every registered rule was exercised", RuleRegistry.all.map { it.id }.toSet(), seen)
    }

    @Test
    fun aFindingAboveTheCeilingIsRejectedNotCapped() {
        val random = kotlin.random.Random(EngineProperties.SEEDS.first())
        val correlation = EngineProperties.item(random, EvidenceLevel.SUSPICIOUS_CORRELATION)
        val highRisk = (
            Finding.create(
                ruleId = "T-08",
                ruleVersion = 1,
                subject = Subject.Device,
                classification = Classification.HIGH_RISK,
                evidence = listOf(correlation),
                explanation = EngineProperties.explanation(whatChanged = false),
                seenAt = EngineProperties.start,
            ) as FindingResult.Created
            ).finding
        val ordinary = EngineProperties.finding(random, "T-01")

        val result = DetectionEngine.finish(listOf(highRisk, ordinary))

        assertEquals(listOf(ordinary), result.findings)
        assertEquals(listOf(EngineRejection.AboveCeiling("T-08", Classification.HIGH_RISK)), result.rejected)
    }

    @Test
    fun anEscalationAboveTheCeilingIsRejected() = forAll("escalation ceiling") { random, _ ->
        val base = EngineProperties.finding(random)
        val attempt = Escalation(
            ofRule = base.ruleId,
            subject = base.subject,
            newEvidence = listOf(EngineProperties.item(random, EvidenceLevel.SUSPICIOUS_CORRELATION)),
            to = listOf(Classification.HIGH_RISK, Classification.CONFIRMED_THREAT).random(random),
            explanation = EngineProperties.explanation(whatChanged = true),
            at = EngineProperties.start,
        )
        val result = DetectionEngine.escalate(listOf(base), listOf(attempt))
        assertEquals(listOf(base), result.findings)
        assertEquals(listOf(EngineRejection.AboveCeiling(base.ruleId, attempt.to)), result.rejected)
    }

    @Test
    fun confirmedThreatCannotBeConstructedFromAnySource() {
        assertTrue("the admissible-source list is empty", AdmissibleSources.levelFour.isEmpty())
        val random = kotlin.random.Random(EngineProperties.SEEDS.last())
        EvidenceSource.entries.forEach { source ->
            val item = EngineProperties.item(random, EvidenceLevel.MALICIOUS_EVIDENCE).copy(source = source)
            val result = Finding.create(
                ruleId = "T-09",
                ruleVersion = 1,
                subject = Subject.Device,
                classification = Classification.CONFIRMED_THREAT,
                evidence = listOf(item),
                explanation = EngineProperties.explanation(whatChanged = false).copy(whatThisDoesNotProve = null),
                seenAt = EngineProperties.start,
            )
            assertTrue("refused for $source", result is FindingResult.Rejected)
        }
    }

    private fun check(finding: Finding) {
        assertTrue("${finding.ruleId} above the ceiling", finding.classification <= DetectionEngine.MAX_CLASSIFICATION)
        assertTrue("${finding.ruleId} unregistered", RuleRegistry.all.any { it.id == finding.ruleId })
        assertEquals(RuleRegistry.all.single { it.id == finding.ruleId }.version, finding.ruleVersion)
        val keys = listOfNotNull(
            finding.explanation.summary,
            finding.explanation.whyClassified,
            finding.explanation.whatThisDoesNotProve,
            finding.explanation.whatChanged,
        ).map { it.key }
        keys.forEach { assertTrue("explanation key, not text: $it", KEY.matches(it)) }
    }
}
