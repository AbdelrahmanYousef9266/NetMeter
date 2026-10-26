package com.teckflame.netmeter.feature.network

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.EmptyState
import com.teckflame.netmeter.core.designsystem.component.EmptyStateAction
import com.teckflame.netmeter.core.designsystem.component.FactsCard
import com.teckflame.netmeter.core.designsystem.component.LabeledValueRow
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.PrimaryButton
import com.teckflame.netmeter.core.designsystem.component.SecondaryButton
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** Maximum content width on large screens (UI/UX Specification, window sizes). */
private val MaxContentWidth = 840.dp

/** Test tags of the Network screen. Public so `:app` instrumented tests can find its nodes. */
object NetworkTestTags {
    /** The scrollable list of sections. */
    const val LIST: String = "networkList"
}

/** Stateless Network screen (UI-SCR-010). Renders [uiState] and reports user events. No business logic. */
@Composable
internal fun NetworkScreen(
    uiState: NetworkUiState,
    onNavigateUp: () -> Unit,
    onRetry: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenNetworkSecurity: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(title = stringResource(R.string.feature_network_title), onNavigateUp = onNavigateUp)
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            when (uiState) {
                NetworkUiState.Loading -> LoadingContent()

                NetworkUiState.Error -> ErrorContent(onRetry)

                is NetworkUiState.Disconnected -> DisconnectedContent(uiState.airplaneModeOn, onOpenWifiSettings)

                is NetworkUiState.Connected ->
                    ConnectedContent(uiState.sections, onOpenWifiSettings, onOpenNetworkSecurity)
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    val loadingDescription = stringResource(R.string.feature_network_loading)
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
        Text(text = stringResource(R.string.feature_network_error_message), style = MaterialTheme.typography.bodyLarge)
        PrimaryButton(stringResource(R.string.feature_network_error_retry), onClick = onRetry)
    }
}

/**
 * No default network (UI-SCR-010). V0.96 UX-17 (L-21): the empty state: the area's own icon (never a status icon),
 * "No network connection.", "Airplane mode is on." when it is, and "Open Wi-Fi settings". Neutral wording, no warning
 * icon or colour.
 */
@Composable
private fun DisconnectedContent(airplaneModeOn: Boolean, onOpenWifiSettings: () -> Unit) {
    EmptyState(
        icon = NetMeterIcons.Network,
        title = stringResource(R.string.feature_network_no_connection),
        body = if (airplaneModeOn) stringResource(R.string.feature_network_airplane_mode_on) else null,
        action = EmptyStateAction(stringResource(R.string.feature_network_open_wifi_settings), onOpenWifiSettings),
        modifier = Modifier.widthIn(max = MaxContentWidth),
    )
}

@Composable
private fun ConnectedContent(
    sections: List<NetworkSection>,
    onOpenWifiSettings: () -> Unit,
    onOpenNetworkSecurity: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = MaxContentWidth)
            .fillMaxWidth()
            .testTag(NetworkTestTags.LIST),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        sections.forEach { section -> section(section, onOpenWifiSettings, onOpenNetworkSecurity) }
    }
}

private fun LazyListScope.section(
    section: NetworkSection,
    onOpenWifiSettings: () -> Unit,
    onOpenNetworkSecurity: () -> Unit,
) {
    item(key = "title:${section.title}") {
        Text(
            text = stringResource(section.title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 8.dp)
                .semantics { heading() },
        )
    }
    section.note?.let { note ->
        item(key = "note:${section.title}") {
            Text(text = note.resolve(LocalResources.current), style = MaterialTheme.typography.bodyMedium)
        }
    }
    // V0.96 UX-16: the section's rows in one card, label left, value right.
    if (section.rows.isNotEmpty()) {
        item(key = "rows:${section.title}") {
            FactsCard { section.rows.forEach { row -> NetworkRowItem(row) } }
        }
    }
    if (section.showNetworkNameExplanation) {
        item(key = "networkName:${section.title}") { NetworkNameExplanation(onOpenWifiSettings) }
    }
    if (section.showNetworkSecurityLink) {
        item(key = "networkSecurity:${section.title}") {
            SecondaryButton(
                stringResource(R.string.feature_network_open_network_security),
                onClick = onOpenNetworkSecurity,
            )
        }
    }
}

/** One labelled value. TalkBack reads it as one item: "label, value" (UI-SCR-010; V0.96 UX-16 layout). */
@Composable
private fun NetworkRowItem(row: NetworkRow) {
    val resources = LocalResources.current
    LabeledValueRow(label = stringResource(row.label), values = row.values.map { it.resolve(resources) })
}

/** OD-019 option A: why the network name is not shown, and where the user can see it. */
@Composable
private fun NetworkNameExplanation(onOpenWifiSettings: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.feature_network_name_explanation),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SecondaryButton(stringResource(R.string.feature_network_open_wifi_settings), onClick = onOpenWifiSettings)
    }
}

@Preview
@Composable
private fun NetworkScreenWifiPreview() {
    NetMeterTheme {
        NetworkScreen(
            uiState = NetworkUiState.Connected(
                listOf(
                    NetworkSection(
                        title = R.string.feature_network_section_connection,
                        rows = listOf(
                            NetworkRow(
                                R.string.feature_network_label_connection,
                                text(R.string.feature_network_type_wifi),
                            ),
                            NetworkRow(
                                R.string.feature_network_label_internet_access,
                                text(R.string.feature_network_internet_verified),
                            ),
                        ),
                    ),
                    NetworkSection(
                        title = R.string.feature_network_section_wifi,
                        rows = listOf(
                            NetworkRow(
                                R.string.feature_network_label_network_name,
                                text(R.string.feature_network_not_shown),
                            ),
                        ),
                        showNetworkNameExplanation = true,
                    ),
                ),
            ),
            onNavigateUp = {},
            onRetry = {},
            onOpenWifiSettings = {},
        )
    }
}

@Preview
@Composable
private fun NetworkScreenAirplanePreview() {
    NetMeterTheme {
        NetworkScreen(
            uiState = NetworkUiState.Disconnected(airplaneModeOn = true),
            onNavigateUp = {},
            onRetry = {},
            onOpenWifiSettings = {},
        )
    }
}
