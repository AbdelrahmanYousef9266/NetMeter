package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.baseline.BaselineTestData
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * V0.9 step 8 (TC-V09-010 digest rules, OD-096; V0.9 Plan §6): "New since your last visit" over real scans with B-01.
 * No last visit recorded counts 0; a finding first seen after the visit counts; a reviewed or dismissed one doesn't
 * (and counts again after Undo only if first seen after the visit); a partial scan keeps the first-seen time of an
 * absent finding (not new when it is back); a complete scan removes it (new again when it is back).
 */
class DigestTest {
    private val clock = FakeClock(now = Instant.parse("2026-10-14T12:00:00Z"), zone = ZoneId.of("UTC"))
    private val installed = FakeInstalledAppsRepository(listOf(app(packageName = APP)))
    private val baseline = BaselineTestData(unusual = setOf(APP))
    private val marks = FakeFindingMarkRepository()

    private suspend fun scan(): AppScan = (
        ScanAppsUseCase(
            installed,
            marks,
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
            baseline = baseline.scanBaseline(clock),
        )() as DomainResult.Success
        ).value

    private fun later(minutes: Long) {
        clock.now = clock.now.plusSeconds(minutes * 60)
    }

    private fun AppScan.newSince(visit: Instant?) = SecurityAlerts.of(this, null)!!.newSince(visit)

    @Test
    fun noLastVisitRecordedCountsNothing() = runTest {
        assertEquals(emptySet<String>(), scan().newSince(null))
    }

    @Test
    fun aFindingFirstSeenAfterTheVisitIsNewUntilMarked() = runTest {
        // A steady app first (with history: its first-sight anchor is its first stored day), then unusual.
        baseline.unusual = emptySet()
        baseline.steady = setOf(APP)
        scan()
        val visit = clock.now
        later(60)
        baseline.steady = emptySet()
        baseline.unusual = setOf(APP)
        val scan = scan()
        val b01 = scan.apps.single().findings.single { it.ruleId == "B-01" }
        assertEquals(setOf(b01.id), scan.newSince(visit))
        assertEquals("seen before the visit: not new", emptySet<String>(), scan.newSince(clock.now))

        val reviewed = scan.withChange(MarkChange.Mark(scan.apps.single(), b01, MarkStatus.REVIEWED), TODAY)
        assertEquals("reviewed: not counted", emptySet<String>(), reviewed.newSince(visit))
        val undone = reviewed.withChange(MarkChange.Unmark(b01.id), TODAY)
        assertEquals("Undo: counted again (first seen after the visit)", setOf(b01.id), undone.newSince(visit))
    }

    @Test
    fun aPartialScanKeepsTheFirstSeenTimeAndACompleteOneStartsAgain() = runTest {
        val first = scan().apps.single().findings.single { it.ruleId == "B-01" }
        val visit = clock.now.plusSeconds(1)

        later(60)
        baseline.unusual = emptySet() // the condition lapses
        installed.readFailures = setOf(APP) // in a partial scan
        scan()
        later(60)
        baseline.unusual = setOf(APP)
        installed.readFailures = emptySet()
        assertEquals("back after a partial scan: not new", emptySet<String>(), scan().newSince(visit))

        later(60)
        baseline.unusual = emptySet() // lapses in a complete scan: the row goes
        scan()
        later(60)
        baseline.unusual = setOf(APP)
        assertEquals("back after a complete scan: new again", setOf(first.id), scan().newSince(visit))
    }

    @Test
    fun networkFindingsAndLearningAppsNeverCount() = runTest {
        baseline.unusual = emptySet()
        baseline.learning = setOf(APP)
        val scan = scan()
        assertEquals(setOf(APP), scan.baseline?.learningPackages)
        assertEquals(1, SecurityAlerts.of(scan, null)!!.learningApps)
        assertEquals(emptySet<String>(), scan.newSince(Instant.EPOCH))
    }

    private companion object {
        const val APP = "test.digest.app"
        val TODAY: LocalDate = LocalDate.of(2026, 10, 14)
    }
}
