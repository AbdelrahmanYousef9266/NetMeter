package com.teckflame.netmeter.feature.traffic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.96 step 5 (the usage rows of App usage and Usage history, [UsageSegments]): each line is a row of segments
 * ("Foreground 290 MB", "Background 20 MB"). At 200 % in a narrow column a segment that doesn't fit moves whole to the
 * next line, and one wider than the line wraps only at its normal spaces: no word or amount is broken ("M" / "B"), and
 * the separator never starts a line. What TalkBack reads (one description per row) is checked by TrafficScreensTest.
 */
@RunWith(AndroidJUnit4::class)
class UsageRowSpacingTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(width: Dp, fontScale: Float, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme { Box(modifier = Modifier.width(width)) { content() } }
            }
        }
    }

    @Composable
    private fun States() {
        UsageSegments(
            segments = listOf(
                stringResource(R.string.feature_traffic_segment_foreground, "290\u00A0MB"),
                stringResource(R.string.feature_traffic_segment_background, "20\u00A0MB"),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    @Composable
    private fun WholeDeviceLine() {
        UsageSegments(
            segments = listOf(
                stringResource(R.string.feature_traffic_segment_wifi, "1.28\u00A0GB"),
                stringResource(R.string.feature_traffic_segment_mobile, "245\u00A0MB"),
            ),
            style = MaterialTheme.typography.bodyLarge,
            lead = stringResource(R.string.feature_traffic_whole_device_label),
        )
    }

    @Test
    fun atTwiceTheFontSizeNoSegmentBreaksInsideAWord() {
        setContent(width = NARROW, fontScale = 2f) { States() }

        val segments = segments()
        assertEquals(
            listOf("Foreground 290\u00A0MB\u00A0\u00B7", "Background 20\u00A0MB"),
            segments.map { it.text },
        )
        segments.forEach(::assertBreaksOnlyAtSpaces)
        // The layout was exercised: the second segment moved to a line of its own, or the first one wrapped.
        assertTrue(
            "nothing wrapped at $NARROW",
            segments[1].top > segments[0].top || segments[0].layout.lineCount > 1,
        )
    }

    @Test
    fun theWholeDeviceLineAtTwiceTheFontSize() {
        setContent(width = NARROW, fontScale = 2f) { WholeDeviceLine() }

        val segments = segments()
        assertEquals(
            listOf("Whole device:", "Wi-Fi 1.28\u00A0GB\u00A0\u00B7", "Mobile data 245\u00A0MB"),
            segments.map { it.text },
        )
        segments.forEach(::assertBreaksOnlyAtSpaces)
    }

    @Test
    fun atTheDefaultSizeTheSegmentsShareOneLine() {
        setContent(width = WIDE, fontScale = 1f) { States() }

        val segments = segments()
        assertEquals(segments[0].top, segments[1].top, 0.5f)
        segments.forEach { assertEquals("\"${it.text}\" on one line", 1, it.layout.lineCount) }
    }

    /** No word is broken: every line but the last ends at a normal space, and no line starts with the separator. */
    private fun assertBreaksOnlyAtSpaces(segment: Segment) {
        val text = segment.text
        val layout = segment.layout
        for (line in 0 until layout.lineCount) {
            val start = layout.getLineStart(line)
            assertTrue("\"$text\": line $line starts with the separator", text.getOrNull(start) != SEPARATOR)
            if (line < layout.lineCount - 1) {
                val end = layout.getLineEnd(line)
                assertTrue(
                    "\"$text\" breaks inside a word after \"${text.substring(start, end)}\"",
                    text[end - 1] == ' ',
                )
            }
        }
    }

    private class Segment(val text: String, val layout: TextLayoutResult, val top: Float)

    private fun segments(): List<Segment> = composeRule
        .onAllNodes(hasAnyAncestor(hasTestTag(USAGE_SEGMENTS_TAG)), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .filter { it.config.getOrNull(SemanticsProperties.Text) != null }
        .map { node -> Segment(node.text(), node.layout(), node.boundsInRoot.top) }

    private fun SemanticsNode.text(): String = config[SemanticsProperties.Text].joinToString { it.text }

    private fun SemanticsNode.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    private companion object {
        val NARROW = 160.dp
        val WIDE = 360.dp
        const val SEPARATOR = '\u00B7'
    }
}
