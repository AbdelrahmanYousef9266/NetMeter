package com.teckflame.netmeter.feature.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Connects [DashboardViewModel] to the stateless [DashboardScreen]. */
@Composable
internal fun DashboardRoute(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(
        uiState = uiState,
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::onRetry,
        modifier = modifier,
    )
}
