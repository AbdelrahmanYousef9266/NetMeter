package com.teckflame.netmeter.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V095-004 (V0.95 step 5; NFR-A11Y-001, -002; WCAG 1.3.1, 1.4.4, 4.1.2): the titles of Settings, About & Privacy,
 * and Data management are headings; a license's show/hide button tells its state; a confirmation dialog's title is a
 * heading; at 200% font About & Privacy cuts no text.
 */
@RunWith(AndroidJUnit4::class)
class SettingsAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(fontScale: Float = 1f, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme { content() }
            }
        }
    }

    @Composable
    private fun About() {
        AboutPrivacyScreen(versionName = "0.96.0", versionCode = 9600, licenses = OpenSourceLicenses, onNavigateUp = {})
    }

    @Test
    fun settingsTitleIsAHeading() {
        setContent {
            SettingsScreen(
                versionName = "0.96.0",
                versionCode = 9600,
                onNavigateUp = {},
                onOpenAboutPrivacy = {},
            )
        }

        composeRule.onNode(hasText("Settings") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun aboutTitleIsAHeadingAndALicenseButtonTellsItsState() {
        setContent { About() }

        composeRule.onNode(hasText("About & Privacy") and isHeading()).assertIsDisplayed()
        val list = composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG)
        list.performScrollToNode(hasContentDescription("Show license text"))
        val show = composeRule.onAllNodesWithContentDescription("Show license text").onFirst()
        assertEquals("Collapsed", show.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))

        show.performClick()

        val hide = composeRule.onAllNodesWithContentDescription("Hide license text").onFirst()
        assertEquals("Expanded", hide.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test
    fun dataManagementTitleAndTheDialogTitleAreHeadings() {
        setContent {
            DataManagementScreen(
                uiState = DataManagementUiState(retention = RetentionPeriod.DAYS_90, confirmingDeleteAll = true),
                actions = DataManagementActions(),
            )
        }

        composeRule.onNode(hasText("Data management") and isHeading()).assertIsDisplayed()
        composeRule.onNode(hasText("Delete all NetLucid data?") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun aboutAtTwiceTheFontSizeCutsNoText() {
        setContent(fontScale = 2f) { About() }

        val list = composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG)
        listOf("On this phone only", "Open-source licenses").forEach { heading ->
            list.performScrollToNode(hasText(heading) and isHeading())
            assertNoPlacedTextIsCut()
        }
    }

    /**
     * The check itself (V0.95 step 5, CI on API 36): it fails on a real cut (a line limit, a box shorter than the
     * lines, a line that isn't wrapped) and not on a short text with room to spare, which `hasVisualOverflow` reported.
     */
    @Test
    fun theCutCheckCatchesRealCutsOnly() {
        composeRule.setContent {
            NetMeterTheme {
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

    private companion object {
        const val LONG_TEXT = "A text far too long for one line of a narrow column"
    }
}
