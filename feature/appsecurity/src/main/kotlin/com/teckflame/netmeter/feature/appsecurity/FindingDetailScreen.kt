package com.teckflame.netmeter.feature.appsecurity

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
import com.teckflame.netmeter.core.findingui.app.AppFindingDetail
import com.teckflame.netmeter.core.findingui.app.AppFindingDetailActions
import com.teckflame.netmeter.core.findingui.app.ResetBaselineDialog

/**
 * Stateless finding detail (UI-SCR-031, UI/UX spec §3d), in this order: label and summary; why you're seeing this
 * (with the evidence level in words); what NetMeter found (each item, where it came from, when); what this doesn't
 * show; what you can do (Android's settings, at least one: invariant 7); the safety note for R-01 and R-09; and
 * "Mark as reviewed" / "Dismiss", or the mark with "Undo".
 */
@Composable
internal fun FindingDetailScreen(
    uiState: FindingDetailUiState,
    packageName: String,
    actions: FindingDetailActions,
    modifier: Modifier = Modifier,
    display: DisplayLookups = DisplayLookups.None,
    baselineReset: BaselineResetActions = BaselineResetActions(),
) {
    val name = appName(packageName, display)
    Scaffold(
        modifier = modifier,
        topBar = {
            // V0.96 UX-12 (L-18): a short title; the full name is in the header card.
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_appsecurity_finding_title),
                onNavigateUp = actions.onNavigateUp,
                actions = { CheckAgainButton(actions.onCheckAgain) },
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
                    .testTag(AppSecurityTestTags.FINDING_DETAIL),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScanStatus(uiState.content, actions.onCheckAgain)
                when (val content = uiState.content) {
                    ScanContent.Loading, ScanContent.Error -> Unit

                    is ScanContent.Result -> {
                        val detail = content.value
                        if (detail == null) {
                            Text(
                                text = stringResource(R.string.feature_appsecurity_finding_not_found),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        } else {
                            FindingSections(detail, name, display, actions)
                        }
                    }
                }
            }
        }
    }
    // V0.9 step 8: B-01's action "Reset what NetMeter learned" asks first (FR-BASELINE-004).
    if (uiState.confirmingBaselineReset) {
        ResetBaselineDialog(name, baselineReset.onCancelled, baselineReset.onConfirmed)
    }
}

@Composable
private fun FindingSections(
    detail: FindingDetail,
    name: String,
    display: DisplayLookups,
    actions: FindingDetailActions,
) {
    val installerName = detail.app.installSource.installerPackage?.let { appName(it, display) }
    AppFindingDetail(
        finding = detail.finding,
        app = detail.app,
        name = name,
        installerName = installerName,
        markedOn = detail.markedOn,
        actions = AppFindingDetailActions(
            onAction = actions.onAction,
            onMark = actions.onMark,
            onUndo = actions.onUndo,
        ),
        appIcon = { AppIcon(detail.app.app.packageName, display) },
    )
}
