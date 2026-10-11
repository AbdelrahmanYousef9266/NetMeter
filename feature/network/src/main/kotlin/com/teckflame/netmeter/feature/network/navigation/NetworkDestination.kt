package com.teckflame.netmeter.feature.network.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.teckflame.netmeter.feature.network.NetworkRoute
import kotlinx.serialization.Serializable

/** Type-safe navigation destination of the Network screen (UI-SCR-010). */
@Serializable
data object NetworkDestination

fun NavController.navigateToNetwork() = navigate(NetworkDestination)

/**
 * Registers the Network screen. Navigation to other features is passed in as callbacks from `:app`:
 * [onOpenNetworkSecurity] is the Wi-Fi section's link to Network Security (V0.6).
 */
fun NavGraphBuilder.networkScreen(onNavigateUp: () -> Unit, onOpenNetworkSecurity: () -> Unit = {}) {
    composable<NetworkDestination> {
        NetworkRoute(onNavigateUp = onNavigateUp, onOpenNetworkSecurity = onOpenNetworkSecurity)
    }
}
