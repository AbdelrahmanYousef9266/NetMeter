package com.teckflame.netmeter.core.database

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V04-001: the history DAO on Android's framework SQLite (in-memory database; touches no radio or setting).
 * V0.9 step 5: also the baseline DAO's queries over the same rows. Days are epoch days; ranges are
 * `[from, toExclusive)`.
 */
@RunWith(AndroidJUnit4::class)
class HistoryDaoTest {
    private val database = Room.inMemoryDatabaseBuilder<NetMeterDatabase>(
        InstrumentationRegistry.getInstrumentation().targetContext,
    ).setDriver(AndroidSQLiteDriver()).build()
    private val dao = database.historyDao()
    private val baseline = database.baselineDao()

    @After
    fun close() {
        database.close()
    }

    private fun app(day: Long, key: String, network: Int = WIFI, fgRx: Long = 100) =
        AppDailyUsageEntity(day, key, network, fgRx, 1, 0, 0)

    private fun device(day: Long, network: Int = WIFI, rx: Long = 500) = DeviceDailyUsageEntity(day, network, rx, 5)

    @Test
    fun replaceDayStoresTheRows(): Unit = runTest {
        dao.replaceDay(DAY, listOf(app(DAY, "pkg:a"), app(DAY, "pkg:a", MOBILE)), listOf(device(DAY)))

        assertEquals(listOf(app(DAY, "pkg:a"), app(DAY, "pkg:a", MOBILE)), dao.appUsage(DAY, DAY + 1))
        assertEquals(listOf(device(DAY)), dao.deviceUsage(DAY, DAY + 1))
    }

    @Test
    fun replaceDayReplacesAndNeverDuplicates(): Unit = runTest {
        dao.replaceDay(DAY, listOf(app(DAY, "pkg:a"), app(DAY, "pkg:b")), listOf(device(DAY)))
        dao.replaceDay(DAY + 1, listOf(app(DAY + 1, "pkg:a")), emptyList())

        dao.replaceDay(DAY, listOf(app(DAY, "pkg:a", fgRx = 999)), listOf(device(DAY, rx = 7)))

        assertEquals(listOf(app(DAY, "pkg:a", fgRx = 999)), dao.appUsage(DAY, DAY + 1))
        assertEquals(listOf(device(DAY, rx = 7)), dao.deviceUsage(DAY, DAY + 1))
        assertEquals(listOf(app(DAY + 1, "pkg:a")), dao.appUsage(DAY + 1, DAY + 2)) // other day untouched
    }

    /** The day is replaced in one transaction: a failing insert leaves the old rows. */
    @Test
    fun failedReplaceRollsBack(): Unit = runTest {
        dao.replaceDay(DAY, listOf(app(DAY, "pkg:a")), listOf(device(DAY)))

        val duplicateKey = listOf(app(DAY, "pkg:new"), app(DAY, "pkg:new"))
        val failure = runCatching { dao.replaceDay(DAY, duplicateKey, emptyList()) }

        assertTrue(failure.isFailure)
        assertEquals(listOf(app(DAY, "pkg:a")), dao.appUsage(DAY, DAY + 1))
        assertEquals(listOf(device(DAY)), dao.deviceUsage(DAY, DAY + 1))
    }

    @Test
    fun rowsOfAnotherDayAreRejected(): Unit = runTest {
        val failure = runCatching { dao.replaceDay(DAY, listOf(app(DAY + 1, "pkg:a")), emptyList()) }

        assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
        assertEquals(emptyList<AppDailyUsageEntity>(), dao.appUsage(DAY, DAY + 2))
    }

    @Test
    fun rangesIncludeTheStartAndExcludeTheEnd(): Unit = runTest {
        (DAY..DAY + 3).forEach { day -> dao.replaceDay(day, listOf(app(day, "pkg:a")), listOf(device(day))) }

        assertEquals(listOf(DAY + 1, DAY + 2), dao.appUsage(DAY + 1, DAY + 3).map { it.day })
        assertEquals(listOf(DAY + 1, DAY + 2), dao.deviceUsage(DAY + 1, DAY + 3).map { it.day })
    }

    @Test
    fun deleteBeforeKeepsTheBoundaryDay(): Unit = runTest {
        (DAY..DAY + 3).forEach { day -> dao.replaceDay(day, listOf(app(day, "pkg:a")), listOf(device(day))) }

        dao.deleteBefore(DAY + 2)

        assertEquals(listOf(DAY + 2, DAY + 3), dao.appUsage(Long.MIN_VALUE, Long.MAX_VALUE).map { it.day })
        assertEquals(listOf(DAY + 2, DAY + 3), dao.deviceUsage(Long.MIN_VALUE, Long.MAX_VALUE).map { it.day })
    }

