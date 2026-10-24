package com.teckflame.netmeter.core.designsystem.component

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V096-006 … -012 (V0.96 step 3, NFR-A11Y-001, -002, -004): the shared components' semantics: headings, one
 * TalkBack item where the review says so, 48 dp targets, content descriptions and tooltips, nothing for a zero count,
 * and the pill row wrapping at 200 % font.
 *
 * **48 dp is the clickable node's own laid-out size** (`layoutInfo.width/height`, including the 48 dp that Material 3
 * reserves with `minimumInteractiveComponentSize`), the rule of `DashboardTouchTargetTest` and
 * `SettingsTouchTargetTest`: every clickable node in the tree is checked ([assertEveryClickableIsAtLeast48Dp]), and
 * how many there are, so a component can't pass by having none. Not `assertHeightIsAtLeast`, which reads the
 * clickable modifier's own bounds: Material 3's icon button reserves 48 dp around a 40 dp clickable area.
 */
@RunWith(AndroidJUnit4::class)
class ComponentsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme { content() }
            }
        }
    }

    /** Every clickable node is laid out at least 48 × 48 dp; [expected] is how many there must be. */
    private fun assertEveryClickableIsAtLeast48Dp(expected: Int) {
        val clickables = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertEquals("clickable nodes", expected, clickables.size)
        clickables.forEach(::assertLaidOutAtLeast48Dp)
    }

    private fun assertLaidOutAtLeast48Dp(node: SemanticsNode) {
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
    fun headerCardTitleIsAHeadingAndTheActionIsAFilled48DpButton() {
        show {
            HeaderCard(
                title = LONG_NAME,
                details = HeaderDetails(
                    subtitle = listOf("Summary"),
                    pills = listOf(StatusPill("Review recommended", PillTone.REVIEW_RECOMMENDED)),
                    action = HeaderAction("Open app info") {},
                ),
                icon = { BrandMark() },
            )
        }

        composeRule.onNodeWithTag(HEADER_CARD_TITLE_TAG)
            .assertTextEquals(LONG_NAME)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithText("Review recommended").assertIsDisplayed()
        composeRule.onNode(hasClickAction() and hasText("Open app info"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEveryClickableIsAtLeast48Dp(expected = 1)
    }

    @Test
    fun headerCardTitleIsNeverTruncatedAt200Percent() {
        show(fontScale = 2f) { HeaderCard(title = LONG_NAME, modifier = Modifier.width(240.dp)) }

        val title = composeRule.onNodeWithTag(HEADER_CARD_TITLE_TAG).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        title.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertTrue("the title wraps instead of being cut", results.single().lineCount > 1)
        assertTrue("no ellipsis", !results.single().hasVisualOverflow)
    }

    @Test
    fun pillRowWrapsAt200PercentInsteadOfOverflowing() {
        show(fontScale = 2f) {
            StatusPillRow(
                listOf(
                    StatusPill("New", PillTone.NEW),
                    StatusPill("Review recommended", PillTone.REVIEW_RECOMMENDED),
                ),
                modifier = Modifier.width(240.dp),
            )
        }

        val first = composeRule.onNodeWithText("New").fetchSemanticsNode().boundsInRoot
        val second = composeRule.onNodeWithText("Review recommended").fetchSemanticsNode().boundsInRoot
        assertTrue("the second pill moves to the next line", second.top >= first.bottom)
    }

    @Test
    fun pillsShareOneRowWhenTheyFit() {
        show {
            StatusPillRow(
                listOf(
                    StatusPill("New", PillTone.NEW),
                    StatusPill("For your information", PillTone.FOR_YOUR_INFORMATION),
                ),
            )
        }

        val first = composeRule.onNodeWithText("New").fetchSemanticsNode().boundsInRoot
        val second = composeRule.onNodeWithText("For your information").fetchSemanticsNode().boundsInRoot
        assertTrue("one row", second.top < first.bottom && second.left > first.left)
    }

    @Test
    fun oneCountSummaryShowsPlainTextOrNothing() {
        show { OneCountSummaryLine(OneCountSummary.card(reviewRecommended = 0, forYourInformation = 0)) }
        composeRule.onAllNodesWithTag(ONE_COUNT_SUMMARY_TAG).assertCountEquals(0)
    }

    @Test
    fun oneCountSummaryUsesTheApprovedLabel() {
        show { OneCountSummaryLine(OneCountSummary.card(reviewRecommended = 2, forYourInformation = 5)) }
        composeRule.onNodeWithTag(ONE_COUNT_SUMMARY_TAG).assertTextEquals("Review recommended (2)")
    }

    @Test
    fun emptyStateTextIsOneHeadingAndTheActionIs48Dp() {
        show {
            EmptyState(
                icon = NetMeterIcons.Network,
                title = "No network connection.",
                body = "Airplane mode is on.",
                action = EmptyStateAction("Open Wi-Fi settings") {},
            )
        }

        composeRule.onNodeWithTag(EMPTY_STATE_TEXT_TAG)
            .assertTextEquals("No network connection.", "Airplane mode is on.")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNode(hasClickAction() and hasText("Open Wi-Fi settings")).assertIsDisplayed()
        assertEveryClickableIsAtLeast48Dp(expected = 1)
    }

    @Test
    fun navigationRowIsOneButtonOfAtLeast48Dp() {
        show { NavigationRow("App usage", onClick = {}, supportingText = "Today and the last 24 hours, by app") }

        composeRule.onNode(hasText("App usage") and hasText("Today and the last 24 hours, by app"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEveryClickableIsAtLeast48Dp(expected = 1)
    }

    @Test
    fun everyButtonStyleIsAtLeast48Dp() {
        show {
            androidx.compose.foundation.layout.Column {
                PrimaryButton("Continue", onClick = {})
                SecondaryButton("Not now", onClick = {})
                InlineTextButton("Open App info", onClick = {})
                DestructiveOutlinedButton("Delete all data", onClick = {})
                DestructiveTextButton("Delete", onClick = {})
            }
        }

        assertEveryClickableIsAtLeast48Dp(expected = 5)
    }

    @Test
    fun topBarActionHasItsLabelAsContentDescriptionAnd48DpAndATooltip() {
        show { TopBarAction(NetMeterIcons.Export, label = "Export usage history", onClick = {}) }

        val action = composeRule.onNode(hasClickAction() and hasContentDescription("Export usage history"))
        action.assertContentDescriptionEquals("Export usage history")
        assertEveryClickableIsAtLeast48Dp(expected = 1)

        // The tooltip: the label as text appears only in the tooltip (the button has it as a content description).
        composeRule.onAllNodes(hasText("Export usage history")).assertCountEquals(0)
        action.performTouchInput { longClick() }
        composeRule.waitUntil(TOOLTIP_TIMEOUT_MS) {
            composeRule.onAllNodes(hasText("Export usage history")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun checksCardHeadingAnnouncesItsStateAndIs48Dp() {
        show { VisibleLimitsCard(expanded = false, onToggle = {}) }

        composeRule.onNodeWithText("What NetLucid checks").assert(
            SemanticsMatcher("collapsed") { it.config.getOrNull(SemanticsProperties.StateDescription) == "Collapsed" },
        )
        assertEveryClickableIsAtLeast48Dp(expected = 1)
    }

    private companion object {
        val MIN_TOUCH_TARGET = 48.dp
        const val LONG_NAME = "An app with a very long name that needs more than one line"
        const val TOOLTIP_TIMEOUT_MS = 5_000L
    }
}
