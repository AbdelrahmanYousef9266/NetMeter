package com.teckflame.netmeter.feature.dashboard.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import com.teckflame.netmeter.feature.dashboard.DashboardTestTags
import com.teckflame.netmeter.feature.dashboard.R
import com.teckflame.netmeter.feature.dashboard.accessibilityDescription
import com.teckflame.netmeter.feature.dashboard.presentation

/**
 * One product area (UI-SCR-001). Shows identity and availability, and for an available area a factual summary
 * from real data (FR-DASH-005): no scores or status colours, and no monitoring value of any kind for a planned
 * area (FR-DASH-002). From V0.5 the App Security summary has counts that match App Security's list sections.
 * A Planned card is not clickable; an available card opens its screen through [onClick]. TalkBack reads the card
 * as a single item.
 *
 * @param summaryParts the resolved summary, for example ["Wi-Fi", "Internet access verified"]; empty for none.
 * @param spokenSummary what TalkBack reads instead of [summaryParts], when it differs (units in words).
 */
@Composable
internal fun ProductAreaCard(
    productArea: ProductArea,
    modifier: Modifier = Modifier,
    summaryParts: List<String> = emptyList(),
    spokenSummary: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val presentation = productArea.id.presentation()
    val name = stringResource(presentation.name)
    val description = stringResource(presentation.description)
    val resources = LocalResources.current
    val accessibilityDescription = remember(productArea, summaryParts, spokenSummary, resources) {
        productArea.accessibilityDescription(
            strings = { id, args -> resources.getString(id, *args) },
            summaryParts = summaryParts,
            spokenSummary = spokenSummary,
        )
    }
    val cardModifier = modifier
        .fillMaxWidth()
        .testTag(DashboardTestTags.productAreaCard(productArea.id))
        .semantics(mergeDescendants = true) {
            contentDescription = accessibilityDescription
            // V0.95 step 5: an available card is announced as a button (UI/UX spec: "role button").
            if (onClick != null && productArea.availability == Availability.Available) role = Role.Button
        }
    val content: @Composable () -> Unit = { CardContent(productArea, name, description, summaryParts) }

    if (onClick != null && productArea.availability == Availability.Available) {
        OutlinedCard(onClick = onClick, modifier = cardModifier) { content() }
    } else {
        OutlinedCard(modifier = cardModifier) { content() }
    }
}

@Composable
private fun CardContent(productArea: ProductArea, name: String, description: String, summaryParts: List<String>) {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(painter = painterResource(productArea.id.presentation().icon), contentDescription = null)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = name, style = MaterialTheme.typography.titleMedium)
            // V0.95 step 5 (NFR-A11Y-002): no line limit, so the description is never cut at a large font size.
            Text(text = description, style = MaterialTheme.typography.bodyMedium)
            val availability = productArea.availability
            if (availability is Availability.Planned) {
                PlannedChip(version = availability.targetVersion)
            } else if (summaryParts.isNotEmpty()) {
                Text(text = summaryText(summaryParts), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * "Wi-Fi · Internet access verified", a single part such as "No connection", or every part joined the same way: the
 * card shows all of them, as TalkBack reads them (V0.7 step 11: a third count was left out on screen before).
 */
@Composable
private fun summaryText(parts: List<String>): String =
    parts.reduce { shown, next -> stringResource(R.string.feature_dashboard_network_summary_two, shown, next) }

/**
 * Non-interactive "Planned for V0.x" label styled as a chip. A plain surface is used instead of a
 * disabled chip so TalkBack does not announce the card as "disabled".
 */
@Composable
private fun PlannedChip(version: ReleaseVersion) {
    Surface(
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(NetMeterIcons.Schedule),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.feature_dashboard_planned_chip, version.toString()),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Preview
@Composable
private fun ProductAreaCardPreview() {
    NetMeterTheme(dynamicColor = false) {
        ProductAreaCard(
            ProductArea(ProductAreaId.PRIVACY_MONITOR, Availability.Planned(ReleaseVersion(0, 5))),
        )
    }
}
