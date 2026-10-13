package com.teckflame.netmeter.feature.alerts.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.teckflame.netmeter.feature.alerts.AlertDetailRoute
import com.teckflame.netmeter.feature.alerts.AlertsRoute
import kotlinx.serialization.Serializable

/** Security Alerts (UI-SCR-060). */
@Serializable
data object AlertsDestination

/** One alert (UI-SCR-060 detail). [findingId] is kept by navigation in the ViewModel's saved state. */
@Serializable
internal data class AlertDetailDestination(val findingId: String) {
    companion object {
        const val FINDING_ID = "findingId"
    }
}

/** Opens Security Alerts; the dashboard's Security Alerts card uses it through `:app` (V0.7 step 11). */
fun NavController.navigateToSecurityAlerts() = navigate(AlertsDestination)

/**
 * Registers Security Alerts: the list and an alert's detail. The route argument (the finding id) is kept by
 * navigation across process death; Up and Back return to the previous screen.
 */
fun NavGraphBuilder.alertsScreens(navController: NavController) {
    composable<AlertsDestination> {
        AlertsRoute(
            onNavigateUp = navController::navigateUp,
            onOpenAlert = { navController.navigate(AlertDetailDestination(it)) },
        )
    }
    composable<AlertDetailDestination> {
        AlertDetailRoute(onNavigateUp = navController::navigateUp)
    }
}
