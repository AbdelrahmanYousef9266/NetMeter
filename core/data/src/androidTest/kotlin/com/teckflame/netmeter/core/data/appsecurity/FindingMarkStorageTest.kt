package com.teckflame.netmeter.core.data.appsecurity

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultFindingMarkRepository
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.database.NetMeterDatabase
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppInventory
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.MarkChange
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.domain.usecase.UpdateFindingMarksUseCase
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * TC-V05-009 (Room part; FR-APPSEC-004, OD-046): marks stored in the real database (its own file) through
 * [DefaultFindingMarkRepository] and the domain use cases. A mark keeps its finding's status at the next scan; undo
 * removes it; a new signer resets it and removes the row; new evidence shows the finding again and keeps the row
 * (V0.7 step 9, OD-071); a removed app's mark is removed.
 */
@RunWith(AndroidJUnit4::class)
class FindingMarkStorageTest {
    private lateinit var database: NetMeterDatabase
    private lateinit var marks: DefaultFindingMarkRepository
    private val apps = AppsOnDevice()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun open() {
        context.deleteDatabase(TEST_DB)
        database = NetMeterDatabase.build(context, Dispatchers.IO, name = TEST_DB)
        marks = DefaultFindingMarkRepository(database.findingMarkDao(), { database.truncateWal() }, Dispatchers.IO)
    }

    @After
    fun close() {
        database.close()
        context.deleteDatabase(TEST_DB)
    }

    private suspend fun scan(): AppScan {
        val scanApps = ScanAppsUseCase(
            apps,
            marks,
            AndroidClock(),
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )
        return (scanApps() as DomainResult.Success).value
    }

    private suspend fun markTheOnlyFinding(status: MarkStatus) {
        val app = scan().apps.single()
        UpdateFindingMarksUseCase(marks, AndroidClock())(MarkChange.Mark(app, app.findings.single(), status))
    }

    @Test
    fun markSurvivesTheNextScanAndUndoRemovesIt() = runBlocking {
        markTheOnlyFinding(MarkStatus.DISMISSED)

        assertEquals(FindingStatus.DISMISSED, scan().apps.single().findings.single().status)
        assertEquals(1, database.findingMarkDao().count())

        UpdateFindingMarksUseCase(marks, AndroidClock())(MarkChange.Unmark(scan().apps.single().findings.single().id))
        assertEquals(FindingStatus.ACTIVE, scan().apps.single().findings.single().status)
        assertEquals(0, database.findingMarkDao().count())
    }

    @Test
    fun newSignerResetsTheMark() = runBlocking {
        markTheOnlyFinding(MarkStatus.REVIEWED)

        apps.signer = OTHER_SIGNER

        assertEquals(FindingStatus.ACTIVE, scan().apps.single().findings.single().status)
        assertEquals(0, database.findingMarkDao().count())
    }

    /**
     * V0.7 step 9 (OD-071, plan §17): new evidence shows the finding again, but the mark is **kept** (it no longer
     * applies); when the marked evidence returns, it applies again; marking again replaces it.
     */
    @Test
    fun newEvidenceReopensTheMark() = runBlocking {
        markTheOnlyFinding(MarkStatus.REVIEWED)
        val marked = database.findingMarkDao().all().single()

        apps.installer = GALAXY_STORE // still an app store, but a different installer: different evidence
        val reopened = scan()

        assertEquals(FindingStatus.ACTIVE, reopened.apps.single().findings.single().status)
        assertEquals("the mark is still stored", listOf(marked), database.findingMarkDao().all())
        assertTrue("and no longer applies", reopened.markedOn.isEmpty())
        assertTrue("what changed since is known", reopened.sinceMarked.containsKey(marked.findingId))

        apps.installer = PLAY // the marked evidence returns
        assertEquals(FindingStatus.REVIEWED, scan().apps.single().findings.single().status)

        apps.installer = GALAXY_STORE
        markTheOnlyFinding(MarkStatus.DISMISSED) // marked again on the new evidence: replaces the old mark
        assertEquals(1, database.findingMarkDao().count())
        assertEquals(FindingStatus.DISMISSED, scan().apps.single().findings.single().status)
        assertTrue(database.findingMarkDao().all().single().evidenceFingerprint != marked.evidenceFingerprint)
    }

    @Test
    fun removedAppLosesItsMark() = runBlocking {
        markTheOnlyFinding(MarkStatus.REVIEWED)

        apps.installed = false

        assertTrue(scan().apps.isEmpty())
        assertEquals(0, database.findingMarkDao().count())
    }

    /** Step 9b: "Reset reviewed findings" removes every mark and leaves the WAL at 0 bytes (no VACUUM). */
    @Test
    fun resetRemovesEveryMarkAndTruncatesTheWal() = runBlocking {
        markTheOnlyFinding(MarkStatus.REVIEWED)
        val wal = File(context.getDatabasePath(TEST_DB).path + "-wal")
        assertTrue("the mark is written to the WAL first", wal.exists() && wal.length() > 0)

        UpdateFindingMarksUseCase(marks, AndroidClock())(MarkChange.ResetAll)

        assertEquals(0, database.findingMarkDao().count())
        assertEquals("WAL length after reset", 0L, if (wal.exists()) wal.length() else 0L)
    }

    /** One app with accessibility turned on, from an app store: rule R-03 gives exactly one finding. */
    private class AppsOnDevice : InstalledAppsRepository {
        var installed = true
        var signer = SIGNER
        var installer = PLAY

        override val ownPackageName = "com.teckflame.netlucid"

        /**
         * V0.7 step 11c: an uninstalled app is absent from a package list that isn't empty (a device always lists
         * other packages, NetMeter at least); an empty list removes no mark.
         */
        override suspend fun inventory(): AppInventory = if (installed) {
            AppInventory(installedApps(), 0)
        } else {
            AppInventory(emptyList(), 0, listedPackages = setOf(ownPackageName))
        }

        override suspend fun installedApps(): List<InstalledApp> = if (!installed) {
            emptyList()
        } else {
            listOf(
                InstalledApp(
                    packageName = "com.example.helper",
                    uid = 10_400,
                    preinstalled = false,
                    installer = InstallerInfo(installer, installer, null, true),
                    signerDigests = listOf(signer),
                    targetSdk = 35,
                    debuggable = false,
                    grantedPermissions = emptySet(),
                    specialAccess = SpecialAccess.entries.associateWith {
                        if (it == SpecialAccess.ACCESSIBILITY) AccessState.ON else AccessState.OFF
                    },
                    monitoringTool = null,
                    firstInstalled = null,
                    lastUpdated = null,
                ),
            )
        }
    }

    private companion object {
        const val TEST_DB = "finding-mark-storage-test.db"
        const val SIGNER = "1111111111111111111111111111111111111111111111111111111111111111"
        const val OTHER_SIGNER = "2222222222222222222222222222222222222222222222222222222222222222"
        const val PLAY = "com.android.vending"
        const val GALAXY_STORE = "com.sec.android.app.samsungapps"
    }
}
