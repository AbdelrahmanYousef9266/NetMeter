package com.teckflame.netmeter

import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

/**
 * V0.7 step 9, phone upgrade check for step 14 (plan §18.3; TC-V07-009, -021; RISK-057). Runs inside NetMeter's
 * process on the real Hilt graph, after this build was installed over the app: opening the database migrates schema
 * 2 to 3. Writes **counts only** to `files/phonecheck/v07-step9-<run>.txt`: stored marks by status and how many were
 * set before V0.7 (no classification), then one scan (as opening App Security does) and how many marks apply, how
 * many findings are shown again ("what changed since you marked it" known), and the marks left after it; history
 * days and rows. No package name, finding id, or byte value. Runs only with `-e runPhoneCheck V07-9`.
 */
@HiltAndroidTest
class MarkUpgradePhoneCheckTest {
    /** Outermost (step 11d): a skipped check builds no Hilt graph. */
    @get:Rule(order = 0)
    val phoneCheck = PhoneCheckRule("V07-9")

    @get:Rule(order = 1)
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var marks: FindingMarkRepository

    @Inject
    lateinit var history: UsageHistoryRepository

    @Inject
    lateinit var scanApps: ScanAppsUseCase

    private val arguments = InstrumentationRegistry.getArguments()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun marksAndHistoryAfterTheUpgrade() = runBlocking {
        val run = arguments.getString("run") ?: "default"
        val stored = withContext(Dispatchers.IO) { marks.marks() }
        val first = history.firstStoredDay().first()
        val rows = withContext(Dispatchers.IO) { history.appUsage(LocalDate.MIN, LocalDate.MAX) }
        val scan = (withContext(Dispatchers.IO) { scanApps() } as DomainResult.Success<AppScan>).value
        val shown = scan.apps.flatMap { it.findings }
        val after = withContext(Dispatchers.IO) { marks.marks() }

        val lines = listOf(
            "v07-step9 run=$run api=${android.os.Build.VERSION.SDK_INT}",
            "marks.stored=${stored.size} reviewed=${stored.count { it.status == MarkStatus.REVIEWED }} " +
                "dismissed=${stored.count { it.status == MarkStatus.DISMISSED }} " +
                "beforeV07=${stored.count { it.classification == null }}",
            "history.days=${rows.map { it.day }.toSet().size} rows=${rows.size} firstStoredDay=${first != null}",
            "scan.findings=${shown.size} marked=${shown.count { it.status != FindingStatus.ACTIVE }} " +
                "shownAgain.withSince=${scan.sinceMarked.size}",
            "marks.afterScan=${after.size} removedByScan=${stored.size - after.size}",
        )
        File(context.filesDir, "phonecheck").apply { mkdirs() }
            .resolve("v07-step9-$run.txt")
            .writeText(lines.joinToString("\n", postfix = "\n"))
    }
}
