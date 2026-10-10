package com.teckflame.netmeter.feature.privacy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/*
 * Routes connect each ViewModel to its stateless screen. Each screen scans when it is resumed and cancels the scan
 * when it is paused (OD-047): nothing runs while Privacy Monitor is not visible.
 */

@Composable
private fun ScanWhileVisible(viewModel: PrivacyScanViewModel) {
    LifecycleResumeEffect(viewModel) {
        viewModel.onVisible()
        onPauseOrDispose { viewModel.onHidden() }
    }
}

@Composable
internal fun PrivacyRoute(
    onNavigateUp: () -> Unit,
    onOpenCapability: (key: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PrivacyViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ScanWhileVisible(viewModel)
    PrivacyScreen(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onCheckAgain = viewModel::onCheckAgain,
        onToggleLimits = viewModel::onToggleLimits,
        onOpenCapability = onOpenCapability,
        modifier = modifier,
    )
}

@Composable
internal fun CapabilityAppsRoute(
    onNavigateUp: () -> Unit,
    onOpenApp: (packageName: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CapabilityAppsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    ScanWhileVisible(viewModel)
    CapabilityAppsScreen(
        uiState = uiState,
        capability = viewModel.capability,
        actions = CapabilityAppsActions(
            onNavigateUp = onNavigateUp,
            onCheckAgain = viewModel::onCheckAgain,
            onOpenSettings = { context.openFirst(viewModel.capability.settingsActions()) },
            onTogglePreinstalled = viewModel::onTogglePreinstalled,
            onOpenApp = onOpenApp,
        ),
        lookups = PrivacyLookups(viewModel::label, viewModel::icon),
        modifier = modifier,
    )
}
