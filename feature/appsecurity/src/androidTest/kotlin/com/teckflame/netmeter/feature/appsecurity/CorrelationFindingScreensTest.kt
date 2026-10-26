package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.access
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.app
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.fromFile
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.names
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scan
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanned
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.7 step 10b (TC-V07-007 on the screens; `CorrelationDisplay.IN_SCREENS = true`): a C-02 finding and C-01's
 * escalation of R-02 render on App Security's app detail (finding rows: label and summary) and finding detail
 * (summary, why, evidence, what changed, what this doesn't show, "Details" with the evidence level and the source
 * lines (V0.96 UX-10, opened first), actions), with T as "5 MB".
 */
@RunWith(AndroidJUnit4::class)
class CorrelationFindingScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Installed from a file, accessibility on, microphone granted: R-02 escalated by C-01, and C-02. */
    private val both: ScannedApp = run {
        val plain = scanned(
            app(
                packageName = "com.example.both",
                installer = fromFile,
                specialAccess = access(SpecialAccess.ACCESSIBILITY),
                granted = setOf("android.permission.RECORD_AUDIO"),
            ),
        )
        val history = CorrelationTestData.history(mapOf(plain.app.packageName to CorrelationTestData.days(4)))
        val outcome = TestFindingRules.correlation.evaluate(
            listOf(AppFindings(plain.app, plain.installSource, plain.findings)),
            history,
            AppSecurityFixtures.scanTime,
        )
        plain.copy(findings = outcome.apps.single().findings)
    }

    @Test
    fun theAppDetailListsBothCorrelationFindingsWithTheirSummaries() {
        composeRule.setContent {
            NetMeterTheme {
                AppDetailScreen(
                    uiState = AppDetailUiState(
                        ScanContent.Result(scan(both).detailOf(both.app.packageName), ScanProgress()),
                    ),
                    packageName = both.app.packageName,
                    onNavigateUp = {},
                    onCheckAgain = {},
                    onToggleSigner = {},
                    onOpenFinding = { _, _ -> },
                    onOpenAppInfo = {},
                    display = names,
                )
            }
        }

        listOf(
            "Review recommended",
            "For your information",
            "Name of com.example.both can see what's on your screen and act for you, and sent 5\u00A0MB or more " +
                "in the background on 4 of the last 7 days.",
            "Name of com.example.both is allowed to use the microphone and sent 5\u00A0MB or more in the " +
                "background on 4 of the last 7 days. This doesn't mean it used the microphone.",
        ).forEach { composeRule.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed() }
    }

    @Test
    fun theEscalatedFindingShowsWhatChangedAndEveryDetailSection() {
        val escalated = both.findings.single { it.ruleId == "R-02" }
        detail(escalated.id)

        openDetails()
        listOf(
            "Review recommended",
            "Based on two things together",
            "What changed",
            "Now also: Name of com.example.both sent 5\u00A0MB or more in the background on 4 of the last 7 days.",
            "This doesn't show what this app sent or why.",
            "Open Accessibility settings",
        ).forEach { composeRule.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed() }
        // Every evidence item, each with its own text; one source line per run of items from the same source.
        assertEvidence(
            items = listOf(
                "Accessibility: turned on",
                "Installed from a file or by another app (Name of com.google.android.packageinstaller)",
                "Data sent in the background on 3 or more of the last 7 days",
                "Accessibility, plus data sent in the background",
            ),
            sourceLines = mapOf(
                "From Android accessibility settings, checked" to 1,
                "From Android package information, checked" to 1,
                "From NetLucid's usage history (from Android's network statistics), checked" to 1,
            ),
        )
    }

    @Test
    fun theC02DetailShowsEverySection() {
        detail(both.findings.single { it.ruleId == "C-02" }.id)
        openDetails()

        listOf(
            "For your information",
            "Android allows this app to use the microphone, and it sent data in the background on 3 or more of the " +
                "last 7 days.",
            "This doesn't show what this app sent, or that it used the microphone or the camera.",
            "Open app info",
        ).forEach { composeRule.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed() }
        assertEvidence(
            items = listOf(
                "Microphone: allowed",
                "Installed from a file or by another app (Name of com.google.android.packageinstaller)",
                "Data sent in the background on 3 or more of the last 7 days",
                "Microphone, plus data sent in the background",
            ),
            // The permission and the install source come from the same source at the same time: one line for both.
            sourceLines = mapOf(
                "From Android package information, checked" to 1,
                "From NetLucid's usage history (from Android's network statistics), checked" to 1,
            ),
        )
    }

    /** Opens the collapsed "Details" (V0.96 UX-10, L-29), where the evidence level and the source lines are. */
    private fun openDetails() {
        composeRule.onAllNodesWithText("From ", substring = true).assertCountEquals(0)
        composeRule.onNodeWithText("Details").performScrollTo().performClick()
    }

    /** Each evidence item's text exactly once, and each source line exactly [sourceLines] times. */
    private fun assertEvidence(items: List<String>, sourceLines: Map<String, Int>) {
        items.forEach { text ->
            composeRule.onAllNodesWithText(text).assertCountEquals(1)
            composeRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        sourceLines.forEach { (line, count) ->
            composeRule.onAllNodesWithText(line, substring = true).assertCountEquals(count)
        }
    }

    private fun detail(findingId: String) {
        composeRule.setContent {
            NetMeterTheme {
                FindingDetailScreen(
                    uiState = FindingDetailUiState(
                        ScanContent.Result(scan(both).findingOf(both.app.packageName, findingId), ScanProgress()),
                    ),
                    packageName = both.app.packageName,
                    actions = FindingDetailActions(),
                    display = names,
                )
            }
        }
    }
}
