package com.teckflame.netmeter.feature.settings

import android.util.Log
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V01-025 (NFR-A11Y-004): every clickable element on Settings and About & Privacy that is laid out on
 * screen has a touch target of at least 48 × 48 dp.
 *
 * Lazy lists compose items ahead of time (prefetch) before measuring and placing them. Those items already
 * have semantics nodes, but no size and no position, so their touch bounds are 0 × 0. Compose exposes a node
 * to accessibility services only if it is placed and attached and its touch bounds are not empty
 * (`getAllUncoveredSemanticsNodesToIntObjectMap` in compose-ui), so TalkBack never sees them. This test
 * therefore checks every placed clickable node, including any placed node of zero size, and logs the
 * unplaced ones together with the merged and unmerged semantics trees (tag [LOG_TAG]).
 */
@RunWith(AndroidJUnit4::class)
class SettingsTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    /**
     * Checks every placed clickable node and logs every clickable node. Returns the placed clickable nodes,
     * which are the ones an accessibility service can receive.
     */
    private fun assertPlacedClickableTouchTargets(step: String): List<SemanticsNode> {
        Log.i(LOG_TAG, "=== $step: merged semantics tree")
        composeRule.onRoot().printToLog(LOG_TAG)
        Log.i(LOG_TAG, "=== $step: unmerged semantics tree")
        composeRule.onRoot(useUnmergedTree = true).printToLog(LOG_TAG)
        val (placed, notPlaced) = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .partition { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
        notPlaced.forEach {
            Log.i(LOG_TAG, "$step: not placed, not exposed to accessibility: \"${it.label()}\" #${it.id}")
        }
        placed.forEach(::assertTouchTargetIsAtLeastMinimum)
        return placed
    }

    /** The touch bounds include the minimum interactive size that Material 3 adds around small components. */
    private fun assertTouchTargetIsAtLeastMinimum(node: SemanticsNode) {
        val bounds = node.touchBoundsInRoot
        val (width, height) = with(composeRule.density) { bounds.width.toDp() to bounds.height.toDp() }
        Log.i(LOG_TAG, "placed: \"${node.label()}\" #${node.id} touch target $width x $height")
        assertTrue(
            "Touch target of \"${node.label()}\" #${node.id} is $width x $height, " +
                "expected at least $MIN_TOUCH_TARGET x $MIN_TOUCH_TARGET",
            width >= MIN_TOUCH_TARGET && height >= MIN_TOUCH_TARGET,
        )
    }

    private fun SemanticsNode.label(): String = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: "unlabelled"

    @Test
    fun settingsClickableElementsAreAtLeast48dp() {
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                SettingsScreen(onNavigateUp = {}, onOpenAboutPrivacy = {})
            }
        }

        // Navigate up and the About & Privacy entry.
        assertEquals(2, assertPlacedClickableTouchTargets("settings").size)
    }

    @Test
    fun aboutPrivacyClickableElementsAreAtLeast48dp() {
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                AboutPrivacyScreen(
                    versionName = "0.1.0",
                    versionCode = 100,
                    licenses = OpenSourceLicenses,
                    onNavigateUp = {},
                )
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        // The license entries are lazy list items: scroll each one into view so its expand button is placed.
        OpenSourceLicenses.map { context.getString(it.name) }.forEach { name ->
            composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG).performScrollToNode(hasText(name))
            val placed = assertPlacedClickableTouchTargets("license \"$name\"")
            assertTrue(
                "No placed expand button while \"$name\" is in view",
                placed.any { it.label() == "Show license text" },
            )
        }
    }

    private companion object {
        val MIN_TOUCH_TARGET = 48.dp
        const val LOG_TAG = "TouchTargetTest"
    }
}
