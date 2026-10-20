package com.teckflame.netmeter.core.findingui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.findingui.FindingSectionHeading
import com.teckflame.netmeter.core.findingui.R
import com.teckflame.netmeter.core.findingui.consecutiveRuns
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/*
 * The shared app finding composables (V0.7 step 11, OD-074): moved from `:feature:appsecurity` when Security Alerts
 * became their second user. App Security's finding detail (UI-SCR-031) and the alert detail (UI-SCR-060) show the
 * same sections with the same text. No rule logic.
 */

/** From this font scale on, "Mark as reviewed" and "Dismiss" are stacked, full width (same rule as UI-SCR-011). */
private const val STACK_BUTTONS_FONT_SCALE = 1.5f

/** An app finding's detail events. */
data class AppFindingDetailActions(
    val onAction: (UserAction) -> Unit = {},
    val onMark: (MarkStatus) -> Unit = {},
    val onUndo: () -> Unit = {},
)

/** Test tag of an app finding's title in its detail (a heading). */
const val FINDING_TITLE_TAG: String = "findingTitle"

/**
 * A finding in a list row: its title (V0.95 step 8), its label as text, and its summary, never a bare label
 * (FR-ALERT-001). The row reads app name, ("New"), title, label, summary.
 */
@Composable
fun AppFindingSummary(finding: Finding, app: ScannedApp, name: String) {
    finding.titleText()?.let { Text(text = it.resolve(name), style = MaterialTheme.typography.titleSmall) }
    ClassificationLabel(finding.classification)
    finding.summaryText(app)?.let { summary ->
        Text(text = summary.resolve(name), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * An app finding's detail (UI-SCR-031, FR-ALERT-002), in this order: the title (a heading, V0.95 step 8); label and
 * summary; why you're seeing this (with
 * the evidence level in words); what NetMeter found (each item; one "From …, checked …" line per run of items from
 * the same source, step 10d); what changed (escalated findings); what this doesn't show; what you can do (Android's
 * settings, at least one: invariant 7); the safety note for R-01 and R-09; and "Mark as reviewed" / "Dismiss", or
 * the mark's day with "Undo" ([markedOn] is the day the user set it).
 */
@Composable
fun AppFindingDetail(
    finding: Finding,
    app: ScannedApp,
    name: String,
    installerName: String?,
    markedOn: LocalDate?,
    actions: AppFindingDetailActions,
) {
    // V0.95 step 8: the title first, as a heading; the top bar keeps the app's name.
    finding.titleText()?.let {
        Text(
            text = it.resolve(name),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .testTag(FINDING_TITLE_TAG)
                .semantics { heading() },
        )
    }
    ClassificationLabel(finding.classification)
    finding.summaryText(app)?.let { Text(it.resolve(name), style = MaterialTheme.typography.bodyLarge) }

    FindingSectionHeading(stringResource(R.string.feature_appsecurity_why_heading))
    finding.whyText()?.let { Text(it.resolve(name)) }
    finding.evidenceLevel.descriptionRes()?.let { Text(stringResource(it)) }

    FindingSectionHeading(stringResource(R.string.feature_appsecurity_found_heading))
    val locale = LocalConfiguration.current.locales[0]
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
    finding.evidence.consecutiveRuns { it.source to it.window.end }.forEach { run ->
        val first = run.first()
        val checked = first.window.end.atZone(ZoneId.systemDefault()).format(formatter)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            run.forEach { item ->
                Text(item.text(app).resolve(name, installerName), style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                text = stringResource(
                    R.string.feature_appsecurity_evidence_from,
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
        FindingSectionHeading(stringResource(R.string.core_findingui_what_changed_heading))
        Text(changed.resolve(name))
    }

    FindingSectionHeading(stringResource(R.string.feature_appsecurity_does_not_show_heading))
    finding.doesNotProveText()?.let { Text(it.resolve(name)) }

    FindingSectionHeading(stringResource(R.string.feature_appsecurity_actions_heading))
    finding.explanation.recommendedActions.forEach { action ->
        OutlinedButton(onClick = { actions.onAction(action) }, modifier = Modifier.fillMaxWidth()) {
            Text(text = stringResource(action.labelRes()))
        }
    }

    if (finding.showsSafetyNote) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.feature_appsecurity_safety_note),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    MarkActions(finding.status, markedOn, actions)
}

/** "Mark as reviewed" and "Dismiss" (text buttons, equal size), or the mark's day with "Undo" (OD-046). */
@Composable
private fun MarkActions(status: FindingStatus, markedOn: LocalDate?, actions: AppFindingDetailActions) {
    val mark = MarkStatus.entries.firstOrNull { it.findingStatus == status }
    if (mark != null && markedOn != null) {
        val formatted = markedOn.format(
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
