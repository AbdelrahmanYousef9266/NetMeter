package com.teckflame.netmeter.feature.networksecurity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.ExpandableHeading
import com.teckflame.netmeter.core.findingui.network.FindingItem
import com.teckflame.netmeter.core.findingui.network.InformationalLabel
import com.teckflame.netmeter.core.findingui.network.NetworkFindingDetail

/*
 * Network Security's findings (UI-SCR-050): the V0.5 finding-detail pattern (UI-SCR-031) inside expandable cards,
 * without "Mark as reviewed" or "Dismiss" (OD-059: nothing is stored). The label and the detail sections are the
 * shared composables of `:core:findingui` (V0.7 step 11), which Security Alerts shows too.
 */

@Composable
internal fun Findings(findings: List<FindingItem>, expanded: Set<String>, actions: NetworkSecurityActions) {
    SectionHeading(stringResource(R.string.feature_networksecurity_findings_heading))
    if (findings.isEmpty()) {
        Text(
            text = stringResource(R.string.feature_networksecurity_no_findings),
            style = MaterialTheme.typography.bodyLarge,
        )
        // V0.95 step 8 (RISK-054 option B): what "no findings" doesn't mean, directly under it.
        Text(
            text = stringResource(R.string.feature_networksecurity_no_findings_limits),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            if (expanded) NetworkFindingDetail(finding, actions.onAction)
        }
    }
}
