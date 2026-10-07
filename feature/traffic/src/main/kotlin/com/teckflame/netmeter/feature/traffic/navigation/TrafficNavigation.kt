package com.teckflame.netmeter.feature.traffic.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.teckflame.netmeter.feature.traffic.AppUsageRoute
import com.teckflame.netmeter.feature.traffic.TrafficRoute
import com.teckflame.netmeter.feature.traffic.UsageAccessRationaleRoute
import com.teckflame.netmeter.feature.traffic.UsageHistoryRoute
import kotlinx.serialization.Serializable

/** Traffic screen (UI-SCR-020). */
@Serializable
data object TrafficDestination

/** App usage screen (UI-SCR-021). */
@Serializable
data object AppUsageDestination

/** Usage history (UI-SCR-022, V0.4). */
@Serializable
data object UsageHistoryDestination

/** Usage Access rationale (UI-SCR-011). */
@Serializable
data object UsageAccessRationaleDestination

fun NavController.navigateToTraffic() = navigate(TrafficDestination)

/**
 * Registers the traffic screens (Traffic, App usage, Usage history, Usage Access rationale). They navigate among
 * themselves (one feature); navigation to other features goes through `:app`.
 *
 * When Usage Access is granted on the rationale screen, it closes and App usage is shown: the rationale is removed
 * from the back stack, and App usage is opened unless the user came from it (then it is already below).
 */
fun NavGraphBuilder.trafficScreens(navController: NavController) {
    composable<TrafficDestination> {
        TrafficRoute(
            onNavigateUp = navController::navigateUp,
            onOpenAppUsage = { navController.navigate(AppUsageDestination) },
            onOpenUsageHistory = { navController.navigate(UsageHistoryDestination) },
            onSetUpUsageAccess = { navController.navigate(UsageAccessRationaleDestination) },
        )
    }
    composable<UsageHistoryDestination> {
        UsageHistoryRoute(
            onNavigateUp = navController::navigateUp,
            onSetUpUsageAccess = { navController.navigate(UsageAccessRationaleDestination) },
        )
    }
    composable<AppUsageDestination> {
        AppUsageRoute(
            onNavigateUp = navController::navigateUp,
            onSetUpUsageAccess = { navController.navigate(UsageAccessRationaleDestination) },
        )
    }
    composable<UsageAccessRationaleDestination> {
        UsageAccessRationaleRoute(
            onNavigateUp = navController::navigateUp,
            onNotNow = navController::navigateUp,
            onGranted = {
                val cameFromAppUsage =
                    navController.previousBackStackEntry?.destination?.hasRoute<AppUsageDestination>() == true
                navController.popBackStack()
                if (!cameFromAppUsage) navController.navigate(AppUsageDestination)
            },
        )
    }
}
