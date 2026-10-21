package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.runtime.Composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.BaselineReport
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.access
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.app
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.debug
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.fromFile
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.marked
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.names
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.plain
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.reader
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanTime
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanned
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

/**
 * V0.95 step 7 (TC-V095-009; W-V05-001, W-V07-001, W-V09-001): App Security's list with every section expanded (the
 * partial-scan note, "Review recommended", "For your information" with B-01, "Still learning", "No findings",
 * "Reviewed", "Dismissed", "Reset reviewed findings") and its Reset dialog; the app detail of an R-01 app, of a
 * learning app, and of the B-01 app with "Reset what NetLucid learned" and its dialog; the finding detail of R-01, of
 * C-01's escalation of R-02 ("What changed"), of B-01, and of a reviewed finding with "Undo". Dialogs only shown,
 * never confirmed. Made-up apps ("Name of com.example.…"). [ScreenshotRule].
 */
@RunWith(AndroidJUnit4::class)
class AppSecurityScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    /** From an app store, steady at 2 MB a day and 60 MB on the last two days: B-01 through the real rule. */
    private val sync: ScannedApp = run {
        val plain = scanned(app(packageName = SYNC))
        val window = BaselineWindow.before(scanTime.atZone(UTC).toLocalDate(), UTC)
        val from = window.from.toEpochDay()
        val rows = (0 until window.days).map { AppDaySent(SYNC, from + it, if (it >= window.days - 2) HIGH else LOW) }
        val history = BaselineHistory.Days.of(window, rows, mapOf(SYNC to from))
        val assessment = TestFindingRules.baseline.assess(
            history,
            CoveredRange(from, from + window.days - 1, from),
            emptyMap(),
        )
        val outcome = TestFindingRules.baseline.evaluate(
            listOf(AppFindings(plain.app, plain.installSource, plain.findings)),
            assessment,
            scanTime,
        )
        plain.copy(findings = plain.findings + outcome.findings)
    }

    /** Installed from a file, accessibility on, microphone granted: R-02 escalated by C-01, and C-02. */
    private val both: ScannedApp = run {
        val plain = scanned(
            app(
                packageName = BOTH,
                installer = fromFile,
                specialAccess = access(SpecialAccess.ACCESSIBILITY),
                granted = setOf("android.permission.RECORD_AUDIO"),
            ),
        )
        val history = CorrelationTestData.history(mapOf(BOTH to CorrelationTestData.days(4)))
        val outcome = TestFindingRules.correlation.evaluate(
            listOf(AppFindings(plain.app, plain.installSource, plain.findings)),
            history,
            scanTime,
        )
        plain.copy(findings = outcome.apps.single().findings)
    }
    private val learning = scanned(app(packageName = LEARNING))
    private val reviewed = debug.marked(FindingStatus.REVIEWED)
    private val dismissed = scanned(app(packageName = OLD, targetSdk = 22)).marked(FindingStatus.DISMISSED)
    private val markedDay = LocalDate.of(2026, 10, 8)

    private val scan = AppScan(
        scanTime,
        listOf(reader, both, sync, learning, reviewed, dismissed, plain),
        coreComponentsLeftOut = 3,
        markedOn = (reviewed.findings + dismissed.findings).associate { it.id to markedDay },
        incompleteApps = 1,
        baseline = BaselineReport(
            status = BaselineStatus.CHECKED,
            evaluated = 2,
            learningPackages = setOf(LEARNING),
            suppressedByCorrelation = 0,
            created = sync.findings.filter { it.ruleId == "B-01" },
            anchorsWritten = 0,
            anchorsRemoved = 0,
            seenRows = 1,
            evaluatedPackages = setOf(SYNC, LEARNING),
        ),
    )

    @Composable
    private fun List(confirmingReset: Boolean = false) {
        AppSecurityListScreen(
            uiState = AppSecurityListUiState(
                content = ScanContent.Result(scan.toSections(), ScanProgress()),
                expanded = CollapsibleSection.entries.toSet(),
                confirmingReset = confirmingReset,
            ),
            actions = AppSecurityListActions(),
            display = names,
        )
    }

    @Composable
    private fun Detail(packageName: String, confirming: Boolean = false) {
        AppDetailScreen(
            uiState = AppDetailUiState(
                ScanContent.Result(scan.detailOf(packageName), ScanProgress()),
                confirmingBaselineReset = confirming,
            ),
            packageName = packageName,
            onNavigateUp = {},
            onCheckAgain = {},
            onToggleSigner = {},
            onOpenFinding = { _, _ -> },
            onOpenAppInfo = {},
            display = names,
        )
    }

    @Composable
    private fun Finding(app: ScannedApp, ruleId: String) {
        val id = app.findings.first { it.ruleId == ruleId }.id
        FindingDetailScreen(
            FindingDetailUiState(ScanContent.Result(scan.findingOf(app.app.packageName, id), ScanProgress())),
            app.app.packageName,
            FindingDetailActions(),
            display = names,
        )
    }

    @Test
    fun screenshots() {
        screenshots.capture(
            "appsecurity",
            listOf(
                Shot("list") { List() },
                Shot("list-reset-dialog", scroll = false) { List(confirmingReset = true) },
                Shot("appdetail") { Detail(reader.app.packageName) },
                Shot("appdetail-learning") { Detail(LEARNING) },
                Shot("appdetail-b01") { Detail(SYNC) },
                Shot("appdetail-reset-baseline-dialog", scroll = false) { Detail(SYNC, confirming = true) },
                Shot("finding-r01") { Finding(reader, "R-01") },
                Shot("finding-c01") { Finding(both, "R-02") },
                Shot("finding-c02") { Finding(both, "C-02") },
                Shot("finding-b01") { Finding(sync, "B-01") },
                Shot("finding-reviewed") { Finding(reviewed, "R-08") },
            ),
        )
    }

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
        const val SYNC = "com.example.sync"
        const val LEARNING = "com.example.new"
        const val BOTH = "com.example.both"
        const val OLD = "com.example.old"
        const val LOW = 2_000_000L
        const val HIGH = 60_000_000L
    }
}
