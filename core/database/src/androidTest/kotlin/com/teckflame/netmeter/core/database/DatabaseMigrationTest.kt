package com.teckflame.netmeter.core.database

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V04-007 baseline and TC-V05-010 (Testing Strategy §8, PRIV-CTRL-013): schema 1 is created from the committed
 * `schemas/.../1.json`, and Room opens it with the current code, migrating it, and validates it. 1 → 2 (V0.5, OD-046)
 * keeps every history row unchanged and adds an empty finding-marks table; the result is validated against the
 * committed `2.json`. Every later version adds its N−1 → N and 1 → N tests here.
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
    }
}
