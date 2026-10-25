package com.teckflame.netmeter.feature.appsecurity

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.BaselineReport
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.app
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.debug
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.reader
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanTime
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanned
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import com.teckflame.netmeter.testing.screenshot.StoreFixtures
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/**
 * V0.96 step 7 (TC-V096-016): the Play store screenshot of App Security's list (`store-04-appsecurity`, API 37, light,
 * 100 %): Plain Reader ("Review recommended", R-01), Night Backup (B-01 through the real rule) and Picture Drawer
 * (R-08) "For your information", Small Diary with no findings; the same apps as the Security Alerts store screenshots.
 * Invented names only ([StoreFixtures]); every text is the app's own. [ScreenshotRule.captureStore].
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    private val names = DisplayLookups(
        label = { StoreFixtures.appName(it) },
        icon = { _, _ -> null },
        version = { "2.4.1" },
    )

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
    private val diary = scanned(app(packageName = DIARY))

    private val scan = AppScan(
        scanTime,
        listOf(reader, sync, debug, diary),
        coreComponentsLeftOut = 0,
        markedOn = emptyMap(),
        baseline = BaselineReport(
            status = BaselineStatus.CHECKED,
            evaluated = 3,
            learningPackages = emptySet(),
            suppressedByCorrelation = 0,
            created = sync.findings.filter { it.ruleId == "B-01" },
            anchorsWritten = 0,
            anchorsRemoved = 0,
            seenRows = 1,
            evaluatedPackages = setOf(SYNC, DIARY, debug.app.packageName),
        ),
    )

    @Test
    fun storeScreenshots() {
        // The store set: one "Review recommended" and two "For your information", nothing else.
        val classifications = scan.apps.flatMap { app -> app.findings.map { it.classification } }
        assertEquals(1, classifications.count { it == Classification.SUSPICIOUS })
        assertEquals(2, classifications.count { it == Classification.INFORMATIONAL })
        assertEquals(3, classifications.size)
        screenshots.captureStore(
            listOf(
                Shot("store-04-appsecurity", scroll = false, dialog = false) {
                    AppSecurityListScreen(
                        uiState = AppSecurityListUiState(
                            content = ScanContent.Result(scan.toSections(), ScanProgress()),
                            // The checks card as after the first visit (collapsed, UX-06): the findings come first.
                            limitsExpanded = false,
                            expanded = CollapsibleSection.entries.toSet(),
                        ),
                        actions = AppSecurityListActions(),
                        display = names,
                    )
                },
            ),
        )
    }

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
        const val SYNC = "com.example.sync"
        const val DIARY = "com.example.diary"
        const val LOW = 2_000_000L
        const val HIGH = 60_000_000L
    }
}
