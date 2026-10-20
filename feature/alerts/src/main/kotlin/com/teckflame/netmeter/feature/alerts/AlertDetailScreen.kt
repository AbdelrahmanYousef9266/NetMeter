package com.teckflame.netmeter.feature.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.findingui.app.AppFindingDetail
import com.teckflame.netmeter.core.findingui.app.AppFindingDetailActions
import com.teckflame.netmeter.core.findingui.app.ResetBaselineDialog
import com.teckflame.netmeter.core.findingui.network.InformationalLabel
import com.teckflame.netmeter.core.findingui.network.NetworkFindingDetail
import com.teckflame.netmeter.core.findingui.network.toItem

/**
 * One alert (FR-ALERT-002, UI-SCR-060 detail): the shared finding detail of `:core:findingui` (the same sections and
 * text as App Security's UI-SCR-031 and Network Security's cards): classification, summary, why with the evidence
 * level, each evidence item (one source line per run of items from the same source), what changed, what this doesn't
 * show, and what you can do. App findings offer "Mark as reviewed" / "Dismiss" / "Undo"; network findings say why they
 * can't be marked (OD-059).
 */
@Composable
internal fun AlertDetailScreen(
    content: AlertDetailContent,
    actions: AlertDetailActions,
    label: suspend (String) -> String?,
    modifier: Modifier = Modifier,
    confirmingBaselineReset: Boolean = false,
) {
    val alert = (content as? AlertDetailContent.Result)?.alert
    val title = when (alert) {
        is Alert.AppAlert -> appName(alert.app.app.packageName, label)
        is Alert.NetworkAlert -> stringResource(R.string.feature_alerts_network_subject)
        null -> stringResource(R.string.feature_alerts_title)
    }
    Scaffold(
        modifier = modifier,
        topBar = { NetMeterTopAppBar(title = title, onNavigateUp = actions.onNavigateUp) },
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
                    .testTag(AlertsTestTags.DETAIL),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChecksStatus(
                    phase = checkPhase(
                        hasResult = content is AlertDetailContent.Result,
                        failedWithoutResult = content == AlertDetailContent.Error,
                        progress = (content as? AlertDetailContent.Result)?.progress,
                    ),
                    onTryAgain = actions.onCheckAgain,
                )
                when (content) {
                    AlertDetailContent.Loading, AlertDetailContent.Error -> Unit

                    is AlertDetailContent.Result -> {
                        when (alert) {
                            null -> Text(
                                text = stringResource(R.string.feature_alerts_finding_not_found),
                                style = MaterialTheme.typography.bodyLarge,
                            )

                            is Alert.AppAlert -> AppAlertDetail(alert, title, label, actions)

                            is Alert.NetworkAlert -> NetworkAlertDetail(alert, actions)
                        }
                    }
                }
            }
        }
    }
    // V0.9 step 8: B-01's action "Reset what NetMeter learned" asks first (FR-BASELINE-004).
    if (confirmingBaselineReset && alert is Alert.AppAlert) {
        ResetBaselineDialog(title, actions.onBaselineResetCancelled, actions.onBaselineResetConfirmed)
    }
}

@Composable
private fun AppAlertDetail(
    alert: Alert.AppAlert,
    name: String,
    label: suspend (String) -> String?,
    actions: AlertDetailActions,
) {
    val installerName = alert.app.installSource.installerPackage?.let { appName(it, label) }
    AppFindingDetail(
        finding = alert.finding,
        app = alert.app,
        name = name,
        installerName = installerName,
        markedOn = alert.markedOn,
        actions = AppFindingDetailActions(
            onAction = actions.onAction,
            onMark = actions.onMark,
            onUndo = actions.onUndo,
        ),
    )
}

@Composable
private fun NetworkAlertDetail(alert: Alert.NetworkAlert, actions: AlertDetailActions) {
    val item = alert.finding.toItem() ?: return
    Text(text = stringResource(item.title), style = MaterialTheme.typography.titleMedium)
    InformationalLabel(item.label)
    Text(text = stringResource(item.summary), style = MaterialTheme.typography.bodyLarge)
    NetworkFindingDetail(item, actions.onAction)
    Text(
        text = stringResource(R.string.feature_alerts_network_unmarkable),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}
