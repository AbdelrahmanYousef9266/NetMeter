package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.findingui.app.ClassificationLabel
import com.teckflame.netmeter.core.findingui.app.resolve
import com.teckflame.netmeter.core.findingui.app.summaryText

/**
 * One app: icon, name, the summary of its most serious active finding, and its label as text; "Pre-installed"
 * for pre-installed apps. One button for TalkBack, read as name, label, summary.
 */
@Composable
internal fun AppRow(row: AppRowUi, display: DisplayLookups, onOpen: () -> Unit) {
    val name = appName(row.packageName, display)
    ItemRow(packageName = row.packageName, display = display, onOpen = onOpen) {
        Text(text = name, style = MaterialTheme.typography.titleMedium)
        row.top?.let { finding -> FindingSummary(finding, row, name) }
        if (row.app.app.preinstalled) {
            Text(
                text = stringResource(R.string.feature_appsecurity_preinstalled),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FindingSummary(finding: Finding, row: AppRowUi, name: String) {
    ClassificationLabel(finding.classification)
    finding.summaryText(row.app)?.let { summary ->
        Text(text = summary.resolve(name), style = MaterialTheme.typography.bodyMedium)
    }
}

/** One marked finding in "Reviewed" or "Dismissed": the app's name, label, and the finding's summary. */
@Composable
internal fun FindingRow(row: FindingRowUi, display: DisplayLookups, onOpen: () -> Unit) {
    val packageName = row.app.app.packageName
    val name = appName(packageName, display)
    ItemRow(packageName = packageName, display = display, onOpen = onOpen) {
        Text(text = name, style = MaterialTheme.typography.titleMedium)
        FindingSummary(row.finding, AppRowUi(row.app, row.finding), name)
    }
}

/** A finding of the app detail screen: label and summary, one button. */
@Composable
internal fun AppFindingRow(finding: Finding, app: AppRowUi, name: String, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FindingSummary(finding, app, name)
    }
}

@Composable
private fun ItemRow(
    packageName: String,
    display: DisplayLookups,
    onOpen: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AppIcon(packageName, display)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}
