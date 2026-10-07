package com.teckflame.netmeter.feature.settings

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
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
        // Every root: an open dialog is a second root.
        Log.i(LOG_TAG, "=== $step: merged semantics tree")
        composeRule.onAllNodes(isRoot()).printToLog(LOG_TAG)
        Log.i(LOG_TAG, "=== $step: unmerged semantics tree")
        composeRule.onAllNodes(isRoot(), useUnmergedTree = true).printToLog(LOG_TAG)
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

        // Navigate up, Data management, and About & Privacy.
        assertEquals(3, assertPlacedClickableSizes("settings").size)
    }

    /** UI-SCR-023: Up, the three period rows, and Delete all data; then each dialog's two buttons. */
    @Test
    fun dataManagementClickableElementsAreAtLeast48dp() {
        var state by mutableStateOf(DataManagementUiState(retention = RetentionPeriod.DAYS_90))
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                DataManagementScreen(uiState = state, actions = DataManagementActions())
            }
        }

        composeRule.onNodeWithTag(DATA_MANAGEMENT_LIST_TAG).performScrollToNode(hasText("30 days"))
        val top = assertPlacedClickableSizes("data management, top").map { it.label() }
        listOf("30 days", "90 days", "1 year").forEach { label ->
            assertTrue("$label in $top", top.any { it.contains(label) })
        }
        composeRule.onNodeWithTag(DATA_MANAGEMENT_LIST_TAG)
            .performScrollToNode(hasText("Delete all data") and hasClickAction())
        val bottom = assertPlacedClickableSizes("data management, bottom").map { it.label() }
        assertTrue("Delete all data in $bottom", "Delete all data" in bottom)

        state = state.copy(pendingRetention = RetentionPeriod.DAYS_30)
        val retentionDialog = assertPlacedClickableSizes("retention dialog").map { it.label() }
        assertTrue(
            "dialog buttons in $retentionDialog",
            "Cancel" in retentionDialog && "Delete older days" in retentionDialog,
        )

        state = state.copy(pendingRetention = null, confirmingDeleteAll = true)
        val deleteDialog = assertPlacedClickableSizes("delete-all dialog").map { it.label() }
        assertTrue("dialog buttons in $deleteDialog", "Cancel" in deleteDialog && "Delete" in deleteDialog)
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
