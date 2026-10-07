package com.teckflame.netmeter.core.data.history

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultUsageHistoryRepository
import com.teckflame.netmeter.core.database.NetMeterDatabase
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/**
 * TC-V04-009 (FR-APP-005, PRIV-CTRL-005): after delete all, no deleted data is left in the database files. Rows
 * with a unique marker package name are stored in a real file database (this test APK's own `databases/`
 * directory), deleted through the repository, and then the raw bytes of `netmeter.db` and `netmeter.db-wal` are
 * searched: the marker is gone and the WAL is 0 bytes. The files themselves remain (decision 2026-10-07).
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
        repository = DefaultUsageHistoryRepository(database, database.historyDao(), Dispatchers.IO)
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

    private companion object {
        const val MARKER_TEXT = "zz.deleteall.marker"
        val MARKER = MARKER_TEXT.toByteArray(Charsets.UTF_8)
        const val DAYS = 60
        const val APPS_PER_DAY = 40
    }
}
