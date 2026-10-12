package com.teckflame.netmeter.feature.networksecurity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.VisibleLimitsCard
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.findingui.R as FindingR

/** Maximum content width on large screens (UI/UX Specification, window sizes). */
private val MaxContentWidth = 840.dp

/** Test tags. Public so `:app` instrumented tests can find the nodes. */
object NetworkSecurityTestTags {
    const val LIST: String = "networkSecurityList"

    fun finding(ruleId: String): String = "networkSecurityFinding:$ruleId"
}

/** The screen's user events. */
internal data class NetworkSecurityActions(
    val onNavigateUp: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onToggleLimits: () -> Unit = {},
    val onToggleFinding: (ruleId: String) -> Unit = {},
    val onAction: (UserAction) -> Unit = {},
    val onOpenNetwork: () -> Unit = {},
)

/**
 * Stateless Network Security (UI-SCR-050, UI/UX spec §3e), in this order: "What NetMeter checks"; the connected
 * Wi-Fi network's facts (security type, internet access, sign-in, Private DNS, proxy); the findings NS-01..NS-04,
 * each expandable to the V0.5 finding-detail sections. Not on Wi-Fi: a plain statement, no findings. No colour or
 * icon says "good" or "bad"; findings are "For your information" as text.
 */
@Composable
internal fun NetworkSecurityScreen(
    uiState: NetworkSecurityUiState,
    actions: NetworkSecurityActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_networksecurity_title),
                onNavigateUp = actions.onNavigateUp,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .testTag(NetworkSecurityTestTags.LIST),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (val content = uiState.content) {
                    NetworkSecurityContent.Loading -> Loading()

                    NetworkSecurityContent.Error -> Failed(actions.onRetry)

                    is NetworkSecurityContent.NotOnWifi -> {
                        Limits(uiState, actions)
                        NotOnWifi(content)
                    }

                    is NetworkSecurityContent.Wifi -> {
                        Limits(uiState, actions)
                        Facts(content.facts, actions.onOpenNetwork)
                        Findings(content.findings, uiState.expandedFindings, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun Limits(uiState: NetworkSecurityUiState, actions: NetworkSecurityActions) {
    VisibleLimitsCard(
        expanded = uiState.limitsExpanded,
        onToggle = actions.onToggleLimits,
        lines = NetworkSecurityLimits,
    )
}

@Composable
private fun Loading() {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.feature_networksecurity_loading),
            style = MaterialTheme.typography.bodyLarge,
        )
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Failed(onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.feature_networksecurity_error),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = onRetry) { Text(text = stringResource(R.string.feature_networksecurity_try_again)) }
    }
}

/** No Wi-Fi network: neutral wording, no warning icon or colour (as UI-SCR-010). */
@Composable
private fun NotOnWifi(content: NetworkSecurityContent.NotOnWifi) {
    Text(
        text = stringResource(
            if (content.noNetwork) {
                R.string.feature_networksecurity_no_network
            } else {
                R.string.feature_networksecurity_not_on_wifi
            },
        ),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 8.dp),
    )
    Text(
        text = stringResource(R.string.feature_networksecurity_checks_wifi_only),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun Facts(facts: List<FactRow>, onOpenNetwork: () -> Unit) {
    SectionHeading(stringResource(R.string.feature_networksecurity_facts_heading))
    facts.forEach { row -> FactItem(row, onOpenNetwork) }
}

/** One labelled value. TalkBack reads it as one item: "label, value[, note]" (as UI-SCR-010). */
@Composable
private fun FactItem(row: FactRow, onOpenNetwork: () -> Unit) {
    val label = stringResource(row.label)
    val value = stringResource(row.value)
    val note = row.note?.let { stringResource(it) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = listOfNotNull(label, value, note).joinToString(", ") },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
        note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (row.opensNetwork) {
        TextButton(onClick = onOpenNetwork) {
            Text(text = stringResource(R.string.feature_networksecurity_proxy_see_network))
        }
    }
}

@Composable
internal fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

@Preview
@Composable
private fun NetworkSecurityScreenPreview() {
    NetMeterTheme(dynamicColor = false) {
        NetworkSecurityScreen(
            uiState = NetworkSecurityUiState(
                content = NetworkSecurityContent.Wifi(
                    facts = listOf(
                        FactRow(
                            R.string.feature_networksecurity_label_security,
                            FindingR.string.feature_networksecurity_type_wpa_personal,
                        ),
                        FactRow(
                            R.string.feature_networksecurity_label_proxy,
                            R.string.feature_networksecurity_proxy_set,
                            opensNetwork = true,
                        ),
                    ),
                    findings = emptyList(),
                ),
            ),
            actions = NetworkSecurityActions(),
        )
    }
}
