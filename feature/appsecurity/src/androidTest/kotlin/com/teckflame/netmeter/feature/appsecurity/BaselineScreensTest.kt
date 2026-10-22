package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.BaselineReport
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.app
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.names
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanned
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/**
 * V0.9 step 8 (TC-V09-010 App Security; FR-PRIVACY-006, FR-BASELINE-002, -004; RISK-068; NFR-A11Y): B-01's row and
 * detail with the plan's words, the learning apps in "Still learning" and never under "No findings", the learning line
 * and "Reset what NetLucid learned" in the app detail (only with a baseline), the confirmation (cancel and confirm),
 * B-01's Reset action; 48 dp targets at 200 % font in the dark theme.
 */
@RunWith(AndroidJUnit4::class)
class BaselineScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** From an app store, steady at 2 MB a day and 60 MB on the last two days: B-01, through the real rule. */
    private val sync: ScannedApp = run {
        val plain = scanned(app(packageName = SYNC))
        val window = BaselineWindow.before(AppSecurityFixtures.scanTime.atZone(UTC).toLocalDate(), UTC)
        val from = window.from.toEpochDay()
        val rows = (0 until window.days).map { AppDaySent(SYNC, from + it, if (it >= window.days - 2) HIGH else LOW) }
        val history = BaselineHistory.Days.of(window, rows, mapOf(SYNC to from))
        val covered = CoveredRange(from, from + window.days - 1, from)
        val assessment = TestFindingRules.baseline.assess(history, covered, emptyMap())
        val entry = AppFindings(plain.app, plain.installSource, plain.findings)
        val outcome = TestFindingRules.baseline.evaluate(listOf(entry), assessment, AppSecurityFixtures.scanTime)
        plain.copy(findings = plain.findings + outcome.findings)
    }
    private val learning = scanned(app(packageName = LEARNING))
    private val plain = AppSecurityFixtures.plain
    private val scan = AppScan(
        AppSecurityFixtures.scanTime,
        listOf(sync, learning, plain),
        coreComponentsLeftOut = 0,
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
    private val b01 = sync.findings.single { it.ruleId == "B-01" }

    private fun setContent(fontScale: Float = 1f, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme(darkTheme = darkTheme, dynamicColor = false) { content() }
            }
        }
    }

    @Composable
    private fun Detail(
        packageName: String,
        confirming: Boolean = false,
        reset: BaselineResetActions = BaselineResetActions(),
        source: AppScan = scan,
    ) {
        AppDetailScreen(
            uiState = AppDetailUiState(
                ScanContent.Result(source.detailOf(packageName), ScanProgress()),
                confirmingBaselineReset = confirming,
            ),
            packageName = packageName,
            onNavigateUp = {},
            onCheckAgain = {},
            onToggleSigner = {},
            onOpenFinding = { _, _ -> },
            onOpenAppInfo = {},
            display = names,
            baselineReset = reset,
        )
    }

    @Test
    fun theListShowsB01ForYourInformationAndLearningAppsApart() {
        setContent {
            AppSecurityListScreen(
                uiState = AppSecurityListUiState(
                    content = ScanContent.Result(scan.toSections(), ScanProgress()),
                    expanded = setOf(CollapsibleSection.LEARNING, CollapsibleSection.NO_FINDINGS),
                ),
                actions = AppSecurityListActions(),
                display = names,
            )
        }
        val list = composeRule.onNodeWithTag(AppSecurityTestTags.LIST)
        listOf("For your information (1)", SUMMARY, "Still learning (1)", "Name of $LEARNING", "No findings (1 app)")
            .forEach { text ->
                list.performScrollToNode(hasText(text))
                composeRule.onNodeWithText(text).assertIsDisplayed()
            }
    }

    @Test
    fun aLearningAppSaysSoNeverNoFindingsAndOffersReset() {
        setContent { Detail(LEARNING) }
        composeRule.onNodeWithTag(AppSecurityTestTags.LEARNING).assertIsDisplayed()
        composeRule.onNodeWithText(LEARNING_LINE).assertIsDisplayed()
        // Step 9 (owner): learning and no other finding: the second line, under the learning line.
        composeRule.onNodeWithTag(AppSecurityTestTags.LEARNING_NO_OTHER_FINDINGS)
            .assertIsDisplayed()
            .assertTextEquals(NO_OTHER_FINDINGS)
        assertEquals(0, count(NO_FINDINGS))
        composeRule.onNodeWithText(RESET).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aLearningAppWithAnotherFindingShowsTheFindingAndNoSecondLine() {
        val debug = scanned(app(packageName = LEARNING_DEBUG, debuggable = true))
        val withFinding = scan.copy(
            apps = scan.apps + debug,
            baseline = scan.baseline!!.copy(
                learningPackages = setOf(LEARNING, LEARNING_DEBUG),
                evaluatedPackages = setOf(SYNC, LEARNING, LEARNING_DEBUG),
            ),
        )
        setContent { Detail(LEARNING_DEBUG, source = withFinding) }
        composeRule.onNodeWithTag(AppSecurityTestTags.LEARNING).assertIsDisplayed()
        composeRule.onNodeWithText(R08_SUMMARY).performScrollTo().assertIsDisplayed()
        assertEquals(0, count(NO_OTHER_FINDINGS))
        assertEquals(0, count(NO_FINDINGS))
    }

    @Test
    fun noResetForAnAppWithoutABaseline() {
        setContent { Detail(plain.app.packageName) }
        composeRule.onNodeWithText(NO_FINDINGS).assertIsDisplayed()
        assertEquals("not learning: No findings, not the second line", 0, count(NO_OTHER_FINDINGS))
        assertEquals(0, count(RESET))
    }

    @Test
    fun theResetDialogCancelsAndConfirms() {
        var cancelled = 0
        var confirmed = 0
        setContent {
            val reset = BaselineResetActions(onCancelled = { cancelled++ }, onConfirmed = { confirmed++ })
            Detail(SYNC, confirming = true, reset = reset)
        }
        composeRule.onNodeWithText(CONFIRM_TEXT).assertIsDisplayed()
        // V0.95 step 8 (L-01): the dialog's title, a heading.
        composeRule.onNode(hasText("Reset what NetLucid learned?") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(1, cancelled)
        composeRule.onNode(hasText(RESET) and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, confirmed)
    }

    @Test
    fun b01sDetailHasThePlansWordsAndTheResetAction() {
        val actions = mutableListOf<UserAction>()
        setContent {
            FindingDetailScreen(
                uiState = FindingDetailUiState(
                    ScanContent.Result(scan.findingOf(SYNC, b01.id), ScanProgress()),
                ),
                packageName = SYNC,
                actions = FindingDetailActions(onAction = { actions += it }),
                display = names,
            )
        }
        listOf(
            "For your information",
            SUMMARY,
            "NetLucid compares how much data Name of $SYNC sends in the background with its own usual amount over " +
                "the last 4 weeks.",
            "Data sent in the background, compared with this app's usual amount",
            "This doesn't show what Name of $SYNC sent or why. Apps can send more than usual after an update, a " +
                "new account, or a backup. NetLucid can't see the content of any data.",
            "Open app info",
        ).forEach { composeRule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        composeRule.onNodeWithText(RESET).performScrollTo().performClick()
        assertEquals(listOf(UserAction.RESET_BASELINE), actions)
    }

    @Test
    fun resetAndTheDialogAt200PercentInTheDarkTheme() {
        setContent(fontScale = 2f, darkTheme = true) { Detail(SYNC, confirming = true) }
        composeRule.onNodeWithText(CONFIRM_TEXT).assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        composeRule.onNode(hasText(RESET) and hasAnyAncestor(isDialog()))
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun theResetButtonIsAtLeast48dpAt200Percent() {
        setContent(fontScale = 2f, darkTheme = true) { Detail(LEARNING) }
        composeRule.onNodeWithText(RESET).performScrollTo().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }

    /** Nodes with [text] in the **unmerged** tree, so a text inside a merged row is counted too. */
    private fun count(text: String): Int =
        composeRule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().size

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
        const val SYNC = "com.example.sync"
        const val LEARNING = "com.example.new"
        const val LOW = 2_000_000L
        const val HIGH = 60_000_000L
        const val SUMMARY = "Name of $SYNC sent much more data in the background than it usually does, on at " +
            "least 2 of the last 3 days."
        const val LEARNING_LINE = "NetLucid is still learning how much data Name of $LEARNING usually sends in the " +
            "background (needs 14 days of history)."
        const val LEARNING_DEBUG = "com.example.learningdebug"
        const val R08_SUMMARY = "Name of $LEARNING_DEBUG is a test (debuggable) version. Apps from app stores " +
            "normally aren't."
        const val NO_FINDINGS = "No findings from the checks NetLucid can perform."
        const val NO_OTHER_FINDINGS = "No findings from NetLucid's other checks."
        const val RESET = "Reset what NetLucid learned"
        const val CONFIRM_TEXT = "NetLucid will start learning again, from today, how much data Name of $SYNC " +
            "usually sends in the background. For at least 14 days, it won't show when this app sends more than " +
            "usual. Your usage history isn't deleted."
    }
}
