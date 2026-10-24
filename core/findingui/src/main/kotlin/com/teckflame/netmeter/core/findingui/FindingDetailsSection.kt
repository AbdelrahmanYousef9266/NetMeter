package com.teckflame.netmeter.core.findingui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.ExpandableHeading
import com.teckflame.netmeter.core.designsystem.R as DesignSystemR

/** Test tag of a finding detail's "Details" heading (V0.96 UX-10). */
const val FINDING_DETAILS_TAG: String = "findingDetails"

/**
 * V0.96 UX-10 (L-29): "Details", an [ExpandableHeading] (a heading, "Expanded" / "Collapsed", at least 48 dp),
 * collapsed when the detail opens and kept across recreation. Expanded, it shows [evidenceLevel] (the evidence level
 * in words, if the finding has one) and [sourceLines] (one "From …, checked …" line per run of evidence items from the
 * same source, step 10d). "What this doesn't show" stays visible above it (Design Principles 2, D-2). Not shown when
 * there is nothing to put in it.
 */
@Composable
internal fun FindingDetailsSection(evidenceLevel: String?, sourceLines: List<String>) {
    if (evidenceLevel == null && sourceLines.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExpandableHeading(
        text = stringResource(DesignSystemR.string.core_designsystem_details),
        expanded = expanded,
        onToggle = { expanded = !expanded },
        modifier = Modifier.testTag(FINDING_DETAILS_TAG),
    )
    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            evidenceLevel?.let { Text(it) }
            sourceLines.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
