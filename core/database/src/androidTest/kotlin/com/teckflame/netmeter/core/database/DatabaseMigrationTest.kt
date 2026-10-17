package com.teckflame.netmeter.core.database

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.security.MessageDigest

/**
 * TC-V04-007 baseline and TC-V05-010 (Testing Strategy §8, PRIV-CTRL-013): schema 1 is created from the committed
 * `schemas/.../1.json`, and Room opens it with the current code, migrating it, and validates it. 1 → 2 (V0.5, OD-046)
 * keeps every history row unchanged and adds an empty finding-marks table; the result is validated against the
 * committed `2.json`. 2 → 3 (V0.7, OD-071, TC-V07-009) adds two nullable mark columns; tested 2 → 3, 1 → 2 → 3 with
 * rows written at each old version, 1 → 3 in one step, and through the app's own Room setup. 3 → 4 (V0.9, OD-093,
 * OD-096, TC-V09-008) adds the empty tables `baseline_anchor` and `seen_finding`; tested 3 → 4 with V0.7 marks
 * (classification and evidence kinds), 2 → 4, 1 → 4, and a schema 3 file through the app's own Room setup. Every
 * later version adds its N−1 → N and 1 → N tests here.
 * Uses only the test APK's own storage. Locally, build twice after a schema change (the first build's test APK
 * lacks the new JSON).
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = instrumentation.targetContext.getDatabasePath(TEST_DB)

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, file, AndroidSQLiteDriver(), NetMeterDatabase::class)

    @After
    fun deleteDatabase() {
        instrumentation.targetContext.deleteDatabase(TEST_DB)
    }

    @Test
    fun schema1OpensWithTheCurrentCode(): Unit = runTest {
        helper.createDatabase(1).use { connection ->
            connection.execSQL(
                "INSERT INTO app_daily_usage (day, app_key, network, fg_rx_bytes, fg_tx_bytes, bg_rx_bytes, " +
                    "bg_tx_bytes) VALUES (20367, 'pkg:a', 0, 1, 2, 3, 4)",
            )
        }

        val database = Room.databaseBuilder<NetMeterDatabase>(instrumentation.targetContext, TEST_DB)
            .setDriver(AndroidSQLiteDriver())
            .addMigrations(*NetMeterDatabase.MIGRATIONS.toTypedArray())
            .build()
        try {
            assertEquals(
                listOf(AppDailyUsageEntity(20367, "pkg:a", 0, 1, 2, 3, 4)),
                database.historyDao().appUsage(Long.MIN_VALUE, Long.MAX_VALUE),
            )
        } finally {
            database.close()
        }
    }

    /** TC-V05-010: 1 → 2 keeps the history rows exactly and adds an empty `finding_acknowledgement` table. */
    @Test
    fun migration1To2KeepsHistoryAndAddsAnEmptyMarksTable(): Unit = runTest {
        helper.createDatabase(1).use { connection ->
            connection.execSQL(
                "INSERT INTO app_daily_usage (day, app_key, network, fg_rx_bytes, fg_tx_bytes, bg_rx_bytes, " +
                    "bg_tx_bytes) VALUES (20367, 'pkg:a', 0, 1, 2, 3, 4), (20368, 'cat:SYSTEM', 1, 5, 6, 7, 8)",
            )
            connection.execSQL(
                "INSERT INTO device_daily_usage (day, network, rx_bytes, tx_bytes) VALUES (20367, 0, 9, 10)",
            )
        }

        helper.runMigrationsAndValidate(2, listOf(NetMeterDatabase.MIGRATION_1_2)).use { connection ->
            assertEquals(2L, connection.single("SELECT COUNT(*) FROM app_daily_usage"))
            val appBytes = "SELECT SUM(fg_rx_bytes + fg_tx_bytes + bg_rx_bytes + bg_tx_bytes) FROM app_daily_usage"
            assertEquals(36L, connection.single(appBytes))
            assertEquals(19L, connection.single("SELECT SUM(rx_bytes + tx_bytes) FROM device_daily_usage"))
            assertEquals(0L, connection.single("SELECT COUNT(*) FROM finding_acknowledgement"))
            assertEquals(2L, connection.single("PRAGMA user_version"))
        }
    }

    /**
     * TC-V07-009 (RISK-057): 2 → 3 with real V0.5/V0.6 rows (history and marks for R-02 and R-04): every column of
     * every row is unchanged, and the two new mark columns are null ("marked before V0.7"). Validated against
     * `3.json`.
     */
    @Test
    fun migration2To3KeepsEveryRowAndAddsNullMarkColumns(): Unit = runTest {
        helper.createDatabase(2).use { connection ->
            connection.writeHistory()
            connection.writeMarks()
        }

        helper.runMigrationsAndValidate(3, listOf(NetMeterDatabase.MIGRATION_2_3)).use { connection ->
            connection.assertHistory()
            connection.assertMarksWithNullNewColumns()
            assertEquals(3L, connection.single("PRAGMA user_version"))
        }
    }

    /** TC-V07-009: the whole chain 1 → 2 → 3, with history written at 1 and marks written at 2. */
    @Test
    fun migration1To3KeepsRowsWrittenAtEachOldVersion(): Unit = runTest {
        helper.createDatabase(1).use { it.writeHistory() }
        helper.runMigrationsAndValidate(2, listOf(NetMeterDatabase.MIGRATION_1_2)).use { it.writeMarks() }

        helper.runMigrationsAndValidate(3, listOf(NetMeterDatabase.MIGRATION_2_3)).use { connection ->
            connection.assertHistory()
            connection.assertMarksWithNullNewColumns()
        }
    }

    /** TC-V07-009: 1 → 3 in one go with every migration (as an app that skipped V0.5 and V0.6 would). */
    @Test
    fun migration1To3InOneStep(): Unit = runTest {
        helper.createDatabase(1).use { it.writeHistory() }

        helper.runMigrationsAndValidate(3, NetMeterDatabase.MIGRATIONS).use { connection ->
            connection.assertHistory()
            assertEquals(0L, connection.single("SELECT COUNT(*) FROM finding_acknowledgement"))
        }
    }

    /**
     * TC-V07-009: a schema 2 file opened with the app's own Room setup (`NetMeterDatabase.build`: migrations only,
     * no destructive fallback, the gate forbids it) is migrated and keeps its marks; a new mark stores both columns.
     */
    @Test
    fun theAppsRoomSetupOpensASchema2FileWithoutLosingData(): Unit = runTest {
        helper.createDatabase(2).use { connection ->
            connection.writeHistory()
            connection.writeMarks()
        }

        val database = NetMeterDatabase.build(instrumentation.targetContext, Dispatchers.IO, TEST_DB)
        try {
            val dao = database.findingMarkDao()
            assertEquals(listOf(R02_MARK, R04_MARK), dao.all())
            assertEquals(2, database.historyDao().appUsage(Long.MIN_VALUE, Long.MAX_VALUE).size)
            val v07 = R02_MARK.copy(status = 0, classification = "SUSPICIOUS", evidenceKinds = "BACKGROUND_DATA")
            dao.save(v07)
            assertEquals(listOf(v07, R04_MARK), dao.all())
        } finally {
            database.close()
        }
    }

    /**
     * TC-V09-008: 3 → 4 with real V0.7 rows (history, and marks with `classification` and `evidence_kinds`): every
     * column of every row is unchanged, and the two new tables exist and are empty. Validated against `4.json`.
     */
    @Test
    fun migration3To4KeepsEveryRowAndAddsTwoEmptyTables(): Unit = runTest {
        helper.createDatabase(3).use { connection ->
            connection.writeHistory()
            connection.writeV07Marks()
        }

        helper.runMigrationsAndValidate(4, listOf(NetMeterDatabase.MIGRATION_3_4)).use { connection ->
            connection.assertHistory()
            connection.assertV07Marks()
            connection.assertEmptyBaselineTables()
            assertEquals(4L, connection.single("PRAGMA user_version"))
        }
    }

    /** TC-V09-008: 2 → 3 → 4, history and V0.5/V0.6 marks written at 2 (their new columns stay null). */
    @Test
    fun migration2To4KeepsEveryRow(): Unit = runTest {
        helper.createDatabase(2).use { connection ->
            connection.writeHistory()
            connection.writeMarks()
        }

        helper.runMigrationsAndValidate(
            4,
            listOf(NetMeterDatabase.MIGRATION_2_3, NetMeterDatabase.MIGRATION_3_4),
        ).use { connection ->
            connection.assertHistory()
            connection.assertMarksWithNullNewColumns()
            connection.assertEmptyBaselineTables()
        }
    }

    /** TC-V09-008: 1 → 4 in one go with every migration (an app that skipped V0.5 to V0.7). */
    @Test
    fun migration1To4InOneStep(): Unit = runTest {
        helper.createDatabase(1).use { it.writeHistory() }

        helper.runMigrationsAndValidate(4, NetMeterDatabase.MIGRATIONS).use { connection ->
            connection.assertHistory()
            assertEquals(0L, connection.single("SELECT COUNT(*) FROM finding_acknowledgement"))
            connection.assertEmptyBaselineTables()
        }
    }

    /**
     * TC-V09-008: a schema 3 file opened with the app's own Room setup is migrated, keeps its history and V0.7 marks,
     * and stores an anchor and a first-seen time.
     */
    @Test
    fun theAppsRoomSetupOpensASchema3FileWithoutLosingData(): Unit = runTest {
        helper.createDatabase(3).use { connection ->
            connection.writeHistory()
            connection.writeV07Marks()
        }

        val database = NetMeterDatabase.build(instrumentation.targetContext, Dispatchers.IO, TEST_DB)
        try {
            assertEquals(listOf(R02_MARK_V07, R04_MARK_V07), database.findingMarkDao().all())
            assertEquals(2, database.historyDao().appUsage(Long.MIN_VALUE, Long.MAX_VALUE).size)
            val state = database.baselineStateDao()
            val anchor = BaselineAnchorEntity("pkg:test.app.marked", 20_380L, "a".repeat(64), "first")
            state.saveAnchors(listOf(anchor))
            state.addSeen(listOf(SeenFindingEntity(id("R-02"), 1_760_000_000_000L)))
            assertEquals(listOf(anchor), state.anchors())
            assertEquals(listOf(SeenFindingEntity(id("R-02"), 1_760_000_000_000L)), state.seen())
        } finally {
            database.close()
        }
    }

    private fun SQLiteConnection.writeHistory() {
        execSQL(
            "INSERT INTO app_daily_usage (day, app_key, network, fg_rx_bytes, fg_tx_bytes, bg_rx_bytes, " +
                "bg_tx_bytes) VALUES (20367, 'pkg:a', 0, 1, 2, 3, 4), (20368, 'cat:SYSTEM', 1, 5, 6, 7, 8)",
        )
        execSQL("INSERT INTO device_daily_usage (day, network, rx_bytes, tx_bytes) VALUES (20367, 0, 9, 10)")
    }

    /** Marks as V0.5/V0.6 wrote them (schema 2): R-02 reviewed, R-04 dismissed. */
    private fun SQLiteConnection.writeMarks() {
        listOf(R02_MARK, R04_MARK).forEach { mark ->
            execSQL(
                "INSERT INTO finding_acknowledgement (finding_id, status, signer_digest, evidence_fingerprint, " +
                    "marked_on) VALUES ('${mark.findingId}', ${mark.status}, '${mark.signerDigest}', " +
                    "'${mark.evidenceFingerprint}', ${mark.markedOn})",
            )
        }
    }

    /** Marks as V0.7 writes them (schema 3): both new columns set. */
    private fun SQLiteConnection.writeV07Marks() {
        listOf(R02_MARK_V07, R04_MARK_V07).forEach { mark ->
            execSQL(
                "INSERT INTO finding_acknowledgement (finding_id, status, signer_digest, evidence_fingerprint, " +
                    "marked_on, classification, evidence_kinds) VALUES ('${mark.findingId}', ${mark.status}, " +
                    "'${mark.signerDigest}', '${mark.evidenceFingerprint}', ${mark.markedOn}, " +
                    "'${mark.classification}', '${mark.evidenceKinds}')",
            )
        }
    }

    private fun SQLiteConnection.assertV07Marks() {
        assertEquals(
            listOf(R02_MARK_V07, R04_MARK_V07).map {
                "${it.findingId}|${it.status}|${it.signerDigest}|${it.evidenceFingerprint}|${it.markedOn}|" +
                    "${it.classification}|${it.evidenceKinds}"
            },
            rows(
                "SELECT finding_id, status, signer_digest, evidence_fingerprint, marked_on, classification, " +
                    "evidence_kinds FROM finding_acknowledgement ORDER BY status",
                7,
            ),
        )
    }

    private fun SQLiteConnection.assertEmptyBaselineTables() {
        assertEquals(0L, single("SELECT COUNT(*) FROM baseline_anchor"))
        assertEquals(0L, single("SELECT COUNT(*) FROM seen_finding"))
    }

    private fun SQLiteConnection.assertHistory() {
        assertEquals(
            listOf(
                "20367|pkg:a|0|1|2|3|4",
                "20368|cat:SYSTEM|1|5|6|7|8",
            ),
            rows(
                "SELECT day, app_key, network, fg_rx_bytes, fg_tx_bytes, bg_rx_bytes, bg_tx_bytes " +
                    "FROM app_daily_usage ORDER BY day",
                7,
            ),
        )
        assertEquals(listOf("20367|0|9|10"), rows("SELECT day, network, rx_bytes, tx_bytes FROM device_daily_usage", 4))
    }

    private fun SQLiteConnection.assertMarksWithNullNewColumns() {
        assertEquals(
            listOf(R02_MARK, R04_MARK).map {
                "${it.findingId}|${it.status}|${it.signerDigest}|${it.evidenceFingerprint}|${it.markedOn}|null|null"
            },
            rows(
                "SELECT finding_id, status, signer_digest, evidence_fingerprint, marked_on, classification, " +
                    "evidence_kinds FROM finding_acknowledgement ORDER BY status",
                7,
            ),
        )
    }

    /** Every row of [sql] as its [columns] values joined by `|`; SQL NULL is `null`. */
    private fun SQLiteConnection.rows(sql: String, columns: Int): List<String> = prepare(sql).use { statement ->
        buildList {
            while (statement.step()) {
                add((0 until columns).joinToString("|") { if (statement.isNull(it)) "null" else statement.getText(it) })
            }
        }
    }

    /** Every step from 1 to the current version has exactly one migration. */
    @Test
    fun everyVersionStepHasAMigration() {
        val steps = NetMeterDatabase.MIGRATIONS.map { it.startVersion to it.endVersion }
        assertEquals((1 until NetMeterDatabase.VERSION).map { it to it + 1 }, steps)
    }

    private fun SQLiteConnection.single(sql: String): Long = prepare(sql).use { statement ->
        statement.step()
        statement.getLong(0)
    }

    private companion object {
        const val TEST_DB = "migration-test.db"

        /** The finding id of [rule] for a synthetic app, as `Finding.stableId`: SHA-256 of "rule|app:package". */
        fun id(rule: String): String = MessageDigest.getInstance("SHA-256")
            .digest("$rule|app:test.app.marked".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        val R02_MARK = FindingMarkEntity(id("R-02"), 0, "a".repeat(64), "b".repeat(64), 20_370L)
        val R04_MARK = FindingMarkEntity(id("R-04"), 1, "c".repeat(64), "d".repeat(64), 20_371L)

        /** V0.7 marks (schema 3): the classification marked and the evidence kinds. */
        val R02_MARK_V07 = R02_MARK.copy(
            classification = "SUSPICIOUS",
            evidenceKinds = "BACKGROUND_DATA,SPECIAL_ACCESS_ENABLED",
        )
        val R04_MARK_V07 = R04_MARK.copy(classification = "INFORMATIONAL", evidenceKinds = "SPECIAL_ACCESS_ENABLED")
    }
}
