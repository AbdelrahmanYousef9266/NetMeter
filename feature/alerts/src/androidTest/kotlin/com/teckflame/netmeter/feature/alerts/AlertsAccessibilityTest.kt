package com.teckflame.netmeter.feature.alerts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.component.CHECK_STATUS_TAG
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.alerts
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.app
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.debug
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.marked
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.names
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.network
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.reader
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.state
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V07-011, -014 (NFR-A11Y; Design Principles 8; UI/UX spec §3f): every placed clickable element of the alert
 * center and the detail is laid out at least 48 × 48 dp, also at 200% font scale; each row is one button read as
 * subject, label, summary; the filter groups and the sections are headings, the sections with their expanded state;
 * the screens render in the dark theme; the list keeps its scroll position when it is recreated (the filters and
 * sections are kept by the ViewModel's saved state, `AlertsViewModelsTest`). Same 48 dp rule as the earlier
 * touch-target tests: the node's own laid-out size. V0.95 step 5 (TC-V095-004): the title heading and the checks' live
 * region.
 */
@RunWith(AndroidJUnit4::class)
class AlertsAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val withMarks = alerts(reader, debug.marked(FindingStatus.DISMISSED))
    private val expanded = state(
        withMarks,
        expanded = AlertSection.entries.toSet(),
        progress = CheckProgress(failed = true),
    )

    private fun setContent(fontScale: Float = 1f, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent { Themed(fontScale, darkTheme, content) }
    }

    @Composable
    private fun Themed(fontScale: Float, darkTheme: Boolean, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            NetMeterTheme(darkTheme = darkTheme) { content() }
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

    private fun checkListAt(vararg stops: String): Set<String> = stops.flatMap { stop ->
        composeRule.onNodeWithTag(AlertsTestTags.LIST).performScrollToNode(hasText(stop))
        assertPlacedClickableSizes()
    }.toSet()

    @Test
    fun listTargetsAreAtLeast48dp() {
        setContent { AlertsScreen(expanded, AlertsActions(), label = names) }

        val labels = checkListAt(
            "What NetLucid checks",
            "All types",
            "Try again",
            "Review recommended (1)",
            "For your information (1)",
            "Dismissed (1)",
        )
        listOf("Navigate up", "Check again", "What NetLucid checks", "Network", "Try again", "Dismissed (1)").forEach {
            assertTrue("$it in $labels", labels.any { label -> label.contains(it) })
        }
    }

    @Test
    fun listAtTwiceTheFontSizeInTheDarkTheme() {
        setContent(fontScale = 2f, darkTheme = true) { AlertsScreen(expanded, AlertsActions(), label = names) }

        checkListAt("What NetLucid checks", "All types", "Review recommended (1)", "Dismissed (1)")
        val row = AlertsTestTags.row(withMarks.app("com.example.debug").finding.id)
        composeRule.onNodeWithTag(AlertsTestTags.LIST).performScrollToNode(hasTestTag(row))
        composeRule.onNodeWithTag(row).assertIsDisplayed()
    }

    @Test
    fun rowsAreOneButtonAndHeadingsCarryTheirState() {
        setContent { AlertsScreen(state(withMarks), AlertsActions(), label = names) }
        val list = composeRule.onNodeWithTag(AlertsTestTags.LIST)

        // V0.96 UX-15: one row of chips; TalkBack reads each chip with its group.
        listOf("Area, Apps", "Type, For your information").forEach {
            composeRule.onNode(hasContentDescription(it) and hasClickAction()).assertIsDisplayed()
        }
        list.performScrollToNode(hasText("Review recommended (1)"))
        val review = composeRule.onNode(hasText("Review recommended (1)") and isHeading()).fetchSemanticsNode()
        assertEquals("Expanded", review.config.getOrNull(SemanticsProperties.StateDescription))
        list.performScrollToNode(hasText("Dismissed (1)"))
        val dismissed = composeRule.onNode(hasText("Dismissed (1)") and isHeading()).fetchSemanticsNode()
        assertEquals("Collapsed", dismissed.config.getOrNull(SemanticsProperties.StateDescription))

        val row = AlertsTestTags.row(withMarks.app("com.example.reader").finding.id)
        list.performScrollToNode(hasTestTag(row))
        val node = composeRule.onNodeWithTag(row).fetchSemanticsNode()
        assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        // V0.95 step 8: app name, title, label (then the summary): one button, read in this order.
        assertEquals(
            listOf("Name of com.example.reader", "Accessibility with more access", "Review recommended"),
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().take(3).map { it.text },
        )
    }

    @Test
    fun detailTargetsStackedAtTwiceTheFontSize() {
        setContent(fontScale = 2f) {
            AlertDetailScreen(
                AlertDetailContent.Result(withMarks.app("com.example.reader"), CheckProgress()),
                AlertDetailActions(),
                label = names,
            )
        }

        listOf("Open Accessibility settings", "Mark as reviewed", "Dismiss").forEach { text ->
            composeRule.onNodeWithText(text).performScrollTo()
            assertPlacedClickableSizes()
        }
        val review = composeRule.onNodeWithText("Mark as reviewed").fetchSemanticsNode().boundsInRoot
        val dismiss = composeRule.onNodeWithText("Dismiss").fetchSemanticsNode().boundsInRoot
        assertTrue("Stacked from font scale 1.5", dismiss.top >= review.bottom)
        composeRule.onNode(hasText("What you can do") and isHeading()).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun markedDetailInTheDarkTheme() {
        setContent(darkTheme = true) {
            AlertDetailScreen(
                AlertDetailContent.Result(withMarks.app("com.example.debug"), CheckProgress()),
                AlertDetailActions(),
                label = names,
            )
        }
        composeRule.onNodeWithText("Undo").performScrollTo()
        val labels = assertPlacedClickableSizes()
        assertTrue("Undo in $labels", "Undo" in labels)
    }

    @Test
    fun networkDetailTargets() {
        setContent(fontScale = 2f, darkTheme = true) {
            AlertDetailScreen(
                AlertDetailContent.Result(withMarks.network(), CheckProgress()),
                AlertDetailActions(),
                label = names,
            )
        }
        composeRule.onNodeWithText("Open Wi-Fi settings").performScrollTo()
        assertTrue("Open Wi-Fi settings" in assertPlacedClickableSizes())
    }

    @Test
    fun theListKeepsItsScrollPositionWhenRecreated() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            Themed(fontScale = 1f, darkTheme = false) { AlertsScreen(expanded, AlertsActions(), label = names) }
        }
        composeRule.onNodeWithTag(AlertsTestTags.LIST).performScrollToNode(hasText("Dismissed (1)"))
        composeRule.onNodeWithText("Dismissed (1)").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Dismissed (1)").assertIsDisplayed()
    }

    /**
     * V0.95 step 5 (TC-V095-004; WCAG 1.3.1, 4.1.3): the title is a heading; the checks' status is one polite live
     * region, the same node from loading to the result and through a new check, so TalkBack announces each change once.
     */
    @Test
    fun theTitleIsAHeadingAndTheStatusIsOnePoliteLiveRegion() {
        var uiState by mutableStateOf(AlertsUiState(content = AlertsContent.Loading))
        setContent { AlertsScreen(uiState, AlertsActions(), label = names) }

        composeRule.onNode(hasText("Security Alerts") and isHeading()).assertIsDisplayed()
        val first = status()
        assertEquals(LiveRegionMode.Polite, first.config.getOrNull(SemanticsProperties.LiveRegion))
        assertEquals("Checking your apps and network…", first.text())

        uiState = state(withMarks)
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        // V0.96 UX-09 (L-05): "Checked {time}" in the device's time format.
        assertTrue(status().text(), status().text().startsWith("Checked "))

        uiState = state(withMarks, progress = CheckProgress(checking = true))
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        assertEquals("Checking your apps and network…", status().text())

        uiState = state(withMarks, progress = CheckProgress(failed = true))
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        assertEquals("Couldn't check your apps.", status().text())
    }

    private fun status(): SemanticsNode = composeRule.onNodeWithTag(CHECK_STATUS_TAG, useUnmergedTree = true)
        .fetchSemanticsNode()

    private fun SemanticsNode.text(): String = config[SemanticsProperties.Text].joinToString { it.text }

    private companion object {
        val MIN = 48.dp
    }
}
