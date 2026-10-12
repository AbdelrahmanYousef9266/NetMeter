package com.teckflame.netmeter.core.domain.model.finding

import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.accessibility
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.app
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.create
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.created
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.escalated
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.explanation
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.item
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.later
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.notificationAccess
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.scan
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.sideloaded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V05-001 (FR-DETECT-001..003, -006, -008; Component Architecture § Finding model, invariants 1-6; OD-043):
 * a finding exists only if every invariant holds, and Confirmed Threat cannot be built while the admissible-source
 * list is empty.
 */
class FindingInvariantsTest {
    private fun rejected(violation: FindingViolation, result: FindingResult) =
        assertEquals(FindingResult.Rejected(violation), result)

    @Test
    fun validFindingKeepsItsFieldsAndDerivesTheEvidenceLevel() {
        val finding = created(create(evidence = listOf(accessibility, sideloaded)))

        assertEquals("R-02", finding.ruleId)
        assertEquals(1, finding.ruleVersion)
        assertEquals(app, finding.subject)
        assertEquals(Classification.INFORMATIONAL, finding.classification)
        assertEquals(EvidenceLevel.CAPABILITY, finding.evidenceLevel)
        assertEquals(listOf(accessibility, sideloaded), finding.evidence)
        assertEquals(explanation, finding.explanation)
        assertEquals(scan, finding.firstSeen)
        assertEquals(scan, finding.lastSeen)
        assertEquals(FindingStatus.ACTIVE, finding.status)
    }

    @Test
    fun ruleMustBeNamedAndVersioned() {
        rejected(FindingViolation.INVALID_RULE, create(ruleId = " "))
        rejected(FindingViolation.INVALID_RULE, create(ruleVersion = 0))
    }

    /** Invariant 1. */
    @Test
    fun evidenceMustNotBeEmpty() {
        rejected(FindingViolation.NO_EVIDENCE, create(evidence = emptyList()))
    }

    /** Invariant 2: the level is the highest among the items, whatever their order. */
    @Test
    fun evidenceLevelIsTheHighestItemLevel() {
        val observed = item(level = EvidenceLevel.OBSERVED_BEHAVIOR)
        val correlated = item(level = EvidenceLevel.SUSPICIOUS_CORRELATION)

        val finding = created(create(evidence = listOf(accessibility, correlated, observed)))

        assertEquals(EvidenceLevel.SUSPICIOUS_CORRELATION, finding.evidenceLevel)
    }

    /** Invariant 3 at level 1 (decided 2026-10-09): Suspicious only for a combination of at least two items. */
    @Test
    fun capabilitySuspiciousNeedsTwoDistinctItems() {
        rejected(FindingViolation.SINGLE_CAPABILITY_ITEM, create(Classification.SUSPICIOUS, listOf(accessibility)))
        rejected(
            FindingViolation.SINGLE_CAPABILITY_ITEM,
            create(Classification.SUSPICIOUS, listOf(accessibility, accessibility)),
        )

        val finding = created(create(Classification.SUSPICIOUS, listOf(accessibility, notificationAccess, sideloaded)))

        assertEquals(Classification.SUSPICIOUS, finding.classification)
    }

    /** The two-item rule is for level 1 only: one observed-behaviour item may be Suspicious (its ceiling). */
    @Test
    fun observedBehaviourSuspiciousNeedsOneItem() {
        val finding = created(create(Classification.SUSPICIOUS, listOf(item(level = EvidenceLevel.OBSERVED_BEHAVIOR))))

        assertEquals(EvidenceLevel.OBSERVED_BEHAVIOR, finding.evidenceLevel)
    }

    /** Invariant 4 and FR-DETECT-008: the admissible-source list is empty, so no level-4 item is accepted. */
    @Test
    fun admissibleSourceListIsEmpty() {
        assertTrue(AdmissibleSources.levelFour.isEmpty())
    }

    @Test
    fun levelFourItemFromAnySourceIsRejected() {
        EvidenceSource.entries.forEach { source ->
            val malicious = item(level = EvidenceLevel.MALICIOUS_EVIDENCE, source = source)
            Classification.entries.forEach { classification ->
                rejected(
                    FindingViolation.INADMISSIBLE_LEVEL_FOUR_SOURCE,
                    create(classification, listOf(accessibility, malicious)),
                )
            }
        }
    }

    /** FR-DETECT-008: every way of asking for Confirmed Threat fails today. */
    @Test
    fun confirmedThreatCannotBeBuilt() {
        val attempts = EvidenceLevel.entries.flatMap { level ->
            EvidenceSource.entries.map { source ->
                listOf(accessibility, notificationAccess, item(level, source = source))
            }
        }

        attempts.forEach { evidence ->
            val result = create(Classification.CONFIRMED_THREAT, evidence)
            assertTrue("Confirmed Threat was built from $evidence", result is FindingResult.Rejected)
        }
    }

    /** Invariant 5. */
    @Test
    fun explanationMustSayWhyAndWhatItDoesNotProve() {
        rejected(FindingViolation.MISSING_EXPLANATION, create(explanation = explanation.copy(summary = TextKey(""))))
        rejected(
            FindingViolation.MISSING_EXPLANATION,
            create(explanation = explanation.copy(whyClassified = TextKey(" "))),
        )
        rejected(
            FindingViolation.MISSING_WHAT_THIS_DOES_NOT_PROVE,
            create(explanation = explanation.copy(whatThisDoesNotProve = null)),
        )
        rejected(
            FindingViolation.MISSING_WHAT_THIS_DOES_NOT_PROVE,
            create(explanation = explanation.copy(whatThisDoesNotProve = TextKey(""))),
        )
    }

