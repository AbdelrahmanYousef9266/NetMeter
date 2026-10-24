package com.teckflame.netmeter.feature.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.EmptyState
import com.teckflame.netmeter.core.designsystem.component.EmptyStateAction
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.OneCountSummary
import com.teckflame.netmeter.core.designsystem.component.OneCountSummaryLine
import com.teckflame.netmeter.core.designsystem.component.SummaryCount
import com.teckflame.netmeter.core.designsystem.component.TopBarAction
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
import com.teckflame.netmeter.feature.dashboard.component.PrivacyRow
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
    onOpenAboutPrivacy: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_dashboard_title),
                actions = {
                    // V0.96 UX-14: the one top-bar pattern (icon, label for TalkBack and as a tooltip, 48 dp).
                    TopBarAction(
                        icon = NetMeterIcons.Settings,
                        label = stringResource(R.string.feature_dashboard_action_settings),
                        onClick = onOpenSettings,
                    )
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
                is DashboardUiState.Content -> DashboardContent(uiState, onOpenProductArea, onOpenAboutPrivacy)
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

/** V0.96 UX-17 (L-23): the error as an empty state with the app's mark, "Couldn't load the dashboard.", "Try again". */
@Composable
private fun ErrorContent(onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EmptyState(
            icon = NetMeterIcons.AppMark,
            title = stringResource(R.string.feature_dashboard_error_message),
            action = EmptyStateAction(stringResource(R.string.feature_dashboard_error_retry), onRetry),
        )
    }
}

@Composable
private fun DashboardContent(
    content: DashboardUiState.Content,
    onOpenProductArea: (ProductAreaId) -> Unit,
    onOpenAboutPrivacy: () -> Unit,
) {
    val summaries = cardSummaries(content)
    // V0.96 UX-07: the top line, from the last checks of this process; only a count above 0 (never an "all clear").
    val top = (content.securityAlertsSummary as? SecurityAlertsCardSummary.Counts)?.let {
        OneCountSummary.top(newSinceLastVisit = it.newSinceLastVisit, reviewRecommended = it.reviewRecommended)
    }
    LazyColumn(
        modifier = Modifier
            .widthIn(max = MaxContentWidth)
            .fillMaxWidth()
            .testTag(DashboardTestTags.LIST),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        top?.let { summary ->
            item(key = "topSummary") { TopSummary(summary) { onOpenProductArea(ProductAreaId.SECURITY_ALERTS) } }
        }
        item(key = "privacyBanner") {
            if (content.privacyCardFull) PrivacyBanner() else PrivacyRow(onOpenAboutPrivacy)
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
            val summary = summaries[productArea.id]
            ProductAreaCard(
                productArea = productArea,
                summaryParts = summary?.visible.orEmpty(),
                spokenSummary = summary?.spoken,
                onClick = { onOpenProductArea(productArea.id) },
            )
        }
    }
}

/** A text resource with its count, if any. */
@Composable
private fun text(id: Int, count: Int?): String = if (count == null) stringResource(id) else stringResource(id, count)

/** A card's visible line(s) and what TalkBack reads instead of them (null: the visible lines). */
private class CardSummary(val visible: List<String>, val spoken: String? = null)

/**
 * Each available card's summary. V0.96 UX-08 (OD-109 B): App Security and Security Alerts show one line, as plain
 * text, and TalkBack reads every count; UX-02 (L-28): Privacy Monitor shows none (its description says what it shows).
 */
@Composable
private fun cardSummaries(content: DashboardUiState.Content): Map<ProductAreaId, CardSummary> {
    val traffic = content.trafficSummary?.let { trafficSummaryText(it) }
    return mapOf(
        ProductAreaId.NETWORK to CardSummary(content.networkSummary?.parts?.map { stringResource(it) }.orEmpty()),
        ProductAreaId.TRAFFIC to CardSummary(traffic?.parts.orEmpty(), traffic?.spoken),
        ProductAreaId.APP_SECURITY to summary(
            content.appSecuritySummary.visibleParts().map { it.text to it.count },
            content.appSecuritySummary.parts().map { it.text to it.count },
        ),
        ProductAreaId.NETWORK_SECURITY to CardSummary(
            content.networkSecuritySummary.parts().map { part -> text(part.text, part.count) },
        ),
        ProductAreaId.SECURITY_ALERTS to summary(
            content.securityAlertsSummary.visibleParts().map { it.text to it.count },
            content.securityAlertsSummary.parts().map { it.text to it.count },
        ),
    )
}

@Composable
private fun summary(visible: List<Pair<Int, Int?>>, all: List<Pair<Int, Int?>>): CardSummary {
    val allTexts = all.map { (id, count) -> text(id, count) }
    return CardSummary(
        visible = visible.map { (id, count) -> text(id, count) },
        spoken = allTexts.takeIf { it.isNotEmpty() }?.joinToString(" ") { "$it." },
    )
}

/**
 * V0.96 UX-07: the dashboard's top line, "New since your last visit ({n})" or "Review recommended ({n})", as plain
 * text (OD-109 B) in a row that opens Security Alerts (48 dp, a button for TalkBack).
 */
@Composable
private fun TopSummary(summary: SummaryCount, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClick = onOpen)
            .testTag(DashboardTestTags.TOP_SUMMARY),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneCountSummaryLine(summary, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Icon(
            painter = painterResource(NetMeterIcons.ChevronRight),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Minimum touch target (NFR-A11Y-004). */
private val MinTouchTarget = 48.dp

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
    NetMeterTheme {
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
    NetMeterTheme {
        DashboardScreen(uiState = DashboardUiState.Error, onOpenSettings = {}, onRetry = {})
    }
}
