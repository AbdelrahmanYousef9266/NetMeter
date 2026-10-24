package com.teckflame.netmeter.feature.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teckflame.netmeter.core.domain.model.ProductAreaId

/** Connects [DashboardViewModel] to the stateless [DashboardScreen]. Only available areas open a screen. */
@Composable
internal fun DashboardRoute(
    onOpenSettings: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenTraffic: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAppSecurity: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenNetworkSecurity: () -> Unit = {},
    onOpenSecurityAlerts: () -> Unit = {},
    onOpenAboutPrivacy: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(
        uiState = uiState,
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::onRetry,
        modifier = modifier,
        onOpenProductArea = { id ->
            when (id) {
                ProductAreaId.NETWORK -> onOpenNetwork()
                ProductAreaId.TRAFFIC -> onOpenTraffic()
                ProductAreaId.APP_SECURITY -> onOpenAppSecurity()
                ProductAreaId.PRIVACY_MONITOR -> onOpenPrivacy()
                ProductAreaId.NETWORK_SECURITY -> onOpenNetworkSecurity()
                ProductAreaId.SECURITY_ALERTS -> onOpenSecurityAlerts()
                else -> Unit // Planned areas are not clickable.
            }
        },
        onOpenAboutPrivacy = onOpenAboutPrivacy,
    )
}
