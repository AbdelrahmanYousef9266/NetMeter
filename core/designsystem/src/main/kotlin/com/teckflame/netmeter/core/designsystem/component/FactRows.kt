package com.teckflame.netmeter.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/**
 * V0.96 UX-16: a group of [LabeledValueRow]s in one outlined card (Network, Network Security, Traffic), instead of a
 * tall page of label-above-value pairs.
 */
@Composable
fun FactsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), content = content)
    }
}

/**
 * V0.96 UX-16: one labelled value: the label on the left, the value (one line per entry of [values]) on the right; at
 * a large font, when both don't fit on one line, the value wraps under the label (nothing is cut off, NFR-A11Y-002).
 * An optional [note] below. TalkBack reads it as one item, "label, value[, note]" (UI-SCR-010's pattern), with
 * [spokenValue] instead of the values when given (units in words, for example "1.2 megabytes per second").
 */
@Composable
fun LabeledValueRow(
    label: String,
    values: List<String>,
    modifier: Modifier = Modifier,
    note: String? = null,
    spokenValue: String? = null,
) {
    val spoken = (listOf(label) + (spokenValue?.let(::listOf) ?: values) + listOfNotNull(note)).joinToString(", ")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(end = 16.dp)
                    .align(Alignment.CenterVertically),
            )
            Column(horizontalAlignment = Alignment.End) {
                values.forEach {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FactsCardPreview() {
    NetMeterTheme {
        FactsCard(modifier = Modifier.padding(16.dp)) {
            LabeledValueRow("Connection", listOf("Wi-Fi"))
            LabeledValueRow("Frequency", listOf("5 GHz (5180 MHz)"))
            LabeledValueRow("IP address", listOf("192.0.2.20/24", "2001:db8::20/64"))
        }
    }
}
