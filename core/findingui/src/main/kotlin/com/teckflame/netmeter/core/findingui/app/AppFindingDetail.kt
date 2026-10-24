package com.teckflame.netmeter.core.findingui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.DestructiveOutlinedButton
import com.teckflame.netmeter.core.designsystem.component.HeaderAction
import com.teckflame.netmeter.core.designsystem.component.HeaderCard
import com.teckflame.netmeter.core.designsystem.component.HeaderDetails
import com.teckflame.netmeter.core.designsystem.component.InlineTextButton
import com.teckflame.netmeter.core.designsystem.component.PillTone
import com.teckflame.netmeter.core.designsystem.component.SecondaryButton
import com.teckflame.netmeter.core.designsystem.component.StatusPill
import com.teckflame.netmeter.core.designsystem.component.StatusPillRow
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.findingui.FindingDetailsSection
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
 * (FR-ALERT-001). V0.96 UX-11: [newLabel] ("New", Security Alerts) and the label share one row of pills. The row reads
 * app name, title, ("New"), label, summary.
 */
@Composable
fun AppFindingSummary(finding: Finding, app: ScannedApp, name: String, newLabel: String? = null) {
    finding.titleText()?.let { Text(text = it.resolve(name), style = MaterialTheme.typography.titleSmall) }
    StatusPillRow(listOfNotNull(newLabel?.let { StatusPill(it, PillTone.NEW) }, finding.classification.pill()))
    finding.summaryText(app)?.let { summary ->
        Text(text = summary.resolve(name), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * An app finding's detail (UI-SCR-031, FR-ALERT-002). V0.96 (UX-10, UX-11, UX-13): first a [HeaderCard] with the
 * app's icon ([appIcon]), its full name, the label as a pill, and the main action (the first that isn't "Reset what
 * NetLucid learned") as the screen's one filled button; then, in this order: the title (a heading, V0.95 step 8);
 * the summary; why you're seeing this; what NetLucid found (each item); what changed (escalated findings); what this
 * doesn't show; "Details", collapsed (UX-10, L-29: the evidence level in words and one "From …, checked …" line per
 * run of items from the same source, step 10d); what you can do (Android's settings: the other actions outlined, then
 * "Reset what NetLucid learned" outlined in the error colour, D-9); the safety note for R-01 and R-09; and "Mark as
 * reviewed" / "Dismiss", or the mark's day with "Undo" ([markedOn] is the day the user set it). The detail-body texts
 * say "this app" (UX-10, L-06 … L-16); the name is in the header.
 */
@Composable
fun AppFindingDetail(
    finding: Finding,
    app: ScannedApp,
    name: String,
    installerName: String?,
    markedOn: LocalDate?,
    actions: AppFindingDetailActions,
    appIcon: (@Composable () -> Unit)? = null,
) {
    val recommended = finding.explanation.recommendedActions
    val main = recommended.firstOrNull { it != UserAction.RESET_BASELINE }
    FindingHeader(finding, name, main, actions, appIcon)
    // V0.95 step 8: the title, as a heading; the top bar says "Finding" (V0.96 UX-12).
    finding.titleText()?.let {
        Text(
            text = it.resolve(name),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .testTag(FINDING_TITLE_TAG)
                .semantics { heading() },
        )
    }
    finding.summaryText(app)?.let { Text(it.resolve(name), style = MaterialTheme.typography.bodyLarge) }

    FindingSectionHeading(stringResource(R.string.feature_appsecurity_why_heading))
    finding.whyText()?.let { Text(it.resolve(name)) }

    FindingSectionHeading(stringResource(R.string.feature_appsecurity_found_heading))
    finding.evidence.forEach { item ->
        Text(item.text(app).resolve(name, installerName), style = MaterialTheme.typography.bodyLarge)
    }

    // V0.7 (FR-ALERT-002, invariant 8): an escalated finding says what changed.
    finding.whatChangedText()?.let { changed ->
        FindingSectionHeading(stringResource(R.string.core_findingui_what_changed_heading))
        Text(changed.resolve(name))
    }

    FindingSectionHeading(stringResource(R.string.feature_appsecurity_does_not_show_heading))
    finding.doesNotProveText()?.let { Text(it.resolve(name)) }
    FindingDetailsSection(
        evidenceLevel = finding.evidenceLevel.descriptionRes()?.let { stringResource(it) },
        sourceLines = sourceLines(finding),
    )

    OtherActions(recommended, main, actions)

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

/** V0.96 UX-10: the header card: the app's icon, its full name, the label as a pill, and the [main] action. */
@Composable
private fun FindingHeader(
    finding: Finding,
    name: String,
    main: UserAction?,
    actions: AppFindingDetailActions,
    appIcon: (@Composable () -> Unit)?,
) {
    HeaderCard(
        title = name,
        details = HeaderDetails(
            pills = listOfNotNull(finding.classification.pill()),
            action = main?.let { action ->
                HeaderAction(
                    stringResource(action.labelRes()),
                ) { actions.onAction(action) }
            },
        ),
        icon = appIcon,
    )
}

/** One "From …, checked …" line per run of evidence items from the same source and time (step 10d). */
@Composable
private fun sourceLines(finding: Finding): List<String> {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
    return finding.evidence.consecutiveRuns { it.source to it.window.end }.map { run ->
        val first = run.first()
        stringResource(
            R.string.feature_appsecurity_evidence_from,
            stringResource(first.source.nameRes()),
            first.window.end.atZone(ZoneId.systemDefault()).format(formatter),
        )
    }
}

/**
 * "What you can do" below the header (UX-13): the actions other than the header's [main] one, outlined; then "Reset
 * what NetLucid learned", outlined in the error colour (D-9). No section when there is nothing left to show.
 */
@Composable
private fun OtherActions(recommended: List<UserAction>, main: UserAction?, actions: AppFindingDetailActions) {
    val others = recommended.filter { it != main && it != UserAction.RESET_BASELINE }
    val reset = UserAction.RESET_BASELINE in recommended
    if (others.isEmpty() && !reset) return
    FindingSectionHeading(stringResource(R.string.feature_appsecurity_actions_heading))
    others.forEach { action ->
        SecondaryButton(
            stringResource(action.labelRes()),
            onClick = { actions.onAction(action) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (reset) {
        DestructiveOutlinedButton(
            stringResource(UserAction.RESET_BASELINE.labelRes()),
            onClick = { actions.onAction(UserAction.RESET_BASELINE) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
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
        InlineTextButton(stringResource(R.string.feature_appsecurity_undo), onClick = actions.onUndo)
        return
    }
    val reviewed: @Composable (Modifier) -> Unit = { buttonModifier ->
        InlineTextButton(
            stringResource(R.string.feature_appsecurity_mark_reviewed),
            onClick = { actions.onMark(MarkStatus.REVIEWED) },
            modifier = buttonModifier,
        )
    }
    val dismiss: @Composable (Modifier) -> Unit = { buttonModifier ->
        InlineTextButton(
            stringResource(R.string.feature_appsecurity_dismiss),
            onClick = { actions.onMark(MarkStatus.DISMISSED) },
            modifier = buttonModifier,
        )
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
