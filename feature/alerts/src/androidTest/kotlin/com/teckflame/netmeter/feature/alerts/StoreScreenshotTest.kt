package com.teckflame.netmeter.feature.alerts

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
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.check
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.checkedAt
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.debug
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.homeWifi
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.reader
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import com.teckflame.netmeter.testing.screenshot.StoreFixtures
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

/**
 * V0.96 step 7 (TC-V096-016): the Play store screenshots of Security Alerts (API 37, light, 100 %): the list with one
 * "Review recommended" (Plain Reader, R-01, "New") and two "For your information" (Night Backup, B-01 through the real
 * rule; Picture Drawer, R-08), on a secured Wi-Fi network with no network finding (`store-02-alerts`); and Plain
 * Reader's finding detail, its header card and "Why you're seeing this" (`store-03-finding`). Invented names only
 * ([StoreFixtures]); every text is the app's own. [ScreenshotRule.captureStore].
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    private val names: suspend (String) -> String? = { StoreFixtures.appName(it) }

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

    private val alerts: SecurityAlerts = requireNotNull(
        SecurityAlerts.of(
            AppScan(
                checkedAt,
                listOf(reader, sync, debug),
                coreComponentsLeftOut = 0,
                markedOn = emptyMap(),
                baseline = BaselineReport(BaselineStatus.CHECKED, 3, emptySet(), 0, sync.findings, 0, 0, 2),
            ),
            check(homeWifi),
        ),
    )

    private val listState = AlertsUiState(
        content = alerts.toResult(
            AreaFilter.ALL,
            ClassificationFilter.ALL,
            DefaultExpandedSections + AlertSection.FOR_YOUR_INFORMATION,
            CheckProgress(),
            newIds = reader.findings.map { it.id }.toSet(),
        ),
        // The checks card as after the first visit (collapsed, UX-06), so the first screen shows the findings.
        limitsExpanded = false,
    )

    @Test
    fun storeScreenshots() {
        // The store set: one "Review recommended" and two "For your information", nothing else.
        val classifications = alerts.alerts.map { it.finding.classification }
        assertEquals(1, classifications.count { it == Classification.SUSPICIOUS })
        assertEquals(2, classifications.count { it == Classification.INFORMATIONAL })
        assertEquals(3, classifications.size)
        val finding = alerts.alerts.first { it is Alert.AppAlert && it.app.app.packageName == reader.app.packageName }
        screenshots.captureStore(
            listOf(
                Shot("store-02-alerts", scroll = false, dialog = false) {
                    AlertsScreen(listState, AlertsActions(), label = names)
                },
                Shot("store-03-finding", scroll = false, dialog = false) {
                    AlertDetailScreen(
                        content = AlertDetailContent.Result(finding, CheckProgress()),
                        actions = AlertDetailActions(),
                        label = names,
                    )
                },
            ),
        )
    }

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
        const val SYNC = "com.example.sync"
        const val LOW = 2_000_000L
        const val HIGH = 60_000_000L
    }
}
