package com.teckflame.netmeter.core.data.traffic

import android.net.ConnectivityManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.source.usage.AndroidNetworkStatsDataSource
import com.teckflame.netmeter.core.data.source.usage.AndroidUsageAccessDataSource
import com.teckflame.netmeter.core.data.source.usage.RawUsageBucket
import com.teckflame.netmeter.core.data.source.usage.UsageMappers
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * V0.4 build step 2 platform probe (TC-V04-018; OD-033, RISK-034, RISK-039, NFR-PERF-004). Reads Android's own usage
 * records day by day, as the planned history copy will, and logs under the logcat tag [TAG]. Procedure: V0.4 Test
 * Plan §5.
 *
 * - **P8** history depth: for each of the last [DEPTH_DAYS] completed local days, per network, the number of UIDs
 *   and the bytes Android still has, per app (UID summary) and for the whole device; then the earliest day with data.
 * - **P9** backfill cost: time to read [BACKFILL_DAYS] completed days, both networks, per app and whole device.
 * - **P10** day split: the sum of [SPLIT_DAYS] daily summaries against one summary over the same days.
 *
 * Runs in the `:core:data` test APK (`com.teckflame.netmeter.core.data.test`); Usage Access must be on for that
 * package, otherwise every test is skipped. It never changes a setting and stores nothing. It logs counts, byte totals,
 * and timings only: no UID list, no package name, no app name (OD-038).
 */
