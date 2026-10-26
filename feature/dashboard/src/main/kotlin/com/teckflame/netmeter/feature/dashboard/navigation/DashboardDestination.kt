package com.teckflame.netmeter.feature.dashboard.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.teckflame.netmeter.feature.dashboard.DashboardRoute
import kotlinx.serialization.Serializable

/** Type-safe navigation destination of the dashboard (start destination). */
@Serializable
data object DashboardDestination

/** Registers the dashboard. Navigation to other features is passed in as callbacks from `:app`. */
fun NavGraphBuilder.dashboardScreen(
    onOpenSettings: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenTraffic: () -> Unit,
    onOpenAppSecurity: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenNetworkSecurity: () -> Unit = {},
    onOpenSecurityAlerts: () -> Unit = {},
    onOpenAboutPrivacy: () -> Unit = {},
) {
    composable<DashboardDestination> {
        DashboardRoute(
            onOpenSettings = onOpenSettings,
            onOpenNetwork = onOpenNetwork,
            onOpenTraffic = onOpenTraffic,
            onOpenAppSecurity = onOpenAppSecurity,
            onOpenPrivacy = onOpenPrivacy,
            onOpenNetworkSecurity = onOpenNetworkSecurity,
            onOpenSecurityAlerts = onOpenSecurityAlerts,
            onOpenAboutPrivacy = onOpenAboutPrivacy,
        )
    }
}
