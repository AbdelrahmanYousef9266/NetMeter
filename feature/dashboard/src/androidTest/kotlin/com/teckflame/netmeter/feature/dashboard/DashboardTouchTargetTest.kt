package com.teckflame.netmeter.feature.dashboard

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V01-025 (NFR-A11Y-004): every clickable element on the dashboard, in every UI state, is laid out at
 * least 48 × 48 dp. The product-area cards are not clickable in V0.1, so the only clickable elements are
 * the Settings action and, in the error state, the retry button.
 *
 * The node's own laid-out size (`layoutInfo.width/height`, including the 48 dp that Material 3 reserves with
 * `minimumInteractiveComponentSize`) is measured, not `touchBoundsInRoot`: touch bounds are clipped to the
 * viewport and include Compose's automatic touch-target expansion, so a visible element laid out smaller
 * than 48 dp would still pass. Same rule as `SettingsTouchTargetTest`.
 */
@RunWith(AndroidJUnit4::class)
class DashboardTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(uiState: DashboardUiState) {
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                DashboardScreen(uiState = uiState, onOpenSettings = {}, onRetry = {})
            }
        }
    }

    /** Checks every clickable node currently in the tree. Returns how many were checked. */
    private fun assertClickableTouchTargets(): Int {
        val clickables = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        clickables.forEach(::assertTouchTargetIsAtLeastMinimum)
        return clickables.size
    }

    private fun assertTouchTargetIsAtLeastMinimum(node: SemanticsNode) {
        val (width, height) = with(composeRule.density) {
            node.layoutInfo.width.toDp() to node.layoutInfo.height.toDp()
        }
        val label = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
            ?: "node ${node.id}"
        assertTrue(
            "\"$label\" is laid out $width x $height, expected at least $MIN_TOUCH_TARGET x $MIN_TOUCH_TARGET",
            width >= MIN_TOUCH_TARGET && height >= MIN_TOUCH_TARGET,
        )
    }

    @Test
    fun contentStateClickableElementsAreAtLeast48dp() {
        setContent(
            DashboardUiState.Content(
                ProductAreaId.entries.map { ProductArea(it, Availability.Planned(ReleaseVersion(0, 2))) },
            ),
        )

        assertEquals(1, assertClickableTouchTargets())
        val node = composeRule.onNode(hasClickAction() and hasContentDescription("Settings")).fetchSemanticsNode()
        assertTouchTargetIsAtLeastMinimum(node)
    }

    @Test
    fun errorStateClickableElementsAreAtLeast48dp() {
        setContent(DashboardUiState.Error)

        assertEquals(2, assertClickableTouchTargets())
        val node = composeRule.onNode(hasClickAction() and hasText("Try again")).fetchSemanticsNode()
        assertTouchTargetIsAtLeastMinimum(node)
    }

    @Test
    fun loadingStateClickableElementsAreAtLeast48dp() {
        setContent(DashboardUiState.Loading)

        assertEquals(1, assertClickableTouchTargets())
    }

    private companion object {
        val MIN_TOUCH_TARGET = 48.dp
    }

    /** TC-V02-008: the available Network card is clickable and at least 48 dp tall and wide. */
    @Test
    fun availableNetworkCardIsAtLeast48dp() {
        val areas = ProductAreaId.entries.map { id ->
            if (id == ProductAreaId.NETWORK) {
                ProductArea(id, Availability.Available)
            } else {
                ProductArea(id, Availability.Planned(ReleaseVersion(0, 3)))
            }
        }
        setContent(
            DashboardUiState.Content(
                areas,
                NetworkCardSummary(listOf(R.string.feature_dashboard_network_no_connection)),
            ),
        )

        // The Settings action and the Network card.
        assertEquals(2, assertClickableTouchTargets())
    }
}