@RunWith(AndroidJUnit4::class)
class UsageHistoryProbeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = AndroidClock()
    private val networkStats = AndroidNetworkStatsDataSource(context)
    private val accessSource = AndroidUsageAccessDataSource(context)

    // Assumption outside runBlocking, so a missing grant is reported as skipped (V0.3 lesson).
    @Before
    fun needsUsageAccess() {
        val android = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        Log.i(TAG, "Device: ${Build.MANUFACTURER} ${Build.MODEL}; $android")
        val access = UsageMappers.usageAccess(accessSource.appOpMode(), accessSource::permissionGranted)
        Log.i(TAG, "Usage Access for ${context.packageName}: $access; time zone ${clock.zone()}")
        assumeTrue("Usage Access must be on for ${context.packageName}", access == UsageAccess.GRANTED)
    }

    @Test
    fun p8HistoryDepth() {
        Log.i(TAG, "=== P8 history depth: $DEPTH_DAYS completed days back from ${today()}")
        val earliest = mutableMapOf<String, LocalDate>()
        var emptyDays = 0
        (1..DEPTH_DAYS).forEach { back ->
            val day = today().minusDays(back.toLong())
            var anyData = false
            val line = NETWORKS.joinToString("; ") { (name, type) ->
                val apps = networkStats.querySummary(type, day.startMillis(), day.plusDays(1).startMillis())
                val device = networkStats.querySummaryForDevice(type, day.startMillis(), day.plusDays(1).startMillis())
                val appBytes = apps.sumOf { it.bytes() }
                if (appBytes > 0) earliest["$name per app"] = day
                if (device.bytes() > 0) earliest["$name device"] = day
                if (appBytes > 0 || device.bytes() > 0) anyData = true
                "$name: uids=${apps.map { it.uid }.distinct().size} app bytes=$appBytes device bytes=${device.bytes()}"
            }
            if (!anyData) emptyDays++
            Log.i(TAG, "P8 $day (-$back): $line")
        }
        Log.i(TAG, "P8 days with no data at all: $emptyDays of $DEPTH_DAYS")
        listOf("Wi-Fi per app", "Wi-Fi device", "mobile per app", "mobile device").forEach { key ->
            val day = earliest[key]
            val age = day?.let { today().toEpochDay() - it.toEpochDay() }
            Log.i(TAG, "P8 earliest day with data, $key: ${day ?: "none"}${age?.let { " ($it days ago)" }.orEmpty()}")
        }
    }

    @Test
    fun p9BackfillCost() {
        Log.i(TAG, "=== P9 backfill cost: $BACKFILL_DAYS completed days, both networks")
        val perCall = mutableListOf<Long>()
        val uidsPerDay = mutableListOf<Int>()
        var rows = 0
        val started = SystemClock.elapsedRealtime()
        (1..BACKFILL_DAYS).forEach { back ->
            val day = today().minusDays(back.toLong())
            val uids = mutableSetOf<Int>()
            NETWORKS.forEach { (_, type) ->
                val (apps, appMillis) = timed {
                    networkStats.querySummary(type, day.startMillis(), day.plusDays(1).startMillis())
                }
                val (_, deviceMillis) = timed {
                    networkStats.querySummaryForDevice(type, day.startMillis(), day.plusDays(1).startMillis())
                }
                perCall += appMillis
                perCall += deviceMillis
                rows += apps.size
                apps.filter { it.bytes() > 0 }.mapTo(uids) { it.uid }
            }
            uidsPerDay += uids.size
        }
        val total = SystemClock.elapsedRealtime() - started
        val sorted = perCall.sorted()
        val perQuery = "median ${sorted[sorted.size / 2]} ms, max ${sorted.last()} ms"
        Log.i(TAG, "P9 total $total ms for ${perCall.size} queries; per query $perQuery")
        Log.i(TAG, "P9 buckets returned: $rows")
        Log.i(
            TAG,
            "P9 UIDs with traffic per day (both networks): median ${uidsPerDay.sorted()[uidsPerDay.size / 2]}, " +
                "max ${uidsPerDay.maxOrNull()}, days with any: ${uidsPerDay.count { it > 0 }} of $BACKFILL_DAYS",
        )
    }

    @Test
    fun p10DaySplit() {
        val first = today().minusDays(SPLIT_DAYS.toLong())
        val end = today()
        Log.i(TAG, "=== P10 day split: $first to $end (exclusive), $SPLIT_DAYS days")
        NETWORKS.forEach { (name, type) ->
            val dailyApps = (0 until SPLIT_DAYS).sumOf { offset ->
                val day = first.plusDays(offset.toLong())
                networkStats.querySummary(type, day.startMillis(), day.plusDays(1).startMillis()).sumOf { it.bytes() }
            }
            val dailyDevice = (0 until SPLIT_DAYS).sumOf { offset ->
                val day = first.plusDays(offset.toLong())
                networkStats.querySummaryForDevice(type, day.startMillis(), day.plusDays(1).startMillis()).bytes()
            }
            val wholeApps = networkStats.querySummary(type, first.startMillis(), end.startMillis()).sumOf { it.bytes() }
            val wholeDevice = networkStats.querySummaryForDevice(type, first.startMillis(), end.startMillis()).bytes()
            val appsDifference = difference(dailyApps, wholeApps)
            val deviceDifference = difference(dailyDevice, wholeDevice)
            Log.i(TAG, "P10 $name per app: sum of days $dailyApps, one query $wholeApps, $appsDifference")
            Log.i(TAG, "P10 $name device: sum of days $dailyDevice, one query $wholeDevice, $deviceDifference")
        }
    }

    private fun today(): LocalDate = LocalDate.ofInstant(clock.now(), clock.zone())

    private fun LocalDate.startMillis(): Long = atStartOfDay(clock.zone()).toInstant().toEpochMilli()

    private fun RawUsageBucket?.bytes(): Long = if (this == null) 0 else rxBytes + txBytes

    private fun <T> timed(block: () -> T): Pair<T, Long> {
        val start = SystemClock.elapsedRealtime()
        val result = block()
        return result to SystemClock.elapsedRealtime() - start
    }

    private fun difference(sum: Long, whole: Long): String {
        val delta = sum - whole
        val percent = if (whole == 0L) "n/a" else "%.3f%%".format(delta * PERCENT / whole)
        return "difference $delta bytes ($percent)"
    }

    private companion object {
        const val TAG = "NetMeterHistoryProbe"
        const val DEPTH_DAYS = 120
        const val BACKFILL_DAYS = 90
        const val SPLIT_DAYS = 7
        const val PERCENT = 100.0

        @Suppress("DEPRECATION") // TYPE_WIFI and TYPE_MOBILE are what NetworkStatsManager takes (as in V0.3).
        val NETWORKS = listOf("Wi-Fi" to ConnectivityManager.TYPE_WIFI, "mobile" to ConnectivityManager.TYPE_MOBILE)
    }
}
