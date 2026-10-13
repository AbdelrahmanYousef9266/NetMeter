package com.teckflame.netmeter.core.domain.model.appsecurity

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.OTHER_SIGNER
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.SIGNER
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * TC-V07-010 (FR-ALERT-003 as amended, OD-071; schema 3): a mark stops applying when the evidence fingerprint
 * changes; an escalation always reopens it, with "what changed"; a classification drop never reopens it; C-02's day
 * count does not reopen it (step 8b); a mark set before V0.7 (no classification or kinds) keeps applying while its
 * fingerprint is unchanged, and when its finding escalates it reopens without "since you marked it"; a correlation
 * finding that lapses keeps its mark and applies it again when it returns; network findings cannot be marked.
 */
class MarkSemanticsTest {
    private val day = LocalDate.of(2026, 10, 12)
    private val at = CorrelationTestData.window.end.plusSeconds(43_200)

    /** Accessibility on, installed from a file: R-02; with the microphone too, C-02 when the history says so. */
    private val reader =
        app(packageName = PKG, installer = fromFile, specialAccess = access(SpecialAccess.ACCESSIBILITY))
    private val talker = reader.copy(grantedPermissions = setOf("android.permission.RECORD_AUDIO"))

    private fun findings(app: InstalledApp, countingDays: Int?): List<Finding> {
        val source = InstallSourceClassifier.classify(app)
        val plain = TestFindingRules.app.evaluate(app, source, at)
        val history = countingDays?.let { CorrelationTestData.history(mapOf(PKG to CorrelationTestData.days(it))) }
            ?: BackgroundHistory.NoUsageAccess
        return TestFindingRules.correlation.evaluate(listOf(AppFindings(app, source, plain)), history, at)
            .apps.single().findings
    }

    private fun apply(findings: List<Finding>, marks: List<FindingMark>, installed: Set<String>? = null) =
        applyMarks(findings.map { SignedFinding(it, SIGNER) }, marks, installed)

    /** A mark as V0.5 and V0.6 stored it: no classification, no kinds (schema 2 rows after the 2 → 3 migration). */
    private fun oldMark(finding: Finding, status: MarkStatus = MarkStatus.DISMISSED) =
        FindingMark(finding.id, status, SIGNER, finding.evidenceFingerprint(), day)

    @Test
    fun aMarkFromBeforeV07KeepsApplyingWhileTheFingerprintIsUnchanged() {
        val r02 = findings(reader, countingDays = null).single()

        val result = apply(listOf(r02), listOf(oldMark(r02)))

        assertEquals(FindingStatus.DISMISSED, result.findings.single().status)
        assertTrue(result.staleMarkIds.isEmpty())
        assertTrue(result.sinceMarked.isEmpty())
    }

    @Test
    fun anEscalationReopensTheMarkWithWhatChangedAndWhatChangedSinceTheMark() {
        val plain = findings(reader, countingDays = null).single()
        val mark = plain.markAs(MarkStatus.REVIEWED, SIGNER, day)
        assertEquals(Classification.INFORMATIONAL, mark.classification)
        assertEquals(setOf(EvidenceKind.SPECIAL_ACCESS_ENABLED, EvidenceKind.INSTALL_SOURCE), mark.evidenceKinds)

        val escalated = findings(reader, countingDays = 4).single()
        val result = apply(listOf(escalated), listOf(mark))

        val shown = result.findings.single()
        assertEquals(Classification.SUSPICIOUS, shown.classification)
        assertEquals(FindingStatus.ACTIVE, shown.status)
        assertNotNull("reopened with the what-changed explanation", shown.explanation.whatChanged)
        assertEquals(
            SinceMarked(
                markedClassification = Classification.INFORMATIONAL,
                markedOn = day,
                kindsAdded = setOf(EvidenceKind.BACKGROUND_DATA, EvidenceKind.CAPABILITY_BEHAVIOUR_CORRELATION),
                kindsGone = emptySet(),
            ),
            result.sinceMarked[shown.id],
        )
        assertTrue("the mark is kept, not deleted", result.staleMarkIds.isEmpty())
    }

    @Test
    fun aMarkFromBeforeV07ReopensOnEscalationWithoutSinceYouMarkedIt() {
        val plain = findings(reader, countingDays = null).single()
        val escalated = findings(reader, countingDays = 4).single()

        val result = apply(listOf(escalated), listOf(oldMark(plain)))

        assertEquals(FindingStatus.ACTIVE, result.findings.single().status)
        assertNotNull(result.findings.single().explanation.whatChanged)
        assertTrue("unknown, so omitted", result.sinceMarked.isEmpty())
        assertTrue(result.staleMarkIds.isEmpty())
    }

