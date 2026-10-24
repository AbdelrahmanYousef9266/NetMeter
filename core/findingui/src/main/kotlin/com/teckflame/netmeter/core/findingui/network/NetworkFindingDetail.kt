package com.teckflame.netmeter.core.findingui.network

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.SecondaryButton
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.findingui.FindingDetailsSection
import com.teckflame.netmeter.core.findingui.FindingSectionHeading
import com.teckflame.netmeter.core.findingui.R
import com.teckflame.netmeter.core.findingui.consecutiveRuns
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/*
 * The shared network finding composables (V0.7 step 11, OD-074): moved from `:feature:networksecurity` when Security
 * Alerts became their second user. Network Security's expandable cards and the alert detail show the same sections
 * with the same text. No "Mark as reviewed" or "Dismiss": nothing about a network is stored (OD-059).
 */

/** "For your information" as text in the neutral tonal colour (OD-043); never red, never a warning icon. */
@Composable
fun InformationalLabel(label: Int) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceVariant, contentColor = colors.onSurfaceVariant, shape = MaterialTheme.shapes.small) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/**
 * A network finding's detail sections (UI-SCR-031 pattern): why you're seeing this, what NetLucid found, what this
 * doesn't show, "Details", collapsed (V0.96 UX-10, L-29: the evidence level in words and one "From …, checked …" line
 * per run of items from the same source, step 10d), and what you can do (outlined buttons, UX-13), except
 * [actionsExcept]: the action a detail's header card already offers (UX-10). With no action left, the section isn't
 * shown.
 */
@Composable
fun NetworkFindingDetail(
    finding: FindingItem,
    onAction: (UserAction) -> Unit,
    actionsExcept: Set<UserAction> = emptySet(),
) {
    FindingSectionHeading(stringResource(R.string.feature_networksecurity_why_heading))
    Text(stringResource(finding.why))

    FindingSectionHeading(stringResource(R.string.feature_networksecurity_found_heading))
    val locale = LocalConfiguration.current.locales[0]
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
    finding.evidence.forEach { line ->
        val text = line.argument?.let { stringResource(line.text, stringResource(it)) } ?: stringResource(line.text)
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }

    FindingSectionHeading(stringResource(R.string.feature_networksecurity_does_not_show_heading))
    Text(stringResource(finding.doesNotShow))
    FindingDetailsSection(
        evidenceLevel = stringResource(R.string.feature_networksecurity_evidence_level_capability),
        sourceLines = finding.evidence.consecutiveRuns { it.source to it.checkedAt }.map { run ->
            stringResource(
                R.string.feature_networksecurity_evidence_from,
                stringResource(run.first().source),
                run.first().checkedAt.atZone(ZoneId.systemDefault()).format(formatter),
            )
        },
    )

    val shown = finding.actions.filter { it !in actionsExcept && it.labelRes() != null }
    if (shown.isEmpty()) return
    FindingSectionHeading(stringResource(R.string.feature_networksecurity_actions_heading))
    shown.forEach { action ->
        SecondaryButton(
            stringResource(requireNotNull(action.labelRes())),
            onClick = { onAction(action) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
