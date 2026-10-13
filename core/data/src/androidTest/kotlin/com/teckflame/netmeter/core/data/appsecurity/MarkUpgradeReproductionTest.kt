package com.teckflame.netmeter.core.data.appsecurity

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultFindingMarkRepository
import com.teckflame.netmeter.core.database.FindingMarkEntity
import com.teckflame.netmeter.core.database.NetMeterDatabase
import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.AlertSession
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkSecurityUseCase
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.domain.usecase.UpdateFindingMarksUseCase
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.repository.FakeNetworkSecuritySource
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/**
 * V0.7 step 11b (data loss on the phone: two marks set with the step 8 build were gone after the step 11 build's first
 * scans). Reproduction on a real database file (this test APK's own file, never NetMeter's):
 * 1. a **schema 2 file as the step 8 build left it**: the tables and `room_master_table` of the committed `2.json`,
 *    `user_version` 2, one history row, and two marks in the step 8 row shape (finding id, status ordinal, signer,
 *    evidence fingerprint of the uncorrelated R finding, day; no V0.7 columns);
 * 2. opened by the app's own `NetMeterDatabase.build` (the real 2 → 3 migration and callbacks);
 * 3. the owner's path through the real repository, scan, and sessions: the dashboard (reads `AlertSession`, starts
 *    nothing), App Security (one scan), and the alert center (the network check finishing first, then a scan).
 *
 * The first two tests are the upgrade itself. The last two are a single scan in which a marked finding is
 * transiently absent (an access Android didn't report, or an app it had no package information for at that moment),
 * then present again: they failed before step 11c (the scan deleted the mark of an absent finding for good) and
 * pass with it (the marks survive).
 */
