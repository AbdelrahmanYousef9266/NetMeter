package com.teckflame.netmeter.feature.networksecurity

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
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
                NetMeterTheme(darkTheme = darkTheme, dynamicColor = false) {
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

    /** Scrolls to each stop and checks the clickable elements there. */
    private fun checkAt(vararg stops: String): Set<String> = stops.flatMap { stop ->
        composeRule.onNodeWithText(stop, substring = true).performScrollTo()
        assertPlacedClickableSizes()
    }.toSet()

    private val stops = arrayOf(
        "What NetMeter checks",
        "See it on the Network screen",
        "Open Wi-Fi network",
        "Sign-in page",
        "Proxy set",
        "Web traffic on this network",
    )

    @Test
    fun targetsAreAtLeast48dp() {
        setContent(everything)

        val labels = checkAt(*stops)
        listOf("Navigate up", "What NetMeter checks", "See it on the Network screen", "Open Wi-Fi settings").forEach {
            assertTrue("$it in $labels", labels.any { label -> label.contains(it) })
        }
    }

    @Test
    fun targetsAtTwiceTheFontSizeInTheDarkTheme() {
        setContent(everything, fontScale = 2f, darkTheme = true)

        checkAt(*stops)
        composeRule.onNodeWithText(NetworkSecurityFixtures.LIMITS_NO_FINDINGS).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Proxy, Set").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun notOnWifiAtTwiceTheFontSize() {
        setContent(state(NetworkSecurityFixtures.mobileData), fontScale = 2f)

        checkAt("What NetMeter checks", "Not connected to Wi-Fi.")
        composeRule.onNodeWithText("Connect to Wi-Fi to see it here.", substring = true).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun headingsInReadingOrderForTalkBack() {
        setContent(state(NetworkSecurityFixtures.open, expanded = setOf("NS-03")))

        val order = listOf(
            "What NetMeter checks",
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

    /** The scroll offset when [text] was brought into view; positions are compared in content coordinates. */
    private fun scrolledBy(text: String): Float {
        val list = composeRule.onNode(hasScrollState()).fetchSemanticsNode()
        return list.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke() ?: error(text)
    }

    private fun hasScrollState() = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private companion object {
        val MIN = 48.dp
    }
}
