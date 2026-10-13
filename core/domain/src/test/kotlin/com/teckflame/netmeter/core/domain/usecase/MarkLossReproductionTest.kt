package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * V0.7 step 11b (data loss on the phone, investigation): two marks set with the step 8 build (6194d71, schema 2, V0.5
 * mark semantics, correlation hidden) were gone after the step 11 build's first scans. These tests write the marks
 * exactly as the step 8 build did (the uncorrelated R finding's id and evidence fingerprint, the app's signer, no
 * classification or evidence kinds: what the 2 → 3 migration leaves) and run the current scan on a phone-like set of
 * apps: an R-04 app from a store, a file-installed app with microphone and "install unknown apps" (R-07 and C-02),
 * and a debuggable app (R-08).
 *
 * Step 11c (the fix): the two transient cases failed before it (2 → 1 marks) and pass unchanged in their assertions;
 * the fake now says that the app without package information is still in the package list. Below them, when a mark
 * is removed and when it is not.
 */
class MarkLossReproductionTest {
    private val clock = FakeClock(now = Instant.parse("2026-10-12T21:59:59Z"), zone = CorrelationTestData.zone)
    private val notifier = app(packageName = NOTIFIER, specialAccess = access(SpecialAccess.NOTIFICATION_ACCESS))
    private val sideloaded = app(
        packageName = SIDELOADED,
        installer = fromFile,
        granted = setOf(RECORD_AUDIO),
        specialAccess = access(SpecialAccess.INSTALL_UNKNOWN_APPS),
    )
    private val debug = app(packageName = DEBUG, debuggable = true)
    private val installed = FakeInstalledAppsRepository(listOf(notifier, sideloaded, debug))
    private val marks = FakeFindingMarkRepository()
    private var history: BackgroundHistory = CorrelationTestData.history(
        mapOf(SIDELOADED to CorrelationTestData.days(4)),
        window = CorrelationTestData.window,
    )
    private val historySource = FakeBackgroundHistorySource { history }

    private val session = AppScanSession(
        ScanAppsUseCase(
            installed,
            marks,
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            historySource,
        ),
        UpdateFindingMarksUseCase(marks, clock),
        clock,
        Dispatchers.Unconfined,
    )

    /** The mark the step 8 build stored for [ruleId] of [app] (its scan showed the uncorrelated R findings). */
    private fun step8Mark(app: InstalledApp, ruleId: String, status: MarkStatus): FindingMark {
        val source = InstallSourceClassifier.classify(app)
        val finding = TestFindingRules.app.check(app, source, clock.now()).findings.single { it.ruleId == ruleId }
        return FindingMark(
            findingId = finding.id,
            status = status,
            signerDigest = app.signerDigest,
            evidenceFingerprint = finding.evidenceFingerprint(),
            markedOn = LocalDate.of(2026, 10, 12),
        )
    }

    private suspend fun writeStep8Marks() {
        marks.save(step8Mark(notifier, "R-04", MarkStatus.REVIEWED))
        marks.save(step8Mark(sideloaded, "R-07", MarkStatus.DISMISSED))
    }

    private suspend fun scan(): AppScan = (session.scan() as DomainResult.Success).value

    private fun AppScan.statusOf(packageName: String, ruleId: String): FindingStatus =
        apps.single { it.app.packageName == packageName }.findings.single { it.ruleId == ruleId }.status

    private suspend fun assertBothMarksKeptAndApplied(scan: AppScan) {
        assertEquals("both marks stored", 2, marks.marks().size)
        assertEquals(FindingStatus.REVIEWED, scan.statusOf(NOTIFIER, "R-04"))
        assertEquals(FindingStatus.DISMISSED, scan.statusOf(SIDELOADED, "R-07"))
    }

    /** The owner's path: dashboard (no scan), then App Security (one scan), with C-02 firing for the marked app. */
    @Test
    fun theFirstScanAfterTheUpgradeKeepsStep8Marks() = runTest {
        writeStep8Marks()

        val scan = scan()

        assertEquals("C-02 is shown", FindingStatus.ACTIVE, scan.statusOf(SIDELOADED, "C-02"))
        assertBothMarksKeptAndApplied(scan)
    }

    /** Then the alert center and App Security again: more scans, also without Usage Access. */
    @Test
    fun laterScansKeepStep8MarksWithOrWithoutHistory() = runTest {
        writeStep8Marks()
        scan()
        history = BackgroundHistory.NoUsageAccess
        scan()
        history = BackgroundHistory.Unreadable

        assertBothMarksKeptAndApplied(scan())
    }

    /**
     * A single scan in which Android doesn't report an app's notification access (the read failed, so the access is
     * "not available" and R-04 doesn't fire); the next scan reads it again. The mark must survive.
     */
    @Test
    fun aMarkSurvivesOneScanWithAnUnreadableAccess() = runTest {
        writeStep8Marks()
        val unreadable = notifier.specialAccess + (SpecialAccess.NOTIFICATION_ACCESS to AccessState.NOT_AVAILABLE)
        installed.apps = listOf(notifier.copy(specialAccess = unreadable), sideloaded, debug)
        scan()
        installed.apps = listOf(notifier, sideloaded, debug)

        assertBothMarksKeptAndApplied(scan())
    }

