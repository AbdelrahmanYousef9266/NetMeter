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
import androidx.compose.ui.unit.Dp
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
 * TC-V01-025 (NFR-A11Y-004): every clickable element on Settings and About & Privacy is laid out at least
 * 48 × 48 dp.
 *
 * What is measured, and why:
 * - The node's own laid-out size (`layoutInfo.width/height`): the outer size of its layout node, including
 *   the 48 dp that Material 3 reserves with `minimumInteractiveComponentSize`. It does not depend on the
 *   scroll position or the screen size.
 * - Not `touchBoundsInRoot`. It is clipped to every clipping ancestor, so a placed list item scrolled out of
 *   the viewport reads 0 × 0 (CI, PR #1). It also adds Compose's automatic minimum-touch-target expansion,
 *   so a visible element laid out smaller than 48 dp would still read 48 dp and pass.
 * - Nodes that are not placed are lazy-list items composed ahead of time (prefetch). They have no size yet,
 *   and Compose does not expose them to accessibility services. They are logged, not measured.
 *
 * Diagnostics (tag [LOG_TAG]): merged and unmerged semantics trees, and every clickable node with its
 * laid-out size, clipped touch bounds, and position.
 */
@RunWith(AndroidJUnit4::class)
class SettingsTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Checks every placed clickable node and logs every clickable node. Returns the placed ones. */
    private fun assertPlacedClickableSizes(step: String): List<SemanticsNode> {
        Log.i(LOG_TAG, "=== $step: merged semantics tree")
        composeRule.onRoot().printToLog(LOG_TAG)
        Log.i(LOG_TAG, "=== $step: unmerged semantics tree")
        composeRule.onRoot(useUnmergedTree = true).printToLog(LOG_TAG)
        val (placed, notPlaced) = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .partition { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
        notPlaced.forEach {
            Log.i(LOG_TAG, "$step: not placed, not exposed to accessibility: \"${it.label()}\" #${it.id}")
        }
        placed.forEach { node ->
            Log.i(
                LOG_TAG,
                "$step: placed \"${node.label()}\" #${node.id} laid out ${node.widthDp()} x ${node.heightDp()}, " +
                    "clipped touch bounds ${node.touchBoundsInRoot}, position ${node.positionInRoot}",
            )
            assertLaidOutAtLeastMinimum(node)
        }
        return placed
    }

    private fun assertLaidOutAtLeastMinimum(node: SemanticsNode) {
        val width = node.widthDp()
        val height = node.heightDp()
        assertTrue(
            "\"${node.label()}\" #${node.id} is laid out $width x $height, " +
                "expected at least $MIN_TOUCH_TARGET x $MIN_TOUCH_TARGET",
            width >= MIN_TOUCH_TARGET && height >= MIN_TOUCH_TARGET,
        )
    }

    private fun SemanticsNode.widthDp(): Dp = with(composeRule.density) { layoutInfo.width.toDp() }

    private fun SemanticsNode.heightDp(): Dp = with(composeRule.density) { layoutInfo.height.toDp() }

    /** Vertical range of the node in root coordinates, not clipped to the viewport. */
    private fun SemanticsNode.verticalRange(): ClosedFloatingPointRange<Float> =
        positionInRoot.y..(positionInRoot.y + layoutInfo.height)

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
        assertEquals(2, assertPlacedClickableSizes("settings").size)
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

        // Scroll each license into view. Its own expand button must then be placed, visible, and at least 48 dp.
        OpenSourceLicenses.map { context.getString(it.name) }.forEach { name ->
            composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG).performScrollToNode(hasText(name))
            val placed = assertPlacedClickableSizes("license \"$name\"")

            val nameRow = composeRule.onNode(hasText(name)).fetchSemanticsNode().verticalRange()
            val expandButton = placed.singleOrNull { node ->
                val row = node.verticalRange()
                node.label() == "Show license text" &&
                    row.start < nameRow.endInclusive &&
                    nameRow.start < row.endInclusive
            }
            assertTrue("No single expand button in the row of \"$name\"", expandButton != null)
            assertTrue(
                "The expand button of \"$name\" is not visible after scrolling to it",
                !expandButton!!.touchBoundsInRoot.isEmpty,
            )
            assertLaidOutAtLeastMinimum(expandButton)
        }
    }

    private companion object {
        val MIN_TOUCH_TARGET = 48.dp
        const val LOG_TAG = "TouchTargetTest"
    }
}
