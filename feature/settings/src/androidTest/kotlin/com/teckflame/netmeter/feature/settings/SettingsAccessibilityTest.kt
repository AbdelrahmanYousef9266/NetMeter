package com.teckflame.netmeter.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
                NetMeterTheme(dynamicColor = false) { content() }
            }
        }
    }

    @Composable
    private fun About() {
        AboutPrivacyScreen(versionName = "0.95.0", versionCode = 9500, licenses = OpenSourceLicenses, onNavigateUp = {})
    }

    @Test
    fun settingsTitleIsAHeading() {
        setContent { SettingsScreen(onNavigateUp = {}, onOpenAboutPrivacy = {}) }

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
        composeRule.onNode(hasText("Delete all NetMeter data?") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun aboutAtTwiceTheFontSizeCutsNoText() {
        setContent(fontScale = 2f) { About() }

        val list = composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG)
        listOf("Privacy", "Open-source licenses").forEach { heading ->
            list.performScrollToNode(hasText(heading) and isHeading())
            assertNoPlacedTextIsCut()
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
}
