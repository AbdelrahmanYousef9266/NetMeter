package com.teckflame.netmeter.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.R
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** Test tag of [OneCountSummaryLine]. */
const val ONE_COUNT_SUMMARY_TAG: String = "oneCountSummary"

/**
 * The approved count labels (V0.7 and V0.9 language reviews; the dashboard's texts, word for word): the only labels a
 * [OneCountSummaryLine] can show.
 */
enum class SummaryLabel(@param:StringRes val text: Int) {
    /** "New since your last visit ({n})" (V0.9, OD-096). */
    NEW_SINCE_LAST_VISIT(R.string.core_designsystem_summary_new_since_last_visit),

    /** "Review recommended ({n})". */
    REVIEW_RECOMMENDED(R.string.core_designsystem_summary_review_recommended),

    /** "For your information ({n})". */
    FOR_YOUR_INFORMATION(R.string.core_designsystem_summary_for_your_information),
}

/** One count with its label, always above 0 (see [OneCountSummary]). */
data class SummaryCount(val label: SummaryLabel, val count: Int)

/**
 * Which one count a summary shows (V0.96 UX-07, UX-08, OD-109 B), or null for none. Never an "all clear": with no
 * count above 0 there is nothing to show (RISK-054); the caller keeps its own "no findings" or "not checked" line.
 */
object OneCountSummary {
    /** A dashboard card (UX-08): "Review recommended" if any, else "For your information" if any. */
    fun card(reviewRecommended: Int, forYourInformation: Int): SummaryCount? = first(
        SummaryCount(SummaryLabel.REVIEW_RECOMMENDED, reviewRecommended),
        SummaryCount(SummaryLabel.FOR_YOUR_INFORMATION, forYourInformation),
    )

    /** The dashboard's top line (UX-07): "New since your last visit" if any, else "Review recommended" if any. */
    fun top(newSinceLastVisit: Int, reviewRecommended: Int): SummaryCount? = first(
        SummaryCount(SummaryLabel.NEW_SINCE_LAST_VISIT, newSinceLastVisit),
        SummaryCount(SummaryLabel.REVIEW_RECOMMENDED, reviewRecommended),
    )

    private fun first(vararg counts: SummaryCount): SummaryCount? = counts.firstOrNull { it.count > 0 }
}

/**
 * V0.96 UX-08 (OD-109 B): one count as **plain text**: no container, no badge, no dot, no colour signal (Design
 * Principles 11 unchanged); the text in the surrounding content colour. Renders **nothing** when [summary] is null or
 * its count isn't above 0 (never an "all clear", RISK-054).
 */
@Composable
fun OneCountSummaryLine(
    summary: SummaryCount?,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    if (summary == null || summary.count <= 0) return
    Text(
        text = stringResource(summary.label.text, summary.count),
        style = style,
        modifier = modifier.testTag(ONE_COUNT_SUMMARY_TAG),
    )
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OneCountSummaryLinePreview() {
    NetMeterTheme {
        Surface {
            OneCountSummaryLine(
                OneCountSummary.card(reviewRecommended = 1, forYourInformation = 2),
                Modifier.padding(16.dp),
            )
        }
    }
}