    /**
     * A single scan that doesn't list an app (Android had no package info for it at that moment, for example while
     * it was being updated: `appPackage` returned null); the next scan lists it again. The mark must survive.
     */
    @Test
    fun aMarkSurvivesOneScanWithoutTheApp() = runTest {
        writeStep8Marks()
        installed.apps = listOf(notifier, debug)
        installed.listedWithoutInfo = setOf(SIDELOADED) // step 11c: in the package list, no package information
        scan()
        installed.apps = listOf(notifier, sideloaded, debug)
        installed.listedWithoutInfo = emptySet()

        assertBothMarksKeptAndApplied(scan())
    }

    /** Uninstalled (absent from a package list that was read and isn't empty): the app's mark is removed. */
    @Test
    fun anUninstalledAppLosesItsMark() = runTest {
        writeStep8Marks()
        installed.apps = listOf(notifier, debug)

        scan()

        assertEquals(listOf(step8Mark(notifier, "R-04", MarkStatus.REVIEWED)), marks.marks())
    }

    /** Listed, but no package information in this scan: the mark is kept and the scan counts 1 incomplete app. */
    @Test
    fun aListedButUnreadableAppKeepsItsMarkAndIsCounted() = runTest {
        writeStep8Marks()
        installed.apps = listOf(notifier, debug)
        installed.listedWithoutInfo = setOf(SIDELOADED)

        val scan = scan()

        assertEquals(1, scan.incompleteApps)
        assertEquals(2, marks.marks().size)
    }

    /** An empty package list proves nothing about what is installed: nothing is removed. */
    @Test
    fun anEmptyPackageListRemovesNothing() = runTest {
        writeStep8Marks()
        installed.apps = emptyList()

        scan()

        assertEquals(2, marks.marks().size)
    }

    /** A package list that couldn't be read fails the scan before any mark is read: nothing is removed. */
    @Test
    fun aFailedPackageListRemovesNothing() = runTest {
        writeStep8Marks()
        installed.failNextRead = java.io.IOException("binder")

        assertEquals(false, session.scan() is DomainResult.Success)
        assertEquals(2, marks.marks().size)
    }

    /**
     * The access was turned off (the finding is gone for good, the app is installed): the mark is kept and doesn't
     * apply; turned on again with the same evidence, it applies again.
     */
    @Test
    fun aFindingGoneBecauseTheAccessWasTurnedOffKeepsItsMarkUnapplied() = runTest {
        writeStep8Marks()
        installed.apps = listOf(notifier.copy(specialAccess = access()), sideloaded, debug)

        val off = scan()

        assertEquals(true, off.apps.single { it.app.packageName == NOTIFIER }.findings.isEmpty())
        assertEquals(2, marks.marks().size)
        assertEquals(false, off.markedOn.containsKey(step8Mark(notifier, "R-04", MarkStatus.REVIEWED).findingId))
        installed.apps = listOf(notifier, sideloaded, debug)
        assertBothMarksKeptAndApplied(scan())
    }

    /**
     * Step 11e: Android gave no signing certificates for the app in this scan (unknown signer): the mark is kept and
     * doesn't apply, and the app counts as not fully read; with the signer back, it applies again.
     */
    @Test
    fun anUnknownSignerKeepsTheMarkUnapplied() = runTest {
        writeStep8Marks()
        installed.apps = listOf(notifier.copy(signerDigests = emptyList()), sideloaded, debug)
        installed.readFailures = setOf(NOTIFIER)

        val unknown = scan()

        assertEquals(2, marks.marks().size)
        assertEquals(FindingStatus.ACTIVE, unknown.statusOf(NOTIFIER, "R-04"))
        assertEquals(1, unknown.incompleteApps)
        installed.apps = listOf(notifier, sideloaded, debug)
        installed.readFailures = emptySet()
        assertBothMarksKeptAndApplied(scan())
    }

    /** Step 11e: a mark set while the signer was unknown is kept (never applied) when a known signer is read. */
    @Test
    fun aMarkWithAnUnknownSignerIsKeptWhenTheSignerIsKnown() = runTest {
        val unknown = step8Mark(notifier, "R-04", MarkStatus.REVIEWED).copy(signerDigest = "")
        marks.save(unknown)

        val scan = scan()

        assertEquals(listOf(unknown), marks.marks())
        assertEquals(FindingStatus.ACTIVE, scan.statusOf(NOTIFIER, "R-04"))
    }

    /** Step 11e: the same known signer: the mark applies. */
    @Test
    fun theSameKnownSignerApplies() = runTest {
        writeStep8Marks()

        assertBothMarksKeptAndApplied(scan())
    }

    /** Step 11e: another known signer (the app was replaced by another publisher's): the mark is removed. */
    @Test
    fun anotherKnownSignerRemovesTheMark() = runTest {
        writeStep8Marks()
        val replaced = notifier.copy(signerDigests = listOf(AppSecurityTestData.OTHER_SIGNER))
        installed.apps = listOf(replaced, sideloaded, debug)

        val scan = scan()

        assertEquals(listOf(step8Mark(sideloaded, "R-07", MarkStatus.DISMISSED)), marks.marks())
        assertEquals(FindingStatus.ACTIVE, scan.statusOf(NOTIFIER, "R-04"))
    }

    private companion object {
        const val NOTIFIER = "test.app.notifier"
        const val SIDELOADED = "test.app.sideloaded"
        const val DEBUG = "test.app.debug"
        const val RECORD_AUDIO = "android.permission.RECORD_AUDIO"
    }
}
