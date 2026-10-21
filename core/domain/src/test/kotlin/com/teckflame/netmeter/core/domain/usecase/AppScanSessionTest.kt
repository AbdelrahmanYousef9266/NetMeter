package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

/**
 * TC-V05-009, -016 (logic; OD-046, OD-047): the process's one scan result, never two scans at once, a failed scan
 * keeps the last result, and marks are applied in memory with their day, as the next scan shows them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppScanSessionTest {
    private val clock = FakeClock(now = scanTime, zone = ZoneId.of("UTC"))
    private val installed = FakeInstalledAppsRepository()
    private val marks = FakeFindingMarkRepository()
    private val session = session(installed)

    private val reader = app(
        packageName = "com.example.reader",
        installer = fromFile,
        specialAccess = access(SpecialAccess.NOTIFICATION_ACCESS),
    )

    private fun session(apps: InstalledAppsRepository) = AppScanSession(
        ScanAppsUseCase(
            apps,
            marks,
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        ),
        UpdateFindingMarksUseCase(marks, clock),
        clock,
        Dispatchers.Unconfined,
    )

    private suspend fun scanned(): AppScan = (session.scan() as DomainResult.Success).value

    @Test
    fun nothingBeforeTheFirstScan() {
        assertNull(session.latest.value)
        assertEquals(0, installed.scans)
    }

    @Test
    fun aScanReplacesTheLatestResultAndAFailureKeepsIt() = runTest {
        installed.apps = listOf(reader)
        val first = scanned()
        assertSame(first, session.latest.value)

        installed.failNextRead = IOException("package list")
        assertTrue(session.scan() is DomainResult.Failure)

        assertSame(first, session.latest.value)
    }

    @Test
    fun neverTwoScansAtOnce() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slow = object : InstalledAppsRepository {
            override val ownPackageName = "com.teckflame.netlucid"
            var active = 0
            var maxActive = 0

            override suspend fun installedApps() = run {
                active++
                maxActive = maxOf(maxActive, active)
                gate.await()
                active--
                listOf(reader)
            }
        }
        val session = session(slow)

        val first = async { session.scan() }
        val second = async { session.scan() }
        runCurrent()
        gate.complete(Unit)
        first.await()
        second.await()

        assertEquals(1, slow.maxActive)
    }

    @Test
    fun aMarkIsStoredAndShownAtOnceWithItsDay() = runTest {
        installed.apps = listOf(reader)
        val scan = scanned()
        val finding = scan.apps.single().findings.single()

        session.update(MarkChange.Mark(scan.apps.single(), finding, MarkStatus.REVIEWED))

        val latest = session.latest.value!!
        assertEquals(FindingStatus.REVIEWED, latest.apps.single().findings.single().status)
        assertEquals(LocalDate.of(2026, 10, 9), latest.markedOn[finding.id])
        assertEquals(MarkStatus.REVIEWED, marks.current.getValue(finding.id).status)
        assertEquals("Same as the next scan", latest.markedOn, scanned().markedOn)
    }

    @Test
    fun undoAndResetMakeFindingsActiveAgain() = runTest {
        installed.apps = listOf(reader)
        val scan = scanned()
        val finding = scan.apps.single().findings.single()
        session.update(MarkChange.Mark(scan.apps.single(), finding, MarkStatus.DISMISSED))

        session.update(MarkChange.Unmark(finding.id))
        assertEquals(FindingStatus.ACTIVE, session.latest.value!!.apps.single().findings.single().status)
        assertTrue(session.latest.value!!.markedOn.isEmpty())

        session.update(MarkChange.Mark(scan.apps.single(), finding, MarkStatus.REVIEWED))
        session.update(MarkChange.ResetAll)
        assertEquals(FindingStatus.ACTIVE, session.latest.value!!.apps.single().findings.single().status)
        assertTrue(session.latest.value!!.markedOn.isEmpty())
        assertTrue(marks.current.isEmpty())
    }

    @Test
    fun aMarkBeforeAnyScanIsStoredOnly() = runTest {
        installed.apps = listOf(reader)
        val scan = ScanAppsUseCase(
            installed,
            marks,
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )()
            .let { (it as DomainResult.Success).value }

        val app = scan.apps.single()
        session.update(MarkChange.Mark(app, app.findings.single(), MarkStatus.REVIEWED))

        assertNull(session.latest.value)
        assertEquals(1, marks.current.size)
    }

    @Test
    fun aMarkThatNoLongerAppliesHasNoDay() = runTest {
        installed.apps = listOf(reader)
        val app = scanned().apps.single()
        session.update(MarkChange.Mark(app, app.findings.single(), MarkStatus.REVIEWED))

        installed.apps = listOf(reader.copy(signerDigests = listOf("0".repeat(64))))

        assertTrue(scanned().markedOn.isEmpty())
    }

    @Test
    fun markStatusOfEachFindingStatus() {
        assertEquals(MarkStatus.REVIEWED, FindingStatus.REVIEWED.toMarkStatus())
        assertEquals(MarkStatus.DISMISSED, FindingStatus.DISMISSED.toMarkStatus())
        assertNull(FindingStatus.ACTIVE.toMarkStatus())
        assertNull(FindingStatus.RESOLVED.toMarkStatus())
    }

    /** V0.5 step 12, TC-V05-023: Delete all forgets the in-memory scan and its marks, after the stored data. */
    @Test
    fun deleteAllForgetsTheScanAndItsMarks() = runTest {
        installed.apps = listOf(reader)
        val app = scanned().apps.single()
        session.update(MarkChange.Mark(app, app.findings.single(), MarkStatus.REVIEWED))
        val history = FakeUsageHistoryRepository()
        val settings = FakeHistorySettingsRepository()

        DeleteAllDataUseCase(history, settings, marks, clock, HistoryWriteLock(), session)()

        assertNull("no result, no marks on screen", session.latest.value)
        assertTrue(marks.current.isEmpty())
        val again = scanned()
        assertEquals(FindingStatus.ACTIVE, again.apps.single().findings.single().status)
        assertTrue(again.markedOn.isEmpty())
    }

    /** A scan that was running when Delete all reset the session does not bring the old result back. */
    @Test
    fun aScanRunningDuringTheResetDoesNotPublish() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slow = object : InstalledAppsRepository {
            override val ownPackageName = "com.teckflame.netlucid"

            override suspend fun installedApps(): List<InstalledApp> {
                gate.await()
                return listOf(reader)
            }
        }
        val session = session(slow)
        val running = async { session.scan() }
        runCurrent()

        session.reset()
        gate.complete(Unit)

        assertTrue(running.await() is DomainResult.Success)
        assertNull(session.latest.value)
        assertTrue("A new scan publishes again", session.scan() is DomainResult.Success)
        assertTrue(session.latest.value != null)
    }

    @Test
    fun theNoneResetDoesNothing() {
        InMemoryScanReset.None.reset()
    }
}
