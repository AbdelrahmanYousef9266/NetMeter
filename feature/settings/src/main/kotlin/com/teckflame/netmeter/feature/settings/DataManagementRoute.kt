package com.teckflame.netmeter.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Connects [DataManagementScreen] to [DataManagementViewModel] (UI-SCR-023). */
@Composable
internal fun DataManagementRoute(
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DataManagementViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DataManagementScreen(
        uiState = uiState,
        actions = DataManagementActions(
            onNavigateUp = onNavigateUp,
            onRetentionSelected = viewModel::onRetentionSelected,
            onRetentionConfirmed = viewModel::onRetentionConfirmed,
            onRetentionDismissed = viewModel::onRetentionDismissed,
            onDeleteAll = viewModel::onDeleteAll,
            onDeleteAllConfirmed = viewModel::onDeleteAllConfirmed,
            onDeleteAllDismissed = viewModel::onDeleteAllDismissed,
            onMessageShown = viewModel::onMessageShown,
        ),
        modifier = modifier,
    )
}
