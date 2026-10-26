package com.teckflame.netmeter.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** Test tag of [StatusPillRow]. */
const val STATUS_PILL_ROW_TAG: String = "statusPillRow"

/**
 * A pill's colours (OD-043, V0.9 OD-096): text in a tonal container, never red, never a warning icon, never colour
 * alone (the pill always has its text, NFR-A11Y-005). Contrast: V0.96 UI Polish Review §6, C07–C09.
 */
enum class PillTone {
    /** "New" (secondaryContainer). */
    NEW,

    /** "Review recommended" (tertiaryContainer). */
    REVIEW_RECOMMENDED,

    /** "For your information" (surfaceVariant). */
    FOR_YOUR_INFORMATION,
}

/** One pill: its already-resolved [text] and its [tone]. */
data class StatusPill(val text: String, val tone: PillTone)

/**
 * V0.96 UX-11: a finding's pills on one row ("New" first, then the classification), wrapping onto the next line when
 * they don't fit (200 % font) instead of stacking. TalkBack reads them in order, each as its own text.
 */
@Composable
fun StatusPillRow(pills: List<StatusPill>, modifier: Modifier = Modifier) {
    if (pills.isEmpty()) return
    FlowRow(
        modifier = modifier.testTag(STATUS_PILL_ROW_TAG),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        pills.forEach { Pill(it) }
    }
}

/** One pill, in the shape the screens already use (small shape, `labelLarge`, 8 × 2 dp padding). */
@Composable
fun Pill(pill: StatusPill, modifier: Modifier = Modifier) {
    val (container, content) = pill.tone.colors()
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.small, modifier = modifier) {
        Text(
            text = pill.text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun PillTone.colors(): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (this) {
        PillTone.NEW -> colors.secondaryContainer to colors.onSecondaryContainer
        PillTone.REVIEW_RECOMMENDED -> colors.tertiaryContainer to colors.onTertiaryContainer
        PillTone.FOR_YOUR_INFORMATION -> colors.surfaceVariant to colors.onSurfaceVariant
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatusPillRowPreview() {
    NetMeterTheme {
        Surface {
            StatusPillRow(
                listOf(StatusPill("New", PillTone.NEW), StatusPill("Review recommended", PillTone.REVIEW_RECOMMENDED)),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
