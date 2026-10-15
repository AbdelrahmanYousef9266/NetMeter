package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.detection.EngineProperties.KEY
import com.teckflame.netmeter.core.detection.EngineProperties.forAll
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures
import com.teckflame.netmeter.core.detection.baseline.BaselineRuleSet
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.AdmissibleSources
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.FindingViolation
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.rules.RuleRejection
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V07-005 ceiling part (OD-068, FR-DETECT-008): nothing above Suspicious leaves the engine, over every registered
 * rule (on generated apps with generated histories for C-01/C-02, and all 1,440 network snapshots) and over generated
 * findings; a finding above it is
 * rejected, not capped; Confirmed Threat cannot be constructed from any source. Explanations are keys (FR-DETECT-007).
 * V0.9 step 5 (TC-V09-005): B-01, not registered yet, has its own ceiling and no-escalation checks.
 */
class CeilingTest {
    @Test
    fun registeredRulesNeverLeaveTheEngineAboveSuspicious() {
        val seen = mutableSetOf<String>()
        forAll("registered rules") { random, case ->
            val (generated, source) = EngineProperties.app(random, case)
            // V0.7 step 8: microphone, camera, both, or neither, and now and then a shared user ID, for C-01/C-02.
            val app = generated.copy(grantedPermissions = GRANTS[case % GRANTS.size], sharedUid = case % 11 == 0)
            val outcome = DetectionRules.app.check(app, source, EngineProperties.start)
            assertTrue(outcome.rejected.isEmpty())
            outcome.findings.forEach { finding ->
                check(finding)
                seen += finding.ruleId
            }
            val history = CorrelationTestData.history(mapOf(app.packageName to CorrelationTestData.days(case % 8)))
            val entry = AppFindings(app, source, outcome.findings)
            val correlated = DetectionRules.correlation.evaluate(listOf(entry), history, EngineProperties.start)
            assertTrue(correlated.rejected.isEmpty())
            correlated.apps.single().findings.forEach { finding ->
                check(finding)
                seen += finding.ruleId
                if (finding.explanation.whatChanged != null) seen += "C-01"
            }
            // V0.9 step 7: B-01 is registered; a quiet app and, every third case, two unusual days.
            val high = 60 * BaselineFixtures.MB
            val unusual = if (case % 3 == 0) mapOf(29 to high, 30 to high) else emptyMap()
            val rows = BaselineFixtures.steady(app.packageName, 2 * BaselineFixtures.MB, unusual)
            val baselineHistory = BaselineFixtures.history(rows)
            val assessment = DetectionRules.baseline.assess(baselineHistory, BaselineFixtures.allCovered, emptyMap())
            val baseline = DetectionRules.baseline.evaluate(correlated.apps, assessment, EngineProperties.start)
            assertTrue(baseline.rejected.isEmpty())
            baseline.findings.forEach { finding ->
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

    /**
     * TC-V09-005 (FR-BASELINE-003, V0.9 Plan §3): B-01 is not registered before the scan step (V0.9 step 7), so it is
     * checked here on its own: over generated apps (any install source, pre-installed or not, shared user ID or not,
     * with or without a C-02 or escalated R-02 finding) and generated histories, every B-01 finding is For your
     * information at level 2, under the ceiling, never level 4, explained with keys and no "what changed".
     */
    @Test
    fun b01NeverLeavesForYourInformation() {
        var seen = 0
        forAll("B-01 ceiling") { random, case ->
            val (generated, source) = EngineProperties.app(random, case)
            val app = generated.copy(sharedUid = case % 11 == 0)
            val others = when (case % 5) {
                0 -> listOf(BaselineFixtures.otherFinding("C-02", app.packageName))
                1 -> listOf(BaselineFixtures.escalatedR02(app.packageName))
                else -> emptyList()
            }
            val quiet = listOf(0L, 2 * BaselineFixtures.MB, 9 * BaselineFixtures.MB).random(random)
            val spikes = (0..30).filter { random.nextInt(6) == 0 }.associateWith {
                random.nextLong(5 * BaselineFixtures.MB, 400 * BaselineFixtures.MB) as Long?
            }
            val gaps = (0..30).filter { random.nextInt(9) == 0 }.associateWith { null as Long? }
            val history = BaselineFixtures.history(BaselineFixtures.steady(app.packageName, quiet, gaps + spikes))
            val outcome = BaselineRuleSet.evaluate(
                listOf(AppFindings(app, source, others)),
                history,
                BaselineFixtures.allCovered,
                BaselineFixtures.at,
            )
            assertTrue(outcome.rejected.isEmpty())
            outcome.findings.forEach { finding ->
                assertEquals("B-01", finding.ruleId)
                assertEquals(BaselineRuleSet.all.single().version, finding.ruleVersion)
                assertEquals(Classification.INFORMATIONAL, finding.classification)
                assertTrue(finding.classification <= DetectionEngine.MAX_CLASSIFICATION)
                assertEquals(EvidenceLevel.OBSERVED_BEHAVIOR, finding.evidenceLevel)
                assertEquals(null, finding.explanation.whatChanged)
                listOfNotNull(
                    finding.explanation.summary,
                    finding.explanation.whyClassified,
                    finding.explanation.whatThisDoesNotProve,
                ).forEach { assertTrue("explanation key, not text: ${it.key}", KEY.matches(it.key)) }
                seen++
            }
        }
        assertTrue("B-01 was exercised", seen > 0)
    }

    /** TC-V09-005: B-01 never escalates (invariant 8 untouched); its sources call no escalation. */
    @Test
    fun b01NeverEscalates() {
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .map { java.io.File(it, "core/detection/src/main/kotlin/com/teckflame/netmeter/core/detection/baseline") }
            .first { it.isDirectory }
        val sources = root.walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("baseline sources found", sources.isNotEmpty())
        val offending = sources.flatMap { file ->
            file.readLines().filter { "escalate(" in it || "Escalation(" in it }.map { "${file.name}: ${it.trim()}" }
        }
        assertEquals(emptyList<String>(), offending)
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

    @Test
    fun rejectionsReachTheCallerWithTheRuleAndReasonOnly() {
        assertEquals(
            listOf(
                RuleRejection("T-08", "ABOVE_CEILING:HIGH_RISK"),
                RuleRejection("T-07", "NOTHING_TO_ESCALATE"),
                RuleRejection("T-06", "ESCALATION_REFUSED:MISSING_WHAT_CHANGED"),
            ),
            listOf(
                EngineRejection.AboveCeiling("T-08", Classification.HIGH_RISK),
                EngineRejection.NothingToEscalate("T-07"),
                EngineRejection.EscalationRefused("T-06", FindingViolation.MISSING_WHAT_CHANGED),
            ).map { it.toRuleRejection() },
        )
    }

    private fun check(finding: Finding) {
        assertTrue("${finding.ruleId} above the ceiling", finding.classification <= DetectionEngine.MAX_CLASSIFICATION)
        assertTrue("${finding.ruleId} unregistered", RuleRegistry.all.any { it.id == finding.ruleId })
        assertTrue("never level 4", finding.evidenceLevel <= EvidenceLevel.SUSPICIOUS_CORRELATION)
        assertEquals(RuleRegistry.all.single { it.id == finding.ruleId }.version, finding.ruleVersion)
        val keys = listOfNotNull(
            finding.explanation.summary,
            finding.explanation.whyClassified,
            finding.explanation.whatThisDoesNotProve,
            finding.explanation.whatChanged,
        ).map { it.key }
        keys.forEach { assertTrue("explanation key, not text: $it", KEY.matches(it)) }
    }

    private companion object {
        val GRANTS = listOf(
            emptySet(),
            setOf("android.permission.RECORD_AUDIO"),
            setOf("android.permission.CAMERA"),
            setOf("android.permission.RECORD_AUDIO", "android.permission.CAMERA"),
        )
    }
}
