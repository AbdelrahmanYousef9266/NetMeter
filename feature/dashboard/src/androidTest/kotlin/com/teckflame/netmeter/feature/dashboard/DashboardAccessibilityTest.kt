package com.teckflame.netmeter.feature.dashboard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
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

        composeRule.onNode(hasText("NetLucid") and isHeading()).assertIsDisplayed()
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

    /**
     * The check itself (V0.95 step 5, CI on API 36): it fails on a real cut (a line limit, a box shorter than the
     * lines, a line that isn't wrapped) and not on a short text with room to spare, which `hasVisualOverflow` reported.
     */
    @Test
    fun theCutCheckCatchesRealCutsOnly() {
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                Column(modifier = Modifier.width(200.dp)) {
                    Text(text = "Short")
                    Text(text = "$LONG_TEXT (line limit)", maxLines = 1)
                    Text(text = "$LONG_TEXT (short box)", modifier = Modifier.height(10.dp))
                    Text(text = "$LONG_TEXT (not wrapped)", softWrap = false)
                }
            }
        }

        val results = placedTexts().associateBy { it.layoutInput.text.text }
        val short = results.getValue("Short")
        assertTrue("the artifact: a short text reports didOverflowWidth", short.didOverflowWidth)
        assertEquals(null, cutOf(short))
        listOf("line limit", "short box", "not wrapped").forEach { cut ->
            assertTrue(cut, cutOf(results.getValue("$LONG_TEXT ($cut)")) != null)
        }
    }

    /**
     * Every placed text is laid out in full: no line limit cuts it, and no box is shorter or narrower than its lines.
     * Not `hasVisualOverflow`: the text's semantics layout (`GetTextLayoutResult`) is rebuilt at the full width of the
     * text's constraints, so a text narrower than its space reports `didOverflowWidth` without being cut.
     */
    private fun assertNoPlacedTextIsCut() {
        val texts = placedTexts()
        assertTrue("texts found", texts.isNotEmpty())
        val cuts = texts.mapNotNull(::cutOf)
        assertTrue(cuts.joinToString(separator = "; "), cuts.isEmpty())
    }

    private fun placedTexts(): List<TextLayoutResult> = composeRule
        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .filter { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
        .flatMap { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            results
        }

    /**
     * Why [result] is cut, or null: more lines than its line limit or a box shorter than its lines
     * (`didOverflowHeight`),
     * or a line wider than its box. The values say why, for the CI log.
     */
    private fun cutOf(result: TextLayoutResult): String? {
        val widest = (0 until result.lineCount).maxOfOrNull { result.getLineRight(it) - result.getLineLeft(it) } ?: 0f
        val lineWiderThanBox = widest > result.size.width + 1f
        if (!result.didOverflowHeight && !lineWiderThanBox) return null
        val paragraph = result.multiParagraph
        return "\"${result.layoutInput.text}\" is cut: didOverflowHeight=${result.didOverflowHeight} " +
            "(didExceedMaxLines=${paragraph.didExceedMaxLines}), didOverflowWidth=${result.didOverflowWidth}, " +
            "widest line=$widest px, size=${result.size} px, lines=${result.lineCount}, " +
            "paragraph=${paragraph.width} x ${paragraph.height} px, constraints=${result.layoutInput.constraints}"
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

    private companion object {
        const val LONG_TEXT = "A text far too long for one line of a narrow column"
    }
}
