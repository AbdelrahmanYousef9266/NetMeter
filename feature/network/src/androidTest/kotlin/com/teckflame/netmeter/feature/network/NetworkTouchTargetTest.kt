package com.teckflame.netmeter.feature.network

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V02-007 (NFR-A11Y-004): every placed clickable element on the Network screen is laid out at least
 * 48 × 48 dp. Same rule as SettingsTouchTargetTest: the node's own laid-out size (`layoutInfo`), not touch bounds,
 * which are clipped to the viewport and include Compose's automatic expansion.
 */
@RunWith(AndroidJUnit4::class)
class NetworkTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(uiState: NetworkUiState) {
        composeRule.setContent {
            NetMeterTheme {
                NetworkScreen(uiState = uiState, onNavigateUp = {}, onRetry = {}, onOpenWifiSettings = {})
            }
        }
    }

    /** Checks every placed clickable node. Returns their labels. */
    private fun assertPlacedClickableSizes(): List<String> {
        val placed = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
        placed.forEach { node ->
            val width = node.widthDp()
            val height = node.heightDp()
            assertTrue(
                "\"${node.label()}\" is laid out $width x $height, " +
                    "expected at least $MIN_TOUCH_TARGET x $MIN_TOUCH_TARGET",
                width >= MIN_TOUCH_TARGET && height >= MIN_TOUCH_TARGET,
            )
        }
        return placed.map { it.label() }
    }

    private fun SemanticsNode.widthDp(): Dp = with(composeRule.density) { layoutInfo.width.toDp() }

    private fun SemanticsNode.heightDp(): Dp = with(composeRule.density) { layoutInfo.height.toDp() }

    private fun SemanticsNode.label(): String = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: "unlabelled"

    @Test
    fun wifiScreenUpButtonAndWifiSettingsButton() {
        val status = NetworkStatus.Connected(
            type = ConnectionType.WIFI,
            network = NetworkTestData.network(Transport.WIFI),
            wifi = Fact.Known(NetworkTestData.wifi()),
        )
        setContent(status.toUiState())
        composeRule.onNodeWithTag(NetworkTestTags.LIST).performScrollToNode(hasText("Open Wi-Fi settings"))

        val labels = assertPlacedClickableSizes()

        assertTrue("Navigate up in $labels", "Navigate up" in labels)
        assertTrue("Open Wi-Fi settings in $labels", "Open Wi-Fi settings" in labels)
    }

    @Test
    fun errorStateRetryButton() {
        setContent(NetworkUiState.Error)

        assertEquals(listOf("Navigate up", "Try again").sorted(), assertPlacedClickableSizes().sorted())
    }

    /** V0.96 UX-17 (L-21): the empty state offers "Open Wi-Fi settings" besides Up; both at least 48 dp. */
    @Test
    fun disconnectedStateHasNavigateUpAndOpenWifiSettings() {
        setContent(NetworkUiState.Disconnected(airplaneModeOn = true))

        assertEquals(listOf("Navigate up", "Open Wi-Fi settings").sorted(), assertPlacedClickableSizes().sorted())
    }

    private companion object {
        val MIN_TOUCH_TARGET = 48.dp
    }
}
