package com.teckflame.netmeter.feature.traffic

import androidx.compose.runtime.Composable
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
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V03-009 (NFR-A11Y-004): every placed clickable element on the traffic screens is laid out at least
 * 48 × 48 dp. Same rule as the V0.1 and V0.2 touch-target tests: the node's own laid-out size (`layoutInfo`), not
 * touch bounds, which are clipped to the viewport and include Compose's automatic expansion.
 */
@RunWith(AndroidJUnit4::class)
class TrafficTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent { NetMeterTheme { content() } }
    }

    private fun assertPlacedClickableSizes(): List<String> {
        val placed = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
        placed.forEach { node ->
            val width = node.widthDp()
            val height = node.heightDp()
            assertTrue(
                "\"${node.label()}\" is laid out $width x $height, expected at least $MIN x $MIN",
                width >= MIN && height >= MIN,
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
    fun trafficScreenWithSetUp() {
        setContent {
            TrafficScreen(TrafficUiState(usageAccess = UsageAccess.NOT_GRANTED), {}, {}, {}, {}, {})
        }
        composeRule.onNodeWithTag(TrafficTestTags.LIST).performScrollToNode(hasText("Set up"))

        val labels = assertPlacedClickableSizes()
        assertTrue("Set up in $labels", "Set up" in labels)
    }

    @Test
    fun trafficScreenWithAppUsageItem() {
        setContent {
            TrafficScreen(TrafficUiState(usageAccess = UsageAccess.GRANTED), {}, {}, {}, {}, {})
        }
        composeRule.onNodeWithTag(TrafficTestTags.LIST).performScrollToNode(hasText("App usage"))

        assertPlacedClickableSizes()
    }

    @Test
    fun trafficScreenErrorRetry() {
        setContent { TrafficScreen(TrafficUiState(live = LiveSection.Error), {}, {}, {}, {}, {}) }

        val labels = assertPlacedClickableSizes()
        assertTrue("Try again in $labels", "Try again" in labels)
    }

    @Test
    fun appUsageRangeRefreshAndUp() {
        setContent {
            AppUsageScreen(
                AppUsageUiState(UsageRange.TODAY, AppUsageContent.NotGranted),
                {},
                {},
                {},
                {},
                { _, _ -> null },
            )
        }

        val labels = assertPlacedClickableSizes()
        listOf("Navigate up", "Refresh", "Today", "Last 24 hours", "Set up").forEach {
            assertTrue("$it in $labels", labels.any { label -> label.contains(it) })
        }
    }

    @Test
    fun rationaleButtons() {
        setContent { UsageAccessRationaleScreen(false, {}, {}, {}, {}) }
        composeRule.onNodeWithTag(TrafficTestTags.RATIONALE).performScrollToNode(hasText("Continue"))

        val labels = assertPlacedClickableSizes()
        listOf("Not now", "Continue").forEach { assertTrue("$it in $labels", it in labels) }
    }

    @Test
    fun rationaleOpenAppInfoAfterAFailedAttempt() {
        setContent { UsageAccessRationaleScreen(true, {}, {}, {}, {}) }

        val labels = assertPlacedClickableSizes()
        assertTrue("Open App info in $labels", "Open App info" in labels)
    }

    /** UI-SCR-022: Export, period buttons, previous/next, Set up in the copying-stopped note (TC-V04-012). */
    @Test
    fun usageHistoryControls() {
        setContent {
            UsageHistoryScreen(
                uiState = UsageHistoryUiState(
                    content = UsageHistoryContent.Report(
                        from = java.time.LocalDate.of(2026, 10, 6),
                        toExclusive = java.time.LocalDate.of(2026, 10, 7),
                        device = com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage(
                            com.teckflame.netmeter.core.domain.model.traffic.ByteCounts(1, 1),
                            com.teckflame.netmeter.core.domain.model.traffic.ByteCounts.ZERO,
                        ),
                        rows = emptyList(),
                        hasData = true,
                        canGoBack = true,
                        canGoForward = true,
                    ),
                    copyStatus = com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus.Stopped(
                        java.time.LocalDate.of(2026, 10, 7),
                    ),
                ),
                onNavigateUp = {},
                onPeriodSelected = {},
                onPrevious = {},
                onNext = {},
                onRetry = {},
                onSetUpUsageAccess = {},
                loadIcon = { _, _ -> null },
                loadLabel = { null },
            )
        }

        val labels = assertPlacedClickableSizes()
        listOf(
            "Export usage history",
            "Day",
            "Week",
            "Month",
            "Previous period",
            "Next period",
            "Set up",
        ).forEach { label ->
            assertTrue("$label in $labels", labels.any { it.contains(label) })
        }
    }

    /** Export while the file is written (with its progress indicator) keeps its 48 dp size. */
    @Test
    fun exportInProgress() {
        setContent {
            UsageHistoryScreen(
                uiState = UsageHistoryUiState(content = UsageHistoryContent.Loading),
                onNavigateUp = {},
                onPeriodSelected = {},
                onPrevious = {},
                onNext = {},
                onRetry = {},
                onSetUpUsageAccess = {},
                loadIcon = { _, _ -> null },
                loadLabel = { null },
                export = HistoryExportUiState(inProgress = true),
            )
        }

        val labels = assertPlacedClickableSizes()
        assertTrue("Export usage history in $labels", labels.any { it.contains("Export usage history") })
    }

    /** OD-035: the export warning's buttons, both at least 48 dp. */
    @Test
    fun exportWarningButtons() {
        setContent {
            UsageHistoryScreen(
                uiState = UsageHistoryUiState(content = UsageHistoryContent.Loading),
                onNavigateUp = {},
                onPeriodSelected = {},
                onPrevious = {},
                onNext = {},
                onRetry = {},
                onSetUpUsageAccess = {},
                loadIcon = { _, _ -> null },
                loadLabel = { null },
                export = HistoryExportUiState(confirming = true),
            )
        }

        val labels = assertPlacedClickableSizes()
        assertTrue("Cancel in $labels", "Cancel" in labels)
        // V0.96 UX-14 (L-20): the top bar's icon is "Export usage history"; the dialog's button is "Export".
        assertTrue("both Export buttons in $labels", "Export usage history" in labels && "Export" in labels)
    }

    private companion object {
        val MIN = 48.dp
    }
}
