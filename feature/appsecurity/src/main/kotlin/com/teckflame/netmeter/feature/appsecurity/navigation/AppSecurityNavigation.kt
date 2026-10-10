package com.teckflame.netmeter.feature.appsecurity.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.teckflame.netmeter.feature.appsecurity.AppDetailRoute
import com.teckflame.netmeter.feature.appsecurity.AppSecurityListRoute
import com.teckflame.netmeter.feature.appsecurity.FindingDetailRoute
import kotlinx.serialization.Serializable

/** App Security list (UI-SCR-030). */
@Serializable
data object AppSecurityDestination

/** An app's detail (UI-SCR-030). [packageName] is kept by navigation in the ViewModel's saved state. */
@Serializable
internal data class AppDetailDestination(val packageName: String) {
    companion object {
        const val PACKAGE_NAME = "packageName"
    }
}

/** A finding (UI-SCR-031). */
@Serializable
internal data class FindingDetailDestination(val packageName: String, val findingId: String) {
    companion object {
        const val PACKAGE_NAME = "packageName"
        const val FINDING_ID = "findingId"
    }
}

fun NavController.navigateToAppSecurity() = navigate(AppSecurityDestination)

/** Opens one app's detail (UI-SCR-030); Privacy Monitor's app lists use it through `:app` (step 11). */
fun NavController.navigateToAppDetail(packageName: String) = navigate(AppDetailDestination(packageName))

/**
 * Registers the App Security screens: the list, an app's detail (UI-SCR-030), and a finding (UI-SCR-031). The
 * route arguments (package name, finding id) are kept by navigation across process death (TC-V05-021). The
 * dashboard's App Security card opens the list (step 11).
 */
fun NavGraphBuilder.appSecurityScreens(navController: NavController) {
    composable<AppSecurityDestination> {
        AppSecurityListRoute(
            onNavigateUp = navController::navigateUp,
            onOpenApp = { navController.navigate(AppDetailDestination(it)) },
            onOpenFinding = { packageName, findingId ->
                navController.navigate(FindingDetailDestination(packageName, findingId))
            },
        )
    }
    composable<AppDetailDestination> {
        AppDetailRoute(
            onNavigateUp = navController::navigateUp,
            onOpenFinding = { packageName, findingId ->
                navController.navigate(FindingDetailDestination(packageName, findingId))
            },
        )
    }
    composable<FindingDetailDestination> {
        FindingDetailRoute(onNavigateUp = navController::navigateUp)
    }
}
