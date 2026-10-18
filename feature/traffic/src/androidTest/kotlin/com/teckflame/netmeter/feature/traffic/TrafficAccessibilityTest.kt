package com.teckflame.netmeter.feature.traffic

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * TC-V095-004 (V0.95 step 5; NFR-A11Y-001, -002, -004; WCAG 1.3.1, 1.4.4, 2.5.5, 4.1.2): the traffic screens' titles
 * are headings; "App usage" and "Usage history" on Traffic are buttons; the range and period selectors tell which
 * choice is selected; the export warning's title is a heading; at 200% font App usage and Usage history (the densest
 * screens: five values per row) cut no text and keep every clickable element at least 48 dp.
 */
@RunWith(AndroidJUnit4::class)
class TrafficAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val device = DeviceUsage(ByteCounts(1_200_000_000, 80_000_000), ByteCounts(240_000_000, 5_000_000))
    private val rows = (1..6).map { index ->
        AppUsageRowUi(
            key = "app:$index",
            title = RowTitle.Name("An app with a long name for the largest font size $index"),
            packageName = null,
            totalBytes = 312_000_000L * index,
            wifiBytes = 280_000_000L * index,
            mobileBytes = 32_000_000L * index,
            foregroundBytes = 290_000_000L * index,
            backgroundBytes = 22_000_000L * index,
        )
    }

    private fun setContent(fontScale: Float = 1f, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme(dynamicColor = false) { content() }
            }
        }
    }

    @Composable
    private fun AppUsage() {
        AppUsageScreen(
            uiState = AppUsageUiState(range = UsageRange.TODAY, content = AppUsageContent.Content(device, rows)),
            onNavigateUp = {},
            onRefresh = {},
            onRangeSelected = {},
            onSetUpUsageAccess = {},
            loadIcon = { _, _ -> null },
        )
    }

    @Composable
    private fun History(export: HistoryExportUiState = HistoryExportUiState()) {
        UsageHistoryScreen(
            uiState = UsageHistoryUiState(
                period = HistoryPeriod.WEEK,
                content = UsageHistoryContent.Report(
                    from = LocalDate.of(2026, 10, 5),
                    toExclusive = LocalDate.of(2026, 10, 12),
                    device = device,
                    rows = rows,
                    hasData = true,
                    canGoBack = true,
                    canGoForward = true,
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
            export = export,
        )
    }

    @Test
    fun trafficTitleIsAHeadingAndItsEntriesAreButtons() {
        setContent {
            TrafficScreen(
                uiState = TrafficUiState(usageAccess = UsageAccess.GRANTED),
                onNavigateUp = {},
                onRetry = {},
                onOpenAppUsage = {},
                onOpenUsageHistory = {},
                onSetUpUsageAccess = {},
            )
        }

        composeRule.onNode(hasText("Traffic") and isHeading()).assertIsDisplayed()
        listOf("App usage", "Usage history").forEach { entry ->
            composeRule.onNodeWithTag(TrafficTestTags.LIST).performScrollToNode(hasText(entry, substring = true))
            val node = composeRule.onNode(hasClickAction() and hasText(entry, substring = true)).fetchSemanticsNode()
            assertEquals(entry, Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        }
    }

    @Test
    fun theRangeAndPeriodSelectorsTellTheSelection() {
        setContent { AppUsage() }

        composeRule.onNode(hasText("App usage") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Today").assertIsSelected()
        composeRule.onNodeWithText("Last 24 hours").assertIsNotSelected()
    }

    @Test
    fun historyPeriodSelectionAndTheExportWarningTitle() {
        setContent { History(export = HistoryExportUiState(confirming = true)) }

        composeRule.onNode(hasText("Week") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
            .assertIsSelected()
        composeRule.onNode(hasText("Day") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
            .assertIsNotSelected()
        composeRule.onNode(hasText("Export usage history?") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun appUsageAtTwiceTheFontSize() {
        setContent(fontScale = 2f) { AppUsage() }

        checkAtEachRow(TrafficTestTags.APP_USAGE_LIST)
    }

    @Test
    fun usageHistoryAtTwiceTheFontSize() {
        setContent(fontScale = 2f) { History() }

        composeRule.onNode(hasText("Usage history") and isHeading()).assertIsDisplayed()
        checkAtEachRow(TrafficTestTags.HISTORY_LIST)
    }

    /** Scrolls to each row (one TalkBack item, read by its content description) and checks text and targets there. */
    private fun checkAtEachRow(listTag: String) {
        assertNoPlacedTextIsCut()
        assertPlacedClickablesAreAtLeast48dp()
        rows.forEach { row ->
            val title = (row.title as RowTitle.Name).name
            composeRule.onNodeWithTag(listTag).performScrollToNode(hasContentDescription(title, substring = true))
            assertNoPlacedTextIsCut()
            assertPlacedClickablesAreAtLeast48dp()
        }
    }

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
