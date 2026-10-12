package com.teckflame.netmeter.feature.networksecurity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.ExpandableHeading
import com.teckflame.netmeter.core.findingui.consecutiveRuns
import com.teckflame.netmeter.core.findingui.network.FindingItem
import com.teckflame.netmeter.core.findingui.network.labelRes
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.teckflame.netmeter.core.findingui.R as FindingR

/*
 * Network Security's findings (UI-SCR-050): the V0.5 finding-detail pattern (UI-SCR-031) inside expandable cards,
 * without "Mark as reviewed" or "Dismiss" (OD-059: nothing is stored).
 */

@Composable
internal fun Findings(findings: List<FindingItem>, expanded: Set<String>, actions: NetworkSecurityActions) {
    SectionHeading(stringResource(R.string.feature_networksecurity_findings_heading))
    if (findings.isEmpty()) {
        Text(
            text = stringResource(R.string.feature_networksecurity_no_findings),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    findings.forEach { finding ->
        FindingCard(finding, finding.ruleId in expanded, actions)
    }
}

/**
 * A finding: its title (a heading that expands and collapses the card), the label as text, and the summary; when
 * expanded, the V0.5 finding-detail sections (UI-SCR-031): why, what NetMeter found, what this doesn't show, and
 * what you can do. No "Mark as reviewed" or "Dismiss": nothing is stored (OD-059).
 */
@Composable
private fun FindingCard(finding: FindingItem, expanded: Boolean, actions: NetworkSecurityActions) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(NetworkSecurityTestTags.finding(finding.ruleId)),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpandableHeading(
                text = stringResource(finding.title),
                expanded = expanded,
                onToggle = { actions.onToggleFinding(finding.ruleId) },
            )
            InformationalLabel(finding.label)
            Text(text = stringResource(finding.summary), style = MaterialTheme.typography.bodyLarge)
            if (expanded) FindingDetail(finding, actions)
        }
    }
}

@Composable
private fun FindingDetail(finding: FindingItem, actions: NetworkSecurityActions) {
    SectionHeading(stringResource(R.string.feature_networksecurity_why_heading))
    Text(stringResource(finding.why))
    Text(stringResource(FindingR.string.feature_networksecurity_evidence_level_capability))

    SectionHeading(stringResource(R.string.feature_networksecurity_found_heading))
    val locale = LocalConfiguration.current.locales[0]
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
    // V0.7 step 10d: consecutive items from the same source at the same time share one "From …, checked …" line.
    finding.evidence.consecutiveRuns { it.source to it.checkedAt }.forEach { run ->
        val checked = run.first().checkedAt.atZone(ZoneId.systemDefault()).format(formatter)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            run.forEach { line ->
                val text = line.argument?.let { stringResource(line.text, stringResource(it)) }
                    ?: stringResource(line.text)
                Text(text = text, style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                text = stringResource(
                    FindingR.string.feature_networksecurity_evidence_from,
                    stringResource(run.first().source),
                    checked,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    SectionHeading(stringResource(R.string.feature_networksecurity_does_not_show_heading))
    Text(stringResource(finding.doesNotShow))

    SectionHeading(stringResource(R.string.feature_networksecurity_actions_heading))
    finding.actions.forEach { action ->
        val label = action.labelRes() ?: return@forEach
        OutlinedButton(onClick = { actions.onAction(action) }, modifier = Modifier.fillMaxWidth()) {
            Text(text = stringResource(label))
        }
    }
}

/** "For your information" as text in the neutral tonal colour (OD-043); never red, never a warning icon. */
@Composable
private fun InformationalLabel(label: Int) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceVariant, contentColor = colors.onSurfaceVariant, shape = MaterialTheme.shapes.small) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
