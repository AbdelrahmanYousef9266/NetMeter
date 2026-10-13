package com.teckflame.netmeter

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationDisplay
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import javax.inject.Inject

/**
 * V0.7 step 8 phone check (plan §18.1; TC-V07-006 on the phone, TC-V07-020 timing, RISK-060). Runs inside NetMeter's
 * process on the real Hilt graph, so it reads NetMeter's own stored history and the phone's apps, exactly as App
 * Security's scan does (debug build: a rejection fails the test, `RejectionPolicy.FailFast`).
 *
 * Step 8c adds per-rule counts (R-01..R-09 shown, reviewed, dismissed) and the rules of any finding about this test
 * APK itself.
 *
 * Step 11f: also writes the scan's breakdown (`AppScan.timings`, milliseconds only; the parts add up to the total),
 * to compare the scan without UI with the screens' time to first content (V0.7 Plan §18.6).
 *
 * Measures the **first** scan of the process (cold: a new process for every `am instrument`, so five runs give five
 * cold times), then writes **counts only** to `files/phonecheck/v07-step8-<run>.txt` of NetMeter: no package name, app
 * name, byte value, or finding id. Runs only with `-e runPhoneCheck V07-8` (never in a full test run). Like opening
 * App Security, the scan removes marks that no longer apply; it writes nothing else.
 */
@HiltAndroidTest
class CorrelationPhoneCheckTest {
    /** Outermost (step 11d): a skipped check builds no Hilt graph. */
    @get:Rule(order = 0)
    val phoneCheck = PhoneCheckRule("V07-8")

    @get:Rule(order = 1)
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var scanApps: ScanAppsUseCase

    private val arguments = InstrumentationRegistry.getArguments()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun correlationOnThePhone() = runBlocking {
        val start = SystemClock.elapsedRealtimeNanos()
        val result = withContext(Dispatchers.IO) { scanApps() }
        val coldMillis = (SystemClock.elapsedRealtimeNanos() - start) / NANOS_PER_MILLI
        val scan = (result as DomainResult.Success<AppScan>).value
        val report = requireNotNull(scan.correlation) { "the scan has a correlation report" }
        val shown = scan.apps.flatMap { it.findings }
        val shownCorrelation = shown.count { it.ruleId == "C-02" || it.explanation.whatChanged != null }

        val lines = listOf(
            "v07-step8 run=${arguments.getString("run") ?: "default"} api=${android.os.Build.VERSION.SDK_INT}",
            "coldScanMs=$coldMillis",
            "status=${report.status} storedDays=${report.storedDays}",
            "c01=${report.escalated.size} c02=${report.created.size} sharedUidExcluded=${report.sharedUidExcluded}",
            "inventory.apps=${scan.apps.size} withSharedUid=${scan.apps.count { it.app.sharedUid }}",
            "shown.findings=${shown.size} shown.correlation=$shownCorrelation " +
                "correlationInScreens=${CorrelationDisplay.IN_SCREENS}",
        ) + scan.timings.lines() + perRule(scan)
        File(context.filesDir, "phonecheck").apply { mkdirs() }
            .resolve("v07-step8-${arguments.getString("run") ?: "default"}.txt")
            .writeText(lines.joinToString("\n", postfix = "\n"))

        // V0.7 step 10: the correlation findings are shown, exactly those of the report.
        assertTrue(CorrelationDisplay.IN_SCREENS)
        val reported = report.escalated.size + report.created.size
        assertEquals("the reported correlation findings are shown", reported, shownCorrelation)
    }

    /**
     * Step 8c: the findings the scan shows, per rule R-01..R-09, all and by mark (reviewed, dismissed), and the rules
     * of the findings about this test APK itself (an `adb`-installed, debuggable package), if the scan sees it. Rule
     * ids and counts only.
     */
    private fun perRule(scan: AppScan): List<String> {
        val shown = scan.apps.flatMap { it.findings }
        fun count(status: FindingStatus?) = RULES.joinToString(" ") { rule ->
            "$rule=${shown.count { it.ruleId == rule && (status == null || it.status == status) }}"
        }
        val testApk = InstrumentationRegistry.getInstrumentation().context.packageName
        val own = scan.apps.filter { it.app.packageName == testApk }
        return listOf(
            "rules.shown ${count(null)}",
            "rules.reviewed ${count(FindingStatus.REVIEWED)}",
            "rules.dismissed ${count(FindingStatus.DISMISSED)}",
            "rules.other ${shown.count { it.ruleId !in RULES }}",
            "testApk.visible=${own.isNotEmpty()} testApk.rules=" +
                own.flatMap { it.findings }.joinToString(",") { it.ruleId }.ifEmpty { "-" },
        )
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
        val RULES = (1..9).map { "R-0$it" }
    }
}
