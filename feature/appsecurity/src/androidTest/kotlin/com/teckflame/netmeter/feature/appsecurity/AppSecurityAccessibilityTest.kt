package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.component.CHECK_STATUS_TAG
import com.teckflame.netmeter.core.designsystem.component.HEADER_CARD_TITLE_TAG
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.debug
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.marked
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.names
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.plain
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.reader
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scan
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scanTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * TC-V05-012 (NFR-A11Y; Design Principles 8): every placed clickable element is laid out at least 48 × 48 dp, also
 * at 200% font scale; headings and expandable sections are announced as such (TalkBack); "Check again" has a content
 * description; the screens render in the dark theme. Same 48 dp rule as the earlier touch-target tests: the node's
 * own laid-out size, not its touch bounds.
 */
@RunWith(AndroidJUnit4::class)
class AppSecurityAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val expandedList = AppSecurityListUiState(
        content = ScanContent.Result(
            scan(reader, debug.marked(FindingStatus.DISMISSED), plain).toSections(),
            ScanProgress(failed = true),
        ),
        expanded = CollapsibleSection.entries.toSet(),
    )

    private fun setContent(fontScale: Float = 1f, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme(darkTheme = darkTheme) { content() }
            }
        }
    }

    private fun assertPlacedClickableSizes(): List<String> {
        val placed = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
        placed.forEach { node ->
            val width = node.widthDp()
            val height = node.heightDp()
            assertTrue(
                "\"${node.label()}\" is laid out $width x $height, expected at least $MIN x $MIN",
                width >= MIN && height >= MIN,
            )
        }
        return placed.map { it.label() }
    }

    private fun SemanticsNode.widthDp(): Dp = with(composeRule.density) { layoutInfo.width.toDp() }

    private fun SemanticsNode.heightDp(): Dp = with(composeRule.density) { layoutInfo.height.toDp() }

    private fun SemanticsNode.label(): String = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: "unlabelled"

    /** Scrolls through the list and checks the clickable elements at each stop. */
    private fun checkListAt(vararg stops: String): Set<String> = stops.flatMap { stop ->
        composeRule.onNodeWithTag(AppSecurityTestTags.LIST).performScrollToNode(hasText(stop, substring = true))
        assertPlacedClickableSizes()
    }.toSet()

    @Test
    fun listTargetsAreAtLeast48dp() {
        setContent { AppSecurityListScreen(expandedList, AppSecurityListActions(), display = names) }

        val labels =
            checkListAt("What NetLucid checks", "Try again", "Review recommended (1)", "Dismissed (1)", "Reset")
        listOf("Navigate up", "Check again", "What NetLucid checks", "Try again", "Reset reviewed findings").forEach {
            assertTrue("$it in $labels", labels.any { label -> label.contains(it) })
        }
    }

    @Test
    fun listAtTwiceTheFontSize() {
        setContent(fontScale = 2f) { AppSecurityListScreen(expandedList, AppSecurityListActions(), display = names) }

        checkListAt("What NetLucid checks", "Review recommended (1)", "No findings (1 app)", "Reset")
        composeRule.onNodeWithTag(AppSecurityTestTags.LIST)
            .performScrollToNode(hasText("Android's own core components aren't listed."))
        composeRule.onNodeWithText("Android's own core components aren't listed.").assertIsDisplayed()
    }

    @Test
    fun headingsAndExpandableSectionsForTalkBack() {
        setContent { AppSecurityListScreen(expandedList, AppSecurityListActions(), display = names) }

        val list = composeRule.onNodeWithTag(AppSecurityTestTags.LIST)
        list.performScrollToNode(hasText("Review recommended (1)"))
        composeRule.onNode(hasText("Review recommended (1)") and isHeading()).assertIsDisplayed()
        list.performScrollToNode(hasText("Dismissed (1)"))
        val dismissed = composeRule.onNode(hasText("Dismissed (1)") and isHeading()).fetchSemanticsNode()
        assertEquals("Expanded", dismissed.config.getOrNull(SemanticsProperties.StateDescription))
        list.performScrollToNode(hasText("What NetLucid checks"))
        composeRule.onNode(hasText("What NetLucid checks") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Check again").assertIsDisplayed()
    }

    @Test
    fun appDetailTargetsAtTwiceTheFontSizeAndInTheDarkTheme() {
        setContent(fontScale = 2f, darkTheme = true) {
            AppDetailScreen(
                uiState = AppDetailUiState(
                    ScanContent.Result(scan(reader).detailOf(reader.app.packageName), ScanProgress(checking = true)),
                ),
                packageName = reader.app.packageName,
                onNavigateUp = {},
                onCheckAgain = {},
                onToggleSigner = {},
                onOpenFinding = { _, _ -> },
                onOpenAppInfo = {},
                display = names,
            )
        }

        listOf("Signing certificate SHA-256", "Review recommended", "Open app info").forEach { text ->
            composeRule.onNodeWithText(text, substring = true).performScrollTo()
            assertPlacedClickableSizes()
        }
        composeRule.onNode(hasText("Access this app has") and isHeading()).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun findingDetailTargetsStackedAtTwiceTheFontSize() {
        val detail = scan(reader).findingOf(reader.app.packageName, reader.findings.single().id)
        setContent(fontScale = 2f) {
            FindingDetailScreen(
                FindingDetailUiState(ScanContent.Result(detail, ScanProgress())),
                "x",
                FindingDetailActions(),
            )
        }

        listOf("Open Accessibility settings", "Open app info", "Mark as reviewed", "Dismiss").forEach { text ->
            composeRule.onNodeWithText(text).performScrollTo()
            assertPlacedClickableSizes()
        }
        val review = composeRule.onNodeWithText("Mark as reviewed").fetchSemanticsNode().boundsInRoot
        val dismiss = composeRule.onNodeWithText("Dismiss").fetchSemanticsNode().boundsInRoot
        assertTrue("Stacked from font scale 1.5", dismiss.top >= review.bottom)
    }

    @Test
    fun markedFindingInTheDarkTheme() {
        val app = debug.marked(FindingStatus.REVIEWED)
        setContent(darkTheme = true) {
            FindingDetailScreen(
                FindingDetailUiState(
                    ScanContent.Result(
                        FindingDetail(app, app.findings.single(), LocalDate.of(2026, 10, 9), scanTime),
                        ScanProgress(),
                    ),
                ),
                "x",
                FindingDetailActions(),
            )
        }

        composeRule.onNodeWithText("Undo").performScrollTo()
        val labels = assertPlacedClickableSizes()
        assertTrue("Undo in $labels", "Undo" in labels)
        composeRule.onNodeWithText("For your information").performScrollTo().assertIsDisplayed()
    }

    /**
     * V0.95 step 5 (TC-V095-004; WCAG 1.3.1, 2.5.5): the Reset dialog's title is a heading and its buttons are at
     * least 48 dp (a dialog's Material 3 text buttons are 40 dp by themselves, as V0.9's Reset dialog fix); the screen
     * title is a heading.
     */
    @Test
    fun resetDialogTitleIsAHeadingAndItsButtonsAreAtLeast48dp() {
        setContent {
            AppSecurityListScreen(expandedList.copy(confirmingReset = true), AppSecurityListActions(), display = names)
        }

        composeRule.onNode(hasText("Reset reviewed findings?") and isHeading()).assertIsDisplayed()
        val labels = assertPlacedClickableSizes()
        listOf("Cancel", "Reset").forEach { assertTrue("$it in $labels", it in labels) }
        composeRule.onNode(hasText("App Security") and isHeading()).assertIsDisplayed()
    }

    /**
     * V0.95 step 5 (TC-V095-004; WCAG 4.1.3): the scan's status is one polite live region, the same node from loading
     * to the result and through a new scan, so TalkBack announces each change once and nothing while it runs.
     */
    @Test
    fun theScanStatusIsOnePoliteLiveRegion() {
        var uiState by mutableStateOf(AppSecurityListUiState())
        setContent { AppSecurityListScreen(uiState, AppSecurityListActions(), display = names) }

        val first = status()
        assertEquals(LiveRegionMode.Polite, first.config.getOrNull(SemanticsProperties.LiveRegion))
        assertEquals("Checking your apps…", first.text())

        uiState = AppSecurityListUiState(ScanContent.Result(scan(reader).toSections(), ScanProgress()))
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        // V0.96 UX-09 (L-05): "Checked {time}" in the device's time format.
        assertTrue(status().text(), status().text().startsWith("Checked "))

        uiState = AppSecurityListUiState(ScanContent.Result(scan(reader).toSections(), ScanProgress(checking = true)))
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        assertEquals("Checking your apps…", status().text())

        uiState = AppSecurityListUiState(ScanContent.Error)
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        assertEquals("Couldn't check your apps.", status().text())
    }

    /** V0.95 step 5 (WCAG 4.1.2): the signing certificate line tells whether it shows the full value. */
    @Test
    fun theSigningCertificateLineTellsItsState() {
        var expanded by mutableStateOf(false)
        setContent {
            AppDetailScreen(
                uiState = AppDetailUiState(
                    ScanContent.Result(scan(reader).detailOf(reader.app.packageName), ScanProgress()),
                    signerExpanded = expanded,
                ),
                packageName = reader.app.packageName,
                onNavigateUp = {},
                onCheckAgain = {},
                onToggleSigner = { expanded = !expanded },
                onOpenFinding = { _, _ -> },
                onOpenAppInfo = {},
                display = names,
            )
        }

        val signer = composeRule.onNode(hasClickAction() and hasText("Signing certificate SHA-256", substring = true))
        assertEquals("Collapsed", signer.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        signer.performScrollTo().performClick()
        assertEquals("Expanded", signer.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    /**
     * V0.96 step 4 fix (UX-10): the package name (how a user tells a look-alike from the real app) and the version stay
     * visible on the app detail, each its own line in the header card under the app's name, not inside anything
     * collapsed; at 200 % a long package name wraps and neither line is cut.
     */
    @Test
    fun theAppDetailHeaderShowsThePackageNameAndVersionWrappedAtTwiceTheFontSize() {
        val longName = "com.example.averyveryverylongpackagename.reader.withseveralmoreparts"
        val app = AppSecurityFixtures.scanned(AppSecurityFixtures.app(packageName = longName))
        setContent(fontScale = 2f) {
            AppDetailScreen(
                uiState = AppDetailUiState(ScanContent.Result(scan(app).detailOf(longName), ScanProgress())),
                packageName = longName,
                onNavigateUp = {},
                onCheckAgain = {},
                onToggleSigner = {},
                onOpenFinding = { _, _ -> },
                onOpenAppInfo = {},
                display = names,
            )
        }

        val title = composeRule.onNodeWithTag(HEADER_CARD_TITLE_TAG, useUnmergedTree = true)
        title.assertTextEquals("Name of $longName")
        val titleBottom = title.fetchSemanticsNode().boundsInRoot.bottom
        listOf(longName, "Version 2.4.1").forEach { line ->
            val node = composeRule.onNodeWithText(line, useUnmergedTree = true)
            node.assertIsDisplayed()
            assertTrue("\"$line\" under the name", node.fetchSemanticsNode().boundsInRoot.top >= titleBottom)
            val layout = node.layoutResult()
            assertTrue("\"$line\" is cut", !layout.didOverflowHeight)
            if (line == longName) assertTrue("the package name wraps", layout.lineCount > 1)
        }
    }

    private fun SemanticsNodeInteraction.layoutResult(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    private fun status(): SemanticsNode = composeRule.onNodeWithTag(CHECK_STATUS_TAG, useUnmergedTree = true)
        .fetchSemanticsNode()

    private fun SemanticsNode.text(): String = config[SemanticsProperties.Text].joinToString { it.text }

    private companion object {
        val MIN = 48.dp
    }
}
