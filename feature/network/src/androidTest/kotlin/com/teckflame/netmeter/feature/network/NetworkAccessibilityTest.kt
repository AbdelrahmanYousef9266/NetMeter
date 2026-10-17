package com.teckflame.netmeter.feature.network

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V095-004 (V0.95 step 5; NFR-A11Y-001, -002, -004; WCAG 1.3.1, 1.4.4, 2.5.5): the Network screen's title and its
 * sections are headings; at 200% font on Wi-Fi (the screen's longest state) every row's text is laid out in full and
 * every clickable element stays at least 48 dp.
 */
@RunWith(AndroidJUnit4::class)
class NetworkAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val wifi = NetworkStatus.Connected(
        type = ConnectionType.WIFI,
        network = NetworkTestData.network(Transport.WIFI),
        wifi = Fact.Known(NetworkTestData.wifi()),
    ).toUiState()

    private fun setContent(fontScale: Float = 1f) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme(dynamicColor = false) {
                    NetworkScreen(uiState = wifi, onNavigateUp = {}, onRetry = {}, onOpenWifiSettings = {})
                }
            }
        }
    }

    @Test
    fun theTitleAndEverySectionAreHeadings() {
        setContent()

        composeRule.onNode(hasText("Network") and isHeading()).assertIsDisplayed()
        listOf("Connection", "Wi-Fi", "Addresses", "DNS", "Link").forEach { section ->
            composeRule.onNodeWithTag(NetworkTestTags.LIST).performScrollToNode(hasText(section) and isHeading())
            composeRule.onNode(hasText(section) and isHeading()).assertIsDisplayed()
        }
    }

    @Test
    fun twiceTheFontSizeCutsNoTextAndKeepsTargets() {
        setContent(fontScale = 2f)

        listOf("Connection, Wi-Fi", "Security, WPA3-Personal", "DNS servers, 192.0.2.1", "Proxy, None").forEach { row ->
            composeRule.onNodeWithTag(NetworkTestTags.LIST).performScrollToNode(hasContentDescription(row))
            assertNoPlacedTextIsCut()
            assertPlacedClickablesAreAtLeast48dp()
        }
    }

    /** Every placed text is laid out in full: no line limit or size cuts it (`hasVisualOverflow`). */
    private fun assertNoPlacedTextIsCut() {
        val texts = composeRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
        assertTrue("texts found", texts.isNotEmpty())
        texts.forEach { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            results.forEach { assertFalse("\"${it.layoutInput.text}\" is cut", it.hasVisualOverflow) }
        }
    }

    private fun assertPlacedClickablesAreAtLeast48dp() {
        composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
            .forEach { node ->
                val (width, height) = with(composeRule.density) {
                    node.layoutInfo.width.toDp() to node.layoutInfo.height.toDp()
                }
                assertTrue("node ${node.id} is $width x $height", width >= 48.dp && height >= 48.dp)
            }
    }
}
