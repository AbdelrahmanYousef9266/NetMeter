package com.teckflame.netmeter.core.data.history

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.appsecurity.InMemoryFindingMarks
import com.teckflame.netmeter.core.data.repository.DefaultUsageHistoryRepository
import com.teckflame.netmeter.core.database.NetMeterDatabase
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.time.Clock
import com.teckflame.netmeter.core.domain.usecase.DeleteAllDataUseCase
import com.teckflame.netmeter.core.domain.usecase.ExportUsageHistoryUseCase
import com.teckflame.netmeter.core.domain.usecase.GetUsageHistoryUseCase
import com.teckflame.netmeter.core.domain.usecase.PurgeExpiredHistoryUseCase
import com.teckflame.netmeter.core.domain.usecase.SetRetentionUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * TC-V04-013 (NFR-PERF-004): history timings on a worst-case dataset, on the device.
 *
 * The data is synthetic and lives in this test APK's own database file ([DB_NAME], in the test package's private
 * storage), never in NetMeter's real database. Worst case per day: [APPS] apps × 2 networks = 300 app rows (the
 * test plan's worst case) plus 2 whole-device rows; 90 days (27,000 app rows) and 365 days (109,500 app rows).
 *
 * Measured, each as median and max: the Usage history screen's load (the same `GetUsageHistoryUseCase.observe`
 * call the screen makes) for Day, Week and Month; reading all 90 days; the export of all rows; the retention purge
 * 365 → 30 days; delete all (cutoff, rows, VACUUM, WAL truncation). Results are logged under the tag [TAG].
 *
 * Pass (NFR-PERF-004): with 90 days stored, each history load and the read of all 90 days takes at most
 * [LOAD_LIMIT_MS] ms (median of [READ_RUNS]). The other timings have no requirement; they are reported only.
 *
 * Runs only with the instrumentation argument `runPerformanceTests=true` (it takes minutes, and timings on a shared
 * CI emulator would not be meaningful). Debug build: timings are pessimistic compared with a release build.
 */
