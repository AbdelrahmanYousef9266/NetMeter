package com.teckflame.netmeter.feature.networksecurity

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.component.CHECK_STATUS_TAG
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.feature.networksecurity.NetworkSecurityFixtures.state
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V06-006 accessibility part (NFR-A11Y; Design Principles 8), as TC-V05-012: every placed clickable element is
 * laid out at least 48 × 48 dp, also at 200% font scale and in the dark theme; the section titles and finding titles
 * are headings (finding titles announce "Expanded" / "Collapsed"), in reading order; "Navigate up" has a label.
 */
@RunWith(AndroidJUnit4::class)
class NetworkSecurityAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Every finding expanded, so every button is on screen. */
    private val everything = state(NetworkSecurityFixtures.open, expanded = setOf("NS-01", "NS-03", "NS-04"))

    private fun setContent(uiState: NetworkSecurityUiState, fontScale: Float = 1f, darkTheme: Boolean = false) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme(darkTheme = darkTheme) {
                    NetworkSecurityScreen(uiState, NetworkSecurityActions())
                }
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

    /**
     * Scrolls to each stop and checks the clickable elements there. Stops match one node exactly: a finding title is
     * also a word of its summary ("Sign-in page" / "Sign-in pages are run by…"), so titles are matched as headings.
     */
    private fun checkAt(vararg stops: SemanticsMatcher): Set<String> = stops.flatMap { stop ->
        composeRule.onNode(stop).performScrollTo()
        assertPlacedClickableSizes()
    }.toSet()

    /** Scrolls to every "Open Wi-Fi settings" button, one by one, and checks the clickable elements there. */
    private fun checkEveryAction(): Set<String> {
        val buttons = composeRule.onAllNodes(hasText(WIFI_SETTINGS) and hasClickAction())
        val count = buttons.fetchSemanticsNodes().size
        assertEquals("one action per expanded finding", 3, count)
        return (0 until count).flatMap { index ->
            buttons[index].performScrollTo()
            assertPlacedClickableSizes()
        }.toSet()
    }

    private fun heading(text: String) = hasText(text) and isHeading()

    private val stops = arrayOf(
        heading("What NetLucid checks"),
        hasText("See it on the Network screen") and hasClickAction(),
        heading("Open Wi-Fi network"),
        heading("Sign-in page"),
        heading("Proxy set"),
    )

    @Test
    fun targetsAreAtLeast48dp() {
        setContent(everything)

        val labels = checkAt(*stops) + checkEveryAction()
        listOf("Navigate up", "What NetLucid checks", "See it on the Network screen", WIFI_SETTINGS).forEach {
            assertTrue("$it in $labels", labels.any { label -> label.contains(it) })
        }
    }

    @Test
    fun targetsAtTwiceTheFontSizeInTheDarkTheme() {
        setContent(everything, fontScale = 2f, darkTheme = true)

        checkAt(*stops)
        checkEveryAction()
        composeRule.onNodeWithText(NetworkSecurityFixtures.LIMITS_NO_FINDINGS).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Proxy, Set").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun notOnWifiAtTwiceTheFontSize() {
        setContent(state(NetworkSecurityFixtures.mobileData), fontScale = 2f)

        checkAt(heading("What NetLucid checks"), hasText("Not connected to Wi-Fi."))
        composeRule.onNodeWithText(
            "Network Security checks the Wi-Fi network you're connected to. Connect to Wi-Fi to see it here.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun headingsInReadingOrderForTalkBack() {
        setContent(state(NetworkSecurityFixtures.open, expanded = setOf("NS-03")))

        val order = listOf(
            "What NetLucid checks",
            "The Wi-Fi network you're connected to",
            "Findings",
            "Open Wi-Fi network",
            "Sign-in page",
            "Proxy set",
        )
        val tops = order.map { text ->
            val heading = composeRule.onNode(hasText(text) and isHeading())
            heading.performScrollTo().assertIsDisplayed()
            heading.fetchSemanticsNode().positionInRoot.y + scrolledBy(text)
        }
        assertEquals("headings in reading order", tops.sorted(), tops)

        val collapsed = composeRule.onNode(hasText("Open Wi-Fi network") and isHeading()).fetchSemanticsNode()
        assertEquals("Collapsed", collapsed.config.getOrNull(SemanticsProperties.StateDescription))
        val expanded = composeRule.onNode(hasText("Sign-in page") and isHeading()).fetchSemanticsNode()
        assertEquals("Expanded", expanded.config.getOrNull(SemanticsProperties.StateDescription))
        composeRule.onNodeWithContentDescription("Navigate up").assertIsDisplayed()
    }

    /**
     * V0.95 step 5 (TC-V095-004; WCAG 1.3.1, 4.1.3): the title is a heading; the check's status is one polite live
     * region, the same node from "Checking the Wi-Fi network…" to the result, so TalkBack announces the change once.
     */
    @Test
    fun theTitleIsAHeadingAndTheStatusIsOnePoliteLiveRegion() {
        var uiState by mutableStateOf(NetworkSecurityUiState(content = NetworkSecurityContent.Loading))
        composeRule.setContent {
            NetMeterTheme { NetworkSecurityScreen(uiState, NetworkSecurityActions()) }
        }

        composeRule.onNode(hasText("Network Security") and isHeading()).assertIsDisplayed()
        val first = status()
        assertEquals(LiveRegionMode.Polite, first.config.getOrNull(SemanticsProperties.LiveRegion))
        assertEquals("Checking the Wi-Fi network…", first.text())

        uiState = state(NetworkSecurityFixtures.home)
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        // V0.96 UX-09 (L-05): "Checked {time}" in the device's time format.
        assertTrue(status().text(), status().text().startsWith("Checked "))

        uiState = NetworkSecurityUiState(content = NetworkSecurityContent.Error)
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        assertEquals("Couldn't read this connection.", status().text())
    }

    private fun status(): SemanticsNode = composeRule.onNodeWithTag(CHECK_STATUS_TAG, useUnmergedTree = true)
        .fetchSemanticsNode()

    private fun SemanticsNode.text(): String = config[SemanticsProperties.Text].joinToString { it.text }

    /** The scroll offset when [text] was brought into view; positions are compared in content coordinates. */
    private fun scrolledBy(text: String): Float {
        val list = composeRule.onNode(hasScrollState()).fetchSemanticsNode()
        return list.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke() ?: error(text)
    }

    private fun hasScrollState() = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private companion object {
        val MIN = 48.dp
        const val WIFI_SETTINGS = "Open Wi-Fi settings"
    }
}
