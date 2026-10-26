package com.teckflame.netmeter.core.designsystem.component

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.R
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** Minimum touch target (NFR-A11Y-004). */
private val MinTouchTarget = 48.dp

/** The approved "What NetMeter checks" lines (V0.5 approval addition 1, RISK-043; UI/UX spec §3d). */
object VisibleLimits {
    /** Exactly these four lines, in this order, on App Security (UI-SCR-030) and Privacy Monitor (UI-SCR-040). */
    val lines: List<Int> = listOf(
        R.string.core_designsystem_limits_profiles,
        R.string.core_designsystem_limits_visibility,
        R.string.core_designsystem_limits_no_findings,
        R.string.core_designsystem_limits_core,
    )
}

/**
 * "What NetMeter checks" (RISK-043): shown above the lists of App Security and Privacy Monitor ([VisibleLimits.lines])
 * and on Network Security with its own [lines] (V0.6). The title row expands and collapses the lines.
 *
 * V0.96 UX-06: the screen owns [expanded]. From step 4 each screen starts it from its remembered state in
 * `:core:domain`'s `UiHints` (`checksCard(screen).expandedOnOpen`: expanded on the screen's first view, then collapsed
 * by default, or the user's last choice), records the first view (`afterOpening`) and every [onToggle]
 * (`withChoice`) through `UiHintsRepository`; Delete all data resets them.
 */
@Composable
fun VisibleLimitsCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    lines: List<Int> = VisibleLimits.lines,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(bottom = if (expanded) 16.dp else 0.dp)) {
            ExpandableHeading(
                text = stringResource(R.string.core_designsystem_limits_title),
                expanded = expanded,
                onToggle = onToggle,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (expanded) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lines.forEach { line ->
                        Text(text = stringResource(line), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/**
 * A heading that expands or collapses what follows: one button, at least 48 dp tall, announced as a heading with
 * its state ("Expanded" / "Collapsed") and its action ("Show" / "Hide").
 */
@Composable
fun ExpandableHeading(text: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val state = stringResource(
        if (expanded) R.string.core_designsystem_expanded else R.string.core_designsystem_collapsed,
    )
    val action = stringResource(if (expanded) R.string.core_designsystem_hide else R.string.core_designsystem_show)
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

@Preview
@Composable
private fun VisibleLimitsCardPreview() {
    NetMeterTheme {
        VisibleLimitsCard(expanded = true, onToggle = {})
    }
}
