package com.teckflame.netmeter.feature.networksecurity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Connects [NetworkSecurityViewModel] to the stateless [NetworkSecurityScreen]. Collection is lifecycle-aware: it
 * stops when the screen is below STARTED, which lets the ViewModel release the network callbacks (NFR-BATTERY-001).
 */
@Composable
internal fun NetworkSecurityRoute(
    onNavigateUp: () -> Unit,
    onOpenNetwork: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NetworkSecurityViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    NetworkSecurityScreen(
        uiState = uiState,
        actions = NetworkSecurityActions(
            onNavigateUp = onNavigateUp,
            onRetry = viewModel::onRetry,
            onToggleLimits = viewModel::onToggleLimits,
            onToggleFinding = viewModel::onToggleFinding,
            onAction = { action -> context.openFirst(action.links()) },
            onOpenNetwork = onOpenNetwork,
        ),
        modifier = modifier,
    )
}
