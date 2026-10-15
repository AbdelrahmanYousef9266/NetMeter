package com.teckflame.netmeter

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.repository.BaselineAnchorRepository
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import javax.inject.Inject

/**
 * V0.9 step 7 phone check (V0.9 Plan §9.2; TC-V09-009, RISK-070, NFR-PERF-007). Runs inside NetMeter's process on the
 * real Hilt graph, so the scan is exactly App Security's: the V0.7 scan with B-01, whose history read and statistic
 * run concurrently with it. Measures the **first** scan of the process (cold: the procedure force-stops NetMeter
 * before each of its five runs).
 *
 * Writes **counts and milliseconds only** to `files/phonecheck/v09-step7-<run>.txt` of NetMeter: no package name,
 * app name, byte value, or finding id. Like opening App Security, the scan writes what a scan writes: the baseline
 * anchors (first sight, a signer change), the first-seen rows, and the removal of marks that no longer apply. It
 * never writes the last visit. Runs only with `-e runPhoneCheck V09-7` (never in a full test run).
 *
 * - `totalMs`: the scan, wall time; `scanMs`: the same without the baseline's laps (the V0.7 part, comparable with
 *   P35's `scanMs` and V0.7's cold scan); `baselineAddedMs`: the baseline's laps (`baselineMs`, waiting for the
 *   concurrent part and B-01's scope and suppression, plus `seenMs`), the time B-01 adds to the scan (target ≤ 150).
 * - `baselineReadMs` and `baselineStatMs`: the concurrent read and statistic (not added to the scan's time).
 * - The scan's full breakdown follows (`ScanTimingLines`), to explain P35's 849 ms against V0.7's 680 ms.
 */
@HiltAndroidTest
class BaselinePhoneCheckTest {
    /** Outermost: a skipped check builds no Hilt graph. */
    @get:Rule(order = 0)
    val phoneCheck = PhoneCheckRule("V09-7")

    @get:Rule(order = 1)
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var scanApps: ScanAppsUseCase

    @Inject
    lateinit var anchors: BaselineAnchorRepository

    @Inject
    lateinit var marks: FindingMarkRepository

    private val arguments = InstrumentationRegistry.getArguments()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun baselineInTheScanOnThePhone() = runBlocking {
        val start = SystemClock.elapsedRealtimeNanos()
        val result = withContext(Dispatchers.IO) { scanApps() }
        val wallMs = (SystemClock.elapsedRealtimeNanos() - start) / NANOS_PER_MILLI
        val scan = (result as DomainResult.Success<AppScan>).value
        val timings = requireNotNull(scan.timings)
        val baseline = requireNotNull(scan.baseline) { "the scan has a baseline report" }
        val added = timings.baselineMs + timings.seenMs
        val inScope = scan.apps.count { !it.app.preinstalled && !it.app.sharedUid }
        val run = arguments.getString("run") ?: "default"

        val lines = listOf(
            "v09-step7 run=$run api=${android.os.Build.VERSION.SDK_INT}",
            "totalMs=$wallMs scanMs=${wallMs - added} baselineAddedMs=$added",
            "baselineReadMs=${timings.baselineReadMs} baselineStatMs=${timings.baselineStatMs}",
            "baseline.status=${baseline.status} appsInScope=$inScope evaluated=${baseline.evaluated} " +
                "eligible=${baseline.evaluated - baseline.learningPackages.size} " +
                "learning=${baseline.learningPackages.size}",
            "b01.found=${baseline.created.size} b01.suppressed=${baseline.suppressedByCorrelation}",
            "seen.rows=${baseline.seenRows ?: "unknown"} anchors.stored=${anchors.anchors().size} " +
                "anchors.written=${baseline.anchorsWritten} anchors.removed=${baseline.anchorsRemoved}",
            "inventory.apps=${scan.apps.size} incompleteApps=${scan.incompleteApps} marks.stored=${marks.marks().size}",
        ) + timings.lines()
        File(context.filesDir, "phonecheck").apply { mkdirs() }
            .resolve("v09-step7-$run.txt")
            .writeText(lines.joinToString("\n", postfix = "\n"))

        assertEquals("the scan's parts add up to its total", timings.totalMs, timings.partsMs)
        assertNotNull(baseline.status)
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
