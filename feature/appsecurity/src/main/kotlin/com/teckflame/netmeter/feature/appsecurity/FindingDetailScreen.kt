package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.domain.usecase.toMarkStatus
import com.teckflame.netmeter.core.findingui.app.ClassificationLabel
import com.teckflame.netmeter.core.findingui.app.descriptionRes
import com.teckflame.netmeter.core.findingui.app.doesNotProveText
import com.teckflame.netmeter.core.findingui.app.labelRes
import com.teckflame.netmeter.core.findingui.app.nameRes
import com.teckflame.netmeter.core.findingui.app.resolve
import com.teckflame.netmeter.core.findingui.app.showsSafetyNote
import com.teckflame.netmeter.core.findingui.app.summaryText
import com.teckflame.netmeter.core.findingui.app.text
import com.teckflame.netmeter.core.findingui.app.whatChangedText
import com.teckflame.netmeter.core.findingui.app.whyText
import com.teckflame.netmeter.core.findingui.consecutiveRuns
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.teckflame.netmeter.core.findingui.R as FindingR

/** From this font scale on, "Mark as reviewed" and "Dismiss" are stacked, full width (same rule as UI-SCR-011). */
private const val STACK_BUTTONS_FONT_SCALE = 1.5f

/** The finding detail's user events. */
internal data class FindingDetailActions(
    val onNavigateUp: () -> Unit = {},
    val onCheckAgain: () -> Unit = {},
    val onAction: (UserAction) -> Unit = {},
    val onMark: (MarkStatus) -> Unit = {},
    val onUndo: () -> Unit = {},
)

/**
 * Stateless finding detail (UI-SCR-031, UI/UX spec §3d), in this order: label and summary; why you're seeing this
 * (with the evidence level in words); what NetMeter found (each item, where it came from, when); what this doesn't
 * show; what you can do (Android's settings, at least one: invariant 7); the safety note for R-01 and R-09; and
 * "Mark as reviewed" / "Dismiss", or the mark with "Undo".
 */
@Composable
internal fun FindingDetailScreen(
    uiState: FindingDetailUiState,
    packageName: String,
    actions: FindingDetailActions,
    modifier: Modifier = Modifier,
    display: DisplayLookups = DisplayLookups.None,
) {
    val name = appName(packageName, display)
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = name,
                onNavigateUp = actions.onNavigateUp,
                actions = { CheckAgainButton(actions.onCheckAgain) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .testTag(AppSecurityTestTags.FINDING_DETAIL),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (val content = uiState.content) {
                    ScanContent.Loading -> Loading()

                    ScanContent.Error -> CheckFailed(actions.onCheckAgain)

                    is ScanContent.Result -> {
                        if (content.progress.checking) CheckingBanner()
                        if (content.progress.failed) CheckFailed(actions.onCheckAgain)
                        val detail = content.value
                        if (detail == null) {
                            Text(
                                text = stringResource(R.string.feature_appsecurity_finding_not_found),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        } else {
                            FindingSections(detail, name, display, actions)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FindingSections(
    detail: FindingDetail,
    name: String,
    display: DisplayLookups,
    actions: FindingDetailActions,
) {
    val finding = detail.finding
    val installerName = detail.app.installSource.installerPackage?.let { appName(it, display) }
    ClassificationLabel(finding.classification)
    finding.summaryText(detail.app)?.let { Text(it.resolve(name), style = MaterialTheme.typography.bodyLarge) }

    SectionHeading(stringResource(R.string.feature_appsecurity_why_heading))
    finding.whyText()?.let { Text(it.resolve(name)) }
    finding.evidenceLevel.descriptionRes()?.let { Text(stringResource(it)) }

    SectionHeading(stringResource(R.string.feature_appsecurity_found_heading))
    val locale = LocalConfiguration.current.locales[0]
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
    // V0.7 step 10d: consecutive items from the same source at the same time share one "From …, checked …" line.
    finding.evidence.consecutiveRuns { it.source to it.window.end }.forEach { run ->
        val first = run.first()
        val checked = first.window.end.atZone(ZoneId.systemDefault()).format(formatter)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            run.forEach { item ->
                Text(item.text(detail.app).resolve(name, installerName), style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                text = stringResource(
                    FindingR.string.feature_appsecurity_evidence_from,
                    stringResource(first.source.nameRes()),
                    checked,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // V0.7 (FR-ALERT-002, invariant 8): an escalated finding says what changed.
    finding.whatChangedText()?.let { changed ->
        SectionHeading(stringResource(FindingR.string.core_findingui_what_changed_heading))
        Text(changed.resolve(name))
    }

    SectionHeading(stringResource(R.string.feature_appsecurity_does_not_show_heading))
    finding.doesNotProveText()?.let { Text(it.resolve(name)) }

    SectionHeading(stringResource(R.string.feature_appsecurity_actions_heading))
    finding.explanation.recommendedActions.forEach { action ->
        OutlinedButton(onClick = { actions.onAction(action) }, modifier = Modifier.fillMaxWidth()) {
            Text(text = stringResource(action.labelRes()))
        }
    }

    if (finding.showsSafetyNote) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(FindingR.string.feature_appsecurity_safety_note),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    MarkActions(detail, actions)
}

/** "Mark as reviewed" and "Dismiss" (text buttons, equal size), or the mark's day with "Undo" (OD-046). */
@Composable
private fun MarkActions(detail: FindingDetail, actions: FindingDetailActions) {
    val mark = detail.finding.status.toMarkStatus()
    val day = detail.markedOn
    if (mark != null && day != null) {
        val formatted = day.format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0]),
        )
        val message = if (mark == MarkStatus.REVIEWED) {
            R.string.feature_appsecurity_marked_reviewed
        } else {
            R.string.feature_appsecurity_marked_dismissed
        }
        Text(text = stringResource(message, formatted), modifier = Modifier.padding(top = 8.dp))
        TextButton(onClick = actions.onUndo) { Text(text = stringResource(R.string.feature_appsecurity_undo)) }
        return
    }
    val reviewed: @Composable (Modifier) -> Unit = { buttonModifier ->
        TextButton(onClick = { actions.onMark(MarkStatus.REVIEWED) }, modifier = buttonModifier) {
            Text(text = stringResource(R.string.feature_appsecurity_mark_reviewed))
        }
    }
    val dismiss: @Composable (Modifier) -> Unit = { buttonModifier ->
        TextButton(onClick = { actions.onMark(MarkStatus.DISMISSED) }, modifier = buttonModifier) {
            Text(text = stringResource(R.string.feature_appsecurity_dismiss))
        }
    }
    if (LocalDensity.current.fontScale >= STACK_BUTTONS_FONT_SCALE) {
        reviewed(Modifier.fillMaxWidth())
        dismiss(Modifier.fillMaxWidth())
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            reviewed(Modifier.weight(1f))
            dismiss(Modifier.weight(1f))
        }
    }
}
