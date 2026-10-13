package com.teckflame.netmeter.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.format.DataFormat
import com.teckflame.netmeter.core.designsystem.format.spokenText
import com.teckflame.netmeter.core.designsystem.format.text
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import com.teckflame.netmeter.feature.dashboard.component.PrivacyBanner
import com.teckflame.netmeter.feature.dashboard.component.ProductAreaCard

/** Maximum content width on large screens (UI/UX Specification, window sizes). */
private val MaxContentWidth = 840.dp

/**
 * Stateless dashboard (UI-SCR-001). Renders [uiState] and reports user events. No business logic.
 */
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenProductArea: (ProductAreaId) -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_dashboard_title),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            painter = painterResource(NetMeterIcons.Settings),
                            contentDescription = stringResource(R.string.feature_dashboard_action_settings),
                        )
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
            when (uiState) {
                DashboardUiState.Loading -> LoadingContent()
                DashboardUiState.Error -> ErrorContent(onRetry = onRetry)
                is DashboardUiState.Content -> DashboardContent(uiState, onOpenProductArea)
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    val loadingDescription = stringResource(R.string.feature_dashboard_loading)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = loadingDescription })
    }
}

@Composable
private fun ErrorContent(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.feature_dashboard_error_message),
            style = MaterialTheme.typography.bodyLarge,
        )
        Button(onClick = onRetry) {
            Text(text = stringResource(R.string.feature_dashboard_error_retry))
        }
    }
}

@Composable
private fun DashboardContent(content: DashboardUiState.Content, onOpenProductArea: (ProductAreaId) -> Unit) {
    val networkSummaryParts = content.networkSummary?.parts?.map { stringResource(it) }.orEmpty()
    val traffic = content.trafficSummary?.let { trafficSummaryText(it) }
    val appSecurityParts = content.appSecuritySummary.parts().map { part ->
        if (part.count == null) stringResource(part.text) else stringResource(part.text, part.count)
    }
    val networkSecurityParts = content.networkSecuritySummary.parts().map { part ->
        if (part.count == null) stringResource(part.text) else stringResource(part.text, part.count)
    }
    val securityAlertsParts = content.securityAlertsSummary.parts().map { part ->
        if (part.count == null) stringResource(part.text) else stringResource(part.text, part.count)
    }
    val privacyParts = listOf(stringResource(R.string.feature_dashboard_privacy_summary))
    LazyColumn(
        modifier = Modifier
            .widthIn(max = MaxContentWidth)
            .fillMaxWidth()
            .testTag(DashboardTestTags.LIST),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "privacyBanner") {
            PrivacyBanner()
        }
        item(key = "productAreasHeader") {
            Text(
                text = stringResource(R.string.feature_dashboard_section_product_areas),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .semantics { heading() },
            )
        }
        items(items = content.productAreas, key = { it.id.name }) { productArea ->
            ProductAreaCard(
                productArea = productArea,
                summaryParts = when (productArea.id) {
                    ProductAreaId.NETWORK -> networkSummaryParts
                    ProductAreaId.TRAFFIC -> traffic?.parts.orEmpty()
                    ProductAreaId.APP_SECURITY -> appSecurityParts
                    ProductAreaId.PRIVACY_MONITOR -> privacyParts
                    ProductAreaId.NETWORK_SECURITY -> networkSecurityParts
                    ProductAreaId.SECURITY_ALERTS -> securityAlertsParts
                },
                spokenSummary = if (productArea.id == ProductAreaId.TRAFFIC) traffic?.spoken else null,
                onClick = { onOpenProductArea(productArea.id) },
            )
        }
    }
}

/** The Traffic card's visible parts ("↓ 1.2 MB/s", "↑ 80 kB/s") and what TalkBack reads. */
private class TrafficSummaryText(val parts: List<String>, val spoken: String)

@Composable
private fun trafficSummaryText(summary: TrafficCardSummary): TrafficSummaryText = when (summary) {
    TrafficCardSummary.Measuring -> stringResource(R.string.feature_dashboard_traffic_measuring).let {
        TrafficSummaryText(listOf(it), it)
    }

    TrafficCardSummary.NotProvided -> stringResource(R.string.feature_dashboard_traffic_not_provided).let {
        TrafficSummaryText(listOf(it), "$it.")
    }

    is TrafficCardSummary.Live -> {
        val down = DataFormat.rate(summary.downloadBytesPerSecond)
        val up = DataFormat.rate(summary.uploadBytesPerSecond)
        TrafficSummaryText(
            parts = listOf(
                stringResource(R.string.feature_dashboard_traffic_down, down.text()),
                stringResource(R.string.feature_dashboard_traffic_up, up.text()),
            ),
            spoken = stringResource(R.string.feature_dashboard_traffic_spoken, down.spokenText(), up.spokenText()),
        )
    }
}

@Preview
@Composable
private fun DashboardScreenContentPreview() {
    NetMeterTheme(dynamicColor = false) {
        DashboardScreen(
            uiState = DashboardUiState.Content(
                listOf(
                    ProductArea(ProductAreaId.NETWORK, Availability.Available),
                    ProductArea(ProductAreaId.TRAFFIC, Availability.Planned(ReleaseVersion(0, 3))),
                ),
                NetworkCardSummary(
                    listOf(
                        R.string.feature_dashboard_network_wifi,
                        R.string.feature_dashboard_network_internet_verified,
                    ),
                ),
            ),
            onOpenSettings = {},
            onRetry = {},
        )
    }
}

@Preview
@Composable
private fun DashboardScreenErrorPreview() {
    NetMeterTheme(dynamicColor = false) {
        DashboardScreen(uiState = DashboardUiState.Error, onOpenSettings = {}, onRetry = {})
    }
}
