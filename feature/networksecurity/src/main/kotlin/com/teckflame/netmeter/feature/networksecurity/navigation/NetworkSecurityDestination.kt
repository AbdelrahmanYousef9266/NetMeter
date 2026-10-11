package com.teckflame.netmeter.feature.networksecurity.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.teckflame.netmeter.feature.networksecurity.NetworkSecurityRoute
import kotlinx.serialization.Serializable

/** Network Security (UI-SCR-050). */
@Serializable
data object NetworkSecurityDestination

fun NavController.navigateToNetworkSecurity() = navigate(NetworkSecurityDestination)

/**
 * Registers Network Security. [onOpenNetwork] opens the Network screen (the proxy host is shown there, never here);
 * `:app` connects it, because features never navigate to each other directly.
 */
fun NavGraphBuilder.networkSecurityScreen(onNavigateUp: () -> Unit, onOpenNetwork: () -> Unit) {
    composable<NetworkSecurityDestination> {
        NetworkSecurityRoute(onNavigateUp = onNavigateUp, onOpenNetwork = onOpenNetwork)
    }
}