    @Test
    fun explanationMustOfferAnAction() {
        val noAction = explanation.copy(recommendedActions = emptyList())
        rejected(FindingViolation.NO_USER_ACTION, create(explanation = noAction))
    }

    /** Invariant 6 (FR-DETECT-006). */
    @Test
    fun escalationNeedsNewEvidence() {
        val finding = created(create(evidence = listOf(accessibility, sideloaded)))

        rejected(
            FindingViolation.NO_NEW_EVIDENCE,
            finding.escalate(listOf(accessibility), Classification.SUSPICIOUS, escalated, later),
        )
        rejected(
            FindingViolation.NO_NEW_EVIDENCE,
            finding.escalate(emptyList(), Classification.SUSPICIOUS, escalated, later),
        )
    }

    @Test
    fun escalationMustRaiseTheClassification() {
        val finding = created(create(evidence = listOf(accessibility, sideloaded)))

        rejected(
            FindingViolation.NOT_AN_ESCALATION,
            finding.escalate(listOf(notificationAccess), Classification.INFORMATIONAL, escalated, later),
        )
    }

    /** Invariant 8 (V0.7, OD-067): an escalation must say what changed. */
    @Test
    fun escalationMustSayWhatChanged() {
        val finding = created(create(evidence = listOf(accessibility, sideloaded)))

        rejected(
            FindingViolation.MISSING_WHAT_CHANGED,
            finding.escalate(listOf(notificationAccess), Classification.SUSPICIOUS, explanation, later),
        )
        rejected(
            FindingViolation.MISSING_WHAT_CHANGED,
            finding.escalate(
                listOf(notificationAccess),
                Classification.SUSPICIOUS,
                explanation.copy(whatChanged = TextKey(" ")),
                later,
            ),
        )
        val escalation = finding.escalate(listOf(notificationAccess), Classification.SUSPICIOUS, escalated, later)
        assertEquals(escalated.whatChanged, created(escalation).explanation.whatChanged)
    }

    /** FR-DETECT-005 (V0.7): the same finding seen twice keeps its content, the earlier first and later last time. */
    @Test
    fun observedAlsoMergesOnlyTheTimesOfTheSameFinding() {
        val first = created(create(evidence = listOf(accessibility, sideloaded)))
        val again = created(
            Finding.create(
                ruleId = "R-02",
                ruleVersion = 1,
                subject = app,
                classification = Classification.INFORMATIONAL,
                evidence = listOf(accessibility, sideloaded),
                explanation = explanation,
                seenAt = later,
            ),
        )
        val merged = again.observedAlso(first)
        assertEquals(scan, merged.firstSeen)
        assertEquals(later, merged.lastSeen)
        assertEquals(again.evidence, merged.evidence)
        assertEquals(merged, first.observedAlso(again).let { again.observedAlso(it) })
        val other = created(create(ruleId = "R-03"))
        assertEquals(
            "Only the same finding can be merged",
            runCatching { first.observedAlso(other) }.exceptionOrNull()?.message,
        )
    }

    @Test
    fun escalationWithNewEvidenceKeepsIdentityAndChecksTheInvariantsAgain() {
        val finding = created(create(evidence = listOf(accessibility, sideloaded))).withStatus(FindingStatus.REVIEWED)

        val escalated =
            created(finding.escalate(listOf(notificationAccess), Classification.SUSPICIOUS, escalated, later))

        assertEquals(finding.id, escalated.id)
        assertEquals(scan, escalated.firstSeen)
        assertEquals(later, escalated.lastSeen)
        assertEquals(FindingStatus.REVIEWED, escalated.status)
        assertEquals(listOf(accessibility, sideloaded, notificationAccess), escalated.evidence)
        rejected(
            FindingViolation.ABOVE_CEILING,
            finding.escalate(listOf(notificationAccess), Classification.HIGH_RISK, FindingFixtures.escalated, later),
        )
    }

    @Test
    fun idIsStablePerRuleAndSubject() {
        val first = created(create(evidence = listOf(accessibility)))
        val again = created(create(evidence = listOf(accessibility, sideloaded)))
        val otherRule = created(create(ruleId = "R-03"))
        val otherApp = created(create(subject = Subject.App("com.example.other")))

        assertEquals(first.id, again.id)
        assertEquals(Finding.stableId("R-02", app), first.id)
        assertEquals(64, first.id.length)
        assertNotEquals(first.id, otherRule.id)
        assertNotEquals(first.id, otherApp.id)
    }

    @Test
    fun subjectKeysAreDistinct() {
        assertEquals("app:com.example.app", app.key)
        assertEquals("network:home", Subject.Network("home").key)
        assertEquals("device", Subject.Device.key)
    }

    @Test
    fun statusChangeKeepsEverythingElse() {
        val finding = created(create())

        val dismissed = finding.withStatus(FindingStatus.DISMISSED)

        assertEquals(FindingStatus.DISMISSED, dismissed.status)
        assertEquals(finding.copyWithoutStatus(), dismissed.copyWithoutStatus())
    }

    @Test(expected = IllegalArgumentException::class)
    fun observationWindowCannotEndBeforeItStarts() {
        ObservationWindow(later, scan)
    }

    private fun Finding.copyWithoutStatus() =
        listOf(id, ruleId, ruleVersion, subject, classification, evidence, explanation)
}
