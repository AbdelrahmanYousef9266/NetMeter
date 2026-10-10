package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.domain.model.finding.Finding

/** The four approved "What NetMeter checks" lines (approval addition 1, RISK-043; UI/UX spec §3d). */
internal val LIMIT_LINES: List<Int> = listOf(
    R.string.feature_appsecurity_limits_profiles,
    R.string.feature_appsecurity_limits_visibility,
    R.string.feature_appsecurity_limits_no_findings,
    R.string.feature_appsecurity_limits_core,
)

/**
 * "What NetMeter checks" (RISK-043): always shown above the lists; its title stays when the user collapses it.
 * The title row is one button of at least 48 dp, announced with its expanded or collapsed state.
 */
@Composable
internal fun LimitsCard(expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth().testTag(AppSecurityTestTags.LIMITS)) {
        Column(modifier = Modifier.padding(bottom = if (expanded) 16.dp else 0.dp)) {
            ExpandableHeader(
                text = stringResource(R.string.feature_appsecurity_limits_title),
                expanded = expanded,
                onToggle = onToggle,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (expanded) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LIMIT_LINES.forEach { line ->
                        Text(text = stringResource(line), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** A heading that expands or collapses what follows: one button, at least 48 dp tall, with its state. */
@Composable
internal fun ExpandableHeader(text: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val state = stringResource(
        if (expanded) R.string.feature_appsecurity_expanded else R.string.feature_appsecurity_collapsed,
    )
    val action = stringResource(if (expanded) R.string.feature_appsecurity_hide else R.string.feature_appsecurity_show)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(onClickLabel = action, role = Role.Button, onClick = onToggle)
            .semantics {
                heading()
                stateDescription = state
            }
            .then(modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(if (expanded) NetMeterIcons.ExpandLess else NetMeterIcons.ExpandMore),
            contentDescription = null,
        )
    }
}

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
