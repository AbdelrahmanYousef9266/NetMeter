package com.teckflame.netmeter.feature.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.ExpandableHeading
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.VisibleLimitsCard
import com.teckflame.netmeter.core.findingui.PartialScanNote
import com.teckflame.netmeter.core.findingui.app.resolve
import com.teckflame.netmeter.core.designsystem.R as DesignR

/** "What NetMeter checks" on this screen (plan §7.1); the last line is the shared, approved one. */
internal val AlertsLimits: List<Int> = listOf(
    DesignR.string.core_designsystem_limits_visibility, // App Security's line (step 12b, owner decision)
    R.string.feature_alerts_limits_network,
    R.string.feature_alerts_limits_correlation,
    R.string.feature_alerts_limits_mic,
    DesignR.string.core_designsystem_limits_no_findings,
)

/**
 * Security Alerts (UI-SCR-060, UI/UX spec §3f): the "What NetMeter checks" card; the area and classification filters;
 * the correlation status when NetMeter couldn't compare access with data use; then the sections "Review recommended",
 * "For your information", "Reviewed", and "Dismissed", each an expandable heading with its count. Every row shows
 * its label and summary. With no findings, an honest empty state that never says the phone is fine.
 */
@Composable
internal fun AlertsScreen(
    uiState: AlertsUiState,
    actions: AlertsActions,
    label: suspend (String) -> String?,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_alerts_title),
                onNavigateUp = actions.onNavigateUp,
                actions = {
                    TextButton(onClick = actions.onCheckAgain) {
                        Text(text = stringResource(R.string.feature_alerts_check_again))
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .testTag(AlertsTestTags.LIST),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "limits") {
                    VisibleLimitsCard(
                        expanded = uiState.limitsExpanded,
                        onToggle = actions.onToggleLimits,
                        lines = AlertsLimits,
                        modifier = Modifier.testTag(AlertsTestTags.LIMITS),
                    )
                }
                item(key = "filters") { Filters(uiState, actions) }
                // One status item in every state, so TalkBack announces the checks' changes (V0.95 step 5).
                val content = uiState.content
                item(key = "status") {
                    ChecksStatus(
                        phase = checkPhase(
                            hasResult = content is AlertsContent.Result,
                            failedWithoutResult = content == AlertsContent.Error,
                            progress = (content as? AlertsContent.Result)?.progress,
                        ),
                        onTryAgain = actions.onCheckAgain,
                    )
                }
                if (content is AlertsContent.Result) result(content, uiState.area, label, actions)
            }
        }
    }
}

private fun LazyListScope.result(
    content: AlertsContent.Result,
    area: AreaFilter,
    label: suspend (String) -> String?,
    actions: AlertsActions,
) {
    if (content.incompleteApps > 0) item(key = "partialScan") { PartialScanNote() }
    content.correlationStatus?.let { status ->
        item(key = "correlation") {
            Text(
                text = status.resolve(appName = ""),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(AlertsTestTags.CORRELATION_STATUS),
            )
        }
    }
    // V0.9 step 8 (RISK-068): apps still learning their baseline, next to the correlation status.
    content.learningStatus?.let { status ->
        item(key = "learning") {
            Text(
                text = status.resolve(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(AlertsTestTags.LEARNING_STATUS),
            )
        }
    }
    if (!content.networkChecked && area != AreaFilter.APPS) {
        item(key = "networkNotChecked") {
            Text(
                text = stringResource(R.string.feature_alerts_network_not_checked),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    // V0.7 step 11c: a scan that couldn't read every app is never shown as "No findings" (the note above says why).
    if (content.sections.isEmpty() && (content.anyAlert || content.incompleteApps == 0)) {
        item(key = "empty") {
            Text(
                text = stringResource(
                    if (content.anyAlert) R.string.feature_alerts_empty_filtered else R.string.feature_alerts_empty,
                ),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag(AlertsTestTags.EMPTY),
            )
        }
    }
    content.sections.forEach { section ->
        item(key = "section:${section.section}") {
            ExpandableHeading(
                text = stringResource(section.section.titleRes(), section.alerts.size),
                expanded = section.expanded,
                onToggle = { actions.onToggleSection(section.section) },
                modifier = Modifier.testTag(AlertsTestTags.section(section.section.name)),
            )
        }
        if (section.expanded) {
            items(section.alerts, key = { "alert:${it.finding.id}" }) { alert ->
                AlertRow(alert, label, isNew = alert.finding.id in content.newIds) {
                    actions.onOpenAlert(alert.finding.id)
                }
            }
        }
    }
}

private fun AlertSection.titleRes(): Int = when (this) {
    AlertSection.REVIEW_RECOMMENDED -> R.string.feature_alerts_section_review
    AlertSection.FOR_YOUR_INFORMATION -> R.string.feature_alerts_section_info
    AlertSection.REVIEWED -> R.string.feature_alerts_section_reviewed
    AlertSection.DISMISSED -> R.string.feature_alerts_section_dismissed
}

/** The two filters as chip groups, each with its own heading for TalkBack; chips wrap at large font sizes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filters(uiState: AlertsUiState, actions: AlertsActions) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterHeading(stringResource(R.string.feature_alerts_filter_area))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AreaFilter.entries.forEach { filter ->
                FilterChip(
                    selected = uiState.area == filter,
                    onClick = { actions.onAreaFilter(filter) },
                    label = { Text(stringResource(filter.labelRes())) },
                )
            }
        }
        FilterHeading(stringResource(R.string.feature_alerts_filter_type))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClassificationFilter.entries.forEach { filter ->
                FilterChip(
                    selected = uiState.classification == filter,
                    onClick = { actions.onClassificationFilter(filter) },
                    label = { Text(stringResource(filter.labelRes())) },
                )
            }
        }
    }
}

@Composable
private fun FilterHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.semantics { heading() },
    )
}

private fun AreaFilter.labelRes(): Int = when (this) {
    AreaFilter.ALL -> R.string.feature_alerts_filter_all_areas
    AreaFilter.APPS -> R.string.feature_alerts_filter_apps
    AreaFilter.NETWORK -> R.string.feature_alerts_filter_network
}

private fun ClassificationFilter.labelRes(): Int = when (this) {
    ClassificationFilter.ALL -> R.string.feature_alerts_filter_all_types
    ClassificationFilter.REVIEW_RECOMMENDED -> R.string.feature_alerts_filter_review
    ClassificationFilter.FOR_YOUR_INFORMATION -> R.string.feature_alerts_filter_info
}
