package com.teckflame.netmeter.core.domain.model.baseline

import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Explanation
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.ObservationWindow
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * TC-V09-008 lifecycle part (FR-BASELINE-004, OD-093, OD-096; V0.9 Plan §6): the anchor and first-seen rules that the
 * scan (step 7) and the screens (step 8) apply. Package names `test.base.*` only.
 */
class BaselineStateRulesTest {
    private val today = LocalDate.of(2026, 10, 14)
    private val first = LocalDate.of(2026, 8, 1)
    private val app = "test.base.a"

    @Test
    fun aFirstAnchorRecordsTheSignerOnTheFirstStoredDay() {
        assertEquals(
            BaselineAnchor(app, first, "s1", AnchorReason.FIRST),
            AnchorRules.onScan(null, app, "s1", first, today),
        )
        assertEquals(
            "no history yet: today; unknown signer: null",
            BaselineAnchor(app, today, null, AnchorReason.FIRST),
            AnchorRules.onScan(null, app, "", null, today),
        )
    }

    @Test
    fun theAnchorMovesOnlyWhenBothSignersAreKnownAndDiffer() {
        val stored = BaselineAnchor(app, first, "s1", AnchorReason.FIRST)
        assertEquals(
            BaselineAnchor(app, today, "s2", AnchorReason.SIGNER),
            AnchorRules.onScan(stored, app, "s2", first, today),
        )
        assertNull("same signer (reinstall): unchanged", AnchorRules.onScan(stored, app, "s1", first, today))
        assertNull("current signer unknown: unchanged", AnchorRules.onScan(stored, app, "", first, today))
        val unknown = stored.copy(signerDigest = null)
        assertEquals(
            "stored signer unknown: filled in, the day does not move",
            unknown.copy(signerDigest = "s2"),
            AnchorRules.onScan(unknown, app, "s2", first, today),
        )
    }

    @Test
    fun aResetAnchorsOnTheResetDay() {
        assertEquals(BaselineAnchor(app, today, "s1", AnchorReason.RESET), AnchorRules.reset(app, "s1", today))
        assertEquals(BaselineAnchor(app, today, null, AnchorReason.RESET), AnchorRules.reset(app, "", today))
    }

    @Test
    fun onlyAnAppMissingFromAReadNonEmptyPackageListLosesItsAnchor() {
        val anchors = listOf(
            BaselineAnchor(app, first, "s1", AnchorReason.FIRST),
            BaselineAnchor("test.base.gone", first, "s1", AnchorReason.RESET),
        )
        assertEquals(setOf("test.base.gone"), AnchorRules.staleAnchors(anchors, setOf(app, "test.base.other")))
        assertEquals("package list not read", emptySet<String>(), AnchorRules.staleAnchors(anchors, null))
        val none = AnchorRules.staleAnchors(anchors, emptySet())
        assertEquals("empty package list proves nothing", emptySet<String>(), none)
        val days = mapOf(app to first.toEpochDay(), "test.base.gone" to first.toEpochDay())
        assertEquals(days, AnchorRules.anchorDays(anchors))
    }

    @Test
    fun aFindingIsSeenOnceAndRemovedOnlyByACompleteScan() {
        val t1 = Instant.parse("2026-10-14T08:00:00Z")
        val t2 = Instant.parse("2026-10-14T09:00:00Z")
        val a = finding("R-04", app)
        val b = finding("B-01", "test.base.b")
        val network = finding("NS-01", null)

        val firstScan = SeenRules.onScan(emptySet(), listOf(a, b, network), complete = true, at = t1)
        assertEquals("app findings only", mapOf(a.id to t1, b.id to t1), firstScan.added)

        val again = SeenRules.onScan(setOf(a.id, b.id), listOf(a, b), complete = true, at = t2)
        assertEquals("shown again: the first time stays", SeenUpdate(emptyMap(), emptySet()), again)

        val partial = SeenRules.onScan(setOf(a.id, b.id), listOf(a), complete = false, at = t2)
        assertEquals("absent from a partial scan: kept", SeenUpdate(emptyMap(), emptySet()), partial)

        val complete = SeenRules.onScan(setOf(a.id, b.id), listOf(a), complete = true, at = t2)
        assertEquals("absent from a complete scan: removed", SeenUpdate(emptyMap(), setOf(b.id)), complete)

        val back = SeenRules.onScan(setOf(a.id), listOf(a, b), complete = true, at = t2)
        assertEquals("back again: new again", SeenUpdate(mapOf(b.id to t2), emptySet()), back)
    }

    @Test
    fun newSinceTheLastVisitCountsActiveAppFindingsFirstSeenAfterIt() {
        val visit = Instant.parse("2026-10-14T08:30:00Z")
        val old = finding("R-04", app)
        val new = finding("B-01", "test.base.b")
        val reviewed = finding("R-06", "test.base.c").withStatus(FindingStatus.REVIEWED)
        val firstSeen = mapOf(
            old.id to Instant.parse("2026-10-14T08:00:00Z"),
            new.id to Instant.parse("2026-10-14T09:00:00Z"),
            reviewed.id to Instant.parse("2026-10-14T09:00:00Z"),
        )
        assertEquals(1, SeenRules.newSinceLastVisit(listOf(old, new, reviewed), firstSeen, visit))
        val never = SeenRules.newSinceLastVisit(listOf(old, new, reviewed), firstSeen, null)
        assertEquals("no last visit recorded (after the upgrade or Delete all): 0", 0, never)
        val unseen = finding("R-07", "test.base.d")
        val withoutRow = SeenRules.newSinceLastVisit(listOf(new, unseen), firstSeen, visit)
        assertEquals("a finding without a first-seen row never counts", 1, withoutRow)
        val atVisit = firstSeen + (unseen.id to visit)
        val exactly = SeenRules.newSinceLastVisit(listOf(new, unseen), atVisit, visit)
        assertEquals("first seen exactly at the visit: not after it", 1, exactly)
        val undone = SeenRules.newSinceLastVisit(listOf(old, new), firstSeen, visit)
        assertEquals("Undo: counted again only if first seen after the visit", 1, undone)
    }

    private fun finding(rule: String, packageName: String?): Finding {
        val result = Finding.create(
            ruleId = rule,
            ruleVersion = 1,
            subject = packageName?.let(Subject::App) ?: Subject.Device,
            classification = Classification.INFORMATIONAL,
            evidence = listOf(
                EvidenceItem(
                    kind = EvidenceKind.BACKGROUND_DATA,
                    level = EvidenceLevel.CAPABILITY,
                    source = EvidenceSource.NETWORK_STATS_HISTORY,
                    window = ObservationWindow.at(Instant.parse("2026-10-14T08:00:00Z")),
                    detail = mapOf("value" to "v"),
                ),
            ),
            explanation = Explanation(
                summary = TextKey("test_summary"),
                whyClassified = TextKey("test_why"),
                whatThisDoesNotProve = TextKey("test_dnp"),
                recommendedActions = listOf(UserAction.APP_INFO),
            ),
            seenAt = Instant.parse("2026-10-14T08:00:00Z"),
        )
        return (result as FindingResult.Created).finding
    }
}
