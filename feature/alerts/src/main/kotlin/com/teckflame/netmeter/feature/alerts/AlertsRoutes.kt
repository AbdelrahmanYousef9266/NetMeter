package com.teckflame.netmeter.feature.alerts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.findingui.links
import com.teckflame.netmeter.core.findingui.openFirst

/*
 * Routes connect each ViewModel to its stateless screen. Each screen runs the checks when it is resumed (first
 * display, back from Android's settings, back from the background) and stops them when it is paused (OD-072):
 * nothing runs while Security Alerts is not visible.
 */

@Composable
private fun CheckWhileVisible(viewModel: AlertsCheckViewModel) {
    LifecycleResumeEffect(viewModel) {
        viewModel.onVisible()
        onPauseOrDispose { viewModel.onHidden() }
    }
}

@Composable
internal fun AlertsRoute(
    onNavigateUp: () -> Unit,
    onOpenAlert: (findingId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AlertsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CheckWhileVisible(viewModel)
    AlertsScreen(
        uiState = uiState,
        actions = AlertsActions(
            onNavigateUp = onNavigateUp,
            onCheckAgain = viewModel::onCheckAgain,
            onAreaFilter = viewModel::onAreaFilter,
            onClassificationFilter = viewModel::onClassificationFilter,
            onToggleSection = viewModel::onToggleSection,
            onToggleLimits = viewModel::onToggleLimits,
            onOpenAlert = onOpenAlert,
        ),
        label = viewModel::label,
        modifier = modifier,
    )
}

@Composable
internal fun AlertDetailRoute(
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AlertDetailViewModel = hiltViewModel(),
) {
    val content by viewModel.uiState.collectAsStateWithLifecycle()
    val confirmingReset by viewModel.confirmingBaselineReset.collectAsStateWithLifecycle()
    val context = LocalContext.current
    CheckWhileVisible(viewModel)
    AlertDetailScreen(
        content = content,
        actions = AlertDetailActions(
            onNavigateUp = onNavigateUp,
            onCheckAgain = viewModel::onCheckAgain,
            onAction = { action: UserAction ->
                val packageName = ((content as? AlertDetailContent.Result)?.alert as? Alert.AppAlert)
                    ?.app?.app?.packageName ?: context.packageName
                // V0.9 step 8: B-01's "Reset what NetMeter learned" is NetMeter's own action, after a confirmation.
                if (action == UserAction.RESET_BASELINE) {
                    viewModel.onBaselineResetRequested()
                } else {
                    context.openFirst(action.links(), packageName)
                }
            },
            onMark = viewModel::onMark,
            onUndo = viewModel::onUndo,
            onBaselineResetCancelled = viewModel::onBaselineResetCancelled,
            onBaselineResetConfirmed = viewModel::onBaselineResetConfirmed,
        ),
        label = viewModel::label,
        modifier = modifier,
        confirmingBaselineReset = confirmingReset,
        icon = viewModel::icon,
    )
}
