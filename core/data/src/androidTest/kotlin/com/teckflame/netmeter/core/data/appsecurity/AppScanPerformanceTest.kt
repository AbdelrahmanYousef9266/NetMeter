package com.teckflame.netmeter.core.data.appsecurity

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultInstalledAppsRepository
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidPackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidSpecialAccessSource
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V05-018, NFR-PERF-007 (proposed, OD-047): a full app scan (the real data sources, the install-source classifier,
 * rules R-01..R-09, marks) within 1 s, median of 10 after one cold run. Runs only with the instrumentation argument
 * `runPerformanceTests=true` (timings on a shared CI emulator say nothing about the reference phone). Logs counts and
 * milliseconds only under [TAG]: no package name.
 */
@RunWith(AndroidJUnit4::class)
class AppScanPerformanceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun requested() {
        assumeTrue(
            "Run with -e runPerformanceTests true",
            InstrumentationRegistry.getArguments().getString("runPerformanceTests") == "true",
        )
    }

    @Test
    fun fullScanWithinOneSecond() = runBlocking {
        val repository = DefaultInstalledAppsRepository(
            AndroidPackageInventorySource(context),
            AndroidSpecialAccessSource(context),
            Dispatchers.IO,
        )
        val scan = ScanAppsUseCase(
            repository,
            InMemoryFindingMarks(),
            AndroidClock(),
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )
        val times = (0..RUNS).map {
            val start = SystemClock.elapsedRealtimeNanos()
            val result = scan()
            val millis = (SystemClock.elapsedRealtimeNanos() - start) / NANOS_PER_MILLI
            millis to (result as DomainResult.Success<AppScan>).value
        }
        val warm = times.drop(1).map { it.first }.sorted()
        val median = warm[warm.size / 2]
        val last = times.last().second
        Log.i(TAG, "Apps scanned ${last.apps.size}, core components left out ${last.coreComponentsLeftOut}")
        Log.i(TAG, "Full scan: cold ${times.first().first} ms; warm median $median ms, max ${warm.last()} ms")
        assertTrue("NFR-PERF-007: median $median ms > $LIMIT_MS ms", median <= LIMIT_MS)
    }

    private companion object {
        const val TAG = "NetMeterAppScan"
        const val RUNS = 10
        const val LIMIT_MS = 1_000L
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
