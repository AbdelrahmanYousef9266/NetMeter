package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.NETMETER
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.OTHER_SIGNER
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.noInstaller
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

/**
 * TC-V05-004, -009, -013, -016 (logic) (FR-APPSEC-001..004, FR-PRIVACY-001, OD-046, OD-047, 2026-10-09 decisions):
 * the scan leaves out Android's core components and NetMeter itself, classifies, evaluates, and applies marks;
 * it runs only when called; the capability view; mark, unmark, and reset.
 */
class AppSecurityUseCasesTest {
    private val clock = FakeClock(now = scanTime, zone = ZoneId.of("America/New_York"))
    private val installed = FakeInstalledAppsRepository()
    private val marks = FakeFindingMarkRepository()
    private val scan = ScanAppsUseCase(
        installed,
        marks,
        clock,
        TestFindingRules.app,
        TestFindingRules.correlation,
        FakeBackgroundHistorySource(),
    )
    private val updateMarks = UpdateFindingMarksUseCase(marks, clock)
    private val capabilityView = GetCapabilityViewUseCase()

    private val monitor = app(
        packageName = "com.example.monitor",
        installer = fromFile,
        specialAccess = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS),
    )
    private val camera = app(packageName = "com.example.camera", granted = setOf("android.permission.CAMERA"))
    private val core =
        app(packageName = "com.example.core", uid = 1000, specialAccess = access(SpecialAccess.USAGE_ACCESS))
    private val self = app(packageName = NETMETER, installer = noInstaller, debuggable = true)

    private suspend fun scanned(): AppScan = (scan() as DomainResult.Success).value

    @Test
    fun scanLeavesOutCoreComponentsAndCountsThem() = runTest {
        installed.apps = listOf(core, camera, monitor.copy(uid = 9_999), app(packageName = "x", uid = 10_000))

        val result = scanned()

        assertEquals(listOf("com.example.camera", "x"), result.apps.map { it.app.packageName })
        assertEquals(2, result.coreComponentsLeftOut)
        assertEquals(scanTime, result.scannedAt)
    }

    @Test
    fun scanClassifiesAndEvaluatesButNeverNetMeterItself() = runTest {
        installed.apps = listOf(monitor, self)

        val apps = scanned().apps.associateBy { it.app.packageName }

        assertEquals(InstallSourceCategory.SIDELOADED, apps.getValue("com.example.monitor").installSource.category)
        assertEquals(Classification.SUSPICIOUS, apps.getValue("com.example.monitor").highestActive)
        assertEquals(listOf("R-01"), apps.getValue("com.example.monitor").findings.map { it.ruleId })
        assertTrue(apps.getValue(NETMETER).findings.isEmpty())
        assertNull(apps.getValue(NETMETER).highestActive)
    }

    @Test
    fun scanRunsOnlyWhenCalled() = runTest {
        installed.apps = listOf(camera)
        assertEquals(0, installed.scans)

        scan()
        scan()

        assertEquals(2, installed.scans)
    }

    @Test
    fun unreadablePackageListIsDataUnavailable() = runTest {
        installed.failNextRead = IOException("binder")

        assertEquals(DomainResult.Failure(DomainError.DataUnavailable), scan())
    }

    @Test
    fun markedFindingKeepsItsStatusAtTheNextScan() = runTest {
        installed.apps = listOf(monitor)
        val first = scanned().apps.single()

        updateMarks(MarkChange.Mark(first, first.findings.single(), MarkStatus.DISMISSED))
        val again = scanned().apps.single()

        assertEquals(FindingStatus.DISMISSED, again.findings.single().status)
        assertNull("a dismissed finding is not active", again.highestActive)
        val stored = marks.current.values.single()
        assertEquals(LocalDate.of(2026, 10, 9), stored.markedOn)
        assertEquals(first.findings.single().evidenceFingerprint(), stored.evidenceFingerprint)
        assertEquals(first.app.signerDigest, stored.signerDigest)
        assertEquals("V0.7 schema 3", Classification.SUSPICIOUS, stored.classification)
        assertEquals(first.findings.single().evidence.map { it.kind }.toSet(), stored.evidenceKinds)
    }

    /** TC-V07-010 (OD-071): changed evidence shows the finding again; the mark is kept for "what changed since". */
    @Test
    fun changedEvidenceShowsTheFindingAgainKeepsTheMarkAndSaysWhatChanged() = runTest {
        installed.apps = listOf(monitor)
        val first = scanned().apps.single()
        updateMarks(MarkChange.Mark(first, first.findings.single(), MarkStatus.DISMISSED))

        val more = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS, SpecialAccess.DEVICE_ADMIN)
        installed.apps = listOf(monitor.copy(specialAccess = more))
        val again = scanned()

        val finding = again.apps.single().findings.single()
        assertEquals(first.findings.single().id, finding.id)
        assertEquals(FindingStatus.ACTIVE, finding.status)
        assertEquals("kept", 1, marks.current.size)
        assertTrue("no 'you marked this on' for a finding that is shown again", again.markedOn.isEmpty())
        val since = again.sinceMarked.getValue(finding.id)
        assertEquals(Classification.SUSPICIOUS, since.markedClassification)
        assertEquals(LocalDate.of(2026, 10, 9), since.markedOn)
        val change = MarkChange.Mark(again.apps.single(), finding, MarkStatus.REVIEWED)
        val remarked = again.withChange(change, LocalDate.of(2026, 10, 10))
        assertTrue("marked again: nothing to say", remarked.sinceMarked.isEmpty())
    }

    @Test
    fun aNetworkFindingCannotBeMarked() = runTest {
        installed.apps = listOf(monitor)
        val scanned = scanned().apps.single()
        val network = TestFindingRules.network.evaluate(NetworkSecurityTestData.openWifi, scanTime).first()

        val refused = runCatching { updateMarks(MarkChange.Mark(scanned, network, MarkStatus.DISMISSED)) }

        assertTrue(refused.exceptionOrNull() is IllegalArgumentException)
        assertTrue("nothing stored", marks.current.isEmpty())
    }

    @Test
    fun signerChangeShowsTheFindingAgainAndRemovesTheMark() = runTest {
        installed.apps = listOf(monitor)
        val first = scanned().apps.single()
        updateMarks(MarkChange.Mark(first, first.findings.single(), MarkStatus.REVIEWED))

        installed.apps = listOf(monitor.copy(signerDigests = listOf(OTHER_SIGNER)))
        val again = scanned().apps.single()

        assertEquals(FindingStatus.ACTIVE, again.findings.single().status)
        assertTrue(marks.current.isEmpty())
    }

    @Test
    fun markOfARemovedAppIsRemovedAtTheNextScan() = runTest {
        installed.apps = listOf(monitor)
        val first = scanned().apps.single()
        updateMarks(MarkChange.Mark(first, first.findings.single(), MarkStatus.REVIEWED))

        // Step 11c: removed = absent from a package list that isn't empty (an empty list removes nothing).
        installed.apps = listOf(app(packageName = "test.app.other"))
        scanned()

        assertTrue(marks.current.isEmpty())
    }

    @Test
    fun unmarkAndResetRemoveMarks() = runTest {
        installed.apps = listOf(monitor, app(packageName = "com.example.debug", debuggable = true))
        val apps = scanned().apps
        apps.forEach { updateMarks(MarkChange.Mark(it, it.findings.single(), MarkStatus.REVIEWED)) }
        assertEquals(2, marks.current.size)

        updateMarks(MarkChange.Unmark(apps.first().findings.single().id))
        assertEquals(1, marks.current.size)

        updateMarks(MarkChange.ResetAll)
        assertTrue(marks.current.isEmpty())
    }

    @Test
    fun capabilityViewListsWhoIsAllowedWhat() = runTest {
        installed.apps = listOf(core, camera, monitor)

        val view = capabilityView(scanned())

        val accessibility = view.specialAccess.single { it.access == SpecialAccess.ACCESSIBILITY }
        assertEquals(listOf("com.example.monitor"), accessibility.apps.map { it.app.packageName })
        assertTrue(accessibility.readable)
        val usage = view.specialAccess.single { it.access == SpecialAccess.USAGE_ACCESS }
        assertTrue("core components are not listed", usage.apps.isEmpty())
        val cameraGroup = view.permissions.single { it.group == PermissionGroup.CAMERA }
        assertEquals(listOf("com.example.camera"), cameraGroup.apps.map { it.app.packageName })
        assertEquals(SpecialAccess.entries.size, view.specialAccess.size)
        assertEquals(PermissionGroup.entries.size, view.permissions.size)
    }

    @Test
    fun capabilityThatNoAppCouldReadIsMarkedUnreadable() = runTest {
        val unreadable = SpecialAccess.entries.associateWith { AccessState.OFF } +
            (SpecialAccess.INSTALL_UNKNOWN_APPS to AccessState.NOT_AVAILABLE)
        installed.apps = listOf(camera.copy(specialAccess = unreadable))

        val view = capabilityView(scanned())

        assertFalse(view.specialAccess.single { it.access == SpecialAccess.INSTALL_UNKNOWN_APPS }.readable)
        assertTrue(view.specialAccess.single { it.access == SpecialAccess.OVERLAY }.readable)
    }

    @Test
    fun capabilityViewOfAnEmptyScanIsReadableAndEmpty() {
        val view = capabilityView(AppScan(scanTime, emptyList(), 0))

        assertTrue(view.specialAccess.all { it.readable && it.apps.isEmpty() })
        assertTrue(view.permissions.all { it.apps.isEmpty() })
    }

    /** OD-054 (decided 2026-10-10): "default" with the permission counts as allowed, and stays its own state. */
    @Test
    fun defaultWithPermissionIsAllowedAndListed() = runTest {
        val states = access() + (SpecialAccess.OVERLAY to AccessState.DEFAULT_WITH_PERMISSION) +
            (SpecialAccess.USAGE_ACCESS to AccessState.DEFAULT_WITH_PERMISSION)
        installed.apps = listOf(camera.copy(specialAccess = states))

        val scan = scanned()
        val app = scan.apps.single().app
        val view = capabilityView(scan)

        assertTrue(app.isOn(SpecialAccess.OVERLAY))
        assertTrue(app.isOn(SpecialAccess.USAGE_ACCESS))
        assertEquals(AccessState.DEFAULT_WITH_PERMISSION, app.access(SpecialAccess.OVERLAY))
        assertFalse(app.isOn(SpecialAccess.INSTALL_UNKNOWN_APPS))
        listOf(SpecialAccess.OVERLAY, SpecialAccess.USAGE_ACCESS).forEach { access ->
            val entry = view.specialAccess.single { it.access == access }
            assertEquals(listOf("com.example.camera"), entry.apps.map { it.app.packageName })
        }
        assertTrue("No rule uses overlay or Usage Access", scan.apps.single().findings.isEmpty())
    }
}
