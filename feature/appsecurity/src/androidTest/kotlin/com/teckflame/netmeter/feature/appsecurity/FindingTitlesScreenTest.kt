package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.findingui.app.FINDING_TITLE_TAG
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.access
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.app
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.fromFile
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.names
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.onePerRule
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.reader
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanTime
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanned
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/**
 * V0.95 step 8 (TC-V095-010; OD-078, OD-103; V0.95 language review §2): every app finding's title, as approved, on its
 * row (the app detail's finding rows) and as its detail's first line, a TalkBack heading: R-01 (two variants) to R-08,
 * R-09 for each of its three kinds, C-01's escalation of R-02, C-02 for the microphone, the camera, and both, and B-01.
 * Each case finds its finding by its summary key, as `TitleText` chooses the title. App Security's list row is one
 * TalkBack item read as app name, title, label, summary.
 *
 * The correlated apps are installed from a file: C-01 and C-02 only look at apps that are neither pre-installed nor
 * from an app store (`CorrelationRuleSet`'s scope), so an app-store app gets no C finding (CI, 2026-10-19).
 */
@RunWith(AndroidJUnit4::class)
class FindingTitlesScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** One finding of one app, by its summary key, and the title it must show; [name] names the case in a failure. */
    private class Case(val name: String, val app: ScannedApp, val summaryKey: String, val title: String)

    private fun correlated(
        packageName: String,
        vararg permissions: String,
        accessibility: Boolean = false,
    ): ScannedApp {
        val plain = scanned(
            app(
                packageName = packageName,
                installer = fromFile,
                specialAccess = if (accessibility) access(SpecialAccess.ACCESSIBILITY) else access(),
                granted = permissions.toSet(),
            ),
        )
        val history = CorrelationTestData.history(mapOf(packageName to CorrelationTestData.days(4)))
        val outcome = TestFindingRules.correlation.evaluate(
            listOf(AppFindings(plain.app, plain.installSource, plain.findings)),
            history,
            scanTime,
        )
        return plain.copy(findings = outcome.apps.single().findings)
    }

    /** From an app store, steady at 2 MB a day and 60 MB on the last two days: B-01 through the real rule. */
    private val sync: ScannedApp = run {
        val plain = scanned(app(packageName = SYNC))
        val window = BaselineWindow.before(scanTime.atZone(UTC).toLocalDate(), UTC)
        val from = window.from.toEpochDay()
        val rows = (0 until window.days).map { AppDaySent(SYNC, from + it, if (it >= window.days - 2) HIGH else LOW) }
        val assessment = TestFindingRules.baseline.assess(
            BaselineHistory.Days.of(window, rows, mapOf(SYNC to from)),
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

    private val rules = onePerRule.associateBy { it.app.packageName }
    private val employee = scanned(app("r09e", monitoringTool = "enterprise_management"))
    private val otherKind = scanned(app("r09o", monitoringTool = "other_value"))
    private val microphone = correlated("c02m", MICROPHONE)
    private val camera = correlated("c02c", CAMERA)
    private val both = correlated("c02b", MICROPHONE, CAMERA)
    private val escalated = correlated("c01", accessibility = true)

    private val cases = listOf(
        Case("R-01 notification access", reader, "appsec_r01_summary", "Accessibility with more access"),
        Case("R-01 device admin", rules.getValue("r01b"), "appsec_r01_summary", "Accessibility with more access"),
        Case(
            "R-02",
            rules.getValue("r02"),
            "appsec_r02_summary",
            "Accessibility, installed from a file or another app",
        ),
        Case("R-03", rules.getValue("r03"), "appsec_r03_summary", "Accessibility turned on"),
        Case("R-04", rules.getValue("r04"), "appsec_r04_summary", "Notification access"),
        Case("R-05", rules.getValue("r05"), "appsec_r05_summary", "Device admin"),
        Case("R-06", rules.getValue("r06"), "appsec_r06_summary", "Built for an older Android version"),
        Case("R-07", rules.getValue("r07"), "appsec_r07_summary", "Can install other apps"),
        Case("R-08", rules.getValue("com.example.debug"), "appsec_r08_summary", "Test (debuggable) version"),
        Case("R-09 parental control", rules.getValue("r09"), R09, "Declares itself a parental control app"),
        Case("R-09 employee management", employee, R09, "Declares itself an employee management app"),
        Case("R-09 other kind", otherKind, R09, "Declares itself a monitoring app"),
        Case("C-01 (R-02 escalated)", escalated, "corr_c01_summary", "Accessibility and background data"),
        Case("C-02 microphone", microphone, "corr_c02_summary_microphone", "Microphone and background data"),
        Case("C-02 camera", camera, "corr_c02_summary_camera", "Camera and background data"),
        Case("C-02 both", both, "corr_c02_summary_both", "Microphone, camera, and background data"),
        Case("B-01", sync, "base_b01_summary", "Unusual background data"),
    )

    private val scan = AppScan(
        scanTime,
        (onePerRule + listOf(employee, otherKind, microphone, camera, both, escalated, sync)).distinctBy {
            it.app.packageName
        },
        coreComponentsLeftOut = 0,
    )

    private var shown: @Composable () -> Unit by mutableStateOf<@Composable () -> Unit>({})

    private fun show(content: @Composable () -> Unit) {
        shown = content
        composeRule.waitForIdle()
    }

    private fun setContent() {
        composeRule.setContent { NetMeterTheme(dynamicColor = false) { shown() } }
    }

    @Test
    fun everyRuleHasItsTitleOnItsRowAndAsItsDetailHeading() {
        setContent()
        assertEquals(17, cases.size)
        cases.forEach(::checkTitle)
    }

    /** [case]'s title on its app-detail row and as its finding detail's heading; a failure names the case. */
    private fun checkTitle(case: Case) {
        val packageName = case.app.app.packageName
        val finding = case.app.findings.firstOrNull { it.explanation.summary.key == case.summaryKey }
            ?: throw AssertionError(
                "${case.name}: no finding with summary key ${case.summaryKey}; the fixture has " +
                    case.app.findings.map { "${it.ruleId}/${it.explanation.summary.key}" },
            )
        try {
            show {
                AppDetailScreen(
                    uiState = AppDetailUiState(ScanContent.Result(scan.detailOf(packageName), ScanProgress())),
                    packageName = packageName,
                    onNavigateUp = {},
                    onCheckAgain = {},
                    onToggleSigner = {},
                    onOpenFinding = { _, _ -> },
                    onOpenAppInfo = {},
                    display = names,
                )
            }
            composeRule.onNode(hasClickAction() and hasText(case.title)).performScrollTo().assertIsDisplayed()

            show {
                FindingDetailScreen(
                    FindingDetailUiState(ScanContent.Result(scan.findingOf(packageName, finding.id), ScanProgress())),
                    packageName,
                    FindingDetailActions(),
                    display = names,
                )
            }
            composeRule.onNodeWithTag(FINDING_TITLE_TAG, useUnmergedTree = true)
                .assert(hasText(case.title))
                .assert(isHeading())
        } catch (failure: AssertionError) {
            throw AssertionError("${case.name}: expected the title \"${case.title}\"", failure)
        }
    }

    @Test
    fun aListRowIsReadAsAppNameTitleLabelSummary() {
        setContent()
        show {
            AppSecurityListScreen(
                AppSecurityListUiState(
                    ScanContent.Result(AppSecurityFixtures.scan(reader).toSections(), ScanProgress()),
                ),
                AppSecurityListActions(),
                display = names,
            )
        }
        val name = "Name of ${reader.app.packageName}"
        composeRule.onNodeWithTag(AppSecurityTestTags.LIST).performScrollToNode(hasClickAction() and hasText(name))
        val row = composeRule.onNode(hasClickAction() and hasText(name)).fetchSemanticsNode()
        assertEquals(
            listOf(name, "Accessibility with more access", "Review recommended", R01_SUMMARY),
            row.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text },
        )
    }

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
        const val SYNC = "com.example.sync"
        const val LOW = 2_000_000L
        const val HIGH = 60_000_000L
        const val MICROPHONE = "android.permission.RECORD_AUDIO"
        const val CAMERA = "android.permission.CAMERA"
        const val R09 = "appsec_r09_summary"
        const val R01_SUMMARY = "Name of com.example.reader can see what's on your screen and act for you " +
            "(accessibility), and can also read your notifications."
    }
}
