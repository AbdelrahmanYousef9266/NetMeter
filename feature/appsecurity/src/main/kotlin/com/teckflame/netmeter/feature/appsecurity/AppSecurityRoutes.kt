package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.findingui.appInfoLinks
import com.teckflame.netmeter.core.findingui.links
import com.teckflame.netmeter.core.findingui.openFirst

/*
 * Routes connect each ViewModel to its stateless screen. Each screen scans when it is resumed (first display, back
 * from Android's settings, back from the background) and cancels the scan when it is paused (OD-047): nothing runs
 * while App Security is not visible.
 */

@Composable
private fun ScanWhileVisible(viewModel: AppScanViewModel) {
    LifecycleResumeEffect(viewModel) {
        viewModel.onVisible()
        onPauseOrDispose { viewModel.onHidden() }
    }
}

@Composable
internal fun AppSecurityListRoute(
    onNavigateUp: () -> Unit,
    onOpenApp: (packageName: String) -> Unit,
    onOpenFinding: (packageName: String, findingId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppSecurityListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ScanWhileVisible(viewModel)
    AppSecurityListScreen(
        uiState = uiState,
        actions = AppSecurityListActions(
            onNavigateUp = onNavigateUp,
            onCheckAgain = viewModel::onCheckAgain,
            onToggleLimits = viewModel::onToggleLimits,
            onToggleSection = viewModel::onToggleSection,
            onOpenApp = onOpenApp,
            onOpenFinding = onOpenFinding,
            onResetRequested = viewModel::onResetRequested,
            onResetCancelled = viewModel::onResetCancelled,
            onResetConfirmed = viewModel::onResetConfirmed,
        ),
        display = DisplayLookups(viewModel::label, viewModel::icon, viewModel::version),
        modifier = modifier,
    )
}

@Composable
internal fun AppDetailRoute(
    onNavigateUp: () -> Unit,
    onOpenFinding: (packageName: String, findingId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    ScanWhileVisible(viewModel)
    AppDetailScreen(
        uiState = uiState,
        packageName = viewModel.packageName,
        onNavigateUp = onNavigateUp,
        onCheckAgain = viewModel::onCheckAgain,
        onToggleSigner = viewModel::onToggleSigner,
        onOpenFinding = onOpenFinding,
        onOpenAppInfo = { context.openFirst(appInfoLinks, viewModel.packageName) },
        display = DisplayLookups(viewModel::label, viewModel::icon, viewModel::version),
        modifier = modifier,
        baselineReset = BaselineResetActions(
            onRequested = viewModel::onBaselineResetRequested,
            onCancelled = viewModel::onBaselineResetCancelled,
            onConfirmed = viewModel::onBaselineResetConfirmed,
        ),
    )
}

@Composable
internal fun FindingDetailRoute(
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FindingDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    ScanWhileVisible(viewModel)
    FindingDetailScreen(
        uiState = uiState,
        packageName = viewModel.packageName,
        actions = FindingDetailActions(
            onNavigateUp = onNavigateUp,
            onCheckAgain = viewModel::onCheckAgain,
            onAction = { action: UserAction ->
                // V0.9 step 8: B-01's "Reset what NetMeter learned" is NetMeter's own action, after a confirmation.
                if (action == UserAction.RESET_BASELINE) {
                    viewModel.onBaselineResetRequested()
                } else {
                    context.openFirst(action.links(), viewModel.packageName)
                }
            },
            onMark = viewModel::onMark,
            onUndo = viewModel::onUndo,
        ),
        display = DisplayLookups(viewModel::label, viewModel::icon, viewModel::version),
        modifier = modifier,
        baselineReset = BaselineResetActions(
            onRequested = viewModel::onBaselineResetRequested,
            onCancelled = viewModel::onBaselineResetCancelled,
            onConfirmed = viewModel::onBaselineResetConfirmed,
        ),
    )
}