@RunWith(AndroidJUnit4::class)
class MarkUpgradeReproductionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = FakeClock(now = Instant.parse("2026-10-12T21:59:59Z"), zone = CorrelationTestData.zone)
    private lateinit var database: NetMeterDatabase
    private lateinit var marks: DefaultFindingMarkRepository

    private val notifier = app(packageName = NOTIFIER, specialAccess = access(SpecialAccess.NOTIFICATION_ACCESS))
    private val sideloaded = app(
        packageName = SIDELOADED,
        installer = fromFile,
        granted = setOf(RECORD_AUDIO),
        specialAccess = access(SpecialAccess.INSTALL_UNKNOWN_APPS),
    )
    private val debug = app(packageName = DEBUG, debuggable = true)
    private val installed = FakeInstalledAppsRepository(listOf(notifier, sideloaded, debug))
    private val history = FakeBackgroundHistorySource {
        CorrelationTestData.history(mapOf(SIDELOADED to CorrelationTestData.days(4)), window = it)
    }
    private val network = FakeNetworkSecuritySource()

    private lateinit var appScanSession: AppScanSession
    private lateinit var alertSession: AlertSession
    private lateinit var networkSession: NetworkSecuritySession

    /** The two step 8 rows: R-04 reviewed, R-07 (on the app C-02 also reports) dismissed. */
    private val step8Rows: List<FindingMarkEntity> by lazy {
        listOf(step8Row(notifier, "R-04", MarkStatus.REVIEWED), step8Row(sideloaded, "R-07", MarkStatus.DISMISSED))
    }

    private fun step8Row(app: InstalledApp, ruleId: String, status: MarkStatus): FindingMarkEntity {
        val source = InstallSourceClassifier.classify(app)
        val finding = TestFindingRules.app.check(app, source, clock.now()).findings.single { it.ruleId == ruleId }
        return FindingMarkEntity(
            findingId = finding.id,
            status = status.ordinal,
            signerDigest = app.signerDigest,
            evidenceFingerprint = finding.evidenceFingerprint(),
            markedOn = LocalDate.of(2026, 10, 12).toEpochDay(),
        )
    }

    /** Writes the schema 2 file with the platform's SQLite, exactly the statements of `2.json`. */
    private fun writeStep8Database() {
        context.deleteDatabase(TEST_DB)
        val file = context.getDatabasePath(TEST_DB).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            SCHEMA_2.forEach(db::execSQL)
            db.execSQL(
                "INSERT INTO app_daily_usage (day, app_key, network, fg_rx_bytes, fg_tx_bytes, bg_rx_bytes, " +
                    "bg_tx_bytes) VALUES (20367, 'pkg:a', 0, 1, 2, 3, 4)",
            )
            step8Rows.forEach { row ->
                db.execSQL(
                    "INSERT INTO finding_acknowledgement (finding_id, status, signer_digest, evidence_fingerprint, " +
                        "marked_on) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>(row.findingId, row.status, row.signerDigest, row.evidenceFingerprint, row.markedOn),
                )
            }
            db.version = 2
        }
    }

    @Before
    fun upgrade() {
        writeStep8Database()
        database = NetMeterDatabase.build(context, Dispatchers.IO, name = TEST_DB)
        marks = DefaultFindingMarkRepository(database.findingMarkDao(), { database.truncateWal() }, Dispatchers.IO)
        val scanApps = ScanAppsUseCase(
            installed,
            marks,
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            history,
        )
        appScanSession = AppScanSession(scanApps, UpdateFindingMarksUseCase(marks, clock), clock, Dispatchers.IO)
        networkSession = NetworkSecuritySession(ObserveNetworkSecurityUseCase(network, clock, TestFindingRules.network))
        alertSession = AlertSession(appScanSession, networkSession)
    }

    @After
    fun close() {
        database.close()
        context.deleteDatabase(TEST_DB)
    }

    private suspend fun scan(): AppScan = (appScanSession.scan() as DomainResult.Success).value

    private fun AppScan.statusOf(packageName: String, ruleId: String): FindingStatus =
        apps.single { it.app.packageName == packageName }.findings.single { it.ruleId == ruleId }.status

    private suspend fun assertStep8MarksKeptAndApplied(scan: AppScan) {
        assertEquals(
            "the step 8 rows, unchanged (V0.7 columns null)",
            step8Rows.sortedBy { it.findingId },
            database.findingMarkDao().all(),
        )
        assertEquals(FindingStatus.REVIEWED, scan.statusOf(NOTIFIER, "R-04"))
        assertEquals(FindingStatus.DISMISSED, scan.statusOf(SIDELOADED, "R-07"))
    }

    /** The owner's path: dashboard (no scan, nothing to show), then App Security (one scan; C-02 shown). */
    @Test
    fun upgradeThenDashboardThenAppSecurity() = runBlocking {
        assertEquals("migrated with both rows", 2, database.findingMarkDao().count())
        assertNull("the dashboard starts no check", alertSession.latest.first())

        val scan = scan()

        assertEquals(FindingStatus.ACTIVE, scan.statusOf(SIDELOADED, "C-02"))
        assertStep8MarksKeptAndApplied(scan)
    }

    /** Through the alert center: its network check finishes first, then its app scan; then App Security again. */
    @Test
    fun upgradeThenAlertCenterWithTheNetworkCheckFirst() = runBlocking {
        network.send(NetworkSecurityTestData.openWifi)
        val check = launch(Dispatchers.IO) { networkSession.checks().collect {} }
        val networkOnly = alertSession.latest.filterNotNull().first()
        assertEquals("the network check came first", false, networkOnly.appsChecked)
        assertEquals(2, database.findingMarkDao().count())

        scan()
        check.cancel()

        assertStep8MarksKeptAndApplied(scan())
    }

    /** One scan in which Android didn't report the app's notification access; the next one did. */
    @Test
    fun aMarkSurvivesOneScanWithAnUnreadableAccess() = runBlocking {
        val unreadable = notifier.specialAccess + (SpecialAccess.NOTIFICATION_ACCESS to AccessState.NOT_AVAILABLE)
        installed.apps = listOf(notifier.copy(specialAccess = unreadable), sideloaded, debug)
        scan()
        installed.apps = listOf(notifier, sideloaded, debug)

        assertStep8MarksKeptAndApplied(scan())
    }

    /** One scan without the app (no package info at that moment, as during an update); the next lists it. */
    @Test
    fun aMarkSurvivesOneScanWithoutTheApp() = runBlocking {
        installed.apps = listOf(notifier, debug)
        installed.listedWithoutInfo = setOf(SIDELOADED) // step 11c: in the package list, no package information
        scan()
        installed.apps = listOf(notifier, sideloaded, debug)
        installed.listedWithoutInfo = emptySet()

        assertStep8MarksKeptAndApplied(scan())
    }

    private companion object {
        const val TEST_DB = "mark-upgrade-reproduction.db"
        const val NOTIFIER = "test.app.notifier"
        const val SIDELOADED = "test.app.sideloaded"
        const val DEBUG = "test.app.debug"
        const val RECORD_AUDIO = "android.permission.RECORD_AUDIO"

        /** `schemas/.../2.json`: every table and Room's identity hash for version 2. */
        val SCHEMA_2 = listOf(
            "CREATE TABLE IF NOT EXISTS `app_daily_usage` (`day` INTEGER NOT NULL, `app_key` TEXT NOT NULL, " +
                "`network` INTEGER NOT NULL, `fg_rx_bytes` INTEGER NOT NULL, `fg_tx_bytes` INTEGER NOT NULL, " +
                "`bg_rx_bytes` INTEGER NOT NULL, `bg_tx_bytes` INTEGER NOT NULL, " +
                "PRIMARY KEY(`day`, `app_key`, `network`))",
            "CREATE TABLE IF NOT EXISTS `device_daily_usage` (`day` INTEGER NOT NULL, `network` INTEGER NOT NULL, " +
                "`rx_bytes` INTEGER NOT NULL, `tx_bytes` INTEGER NOT NULL, PRIMARY KEY(`day`, `network`))",
            "CREATE TABLE IF NOT EXISTS `finding_acknowledgement` (`finding_id` TEXT NOT NULL, " +
                "`status` INTEGER NOT NULL, `signer_digest` TEXT NOT NULL, `evidence_fingerprint` TEXT NOT NULL, " +
                "`marked_on` INTEGER NOT NULL, PRIMARY KEY(`finding_id`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) " +
                "VALUES(42, '3e0dfe53bb77dc112f68419e6dbf4b06')",
        )
    }
}
