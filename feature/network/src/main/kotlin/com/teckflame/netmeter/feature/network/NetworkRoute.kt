package com.teckflame.netmeter.feature.network

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Connects [NetworkViewModel] to the stateless [NetworkScreen]. Collection is lifecycle-aware: it stops when the
 * screen is below STARTED, which lets the ViewModel release the network callbacks (NFR-BATTERY-001).
 */
@Composable
internal fun NetworkRoute(
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenNetworkSecurity: () -> Unit = {},
    viewModel: NetworkViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    NetworkScreen(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onRetry = viewModel::onRetry,
        onOpenWifiSettings = { context.openWifiSettings() },
        modifier = modifier,
        onOpenNetworkSecurity = onOpenNetworkSecurity,
    )
}

/** Opens Android's Wi-Fi settings, where the user can see the network name (OD-019 option A). */
private fun Context.openWifiSettings() {
    try {
        startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
    } catch (ignored: ActivityNotFoundException) {
        // A device without a Wi-Fi settings screen: there is nothing to open, and the screen stays as it is.
    }
}
