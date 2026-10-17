package com.teckflame.netmeter.core.data.history

import android.content.Context
import android.os.SystemClock
import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultBaselineAnchorRepository
import com.teckflame.netmeter.core.data.repository.DefaultFindingMarkRepository
import com.teckflame.netmeter.core.data.repository.DefaultSeenFindingRepository
import com.teckflame.netmeter.core.data.repository.DefaultUsageHistoryRepository
import com.teckflame.netmeter.core.database.NetMeterDatabase
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.baseline.AnchorReason
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.time.Clock
import com.teckflame.netmeter.core.domain.usecase.DeleteAllDataUseCase
import com.teckflame.netmeter.core.domain.usecase.PurgeExpiredHistoryUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * TC-V04-009 and TC-V04-004 (FR-APP-005, FR-TRAFFIC-007, PRIV-CTRL-005): after delete all, and after a retention
 * purge, no deleted data is left in the database files. Rows with unique marker package names are stored in a real
 * file database (this test APK's own `databases/` directory), deleted through the repository, and then the raw
 * bytes of `netmeter.db` and `netmeter.db-wal` are searched: the deleted markers are gone, kept rows stay, and the
 * WAL is 0 bytes. The files themselves remain (decision 2026-10-07). Also checks that `secure_delete` is on.
 *
 * TC-V05-023 (V0.5, OD-046, RISK-049): Delete all through `DeleteAllDataUseCase` also removes every finding mark;
 * no mark row remains, a marker stored in the marks is in neither file, and the WAL is 0 bytes.
 *
 * TC-V09-008 (V0.9, schema 4): the same for baseline anchors, first-seen times, and the last visit.
 */
@RunWith(AndroidJUnit4::class)
class DeleteAllErasesDataTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: NetMeterDatabase
    private lateinit var repository: DefaultUsageHistoryRepository

    private val databaseFile: File get() = context.getDatabasePath(NetMeterDatabase.NAME)
    private val walFile: File get() = File(databaseFile.path + "-wal")

    @Before
    fun open() {
        context.deleteDatabase(NetMeterDatabase.NAME)
        database = NetMeterDatabase.build(context, Dispatchers.IO)
        repository = DefaultUsageHistoryRepository(
            database,
            database.historyDao(),
            database.baselineDao(),
            database.baselineStateDao(),
            Dispatchers.IO,
        )
    }

    @After
    fun close() {
        database.close()
        context.deleteDatabase(NetMeterDatabase.NAME)
    }

    private fun bytesOf(file: File): ByteArray = if (file.exists()) file.readBytes() else ByteArray(0)

    private fun ByteArray.contains(marker: ByteArray): Boolean =
        (0..size - marker.size).any { start -> marker.indices.all { this[start + it] == marker[it] } }

    private fun markerInFiles(): Boolean = bytesOf(databaseFile).contains(MARKER) || bytesOf(walFile).contains(MARKER)

    private fun inFiles(marker: String): Boolean {
        val bytes = marker.toByteArray(Charsets.UTF_8)
        return bytesOf(databaseFile).contains(bytes) || bytesOf(walFile).contains(bytes)
    }

    private suspend fun storeDays(days: List<LocalDate>, marker: String) {
        days.forEach { day ->
            val apps = (0 until APPS_PER_DAY).map { index ->
                DailyAppUsage(
                    day = day,
                    app = AppKey.Package("$marker.$index"),
                    network = UsageNetwork.WIFI,
                    foreground = ByteCounts(1, 1),
                    background = ByteCounts.ZERO,
                )
            }
            repository.replaceDay(DayRecord(day, apps, emptyList()))
        }
    }

    /** PRIV-CTRL-005: set when the database opens, on the connection that writes. */
    @Test
    fun secureDeleteIsOn(): Unit = runBlocking {
        val value = database.useWriterConnection { connection ->
            connection.usePrepared("PRAGMA secure_delete") {
                it.step()
                it.getLong(0)
            }
        }
        assertEquals("PRAGMA secure_delete", 1L, value)
    }

    /**
     * Retention 30 days: the purged days' marker is gone from both files, the kept days' marker and rows stay, the
     * WAL is 0 bytes. The old days are checkpointed into `netmeter.db` first (as SQLite does over time), so the
     * purge must also erase them there, not only in the WAL.
     */
    @Test
    fun purgeLeavesNoPurgedDataInTheFiles(): Unit = runBlocking {
        val today = LocalDate.of(2026, 10, 8)
        val zone = ZoneId.systemDefault()
        val clock = object : Clock {
            override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

            override fun now(): Instant = today.atStartOfDay(zone).plusHours(NOON_HOURS).toInstant()

            override fun zone(): ZoneId = zone
        }
        val settings = MemorySettings(HistorySettings(retention = RetentionPeriod.DAYS_30))
        storeDays((OLD_FROM downTo OLD_TO).map { today.minusDays(it) }, PURGED_MARKER)
        assertTrue(database.truncateWal()) // the old days now live in netmeter.db
        storeDays((KEPT_FROM downTo 1L).map { today.minusDays(it) }, KEPT_MARKER)
        assertTrue("both markers stored before the purge", inFiles(PURGED_MARKER) && inFiles(KEPT_MARKER))

        PurgeExpiredHistoryUseCase(repository, settings, clock)()

        assertFalse("purged marker found in the files", inFiles(PURGED_MARKER))
        assertTrue("kept marker missing from the files", inFiles(KEPT_MARKER))
        val keptDays = repository.appUsage(LocalDate.MIN, LocalDate.MAX).map { it.day }.distinct()
        assertEquals(KEPT_FROM.toInt(), keptDays.size)
        assertEquals("netmeter.db-wal length", 0L, if (walFile.exists()) walFile.length() else 0L)
    }

    private class MemorySettings(initial: HistorySettings) : HistorySettingsRepository {
        private val state = MutableStateFlow(initial)

        override fun settings(): Flow<HistorySettings> = state

        override suspend fun current(): HistorySettings = state.value

        override suspend fun update(transform: (HistorySettings) -> HistorySettings) = state.update(transform)
    }

    @Test
    fun deleteAllLeavesNoDeletedDataInTheFiles(): Unit = runBlocking {
        // 60 days with many rows each, so the data fills many pages in both the WAL and the database file.
        val first = LocalDate.of(2026, 8, 1)
        repeat(DAYS) { offset ->
            val day = first.plusDays(offset.toLong())
            val apps = (0 until APPS_PER_DAY).map { index ->
                DailyAppUsage(
                    day = day,
                    app = AppKey.Package("$MARKER_TEXT.$index"),
                    network = UsageNetwork.WIFI,
                    foreground = ByteCounts(1_000L + index, 10),
                    background = ByteCounts.ZERO,
                )
            }
            repository.replaceDay(
                DayRecord(day, apps, listOf(DailyDeviceUsage(day, UsageNetwork.WIFI, ByteCounts(5_000, 50)))),
            )
        }
        assertTrue("the marker must be found before deleting, or the search proves nothing", markerInFiles())

        repository.deleteAll()

        assertTrue(repository.appUsage(LocalDate.MIN, LocalDate.MAX).isEmpty())
        assertTrue("the database file remains", databaseFile.exists())
        assertFalse("marker found in netmeter.db", bytesOf(databaseFile).contains(MARKER))
        assertFalse("marker found in netmeter.db-wal", bytesOf(walFile).contains(MARKER))
        assertEquals("netmeter.db-wal length", 0L, if (walFile.exists()) walFile.length() else 0L)
    }

    /** TC-V05-023, and at schema 3 (V0.7, TC-V07-009): marks and history together, through the app's use case. */
    @Test
    fun deleteAllRemovesFindingMarksAndLeavesNoneInTheFiles(): Unit = runBlocking {
        val marks = DefaultFindingMarkRepository(database.findingMarkDao(), { database.truncateWal() }, Dispatchers.IO)
        storeDays((1L..MARKED_DAYS).map { LocalDate.of(2026, 9, 1).plusDays(it) }, MARKER_TEXT)
        repeat(MARKS) { index ->
            marks.save(
                FindingMark(
                    findingId = index.toString().padStart(HEX, '0'),
                    status = if (index % 2 == 0) MarkStatus.REVIEWED else MarkStatus.DISMISSED,
                    signerDigest = "$MARK_MARKER.$index",
                    evidenceFingerprint = "$MARK_MARKER.evidence.$index",
                    markedOn = LocalDate.of(2026, 10, 9),
                    // V0.7 schema 3: the two new columns go with the rows (TC-V07-009, plan §5.2).
                    classification = Classification.INFORMATIONAL,
                    evidenceKinds = setOf(EvidenceKind.SPECIAL_ACCESS_ENABLED, EvidenceKind.INSTALL_SOURCE),
                ),
            )
        }
        assertEquals(MARKS, database.findingMarkDao().count())
        assertTrue("the mark marker must be found before deleting", inFiles(MARK_MARKER))

        val clock = object : Clock {
            override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

            override fun now(): Instant = Instant.parse("2026-10-09T12:00:00Z")

            override fun zone(): ZoneId = ZoneId.of("UTC")
        }
        DeleteAllDataUseCase(repository, MemorySettings(HistorySettings()), marks, clock)()

        assertEquals(0, database.findingMarkDao().count())
        assertTrue(marks.marks().isEmpty())
        assertTrue(repository.appUsage(LocalDate.MIN, LocalDate.MAX).isEmpty())
        assertFalse("mark marker found in the files", inFiles(MARK_MARKER))
        assertFalse("history marker found in the files", inFiles(MARKER_TEXT))
        assertEquals("netmeter.db-wal length", 0L, if (walFile.exists()) walFile.length() else 0L)
    }

    /**
     * TC-V09-008 (V0.9, schema 4, OD-093, OD-096): Delete all also removes every baseline anchor and first-seen time
     * and clears the last visit; no anchor or first-seen row remains, their markers are in neither file, the WAL is 0
     * bytes. The retention purge leaves both tables.
     */
    @Test
    fun deleteAllRemovesAnchorsSeenFindingsAndTheLastVisit(): Unit = runBlocking {
        val anchors = DefaultBaselineAnchorRepository(database.baselineStateDao(), Dispatchers.IO)
        val seen = DefaultSeenFindingRepository(database.baselineStateDao(), Dispatchers.IO)
        storeDays((1L..MARKED_DAYS).map { LocalDate.of(2026, 9, 1).plusDays(it) }, MARKER_TEXT)
        repeat(MARKS) { index ->
            val day = LocalDate.of(2026, 9, 2)
            anchors.save(listOf(BaselineAnchor("$ANCHOR_MARKER.$index", day, "$ANCHOR_MARKER.s", AnchorReason.FIRST)))
        }
        val firstSeen = Instant.parse("2026-10-09T12:00:00Z")
        // Unique before padding: "$SEEN_MARKER$it".padEnd(...) made 1/10, 2/20, 3/30, 4/40 the same id.
        val ids = (0 until MARKS).map { (SEEN_MARKER + it.toString().padStart(ID_DIGITS, '0')).padEnd(HEX, '0') }
        seen.add(ids.associateWith { firstSeen })
        assertEquals("setup: every anchor stored", MARKS, anchors.anchors().size)
        assertEquals("setup: every first-seen time stored", MARKS, seen.firstSeen().size)
        val settings = MemorySettings(HistorySettings(alertsLastVisit = Instant.parse("2026-10-09T11:00:00Z")))
        val clock = object : Clock {
            override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

            override fun now(): Instant = Instant.parse("2026-10-09T12:00:00Z")

            override fun zone(): ZoneId = ZoneId.of("UTC")
        }
        PurgeExpiredHistoryUseCase(repository, settings, clock)()
        assertEquals("the purge leaves anchors", MARKS, anchors.anchors().size)
        assertEquals("the purge leaves first-seen times", MARKS, seen.firstSeen().size)
        assertTrue("the markers must be found before deleting", inFiles(ANCHOR_MARKER) && inFiles(SEEN_MARKER))

        val marks = DefaultFindingMarkRepository(database.findingMarkDao(), { database.truncateWal() }, Dispatchers.IO)
        DeleteAllDataUseCase(repository, settings, marks, clock)()

        assertTrue(anchors.anchors().isEmpty())
        assertTrue(seen.firstSeen().isEmpty())
        assertEquals(null, settings.current().alertsLastVisit)
        assertFalse("anchor marker found in the files", inFiles(ANCHOR_MARKER))
        assertFalse("first-seen marker found in the files", inFiles(SEEN_MARKER))
        assertEquals("netmeter.db-wal length", 0L, if (walFile.exists()) walFile.length() else 0L)
    }

    private companion object {
        const val ANCHOR_MARKER = "zz.anchor.marker"

        /** Finding ids are hex: a hex marker, padded to 64 characters. */
        const val SEEN_MARKER = "5ee0f1d0c0ffee"

        /** Digits of the index in a first-seen id: enough for [MARKS] (50). */
        const val ID_DIGITS = 4
        const val MARK_MARKER = "zz.findingmark.marker"
        const val MARKS = 50
        const val MARKED_DAYS = 10L
        const val HEX = 64
        const val MARKER_TEXT = "zz.deleteall.marker"
        val MARKER = MARKER_TEXT.toByteArray(Charsets.UTF_8)
        const val DAYS = 60
        const val APPS_PER_DAY = 40
        const val PURGED_MARKER = "zz.purged.marker"
        const val KEPT_MARKER = "zz.kept.marker"
        const val OLD_FROM = 90L
        const val OLD_TO = 40L
        const val KEPT_FROM = 20L
        const val NOON_HOURS = 12L
    }
}
