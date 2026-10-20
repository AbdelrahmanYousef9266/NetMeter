package com.teckflame.netmeter.feature.alerts

import androidx.compose.runtime.Composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.BaselineReport
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.check
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.checkedAt
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.debug
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.marked
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.markedDay
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.names
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.openWifi
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.reader
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

/**
 * V0.95 step 7 (TC-V095-009; W-V07-001, W-V09-001): Security Alerts with every section expanded (the filters, the
 * partial-scan note, the learning line, "New" on one row, an app and a network finding, B-01, a dismissed finding);
 * the detail of an app alert, of the network alert ("can't be marked"), and of B-01 with "Reset what NetMeter
 * learned" and its dialog (only shown, never confirmed). Made-up apps; no network name exists in the data.
 * [ScreenshotRule].
 */
@RunWith(AndroidJUnit4::class)
class AlertsScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    /** From an app store, steady at 2 MB a day and 60 MB on the last two days: B-01 through the real rule. */
    private val sync: ScannedApp = run {
        val app = InstalledApp(
            packageName = SYNC,
            uid = 10_300,
            preinstalled = false,
            installer = InstallerInfo("com.android.vending", "com.android.vending", PackageSource.UNSPECIFIED, true),
            signerDigests = listOf("a".repeat(64)),
            targetSdk = 35,
            debuggable = false,
            grantedPermissions = emptySet(),
            specialAccess = SpecialAccess.entries.associateWith { AccessState.OFF },
            monitoringTool = null,
            firstInstalled = Instant.parse("2026-01-15T09:30:00Z"),
            lastUpdated = Instant.parse("2026-09-01T09:30:00Z"),
        )
        val source = InstallSourceClassifier.classify(app)
        val window = BaselineWindow.before(checkedAt.atZone(UTC).toLocalDate(), UTC)
        val from = window.from.toEpochDay()
        val rows = (0 until window.days).map { AppDaySent(SYNC, from + it, if (it >= window.days - 2) HIGH else LOW) }
        val history = BaselineHistory.Days.of(window, rows, mapOf(SYNC to from))
        val assessment = TestFindingRules.baseline.assess(
            history,
            CoveredRange(from, from + window.days - 1, from),
            emptyMap(),
        )
        val outcome = TestFindingRules.baseline.evaluate(
            listOf(AppFindings(app, source, emptyList())),
            assessment,
            checkedAt,
        )
        ScannedApp(app, source, outcome.findings)
    }
    private val dismissed = debug.marked(FindingStatus.DISMISSED)
    private val alerts: SecurityAlerts = requireNotNull(
        SecurityAlerts.of(
            AppScan(
                checkedAt,
                listOf(reader, sync, dismissed),
                coreComponentsLeftOut = 0,
                markedOn = dismissed.findings.associate { it.id to markedDay },
                baseline = BaselineReport(BaselineStatus.CHECKED, 3, setOf(LEARNING), 0, sync.findings, 0, 0, 2),
            ),
            check(openWifi),
        ),
    ).copy(incompleteApps = 1)

    private val listState = AlertsUiState(
        content = alerts.toResult(
            AreaFilter.ALL,
            ClassificationFilter.ALL,
            AlertSection.entries.toSet(),
            CheckProgress(),
            newIds = reader.findings.map { it.id }.toSet(),
        ),
    )

    private fun alertOf(predicate: (Alert) -> Boolean): Alert = alerts.alerts.first(predicate)

    @Composable
    private fun Detail(alert: Alert, confirming: Boolean = false) {
        AlertDetailScreen(
            content = AlertDetailContent.Result(alert, CheckProgress()),
            actions = AlertDetailActions(),
            label = names,
            confirmingBaselineReset = confirming,
        )
    }

    @Test
    fun screenshots() {
        val appAlert = alertOf { it is Alert.AppAlert && it.app.app.packageName == reader.app.packageName }
        val networkAlert = alertOf { it is Alert.NetworkAlert }
        val b01 = alertOf { it.finding.ruleId == "B-01" }
        screenshots.capture(
            "alerts",
            listOf(
                Shot("list") { AlertsScreen(listState, AlertsActions(), label = names) },
                Shot("detail-app") { Detail(appAlert) },
                Shot("detail-network") { Detail(networkAlert) },
                Shot("detail-b01") { Detail(b01) },
                Shot("detail-b01-reset-dialog", scroll = false) { Detail(b01, confirming = true) },
            ),
        )
    }

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
        const val SYNC = "com.example.sync"
        const val LEARNING = "com.example.new"
        const val LOW = 2_000_000L
        const val HIGH = 60_000_000L
    }
}