    @Test
    fun aClassificationDropNeverReopensAndTheMarkAppliesWhenItReturns() {
        val escalated = findings(reader, countingDays = 5).single()
        val mark = escalated.markAs(MarkStatus.DISMISSED, SIGNER, day)
        val lapsed = findings(reader, countingDays = 2).single()
        assertEquals(Classification.INFORMATIONAL, lapsed.classification)
        assertNotEquals(escalated.evidenceFingerprint(), lapsed.evidenceFingerprint())

        val dropped = apply(listOf(lapsed), listOf(mark))
        val back = apply(listOf(findings(reader, countingDays = 7).single()), listOf(mark))

        assertEquals("a drop never reopens", FindingStatus.DISMISSED, dropped.findings.single().status)
        assertTrue(dropped.staleMarkIds.isEmpty() && dropped.sinceMarked.isEmpty())
        assertEquals(FindingStatus.DISMISSED, back.findings.single().status)
    }

    @Test
    fun theC02DayCountDoesNotReopenTheMark() {
        val three = findings(talker, countingDays = 3).single { it.ruleId == "C-02" }
        val six = findings(talker, countingDays = 6).single { it.ruleId == "C-02" }
        assertNotEquals(three.explanation.summary.args["days"], six.explanation.summary.args["days"])

        val result = apply(listOf(six), listOf(three.markAs(MarkStatus.DISMISSED, SIGNER, day)))

        assertEquals(FindingStatus.DISMISSED, result.findings.single().status)
    }

    /**
     * Step 11c (replaces step 9's C-02 "candidates"): a lapsed finding keeps its mark while the app is installed (its
     * id is among the ids an installed app could have) and loses it only when the app is gone.
     */
    @Test
    fun aLapsedCorrelationFindingKeepsItsMarkWhileTheAppIsInstalled() {
        val c02 = findings(talker, countingDays = 4).single { it.ruleId == "C-02" }
        val mark = c02.markAs(MarkStatus.REVIEWED, SIGNER, day)
        val lapsed = findings(talker, countingDays = 1)
        assertTrue("C-02 lapsed", lapsed.none { it.ruleId == "C-02" })

        assertTrue("kept during the lapse", apply(lapsed, listOf(mark), setOf(c02.id)).staleMarkIds.isEmpty())
        assertTrue("no package list: kept", apply(lapsed, listOf(mark)).staleMarkIds.isEmpty())
        val uninstalled = apply(emptyList(), listOf(mark), installed = emptySet())
        assertEquals("app uninstalled: removed", setOf(c02.id), uninstalled.staleMarkIds)
        val back = apply(findings(talker, countingDays = 6), listOf(mark), setOf(c02.id))
        assertEquals(FindingStatus.REVIEWED, back.findings.single { it.ruleId == "C-02" }.status)
    }

    @Test
    fun otherEvidenceReopensAndAnotherSignerRemovesTheMark() {
        val accessibility = app(packageName = PKG, specialAccess = access(SpecialAccess.ACCESSIBILITY))
        fun r03(category: InstallSourceCategory) = TestFindingRules.app.evaluate(
            accessibility,
            InstallSource(category, null),
            at,
        ).single { it.ruleId == "R-03" }
        val before = r03(InstallSourceCategory.APP_STORE)
        val after = r03(InstallSourceCategory.RESTORED)
        assertEquals(before.id, after.id)
        val mark = before.markAs(MarkStatus.REVIEWED, SIGNER, day)

        val reopened = apply(listOf(after), listOf(mark))
        val otherSigner = applyMarks(listOf(SignedFinding(before, OTHER_SIGNER)), listOf(mark))

        assertEquals("the mark stops applying", FindingStatus.ACTIVE, reopened.findings.single().status)
        assertEquals(
            SinceMarked(Classification.INFORMATIONAL, day, kindsAdded = emptySet(), kindsGone = emptySet()),
            reopened.sinceMarked[before.id],
        )
        assertTrue("kept for what changed since", reopened.staleMarkIds.isEmpty())
        assertEquals(FindingStatus.ACTIVE, otherSigner.findings.single().status)
        assertEquals(setOf(before.id), otherSigner.staleMarkIds)
    }

    @Test
    fun networkFindingsAreUnmarkable() {
        val network = TestFindingRules.network.evaluate(NetworkSecurityTestData.openWifi, at).first()

        val refused = runCatching { network.markAs(MarkStatus.DISMISSED, SIGNER, day) }.exceptionOrNull()

        assertTrue(refused is IllegalArgumentException)
    }

    private companion object {
        const val PKG = "test.app.marked"
    }
}
