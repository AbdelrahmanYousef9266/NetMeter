package com.teckflame.netmeter.core.data.traffic

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultAppUsageRepository
import com.teckflame.netmeter.core.data.source.traffic.AndroidTrafficStatsDataSource
import com.teckflame.netmeter.core.data.source.traffic.RawTrafficCounters
import com.teckflame.netmeter.core.data.source.usage.AndroidAppIdentityDataSource
import com.teckflame.netmeter.core.data.source.usage.AndroidNetworkStatsDataSource
import com.teckflame.netmeter.core.data.source.usage.AndroidUsageAccessDataSource
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageResult
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.core.domain.usecase.GetAppUsageUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.3 build step 5 platform probe (TC-V03-014; RISK-025..029). Reads the real platform through the real data
 * sources and logs what Android reports under the logcat tag [TAG], for comparison with Android's own settings
 * screens. Procedure, scenarios P0–P7, and the settings check before each run: V0.3 Test Plan §5a.
 *
 * It runs in the `:core:data` test APK (`com.teckflame.netmeter.core.data.test`), so Usage Access for the probe is
 * granted to that package. It never changes a setting. Usage values and app names are written only to the
 * device's own logcat by this test APK, never by the app.
 *
 * Assertions are deliberately loose (any network, any grant state): counters are read, and the per-app query
 * returns a result instead of crashing.
 */
@RunWith(AndroidJUnit4::class)
class TrafficPlatformProbeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = AndroidClock()
    private val counters = AndroidTrafficStatsDataSource(clock)
    private val accessSource = AndroidUsageAccessDataSource(context)
    private val repository = DefaultAppUsageRepository(
        networkStats = AndroidNetworkStatsDataSource(context),
        usageAccess = accessSource,
        appIdentity = AndroidAppIdentityDataSource(context),
        ioDispatcher = Dispatchers.IO,
    )

    // Explicit Unit: JUnit 4 requires void test methods (V0.2 lesson).
    @Test
    fun reportsCountersUsageAccessAndPerAppUsage(): Unit = runBlocking {
        Log.i(
            TAG,
            "Device: ${Build.MANUFACTURER} ${Build.MODEL}; " +
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
        Log.i(TAG, "Probe package: ${context.packageName}")

        val oneSecond = sample(intervalMillis = 1_000, readings = 11)
        val twoSeconds = sample(intervalMillis = 2_000, readings = 6)
        assertTrue("Counters were read", oneSecond + twoSeconds > 0)

        Log.i(TAG, "Usage Access app-op mode: ${accessSource.appOpMode()} (0 allowed, 1 ignored, 2 errored, 3 default)")
        Log.i(TAG, "PACKAGE_USAGE_STATS permission check: ${accessSource.permissionGranted()}")
        val access = repository.usageAccess()
        Log.i(TAG, "Usage Access: $access")
        logSettingsIntents()

        val useCase = GetAppUsageUseCase(repository, clock)
        UsageRange.entries.forEach { range ->
            val result = useCase(range)
            logUsage(range, result)
            if (access == UsageAccess.NOT_GRANTED) {
                assertTrue("Without Usage Access: $result", result == AppUsageResult.NotGranted)
            }
        }
        if (access == UsageAccess.NOT_GRANTED) {
            // Shows how Android answers a query without Usage Access (SecurityException mapped to a value).
            val interval = UsageRange.TODAY.interval(clock.now(), clock.zone())
            Log.i(TAG, "Direct query without Usage Access returns: ${repository.uidUsage(interval)}")
        }
    }

    /** Reads the counters [readings] times, [intervalMillis] apart, and logs each pair. Returns the readings taken. */
    private suspend fun sample(intervalMillis: Long, readings: Int): Int {
        Log.i(TAG, "--- TrafficStats every $intervalMillis ms, $readings readings")
        var previous: RawTrafficCounters? = null
        var unchanged = 0
        repeat(readings) { index ->
            val current = counters.read()
            val last = previous
            if (last == null) {
                Log.i(
                    TAG,
                    "#0 total rx=${current.totalRxBytes} tx=${current.totalTxBytes} " +
                        "mobile rx=${current.mobileRxBytes} tx=${current.mobileTxBytes}",
                )
            } else {
                val elapsed = current.elapsedRealtimeMillis - last.elapsedRealtimeMillis
                val rx = current.totalRxBytes - last.totalRxBytes
                val tx = current.totalTxBytes - last.totalTxBytes
                if (rx == 0L && tx == 0L) unchanged++
                Log.i(
                    TAG,
                    "#$index after $elapsed ms: total +rx=$rx +tx=$tx " +
                        "(${rx * MILLIS_PER_SECOND / elapsed} / ${tx * MILLIS_PER_SECOND / elapsed} B/s), " +
                        "mobile +rx=${current.mobileRxBytes - last.mobileRxBytes} " +
                        "+tx=${current.mobileTxBytes - last.mobileTxBytes}",
                )
            }
            previous = current
            if (index < readings - 1) delay(intervalMillis)
        }
        Log.i(TAG, "Unchanged consecutive readings at $intervalMillis ms: $unchanged of ${readings - 1}")
        return readings
    }

    /** Which Settings activity each Usage Access intent resolves to (visibility-filtered; null may mean hidden). */
    private fun logSettingsIntents() {
        val packageManager = context.packageManager
        listOf(
            "list" to Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            "NetLucid" to Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$APP_PACKAGE")),
            "probe" to Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}")),
            "app info" to Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$APP_PACKAGE")),
        ).forEach { (name, intent) ->
            val activity = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
            Log.i(TAG, "Intent '$name' resolves to: ${activity?.let { "${it.packageName}/${it.name}" }}")
        }
    }

    private fun logUsage(range: UsageRange, result: AppUsageResult) {
        Log.i(TAG, "--- Per-app usage, $range")
        when (result) {
            AppUsageResult.NotGranted -> Log.i(TAG, "Not granted: nothing queried")

            AppUsageResult.Unavailable -> Log.i(TAG, "Unavailable: Android could not provide the data")

            is AppUsageResult.Report -> {
                Log.i(TAG, "Interval: ${result.interval.start} to ${result.interval.end}")
                Log.i(TAG, "Whole device: ${result.device}")
                Log.i(
                    TAG,
                    "Rows: ${result.rows.size}; by kind: " +
                        result.rows.groupingBy { it.identity::class.simpleName }.eachCount(),
                )
                result.rows.take(TOP_ROWS).forEachIndexed { index, row ->
                    val name = (row.identity as? AppIdentity.App)?.let { "${it.label} (${it.packageName})" }
                        ?: row.identity.toString()
                    Log.i(
                        TAG,
                        "${index + 1}. $name x${row.uidCount}: total ${row.usage.total}; " +
                            "Wi-Fi ${row.usage.wifi}, mobile ${row.usage.mobile}; " +
                            "foreground ${row.usage.foreground}, background ${row.usage.background}",
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "NetMeterProbe"
        const val APP_PACKAGE = "com.teckflame.netlucid" // the app (V0.95.1 application ID), not this test APK
        const val TOP_ROWS = 10
        const val MILLIS_PER_SECOND = 1_000
    }
}