@RunWith(AndroidJUnit4::class)
class HistoryPerformanceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val zone: ZoneId = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 10, 8)
    private val clock = object : Clock {
        override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

        override fun now(): Instant = today.atTime(NOON, 0).atZone(zone).toInstant()

        override fun zone(): ZoneId = zone
    }
    private lateinit var database: NetMeterDatabase
    private lateinit var repository: DefaultUsageHistoryRepository
    private lateinit var settings: MemorySettings

    @Before
    fun open() {
        val requested = InstrumentationRegistry.getArguments().getString(RUN_ARGUMENT) == "true"
        assumeTrue("Runs only with the instrumentation argument $RUN_ARGUMENT=true", requested)
        context.deleteDatabase(DB_NAME)
        database = NetMeterDatabase.build(context, Dispatchers.IO, DB_NAME)
        repository = DefaultUsageHistoryRepository(
            database,
            database.historyDao(),
            database.baselineDao(),
            database.baselineStateDao(),
            Dispatchers.IO,
        )
        settings = MemorySettings()
    }

    @After
    fun close() {
        if (::database.isInitialized) database.close()
        context.deleteDatabase(DB_NAME)
    }

    @Test
    fun ninetyDays(): Unit = runBlocking {
        seed(days = 90)
        logSizes("90 days")
        val loads = HistoryPeriod.entries.associateWith { period ->
            timeRuns("90 days: load $period") { load(period) }
        }
        val allDays = timeRuns("90 days: read all 90 days") {
            val apps = repository.appUsage(LocalDate.MIN, LocalDate.MAX)
            apps.size + repository.deviceUsage(LocalDate.MIN, LocalDate.MAX).size
        }
        timeRuns("90 days: export all rows") { export() }
        timeDestructive("90 days: delete all", setUp = { seed(days = 90) }) { deleteAll() }

        (loads + mapOf(null to allDays)).forEach { (period, stats) ->
            assertTrue(
                "NFR-PERF-004: ${period ?: "all 90 days"} median ${stats.median} ms > $LOAD_LIMIT_MS ms",
                stats.median <= LOAD_LIMIT_MS,
            )
        }
    }

    @Test
    fun oneYear(): Unit = runBlocking {
        seed(days = 365)
        logSizes("365 days")
        HistoryPeriod.entries.forEach { period -> timeRuns("365 days: load $period") { load(period) } }
        timeRuns("365 days: export all rows") { export() }
        timeDestructive(
            "365 days: purge 365 -> 30 days",
            setUp = {
                seed(days = 365)
                settings.update { HistorySettings(retention = RetentionPeriod.DAYS_365) }
            },
        ) {
            val purge = PurgeExpiredHistoryUseCase(repository, settings, clock)
            SetRetentionUseCase(settings, purge)(RetentionPeriod.DAYS_30)
            val kept = distinctDays()
            assertTrue("about 30 days kept, not $kept", kept in KEPT_AFTER_PURGE)
        }
        timeDestructive("365 days: delete all", setUp = { seed(days = 365) }) { deleteAll() }
    }

    /** Stores [days] days ending yesterday, one transaction per day, as the history copy does. */
    private suspend fun seed(days: Int) {
        repository.deleteAll()
        val started = SystemClock.elapsedRealtime()
        (1..days).forEach { back ->
            val day = today.minusDays(back.toLong())
            val apps = (0 until APPS).flatMap { index ->
                UsageNetwork.entries.map { network ->
                    DailyAppUsage(
                        day = day,
                        app = AppKey.Package("com.example.perf.app%03d".format(index)),
                        network = network,
                        foreground = ByteCounts(1_000_000L * (index + 1) + back, 50_000L + index),
                        background = ByteCounts(20_000L + index, 2_000L + back),
                    )
                }
            }
            val device = UsageNetwork.entries.map { network ->
                DailyDeviceUsage(day, network, ByteCounts(900_000_000L + back, 9_000_000))
            }
            repository.replaceDay(DayRecord(day, apps, device))
        }
        Log.i(TAG, "seeded $days days (${days * APPS * 2} app rows) in ${SystemClock.elapsedRealtime() - started} ms")
    }

    private suspend fun load(period: HistoryPeriod): Int =
        GetUsageHistoryUseCase(repository).observe(period, today.minusDays(1), DayOfWeek.MONDAY).first().rows.size

    private suspend fun export(): Int =
        ExportUsageHistoryUseCase(repository).invoke { key -> (key as AppKey.Package).packageName }.length

    private suspend fun deleteAll() {
        DeleteAllDataUseCase(repository, settings, InMemoryFindingMarks(), clock)()
        assertEquals(0, distinctDays())
    }

    private suspend fun distinctDays(): Int =
        repository.appUsage(LocalDate.MIN, LocalDate.MAX).map { it.day }.distinct().size

    private fun logSizes(label: String) {
        val db = context.getDatabasePath(DB_NAME)
        val wal = File(db.path + "-wal")
        Log.i(TAG, "$label: database ${db.length()} B, WAL ${if (wal.exists()) wal.length() else 0} B")
    }

    private data class Stats(val median: Long, val max: Long)

    /** One warm-up run, then [READ_RUNS] timed runs. */
    private suspend fun timeRuns(label: String, block: suspend () -> Int): Stats {
        val size = block()
        val times = (1..READ_RUNS).map {
            val started = SystemClock.elapsedRealtimeNanos()
            block()
            (SystemClock.elapsedRealtimeNanos() - started) / NANOS_PER_MILLI
        }
        return report(label, times, "result size $size")
    }

    /** [DESTRUCTIVE_RUNS] runs, each on freshly seeded data ([setUp] is not timed). */
    private suspend fun timeDestructive(label: String, setUp: suspend () -> Unit, block: suspend () -> Unit): Stats {
        val times = (1..DESTRUCTIVE_RUNS).map {
            setUp()
            val started = SystemClock.elapsedRealtimeNanos()
            block()
            (SystemClock.elapsedRealtimeNanos() - started) / NANOS_PER_MILLI
        }
        logSizes("$label, after the last run")
        return report(label, times, "")
    }

    private fun report(label: String, times: List<Long>, note: String): Stats {
        val sorted = times.sorted()
        val stats = Stats(median = sorted[sorted.size / 2], max = sorted.last())
        Log.i(TAG, "$label: median ${stats.median} ms, max ${stats.max} ms, runs ${times.size} $sorted $note".trim())
        return stats
    }

    /** In-memory settings: the purge and delete all read and write them; nothing touches NetMeter's own file. */
    private class MemorySettings : HistorySettingsRepository {
        private val state = MutableStateFlow(HistorySettings())

        override fun settings(): Flow<HistorySettings> = state

        override suspend fun current(): HistorySettings = state.value

        override suspend fun update(transform: (HistorySettings) -> HistorySettings) = state.update(transform)
    }

    private companion object {
        const val TAG = "NetMeterPerf"
        const val RUN_ARGUMENT = "runPerformanceTests"
        const val DB_NAME = "netmeter-performance-test.db"
        const val APPS = 150
        const val READ_RUNS = 10
        const val DESTRUCTIVE_RUNS = 5
        const val LOAD_LIMIT_MS = 500L
        const val NOON = 12
        const val NANOS_PER_MILLI = 1_000_000L
        val KEPT_AFTER_PURGE = 29..31
    }
}