    /** FR-APP-005: every row of both tables is deleted, whatever its day value (including the extremes). */
    @Test
    fun deleteAllEmptiesBothTablesForEveryDayValue(): Unit = runTest {
        dao.replaceDay(DAY, listOf(app(DAY, "pkg:a")), listOf(device(DAY)))
        val extremes = listOf(Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE)
        database.useWriterConnection { connection ->
            extremes.forEach { day ->
                connection.usePrepared(
                    "INSERT INTO app_daily_usage VALUES ($day, 'pkg:x', 0, 1, 1, 1, 1)",
                ) { it.step() }
                connection.usePrepared("INSERT INTO device_daily_usage VALUES ($day, 0, 1, 1)") { it.step() }
            }
        }
        assertEquals(5L to 5L, counts())

        dao.deleteAll()

        assertEquals(0L to 0L, counts())
    }

    private fun sent(day: Long, key: String, network: Int = WIFI, bgTx: Long) =
        AppDailyUsageEntity(day, key, network, 100, 1, 50, bgTx)

    /**
     * V0.9 step 5 (FR-BASELINE-001, RISK-070): one grouped query sums background bytes sent per app and day over both
     * networks, leaves out category rows and days outside `[from, toExclusive)`, and keeps an app's row with 0 sent.
     */
    @Test
    fun backgroundSentPerDayIsSummedOverNetworksForPackagesOnly(): Unit = runTest {
        dao.replaceDay(DAY - 1, listOf(sent(DAY - 1, "pkg:a", bgTx = 99)), emptyList())
        dao.replaceDay(
            DAY,
            listOf(
                sent(DAY, "pkg:a", WIFI, bgTx = 3),
                sent(DAY, "pkg:a", MOBILE, bgTx = 4),
                sent(DAY, "pkg:b", WIFI, bgTx = 0),
                sent(DAY, "cat:SYSTEM_COMPONENT", WIFI, bgTx = 99),
            ),
            emptyList(),
        )
        dao.replaceDay(DAY + 1, listOf(sent(DAY + 1, "pkg:a", MOBILE, bgTx = 5)), emptyList())
        dao.replaceDay(DAY + 2, listOf(sent(DAY + 2, "pkg:a", bgTx = 99)), emptyList())

        assertEquals(
            listOf(AppDaySentRow("pkg:a", DAY, 7), AppDaySentRow("pkg:a", DAY + 1, 5), AppDaySentRow("pkg:b", DAY, 0)),
            baseline.backgroundSentPerDay(DAY, DAY + 2),
        )
        assertEquals(emptyList<AppDaySentRow>(), baseline.backgroundSentPerDay(DAY + 3, DAY + 10))
    }

    /** V0.9 step 5: each app's first stored day before the end, package rows only (B-01's default anchor). */
    @Test
    fun firstDayPerAppIsTheEarliestPackageRowBeforeTheEnd(): Unit = runTest {
        dao.replaceDay(DAY - 5, listOf(sent(DAY - 5, "cat:NOT_VISIBLE", bgTx = 1)), emptyList())
        dao.replaceDay(DAY - 3, listOf(sent(DAY - 3, "pkg:a", MOBILE, bgTx = 0)), emptyList())
        dao.replaceDay(DAY, listOf(sent(DAY, "pkg:a", bgTx = 1), sent(DAY, "pkg:b", bgTx = 1)), emptyList())
        dao.replaceDay(DAY + 4, listOf(sent(DAY + 4, "pkg:c", bgTx = 1)), emptyList())

        assertEquals(
            setOf(AppFirstDayRow("pkg:a", DAY - 3), AppFirstDayRow("pkg:b", DAY)),
            baseline.firstDayPerApp(DAY + 4).toSet(),
        )
    }

    /** Row counts of (app_daily_usage, device_daily_usage), read with SQL so no day range can hide a row. */
    private suspend fun counts(): Pair<Long, Long> = database.useReaderConnection { connection ->
        val apps = connection.usePrepared("SELECT COUNT(*) FROM app_daily_usage") {
            it.step()
            it.getLong(0)
        }
        val device = connection.usePrepared("SELECT COUNT(*) FROM device_daily_usage") {
            it.step()
            it.getLong(0)
        }
        apps to device
    }

    private companion object {
        const val DAY = 20_367L // 2025-10-06
        const val WIFI = 0
        const val MOBILE = 1
    }
}
