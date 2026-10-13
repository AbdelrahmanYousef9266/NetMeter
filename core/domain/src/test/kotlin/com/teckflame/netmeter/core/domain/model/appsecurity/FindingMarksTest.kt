package com.teckflame.netmeter.core.domain.model.appsecurity

import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.OTHER_SIGNER
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.SIGNER
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate

/**
 * TC-V05-009 (FR-APPSEC-004, OD-046, approval addition 3): a mark applies only while the app's signer and the
 * finding's evidence are unchanged; otherwise the finding shows again. Another signer or a gone finding makes the mark
 * stale; since V0.7 (OD-071, `MarkSemanticsTest`) a mark whose evidence changed is kept but does not apply.
 */
class FindingMarksTest {
    private val day = LocalDate.of(2026, 10, 9)

    private fun accessibilityFinding(vararg on: SpecialAccess, at: java.time.Instant = scanTime): Finding =
        TestFindingRules.app.evaluate(
            app(specialAccess = access(SpecialAccess.ACCESSIBILITY, *on)),
            InstallSource(InstallSourceCategory.APP_STORE, "com.android.vending"),
            at,
        ).first { it.ruleId == "R-03" }

    private fun mark(finding: Finding, status: MarkStatus = MarkStatus.REVIEWED, signer: String = SIGNER) =
        FindingMark(finding.id, status, signer, finding.evidenceFingerprint(), day)

    @Test
    fun markAppliesWhileSignerAndEvidenceMatch() {
        val finding = accessibilityFinding()

        val reviewed = applyMarks(listOf(SignedFinding(finding, SIGNER)), listOf(mark(finding)))
        val dismissed = applyMarks(listOf(SignedFinding(finding, SIGNER)), listOf(mark(finding, MarkStatus.DISMISSED)))

        assertEquals(FindingStatus.REVIEWED, reviewed.findings.single().status)
        assertEquals(FindingStatus.DISMISSED, dismissed.findings.single().status)
        assertEquals(emptySet<String>(), reviewed.staleMarkIds)
    }

    @Test
    fun signerChangeResetsTheMark() {
        val finding = accessibilityFinding()

        val result = applyMarks(listOf(SignedFinding(finding, OTHER_SIGNER)), listOf(mark(finding)))

        assertEquals(FindingStatus.ACTIVE, result.findings.single().status)
        assertEquals(setOf(finding.id), result.staleMarkIds)
    }

    /** V0.7 (OD-071): the mark stops applying; it is kept, not removed, so "what changed since" can be shown. */
    @Test
    fun evidenceChangeResetsTheMark() {
        val before = accessibilityFinding()
        val after = TestFindingRules.app.evaluate(
            app(specialAccess = access(SpecialAccess.ACCESSIBILITY)),
            InstallSource(InstallSourceCategory.RESTORED, "com.sec.android.easyMover"),
            scanTime,
        ).first { it.ruleId == "R-03" }

        assertEquals(before.id, after.id)
        val result = applyMarks(listOf(SignedFinding(after, SIGNER)), listOf(mark(before)))

        assertEquals(FindingStatus.ACTIVE, result.findings.single().status)
        assertEquals(emptySet<String>(), result.staleMarkIds)
        assertEquals("a mark from before V0.7 knows no since", emptyMap<String, SinceMarked>(), result.sinceMarked)
    }

    /**
     * Step 11c: a mark whose finding is absent is kept unless its id is none an installed app could have (the app is
     * gone); without a package list nothing absent is removed.
     */
    @Test
    fun markForAnAbsentFindingIsStaleOnlyWhenItsAppIsGone() {
        val finding = accessibilityFinding()
        val unknown = FindingMark("no-such-finding", MarkStatus.DISMISSED, SIGNER, "fingerprint", day)

        val gone = applyMarks(listOf(SignedFinding(finding, SIGNER)), listOf(unknown), setOf(finding.id))
        val installed = applyMarks(listOf(SignedFinding(finding, SIGNER)), listOf(unknown), setOf("no-such-finding"))
        val noList = applyMarks(listOf(SignedFinding(finding, SIGNER)), listOf(unknown))

        assertEquals(FindingStatus.ACTIVE, gone.findings.single().status)
        assertEquals(setOf("no-such-finding"), gone.staleMarkIds)
        assertEquals(emptySet<String>(), installed.staleMarkIds)
        assertEquals(emptySet<String>(), noList.staleMarkIds)
    }

    @Test
    fun fingerprintIgnoresScanTimeAndOrderButNotEvidence() {
        val now = accessibilityFinding()
        val tomorrow = accessibilityFinding(at = scanTime.plusSeconds(86_400))

        assertEquals(now.evidenceFingerprint(), tomorrow.evidenceFingerprint())
        assertEquals(64, now.evidenceFingerprint().length)
        val other = TestFindingRules.app.evaluate(
            app(specialAccess = access(SpecialAccess.ACCESSIBILITY)),
            InstallSource(InstallSourceCategory.APP_STORE, "com.sec.android.app.samsungapps"),
            scanTime,
        ).first { it.ruleId == "R-03" }
        assertNotEquals(now.evidenceFingerprint(), other.evidenceFingerprint())
    }

    @Test
    fun signerDigestIsIndependentOfOrder() {
        val one = app().copy(signerDigests = listOf(SIGNER, OTHER_SIGNER))
        val two = app().copy(signerDigests = listOf(OTHER_SIGNER, SIGNER))

        assertEquals(one.signerDigest, two.signerDigest)
    }

    @Test
    fun onlyReviewedAndDismissedExist() {
        assertEquals(
            listOf(FindingStatus.REVIEWED, FindingStatus.DISMISSED),
            MarkStatus.entries.map { it.findingStatus },
        )
    }
}
