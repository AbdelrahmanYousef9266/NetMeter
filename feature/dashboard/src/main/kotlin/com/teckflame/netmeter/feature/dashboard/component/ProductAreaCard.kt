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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import com.teckflame.netmeter.feature.dashboard.R
import com.teckflame.netmeter.feature.dashboard.presentation

/** Test tag of the card for [id]. */
internal fun productAreaCardTag(id: ProductAreaId): String = "productAreaCard:${id.name}"

/**
 * One product area (UI-SCR-001). Shows identity and availability only: no results, scores, counts,
 * or status colours (FR-DASH-002). Not clickable in V0.1. TalkBack reads it as a single item.
 */
@Composable
internal fun ProductAreaCard(productArea: ProductArea, modifier: Modifier = Modifier) {
    val presentation = productArea.id.presentation()
    val name = stringResource(presentation.name)
    val description = stringResource(presentation.description)
    val accessibilityDescription = when (val availability = productArea.availability) {
        is Availability.Planned -> stringResource(
            R.string.feature_dashboard_card_planned_a11y,
            name,
            description,
            availability.targetVersion.toString(),
        )
        Availability.Available -> stringResource(R.string.feature_dashboard_card_available_a11y, name, description)
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(productAreaCardTag(productArea.id))
            .semantics(mergeDescendants = true) { contentDescription = accessibilityDescription },
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(painter = painterResource(presentation.icon), contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = name, style = MaterialTheme.typography.titleMedium)
                Text(text = description, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                val availability = productArea.availability
                if (availability is Availability.Planned) {
                    PlannedChip(version = availability.targetVersion)
                }
            }
        }
    }
}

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
