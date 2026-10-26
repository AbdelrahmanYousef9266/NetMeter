package com.teckflame.netmeter.feature.traffic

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.FactsCard
import com.teckflame.netmeter.core.designsystem.component.NavigationRow
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.PrimaryButton
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate
import com.teckflame.netmeter.core.domain.model.traffic.TrafficRates
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess

/** Stateless Traffic screen (UI-SCR-020). Renders [uiState] and reports user events. No business logic. */
@Composable
internal fun TrafficScreen(
    uiState: TrafficUiState,
    onNavigateUp: () -> Unit,
    onRetry: () -> Unit,
    onOpenAppUsage: () -> Unit,
    onOpenUsageHistory: () -> Unit,
    onSetUpUsageAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(title = stringResource(R.string.feature_traffic_title), onNavigateUp = onNavigateUp)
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
                    .testTag(TrafficTestTags.LIST),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                nowSection(uiState.live, uiState.vpnActive, onRetry)
                sessionSection(uiState.live)
                perAppSection(uiState.usageAccess, onOpenAppUsage, onOpenUsageHistory, onSetUpUsageAccess)
            }
        }
    }
}

private fun LazyListScope.nowSection(live: LiveSection, vpnActive: Boolean, onRetry: () -> Unit) {
    item(key = "nowHeading") { SectionHeading(stringResource(R.string.feature_traffic_section_now)) }
    when (live) {
        is LiveSection.Measuring -> rateRows(rates = null)

        is LiveSection.Live -> rateRows(live.rates)

        LiveSection.NotProvided -> item(key = "notProvided") {
            Text(
                text = stringResource(R.string.feature_traffic_not_provided),
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        LiveSection.Error -> item(key = "error") {
            ErrorWithRetry(message = stringResource(R.string.feature_traffic_error_message), onRetry = onRetry)
        }
    }
    item(key = "explanation") {
        Text(
            text = stringResource(R.string.feature_traffic_live_explanation),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (vpnActive) {
        item(key = "vpnNote") {
            Text(text = stringResource(R.string.feature_traffic_vpn_note), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * Download and upload as large numbers (V0.96 UX-16), side by side and wrapping at a large font; then mobile data and
 * other networks in a card; "Measuring…" while [rates] is null.
 */
@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.rateRows(rates: TrafficRates?) {
    item(key = "rates") {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LargeRate(
                stringResource(R.string.feature_traffic_label_download),
                rates?.let { rateText(it.total.downloadBytesPerSecond) } ?: measuring(),
            )
            LargeRate(
                stringResource(R.string.feature_traffic_label_upload),
                rates?.let { rateText(it.total.uploadBytesPerSecond) } ?: measuring(),
            )
        }
    }
    item(key = "byNetwork") {
        FactsCard {
            LabelValueRow(
                stringResource(R.string.feature_traffic_label_mobile),
                rates?.let { factPair(it.mobile) } ?: measuring(),
            )
            LabelValueRow(
                stringResource(R.string.feature_traffic_label_other_networks),
                rates?.let { factPair(it.otherNetworks) } ?: measuring(),
            )
        }
    }
}

private fun LazyListScope.sessionSection(live: LiveSection) {
    val session = when (live) {
        is LiveSection.Measuring -> live.session
        is LiveSection.Live -> live.session
        else -> return
    }
    item(key = "sessionHeading") { SectionHeading(stringResource(R.string.feature_traffic_section_session)) }
    item(key = "session") {
        FactsCard {
            LabelValueRow(stringResource(R.string.feature_traffic_label_downloaded), usageText(session.downloadBytes))
            LabelValueRow(stringResource(R.string.feature_traffic_label_uploaded), usageText(session.uploadBytes))
        }
    }
}

private fun LazyListScope.perAppSection(
    usageAccess: UsageAccess?,
    onOpenAppUsage: () -> Unit,
    onOpenUsageHistory: () -> Unit,
    onSetUpUsageAccess: () -> Unit,
) {
    if (usageAccess == null) return
    item(key = "perAppHeading") { SectionHeading(stringResource(R.string.feature_traffic_section_per_app)) }
    item(key = "perApp") {
        when (usageAccess) {
            // V0.96 UX-21: the design system's navigation row.
            UsageAccess.GRANTED -> NavigationRow(
                title = stringResource(R.string.feature_traffic_app_usage),
                onClick = onOpenAppUsage,
                supportingText = stringResource(R.string.feature_traffic_app_usage_supporting),
                horizontalPadding = 0.dp,
            )

            UsageAccess.NOT_GRANTED -> NeedsUsageAccess(onSetUpUsageAccess)
        }
    }
    // Always shown: stored days stay viewable when Usage Access is off (OD-039).
    item(key = "usageHistory") {
        NavigationRow(
            title = stringResource(R.string.feature_traffic_usage_history),
            onClick = onOpenUsageHistory,
            supportingText = stringResource(R.string.feature_traffic_usage_history_supporting),
            horizontalPadding = 0.dp,
        )
    }
}

/**
 * "Per-app data usage needs Usage Access." and "Set up". No dialog, no repeated prompt. V0.96 UX-13: "Set up" is the
 * screen's main step, filled.
 */
@Composable
internal fun NeedsUsageAccess(onSetUp: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.feature_traffic_needs_usage_access),
            style = MaterialTheme.typography.bodyLarge,
        )
        PrimaryButton(stringResource(R.string.feature_traffic_set_up), onClick = onSetUp)
    }
}

@Composable
private fun measuring(): Spoken = Spoken(stringResource(R.string.feature_traffic_measuring))

@Composable
private fun factPair(rate: Fact<ByteRate>): Spoken = when (rate) {
    is Fact.Known -> ratePairText(rate.value)
    is Fact.Unavailable -> Spoken(stringResource(R.string.feature_traffic_not_provided_value))
}

@Preview
@Composable
private fun TrafficScreenLivePreview() {
    NetMeterTheme {
        TrafficScreen(
            uiState = TrafficUiState(
                live = LiveSection.Live(
                    rates = TrafficRates(
                        total = ByteRate(1_200_000.0, 80_000.0),
                        mobile = Fact.Known(ByteRate(400.0, 100.0)),
                        otherNetworks = Fact.Known(ByteRate(1_199_600.0, 79_900.0)),
                    ),
                    session = ByteCounts(245_000_000, 3_400_000),
                ),
                usageAccess = UsageAccess.NOT_GRANTED,
            ),
            onNavigateUp = {},
            onRetry = {},
            onOpenAppUsage = {},
            onOpenUsageHistory = {},
            onSetUpUsageAccess = {},
        )
    }
}
