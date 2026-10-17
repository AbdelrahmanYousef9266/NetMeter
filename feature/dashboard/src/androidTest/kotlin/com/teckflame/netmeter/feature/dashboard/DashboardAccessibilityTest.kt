package com.teckflame.netmeter.feature.dashboard

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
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
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V095-004 (V0.95 step 5; NFR-A11Y-001, -002, -004; WCAG 1.3.1, 1.4.4, 2.5.5, 4.1.2): the dashboard's title is a
 * heading; an available card is one button for TalkBack; at 200% font every card's text is laid out in full (no text
 * cut by a line limit: the description had `maxLines = 3` before) and every clickable element stays at least 48 dp.
 */
@RunWith(AndroidJUnit4::class)
class DashboardAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val areas = ProductAreaId.entries.map { id ->
        if (id == ProductAreaId.NETWORK) {
            ProductArea(id, Availability.Available)
        } else {
            ProductArea(id, Availability.Planned(ReleaseVersion(0, 3)))
        }
    }
    private val content = DashboardUiState.Content(
        areas,
        NetworkCardSummary(listOf(R.string.feature_dashboard_network_wifi, R.string.feature_dashboard_network_metered)),
    )

    private fun setContent(fontScale: Float = 1f) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme(dynamicColor = false) {
                    DashboardScreen(uiState = content, onOpenSettings = {}, onRetry = {})
                }
            }
        }
    }

    @Test
    fun theTitleAndTheSectionAreHeadings() {
        setContent()

        composeRule.onNode(hasText("NetMeter") and isHeading()).assertIsDisplayed()
        composeRule.onNode(hasText("Product areas") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun anAvailableCardIsOneButtonAndAPlannedCardIsNot() {
        setContent()

        val available = composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.NETWORK))
            .fetchSemanticsNode()
        assertEquals(Role.Button, available.config.getOrNull(SemanticsProperties.Role))
        val planned = composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.TRAFFIC))
            .fetchSemanticsNode()
        assertEquals(null, planned.config.getOrNull(SemanticsProperties.Role))
    }

    @Test
    fun twiceTheFontSizeCutsNoTextAndKeepsTargets() {
        setContent(fontScale = 2f)

        val list = composeRule.onNodeWithTag(DashboardTestTags.LIST)
        ProductAreaId.entries.forEach { id ->
            list.performScrollToNode(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tagOf(id)))
            assertNoPlacedTextIsCut()
            assertPlacedClickablesAreAtLeast48dp()
        }
    }

    private fun tagOf(id: ProductAreaId): String = DashboardTestTags.productAreaCard(id)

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
